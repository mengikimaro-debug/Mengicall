package com.example.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Handles quick action buttons on Pop-up Call Notifications even when MengiCall is closed.
 */
class CallNotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_ANSWER_POPUP -> {
                CallSessionController.answerCall(context, keepPopupIfPopup = true)
            }
            ACTION_DECLINE_CALL, ACTION_HANGUP_CALL -> {
                CallSessionController.endOrRejectCall(context)
            }
            ACTION_TOGGLE_MUTE -> {
                CallSessionController.toggleMute(context)
            }
            ACTION_TOGGLE_SPEAKER -> {
                CallSessionController.toggleSpeaker(context)
            }
        }
    }

    companion object {
        const val ACTION_ANSWER_POPUP = "com.example.mengicall.ACTION_ANSWER_POPUP"
        const val ACTION_DECLINE_CALL = "com.example.mengicall.ACTION_DECLINE_CALL"
        const val ACTION_HANGUP_CALL = "com.example.mengicall.ACTION_HANGUP_CALL"
        const val ACTION_TOGGLE_MUTE = "com.example.mengicall.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.mengicall.ACTION_TOGGLE_SPEAKER"
    }
}
