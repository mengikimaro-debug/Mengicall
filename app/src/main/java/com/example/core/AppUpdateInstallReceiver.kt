package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Receives Android PackageInstaller session results for MengiCall's automatic GitHub Release updates.
 * Automatically launches Android's system confirmation screen if the OS requires user confirmation,
 * or finalizes unattended self-installs on Android 12+.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        val versionName = intent.getStringExtra(GitHubAppUpdater.EXTRA_VERSION_NAME).orEmpty()
        val apkPath = intent.getStringExtra(GitHubAppUpdater.EXTRA_APK_PATH)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(confirmIntent) }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                GitHubAppUpdater.onInstallSucceeded(
                    context = context,
                    versionName = versionName.ifBlank { "latest" },
                    apkPath = apkPath
                )
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                GitHubAppUpdater.onInstallFailed("Update installation was cancelled.")
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                GitHubAppUpdater.onInstallFailed(
                    "Signature conflict: make sure all GitHub Releases use the same upload keystore secrets."
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                GitHubAppUpdater.onInstallFailed("Not enough storage space to install the update.")
            }

            else -> {
                val detail = statusMessage.ifBlank { "Android installer returned status $status" }
                GitHubAppUpdater.onInstallFailed("Update install failed: $detail")
            }
        }
    }
}
