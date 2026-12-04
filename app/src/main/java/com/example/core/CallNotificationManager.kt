package com.example.core

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.telecom.CallNotificationActionReceiver
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Android System Call Notification Manager.
 *
 * Drives all Pop-up Calls natively under the Android OS using official [NotificationCompat.CallStyle]:
 * - [CHANNEL_INCOMING_CALLS] (IMPORTANCE_HIGH, CATEGORY_CALL): Android System heads-up incoming call
 *   pop-up with native Answer / Decline controls, plus fullScreenIntent when the screen is locked/off.
 * - [CHANNEL_ACTIVE_CALL] (IMPORTANCE_DEFAULT, silent): Android System ongoing call pop-up & status
 *   bar chip with chronometer, Hang Up, Mute, and Speaker actions.
 * - [CHANNEL_CALL_FOREGROUND_SILENT] (IMPORTANCE_LOW): Quiet foreground indicator strictly while
 *   the Full-Screen call screen is actively displayed on screen.
 */
object CallNotificationManager {

    const val CHANNEL_INCOMING_CALLS = "mengicall_incoming_calls_v3"
    private const val LEGACY_CHANNEL_INCOMING_CALLS_V2 = "mengicall_incoming_calls_v2"
    const val CHANNEL_CALL_FOREGROUND_SILENT = "mengicall_call_foreground_silent_v1"
    const val CHANNEL_ACTIVE_CALL = "mengicall_active_call_v2"
    const val CHANNEL_MISSED_CALLS = "mengicall_missed_calls_v1"
    const val CHANNEL_APP_UPDATES = "mengicall_app_updates_v1"

    const val NOTIFICATION_ID_CALL = 4101
    private const val NOTIFICATION_ID_MISSED_BASE = 4200
    const val NOTIFICATION_ID_APP_UPDATE = 4301
    private const val MISSED_DEDUP_WINDOW_MS = 6_000L

    private val missedCountsByKey = ConcurrentHashMap<String, Int>()
    private val lastMissedAtByKey = ConcurrentHashMap<String, Long>()
    private val activeMissedNotificationIds = CopyOnWriteArraySet<Int>()
    private val hideSavedCallerNumber = AtomicBoolean(false)

    fun setHideSavedCallerNumber(enabled: Boolean) {
        hideSavedCallerNumber.set(enabled)
    }

    fun isHideSavedCallerNumberEnabled(): Boolean = hideSavedCallerNumber.get()

