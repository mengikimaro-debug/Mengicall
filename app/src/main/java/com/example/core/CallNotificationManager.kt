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

    const val CHANNEL_INCOMING_CALLS = "mengicall_incoming_calls_v2"
    const val CHANNEL_CALL_FOREGROUND_SILENT = "mengicall_call_foreground_silent_v1"
    const val CHANNEL_ACTIVE_CALL = "mengicall_active_call_v2"

    const val NOTIFICATION_ID_CALL = 4101

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val ringtoneUri = runCatching { RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) }.getOrNull()
            val ringtoneAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val incomingChannel = NotificationChannel(
                CHANNEL_INCOMING_CALLS,
                context.getString(R.string.channel_incoming_calls),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Single authoritative incoming call alert when MengiCall is in background or screen is locked"
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 420L, 260L, 420L)
                if (ringtoneUri != null) {
                    setSound(ringtoneUri, ringtoneAttributes)
                }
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

            manager.createNotificationChannel(incomingChannel)
            manager.createNotificationChannel(silentForegroundChannel)
            manager.createNotificationChannel(activeChannel)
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

    private fun createOpenCallPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(MainActivity.EXTRA_OPEN_CALL_POPUP, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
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
     * Used ONLY when MengiCall is NOT already on screen so there is strictly ONE popup.
     */
    fun buildIncomingCallNotification(
        context: Context,
        callerName: String,
        phoneNumber: String,
        simSlotLabel: String = "Line 1",
        useFullScreenIntent: Boolean = false
    ): Notification {
        ensureChannels(context)
        val contentPending = createOpenCallPendingIntent(context, 100)
        val answerPending = createActionBroadcastPendingIntent(
            context,
            101,
            CallNotificationActionReceiver.ACTION_ANSWER_POPUP
        )
        val declinePending = createActionBroadcastPendingIntent(
            context,
            102,
            CallNotificationActionReceiver.ACTION_DECLINE_CALL
        )

        val displayTitle = callerName.ifBlank { phoneNumber.ifBlank { "Incoming Call" } }
        val callerPerson = Person.Builder()
            .setName(displayTitle)
            .setImportant(true)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(displayTitle)
            .setContentText("Incoming call • $simSlotLabel • $phoneNumber")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentPending)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePending,
                    answerPending
                )
            )

        if (useFullScreenIntent) {
            builder.setFullScreenIntent(contentPending, true)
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
        val contentPending = createOpenCallPendingIntent(context, 106)
        val answerPending = createActionBroadcastPendingIntent(
            context,
            101,
            CallNotificationActionReceiver.ACTION_ANSWER_POPUP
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
        useFullScreenIntent: Boolean = false
    ) {
        if (!canPostNotifications(context)) return
        val notification = buildIncomingCallNotification(
            context = context,
            callerName = callerName,
            phoneNumber = phoneNumber,
            simSlotLabel = simSlotLabel,
            useFullScreenIntent = useFullScreenIntent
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
}
