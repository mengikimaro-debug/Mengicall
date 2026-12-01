package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Ensures MengiCall's notification channels and call protection readiness
 * are immediately initialized after Android boots or after app updates.
 */
class MengiBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            try {
                CallNotificationManager.ensureChannels(context.applicationContext)
                if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    GitHubAppUpdater.cleanupCachedApks(context.applicationContext)
                }
            } catch (_: Throwable) {
                // Safe no-op if device is still in direct boot before credential unlock
            }
        }
    }
}
