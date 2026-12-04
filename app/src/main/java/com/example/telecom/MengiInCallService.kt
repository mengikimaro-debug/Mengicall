package com.example.telecom

import android.app.Notification
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.app.ServiceCompat
import com.example.core.CallNotificationManager

/**
 * Self-reliant Android Telecom InCallService enabling MengiCall to serve as the authoritative
 * system Default Phone App with Foreground Service protection (phoneCall) and real-time audio sync.
 */
class MengiInCallService : InCallService() {

    private var isRunningForeground = false

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)
            CallSessionController.onSystemCallStateChanged(applicationContext, call, state)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details?) {
            super.onDetailsChanged(call, details)
            CallSessionController.onSystemCallDetailsChanged(applicationContext, call)
        }

        override fun onChildrenChanged(call: Call, children: MutableList<Call>?) {
            super.onChildrenChanged(call, children)
            CallSessionController.onSystemConferenceChanged(applicationContext)
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>?) {
            super.onConferenceableCallsChanged(call, conferenceableCalls)
            CallSessionController.onSystemConferenceChanged(applicationContext)
        }
    }

    override fun onCreate() {
        super.onCreate()
        CallNotificationManager.ensureChannels(applicationContext)
        CallSessionController.syncPrivacyPreferenceFromStorage(applicationContext)
        CallSessionController.attachInCallService(this)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        call.registerCallback(callCallback)
        CallSessionController.onSystemCallAdded(applicationContext, call)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        CallSessionController.onSystemCallRemoved(applicationContext, call)
    }

    @Deprecated("Deprecated in Android API 34, kept for broad device audio state sync")
    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        if (audioState != null) {
            CallSessionController.onSystemCallAudioStateChanged(
                isMuted = audioState.isMuted,
                isSpeakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER
            )
        }
    }

    /**
     * Promotes this InCallService as a protected Foreground Phone Call Service once, then updates
     * the existing notification cleanly via NotificationManagerCompat so repeated call detail
     * updates never reset the heads-up pop-up or drop user taps on Answer/Decline.
     */
    fun promoteOrUpdateForeground(notification: Notification) {
        if (isRunningForeground) {
            try {
                androidx.core.app.NotificationManagerCompat.from(this)
                    .notify(CallNotificationManager.NOTIFICATION_ID_CALL, notification)
                return
            } catch (_: Throwable) {
                // Fall through to startForeground re-sync
            }
        }
        try {
            val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                CallNotificationManager.NOTIFICATION_ID_CALL,
                notification,
                fgType
            )
            isRunningForeground = true
        } catch (_: Throwable) {
            // Fallback directly to NotificationManagerCompat so incoming call popup is NEVER lost
            try {
                androidx.core.app.NotificationManagerCompat.from(this)
                    .notify(CallNotificationManager.NOTIFICATION_ID_CALL, notification)
            } catch (_: Throwable) {
                // Permission revoked
            }
        }
    }

    fun demoteForeground() {
        if (!isRunningForeground) return
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
            // Ignore
        } finally {
            isRunningForeground = false
        }
    }

    override fun onDestroy() {
        com.example.core.HapticVibrationManager.stopVibration(applicationContext)
        demoteForeground()
        CallNotificationManager.dismissCallNotification(applicationContext)
        CallSessionController.attachInCallService(null)
        super.onDestroy()
    }
}