    /**
     * Returns true when the user has enabled hiding saved numbers during calls AND [callerName]
     * is a genuine saved contact name distinct from the raw [phoneNumber].
     * Unsaved numbers always continue to show their phone number.
     */
    fun shouldHideCallerNumber(
        hideSetting: Boolean,
        callerName: String,
        phoneNumber: String,
        isSavedContact: Boolean = true
    ): Boolean {
        if (!hideSetting || !isSavedContact) return false
        val cleanName = callerName.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanName.isBlank() || cleanPhone.isBlank()) return false
        if (cleanName.equals("Unknown Number", ignoreCase = true) ||
            cleanName.equals("Unknown Caller", ignoreCase = true) ||
            cleanName.equals("Incoming Call", ignoreCase = true) ||
            cleanName.equals("Conference Call", ignoreCase = true)
        ) return false
        if (cleanName == cleanPhone) return false
        val normName = CryptoManager.normalizePhone(cleanName)
        val normPhone = CryptoManager.normalizePhone(cleanPhone)
        if (normName.isNotBlank() && normPhone.isNotBlank() && normName == normPhone) return false
        return true
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            // Clean up legacy incoming channel that had a competing notification sound
            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_INCOMING_CALLS_V2) }

            // Android Telecom natively plays the device/SIM/contact ringtone for our Default Dialer
            // InCallService, so this high-priority CallStyle channel keeps sound/vibration null to
            // prevent double-ringing or audio-focus cutoffs while ensuring full heads-up & lockscreen display.
            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_CALLS,
                context.getString(R.string.channel_incoming_calls),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming call heads-up pop-up and full-screen lockscreen alerts"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                runCatching { setBypassDnd(true) }
            }

            val silentForegroundChannel = NotificationChannel(
                CHANNEL_CALL_FOREGROUND_SILENT,
                "Active Call Background Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Quiet status-bar indicator while MengiCall call screen is open (prevents duplicate popups)"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val activeChannel = NotificationChannel(
                CHANNEL_ACTIVE_CALL,
                context.getString(R.string.channel_active_calls),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Android system ongoing call pop-up and quick controls"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val missedSoundUri = runCatching {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            }.getOrNull()
            val missedSoundAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val missedChannel = NotificationChannel(
                CHANNEL_MISSED_CALLS,
                context.getString(R.string.channel_missed_calls),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Missed call alerts with quick Call Back and Message actions"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 180L, 110L, 180L)
                if (missedSoundUri != null) {
                    setSound(missedSoundUri, missedSoundAttrs)
                }
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val updatesChannel = NotificationChannel(
                CHANNEL_APP_UPDATES,
                context.getString(R.string.channel_app_updates),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Automatic MengiCall release downloads and one-tap in-place installation alerts"
                enableVibration(false)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            manager.createNotificationChannel(incomingChannel)
            manager.createNotificationChannel(silentForegroundChannel)
            manager.createNotificationChannel(activeChannel)
            manager.createNotificationChannel(missedChannel)
            manager.createNotificationChannel(updatesChannel)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun createOpenCallPendingIntent(
        context: Context,
        requestCode: Int,
        isFullScreenLaunch: Boolean = false
    ): PendingIntent {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                if (isFullScreenLaunch) Intent.FLAG_ACTIVITY_NO_USER_ACTION else 0
            putExtra(MainActivity.EXTRA_OPEN_CALL_POPUP, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createAnswerActivityPendingIntent(
        context: Context,
        requestCode: Int,
        forceFullScreen: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, com.example.telecom.CallActionActivity::class.java).apply {
            action = com.example.telecom.CallActionActivity.ACTION_ANSWER_CALL
            putExtra(com.example.telecom.CallActionActivity.EXTRA_FORCE_FULLSCREEN, forceFullScreen)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_ANIMATION or
                Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createActionBroadcastPendingIntent(
        context: Context,
        requestCode: Int,
        action: String
    ): PendingIntent {
        val intent = Intent(context, CallNotificationActionReceiver::class.java).apply {
            this.action = action
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Builds the official Android [NotificationCompat.CallStyle.forIncomingCall] notification.
     * Used when MengiCall is in the background or screen is locked so Android shows a single
     * heads-up pop-up banner when unlocked and full-screen incoming UI when locked/off.
     */
    fun buildIncomingCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        simSlotLabel: String = "Line 1",
        useFullScreenIntent: Boolean = true,
        isSavedContact: Boolean = true
    ): Notification {
        ensureChannels(context)
        val contentPending = createOpenCallPendingIntent(context, 100, isFullScreenLaunch = false)
        val fullScreenPending = createOpenCallPendingIntent(context, 108, isFullScreenLaunch = true)
        val answerPending = createAnswerActivityPendingIntent(
            context = context,
            requestCode = 101,
            forceFullScreen = false
        )
        val declinePending = createActionBroadcastPendingIntent(
            context,
            102,
            CallNotificationActionReceiver.ACTION_DECLINE_CALL
        )

        val displayTitle = callerName.ifBlank { phoneNumber.ifBlank { "Incoming Call" } }
        val hideNumber = shouldHideCallerNumber(
            hideSetting = hideSavedCallerNumber.get(),
            callerName = displayTitle,
            phoneNumber = phoneNumber,
            isSavedContact = isSavedContact
        )
        val callerPerson = Person.Builder()
            .setName(displayTitle)
            .setImportant(true)
            .build()

        val contentSubtitle = buildString {
            append("Incoming call")
            append(" • ")
            append(simSlotLabel)
            if (!hideNumber && phoneNumber.isNotBlank() && displayTitle != phoneNumber) {
                append(" • ")
                append(phoneNumber)
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(displayTitle)
            .setContentText(contentSubtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPending)
            .addPerson(callerPerson)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePending,
                    answerPending
                )
            )

        if (useFullScreenIntent) {
            builder.setFullScreenIntent(fullScreenPending, true)
        }

        return builder.build().apply {
            flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
        }
    }

    /**
     * Builds a minimized, non-heads-up ongoing foreground notification on [CHANNEL_CALL_FOREGROUND_SILENT]
     * (`IMPORTANCE_LOW`, silent) that still provides full [NotificationCompat.CallStyle] controls
     * (Answer / Decline when incoming, or Hang Up / Mute / Speaker when active) whenever the user pulls
     * down the phone's Notification Bar or swipes away the heads-up pop-up.
     */
    fun buildSilentInAppCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        statusLabel: String,
        isIncoming: Boolean = false,
        isMuted: Boolean = false,
        isSpeakerOn: Boolean = false
    ): Notification {
        ensureChannels(context)
        val contentPending = createOpenCallPendingIntent(context, 106, isFullScreenLaunch = false)
        val answerPending = createAnswerActivityPendingIntent(
            context = context,
            requestCode = 109,
            forceFullScreen = false
        )
        val declinePending = createActionBroadcastPendingIntent(
            context,
            102,
            CallNotificationActionReceiver.ACTION_DECLINE_CALL
        )
        val mutePending = createActionBroadcastPendingIntent(
            context,
            104,
            CallNotificationActionReceiver.ACTION_TOGGLE_MUTE
        )
        val hangupPending = createActionBroadcastPendingIntent(
            context,
            105,
            CallNotificationActionReceiver.ACTION_HANGUP_CALL
        )
        val speakerPending = createActionBroadcastPendingIntent(
            context,
            107,
            CallNotificationActionReceiver.ACTION_TOGGLE_SPEAKER
        )

        val displayTitle = callerName.ifBlank { phoneNumber.ifBlank { "MengiCall" } }
        val callerPerson = Person.Builder()
            .setName(displayTitle)
            .setImportant(true)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_CALL_FOREGROUND_SILENT)
            .setSmallIcon(
                if (isIncoming) android.R.drawable.sym_call_incoming
                else android.R.drawable.sym_action_call
            )
            .setContentTitle(displayTitle)
            .setContentText(statusLabel)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(!isIncoming)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPending)
            .addPerson(callerPerson)

        if (isIncoming) {
            builder.setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePending,
                    answerPending
                )
            )
        } else {
            builder.setStyle(
                NotificationCompat.CallStyle.forOngoingCall(
                    callerPerson,
                    hangupPending
                )
            )
            builder.addAction(
                android.R.drawable.ic_lock_silent_mode,
                if (isMuted) "Unmute" else "Mute",
                mutePending
            )
            builder.addAction(
                android.R.drawable.ic_lock_silent_mode_off,
                if (isSpeakerOn) "Earpiece" else "Speaker",
                speakerPending
            )
        }

        return builder.build().apply {
            flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
        }
    }

    /**
     * Builds the official Android [NotificationCompat.CallStyle.forOngoingCall] notification
     * for active/connected calls with Hang Up, Mute, and Speaker system controls.
     */
    fun buildActiveCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        isMuted: Boolean,
        isSpeakerOn: Boolean = false,
        simSlotLabel: String = "Line 1"
    ): Notification {
        ensureChannels(context)
        val contentPending = createOpenCallPendingIntent(context, 103)
        val mutePending = createActionBroadcastPendingIntent(
            context,
            104,
            CallNotificationActionReceiver.ACTION_TOGGLE_MUTE
        )
        val hangupPending = createActionBroadcastPendingIntent(
            context,
            105,
            CallNotificationActionReceiver.ACTION_HANGUP_CALL
        )
        val speakerPending = createActionBroadcastPendingIntent(
            context,
            107,
            CallNotificationActionReceiver.ACTION_TOGGLE_SPEAKER
        )

        val displayTitle = callerName.ifBlank { phoneNumber.ifBlank { "Active Call" } }
        val callerPerson = Person.Builder()
            .setName(displayTitle)
            .setImportant(true)
            .build()

        val statusText = buildString {
            append(simSlotLabel)
            append(" • Ongoing call")
            if (isMuted) append(" • Muted")
            if (isSpeakerOn) append(" • Speaker")
        }

        return NotificationCompat.Builder(context, CHANNEL_ACTIVE_CALL)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle(displayTitle)
            .setContentText(statusText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPending)
            .addPerson(callerPerson)
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(
                    callerPerson,
                    hangupPending
                )
            )
            .addAction(
                android.R.drawable.ic_lock_silent_mode,
                if (isMuted) "Unmute" else "Mute",
                mutePending
            )
            .addAction(
                android.R.drawable.ic_lock_silent_mode_off,
                if (isSpeakerOn) "Earpiece" else "Speaker",
                speakerPending
            )
            .build()
            .apply {
                flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
            }
    }

    fun showIncomingCallPopupNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        simSlotLabel: String = "Line 1",
        useFullScreenIntent: Boolean = false,
        isSavedContact: Boolean = true
    ) {
        if (!canPostNotifications(context)) return
        val notification = buildIncomingCallNotification(
            context = context,
            callerName = callerName,
            phoneNumber = phoneNumber,
            simSlotLabel = simSlotLabel,
            useFullScreenIntent = useFullScreenIntent,
            isSavedContact = isSavedContact
        )
        notifyCall(context, notification)
    }

    fun showSilentInAppCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        statusLabel: String,
        isIncoming: Boolean = false,
        isMuted: Boolean = false,
        isSpeakerOn: Boolean = false
    ) {
        if (!canPostNotifications(context)) return
        val notification = buildSilentInAppCallNotification(
            context = context,
            callerName = callerName,
            phoneNumber = phoneNumber,
            statusLabel = statusLabel,
            isIncoming = isIncoming,
            isMuted = isMuted,
            isSpeakerOn = isSpeakerOn
        )
        notifyCall(context, notification)
    }

    fun showActiveCallPopupNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        isMuted: Boolean,
        isSpeakerOn: Boolean = false,
        simSlotLabel: String = "Line 1"
    ) {
        if (!canPostNotifications(context)) return
        val notification = buildActiveCallNotification(
            context = context,
            callerName = callerName,
            phoneNumber = phoneNumber,
            isMuted = isMuted,
            isSpeakerOn = isSpeakerOn,
            simSlotLabel = simSlotLabel
        )
        notifyCall(context, notification)
    }

    private fun notifyCall(context: Context, notification: Notification) {
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_CALL, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun dismissCallNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_CALL)
        } catch (_: Throwable) {
            // Ignore
        }
    }

    private fun missedNotificationKey(phoneNumber: String): String {
        val norm = CryptoManager.normalizePhone(phoneNumber)
        return norm.ifBlank { phoneNumber.trim().ifBlank { "unknown_missed" } }
    }

    private fun missedNotificationIdForKey(key: String): Int {
        return NOTIFICATION_ID_MISSED_BASE + (abs(key.hashCode()) % 500)
    }

    /**
     * Posts a native Android Missed Call notification in the system notification bar with
     * one-tap Call Back and Message actions, and opens the Recents tab when tapped.
     *
     * Deduplicates back-to-back calls (e.g., InCallService DISCONNECTED + Telecom
     * ACTION_SHOW_MISSED_CALLS_NOTIFICATION or async contact-name updates) within
     * [MISSED_DEDUP_WINDOW_MS] so it updates cleanly without double-buzzing.
     */
    fun showMissedCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        simSlotLabel: String? = null,
        explicitCount: Int? = null,
        isSilentUpdate: Boolean = false,
        timestampMs: Long = System.currentTimeMillis(),
        isSavedContact: Boolean = true
    ) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!canPostNotifications(appContext)) return

        val cleanPhone = phoneNumber.trim()
        val key = missedNotificationKey(cleanPhone)
        val notifId = missedNotificationIdForKey(key)
        val now = System.currentTimeMillis()
        val lastPostedAt = lastMissedAtByKey[key] ?: 0L
        val isDuplicateBurst = (now - lastPostedAt) in 1L..MISSED_DEDUP_WINDOW_MS

        val resolvedCount = when {
            isSilentUpdate -> (missedCountsByKey[key] ?: explicitCount ?: 1).coerceAtLeast(1)
            explicitCount != null && explicitCount > 0 -> {
                val existing = missedCountsByKey[key] ?: 0
                if (isDuplicateBurst) maxOf(existing, explicitCount) else explicitCount
            }
            isDuplicateBurst -> (missedCountsByKey[key] ?: 1).coerceAtLeast(1)
            else -> ((missedCountsByKey[key] ?: 0) + 1).coerceAtLeast(1)
        }
        missedCountsByKey[key] = resolvedCount
        if (!isSilentUpdate) {
            lastMissedAtByKey[key] = now
        }

        val displayTitle = callerName.trim().ifBlank {
            cleanPhone.ifBlank { "Unknown Caller" }
        }
        val titleText = if (resolvedCount > 1) {
            "$resolvedCount missed calls"
        } else {
            "Missed call"
        }
        val hideNumber = shouldHideCallerNumber(
            hideSetting = hideSavedCallerNumber.get(),
            callerName = displayTitle,
            phoneNumber = cleanPhone,
            isSavedContact = isSavedContact
        )
        val bodyText = buildString {
            append(displayTitle)
            if (!hideNumber && cleanPhone.isNotBlank() && displayTitle != cleanPhone) {
                append(" • ")
                append(cleanPhone)
            }
            if (!simSlotLabel.isNullOrBlank()) {
                append(" • ")
                append(simSlotLabel)
            }
        }

        val openRecentsIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(MainActivity.EXTRA_OPEN_RECENTS_TAB, true)
        }
        val contentPending = PendingIntent.getActivity(
            appContext,
            notifId,
            openRecentsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_MISSED_CALLS)
            .setSmallIcon(android.R.drawable.stat_notify_missed_call)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MISSED_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setWhen(timestampMs)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setOngoing(false)
            .setOnlyAlertOnce(isSilentUpdate || isDuplicateBurst)
            .setNumber(resolvedCount)
            .setContentIntent(contentPending)

        if (isSilentUpdate || isDuplicateBurst) {
            builder.setSilent(true)
        }

        if (cleanPhone.isNotBlank() && cleanPhone != "Unknown Number") {
            val callBackIntent = Intent(appContext, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_CALL_BACK_MISSED
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE_NUMBER, cleanPhone)
                putExtra(CallNotificationActionReceiver.EXTRA_CALLER_NAME, displayTitle)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
            }
            val callBackPending = PendingIntent.getBroadcast(
                appContext,
                notifId * 10 + 1,
                callBackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.sym_action_call,
                "Call back",
                callBackPending
            )

            val messageIntent = Intent(appContext, CallNotificationActionReceiver::class.java).apply {
                action = CallNotificationActionReceiver.ACTION_MESSAGE_MISSED
                putExtra(CallNotificationActionReceiver.EXTRA_PHONE_NUMBER, cleanPhone)
                putExtra(CallNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
            }
            val messagePending = PendingIntent.getBroadcast(
                appContext,
                notifId * 10 + 2,
                messageIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.sym_action_chat,
                "Message",
                messagePending
            )
        }

        try {
            NotificationManagerCompat.from(appContext).notify(notifId, builder.build())
            activeMissedNotificationIds.add(notifId)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS revoked
        }
    }

    /**
     * Dismisses a specific missed-call notification by phone/ID or clears all active missed-call
     * notifications (e.g., when the user opens the Recents tab).
     */
    fun dismissMissedCallNotifications(
        context: Context,
        phoneNumber: String? = null,
        notificationId: Int? = null
    ) {
        val manager = NotificationManagerCompat.from(context.applicationContext)
        try {
            if (notificationId != null && notificationId >= NOTIFICATION_ID_MISSED_BASE) {
                manager.cancel(notificationId)
                activeMissedNotificationIds.remove(notificationId)
            }
            if (!phoneNumber.isNullOrBlank()) {
                val key = missedNotificationKey(phoneNumber)
                val id = missedNotificationIdForKey(key)
                manager.cancel(id)
                activeMissedNotificationIds.remove(id)
                missedCountsByKey.remove(key)
                lastMissedAtByKey.remove(key)
            } else if (notificationId == null) {
                activeMissedNotificationIds.forEach { id ->
                    manager.cancel(id)
                }
                activeMissedNotificationIds.clear()
                missedCountsByKey.clear()
                lastMissedAtByKey.clear()
            }
        } catch (_: Throwable) {
            // Ignore
        }
    }

    /**
     * Posts a high-priority system notification when a verified MengiCall release update is ready
     * to install or needs one-time install permission while the app is in the background.
     */
    fun showAppUpdateNotification(
        context: Context,
        title: String,
        body: String,
        tapIntent: Intent
    ) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!canPostNotifications(appContext)) return
        runCatching {
            val safeIntent = Intent(tapIntent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pending = PendingIntent.getActivity(
                appContext,
                NOTIFICATION_ID_APP_UPDATE,
                safeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(appContext, CHANNEL_APP_UPDATES)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID_APP_UPDATE, notification)
        }
    }

    fun dismissAppUpdateNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID_APP_UPDATE)
        }
    }
}
