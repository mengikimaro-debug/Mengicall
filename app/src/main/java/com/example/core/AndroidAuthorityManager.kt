package com.example.core

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.telecom.CallSessionController

enum class AuthorityActionType {
    DEFAULT_DIALER_ROLE,
    CALL_SCREENING_ROLE,
    RUNTIME_PERMISSIONS,
    FULL_SCREEN_INTENT,
    DO_NOT_DISTURB_ACCESS,
    BATTERY_UNRESTRICTED,
    NOTIFICATIONS_SETTINGS,
    INSTALL_UNKNOWN_APPS
}

data class AuthorityCapabilityStatus(
    val id: String,
    val title: String,
    val subtitle: String,
    val granted: Boolean,
    val actionType: AuthorityActionType,
    val actionLabel: String
)

data class AndroidAuthoritySnapshot(
    val isDefaultDialer: Boolean = false,
    val isCallScreeningActive: Boolean = false,
    val hasCallAndPhonePermissions: Boolean = false,
    val hasContactsPermissions: Boolean = false,
    val hasCallLogPermissions: Boolean = false,
    val hasAudioAndBluetoothPermissions: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val hasFullScreenCallAuthority: Boolean = false,
    val hasDoNotDisturbOverride: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val canInstallAppUpdates: Boolean = false,
    val items: List<AuthorityCapabilityStatus> = emptyList()
) {
    val grantedCount: Int get() = items.count { it.granted }
    val totalCount: Int get() = items.size.coerceAtLeast(1)
    val readinessPercent: Int get() = ((grantedCount * 100f) / totalCount.toFloat()).toInt().coerceIn(0, 100)
    val isFullAuthorityActive: Boolean get() = items.isNotEmpty() && items.all { it.granted }
}

/**
 * Central Android System Authority & Permissions Controller for MengiCall.
 * Evaluates live system roles, runtime telecom/contacts/call-log/audio/Bluetooth permissions,
 * full-screen incoming call wake authority, DND override, battery readiness, and launches
 * native Android system settings screens cleanly.
 */
object AndroidAuthorityManager {

    fun getAllRuntimePermissions(): Array<String> {
        val perms = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.RECORD_AUDIO
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            perms.add(Manifest.permission.ANSWER_PHONE_CALLS)
            perms.add(Manifest.permission.READ_PHONE_NUMBERS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            perms.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return perms.toTypedArray()
    }

    fun getMissingRuntimePermissions(context: Context): Array<String> {
        return getAllRuntimePermissions().filter { perm ->
            ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
        }.toTypedArray()
    }

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun canUseFullScreenCalls(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.canUseFullScreenIntent() == true
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        } catch (_: Throwable) {
            true
        }
    }

    fun hasDoNotDisturbAccess(context: Context): Boolean {
        return try {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.isNotificationPolicyAccessGranted == true
        } catch (_: Throwable) {
            false
        }
    }

