package com.example.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.core.CallNotificationManager

/**
 * Handles quick action buttons on Pop-up Call & Missed Call Notifications even when MengiCall is closed.
 */
class CallNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        when (intent?.action) {
            ACTION_ANSWER_POPUP -> {
                CallSessionController.answerCall(appContext, keepPopupIfPopup = true)
            }
            ACTION_DECLINE_CALL, ACTION_HANGUP_CALL -> {
                CallSessionController.endOrRejectCall(appContext)
            }
            ACTION_TOGGLE_MUTE -> {
                CallSessionController.toggleMute(appContext)
            }
            ACTION_TOGGLE_SPEAKER -> {
                CallSessionController.toggleSpeaker(appContext)
            }
            ACTION_CALL_BACK_MISSED -> {
                val phone = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty().trim()
                val name = intent.getStringExtra(EXTRA_CALLER_NAME).orEmpty().trim()
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1).takeIf { it > 0 }
                CallNotificationManager.dismissMissedCallNotifications(
                    context = appContext,
                    phoneNumber = phone.ifBlank { null },
                    notificationId = notifId
                )
                if (phone.isNotBlank()) {
                    CallSessionController.placeOutgoingCall(
                        context = appContext,
                        phoneNumber = phone,
                        callerName = name
                    )
                }
            }
            ACTION_MESSAGE_MISSED -> {
                val phone = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty().trim()
                val notifId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1).takeIf { it > 0 }
                CallNotificationManager.dismissMissedCallNotifications(
                    context = appContext,
                    phoneNumber = phone.ifBlank { null },
                    notificationId = notifId
                )
                if (phone.isNotBlank()) {
                    runCatching {
                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        appContext.startActivity(smsIntent)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_ANSWER_POPUP = "com.example.mengicall.ACTION_ANSWER_POPUP"
        const val ACTION_DECLINE_CALL = "com.example.mengicall.ACTION_DECLINE_CALL"
        const val ACTION_HANGUP_CALL = "com.example.mengicall.ACTION_HANGUP_CALL"
        const val ACTION_TOGGLE_MUTE = "com.example.mengicall.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.mengicall.ACTION_TOGGLE_SPEAKER"
        const val ACTION_CALL_BACK_MISSED = "com.example.mengicall.ACTION_CALL_BACK_MISSED"
        const val ACTION_MESSAGE_MISSED = "com.example.mengicall.ACTION_MESSAGE_MISSED"

        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
