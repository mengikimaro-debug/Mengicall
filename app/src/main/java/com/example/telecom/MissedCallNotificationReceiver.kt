package com.example.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.TelecomManager
import com.example.core.CallNotificationManager

/**
 * Receives Android Telecom's official [TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION]
 * broadcast whenever MengiCall is the Default Phone App and missed calls occur or are cleared.
 */
class MissedCallNotificationReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION) return
        CallNotificationManager.ensureChannels(context.applicationContext)
        val count = intent.getIntExtra(TelecomManager.EXTRA_NOTIFICATION_COUNT, 0)
        val phoneNumber = intent.getStringExtra(TelecomManager.EXTRA_NOTIFICATION_PHONE_NUMBER)
        CallSessionController.handleSystemMissedCallsBroadcast(
            context = context.applicationContext,
            missedCount = count,
            phoneNumber = phoneNumber
        )
    }
}