    fun isBatteryUnrestricted(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(PowerManager::class.java)
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } catch (_: Throwable) {
            false
        }
    }

    fun inspectAuthority(context: Context): AndroidAuthoritySnapshot {
        val defaultDialer = CallSessionController.isDefaultDialer(context)
        val callScreening = CallSessionController.isCallScreeningHeld(context)

        val phoneCore = isGranted(context, Manifest.permission.CALL_PHONE) &&
            isGranted(context, Manifest.permission.READ_PHONE_STATE) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
                (isGranted(context, Manifest.permission.ANSWER_PHONE_CALLS) &&
                    isGranted(context, Manifest.permission.READ_PHONE_NUMBERS)))

        val contactsOk = isGranted(context, Manifest.permission.READ_CONTACTS) &&
            isGranted(context, Manifest.permission.WRITE_CONTACTS)

        val callLogOk = isGranted(context, Manifest.permission.READ_CALL_LOG) &&
            isGranted(context, Manifest.permission.WRITE_CALL_LOG)

        val audioBtOk = isGranted(context, Manifest.permission.RECORD_AUDIO) &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                isGranted(context, Manifest.permission.BLUETOOTH_CONNECT))

        val notificationsOk = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                isGranted(context, Manifest.permission.POST_NOTIFICATIONS))

        val fullScreenOk = canUseFullScreenCalls(context)
        val dndOk = hasDoNotDisturbAccess(context)
        val batteryOk = isBatteryUnrestricted(context)
        val installUpdatesOk = GitHubAppUpdater.canRequestPackageInstalls(context)

        val items = listOf(
            AuthorityCapabilityStatus(
                id = "default_dialer",
                title = "Default Phone & Dialer Authority",
                subtitle = "Full system control to place, answer, hold, DTMF & route Dual-SIM calls",
                granted = defaultDialer,
                actionType = AuthorityActionType.DEFAULT_DIALER_ROLE,
                actionLabel = if (defaultDialer) "Active" else "Set Default"
            ),
            AuthorityCapabilityStatus(
                id = "call_screening",
                title = "System Call Screening & Auto-Blocker",
                subtitle = "Block unknown, spam & 5x/3h repeat callers at Android telecom level",
                granted = callScreening,
                actionType = AuthorityActionType.CALL_SCREENING_ROLE,
                actionLabel = if (callScreening) "Active" else "Enable"
            ),
            AuthorityCapabilityStatus(
                id = "phone_sim",
                title = "Direct Calling, Answer & Dual-SIM Lines",
                subtitle = "CALL_PHONE, READ_PHONE_STATE, ANSWER_PHONE_CALLS & SIM numbers",
                granted = phoneCore,
                actionType = AuthorityActionType.RUNTIME_PERMISSIONS,
                actionLabel = if (phoneCore) "Granted" else "Grant"
            ),
            AuthorityCapabilityStatus(
                id = "contacts_sync",
                title = "Full Device Contacts Read & Write",
                subtitle = "Sync, save, edit and manage Android phonebook contacts directly",
                granted = contactsOk,
                actionType = AuthorityActionType.RUNTIME_PERMISSIONS,
                actionLabel = if (contactsOk) "Granted" else "Grant"
            ),
            AuthorityCapabilityStatus(
                id = "call_log_control",
                title = "Full Call History Read & Delete",
                subtitle = "View complete device call logs, analytics & permanently delete calls",
                granted = callLogOk,
                actionType = AuthorityActionType.RUNTIME_PERMISSIONS,
                actionLabel = if (callLogOk) "Granted" else "Grant"
            ),
            AuthorityCapabilityStatus(
                id = "audio_bt",
                title = "HD Call Recording & Bluetooth Audio",
                subtitle = "Microphone recording, speakerphone & Bluetooth headset/car routing",
                granted = audioBtOk,
                actionType = AuthorityActionType.RUNTIME_PERMISSIONS,
                actionLabel = if (audioBtOk) "Granted" else "Grant"
            ),
            AuthorityCapabilityStatus(
                id = "notifications_alerts",
                title = "Incoming Call Pop-up Notifications",
                subtitle = "High-priority heads-up call pop-ups and active call controls",
                granted = notificationsOk,
                actionType = AuthorityActionType.NOTIFICATIONS_SETTINGS,
                actionLabel = if (notificationsOk) "Allowed" else "Allow"
            ),
            AuthorityCapabilityStatus(
                id = "fullscreen_wake",
                title = "Lockscreen Instant Wake & Full-Screen Call",
                subtitle = "Immediately wake locked screen when incoming calls arrive",
                granted = fullScreenOk,
                actionType = AuthorityActionType.FULL_SCREEN_INTENT,
                actionLabel = if (fullScreenOk) "Allowed" else "Enable"
            ),
            AuthorityCapabilityStatus(
                id = "dnd_override",
                title = "Do Not Disturb & Emergency Ring Control",
                subtitle = "Allow Emergency SOS calls and priority alerts through DND mode",
                granted = dndOk,
                actionType = AuthorityActionType.DO_NOT_DISTURB_ACCESS,
                actionLabel = if (dndOk) "Allowed" else "Enable"
            ),
            AuthorityCapabilityStatus(
                id = "battery_unrestricted",
                title = "Unrestricted Background Call Readiness",
                subtitle = "Prevent Android battery sleep from delaying incoming call pop-ups",
                granted = batteryOk,
                actionType = AuthorityActionType.BATTERY_UNRESTRICTED,
                actionLabel = if (batteryOk) "Unrestricted" else "Allow"
            ),
            AuthorityCapabilityStatus(
                id = "install_app_updates",
                title = "In-Place Auto-Update Installer",
                subtitle = "Allow MengiCall to install signed upgrades over itself without losing data",
                granted = installUpdatesOk,
                actionType = AuthorityActionType.INSTALL_UNKNOWN_APPS,
                actionLabel = if (installUpdatesOk) "Allowed" else "Allow"
            )
        )

        return AndroidAuthoritySnapshot(
            isDefaultDialer = defaultDialer,
            isCallScreeningActive = callScreening,
            hasCallAndPhonePermissions = phoneCore,
            hasContactsPermissions = contactsOk,
            hasCallLogPermissions = callLogOk,
            hasAudioAndBluetoothPermissions = audioBtOk,
            hasNotificationPermission = notificationsOk,
            hasFullScreenCallAuthority = fullScreenOk,
            hasDoNotDisturbOverride = dndOk,
            isBatteryUnrestricted = batteryOk,
            canInstallAppUpdates = installUpdatesOk,
            items = items
        )
    }

    fun openFullScreenIntentSettings(context: Context): Boolean {
        return launchSafe(
            context,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            } else {
                createAppNotificationsIntent(context)
            },
            fallback = createAppNotificationsIntent(context)
        )
    }

    fun openDoNotDisturbSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            fallback = createAppDetailsIntent(context)
        )
    }

    fun openBatteryUnrestrictedSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            fallback = createAppDetailsIntent(context)
        )
    }

    fun openAppNotificationsSettings(context: Context): Boolean {
        return launchSafe(
            context,
            createAppNotificationsIntent(context),
            fallback = createAppDetailsIntent(context)
        )
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        return launchSafe(context, createAppDetailsIntent(context))
    }

    fun openCallingAccountsSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(TelecomManager.ACTION_CHANGE_PHONE_ACCOUNTS),
            fallback = Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
        )
    }

    fun openDefaultAppsSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openSoundAndRingtoneSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(Settings.ACTION_SOUND_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS)
        )
    }

    fun openBluetoothSettings(context: Context): Boolean {
        return launchSafe(
            context,
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            fallback = Intent(Settings.ACTION_SETTINGS)
        )
    }

    private fun createAppNotificationsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            createAppDetailsIntent(context)
        }
    }

    private fun createAppDetailsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }

    private fun launchSafe(context: Context, primary: Intent, fallback: Intent? = null): Boolean {
        val intents = listOfNotNull(primary, fallback)
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: Throwable) {
                // Try fallback
            }
        }
        return false
    }
}
