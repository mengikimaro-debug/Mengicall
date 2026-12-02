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
                val launched = if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    runCatching {
                        context.startActivity(confirmIntent)
                        true
                    }.getOrDefault(false)
                } else {
                    false
                }

                if (!launched && !apkPath.isNullOrBlank()) {
                    GitHubAppUpdater.launchSystemPackageInstaller(context, java.io.File(apkPath))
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
                GitHubAppUpdater.onInstallFailed("Usakinishaji wa toleo jipya umeghairiwa (Update cancelled).")
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                GitHubAppUpdater.onInstallFailed(
                    "Toleo la zamani kwenye simu lilitumia saini ya muda (Old build signature conflict). " +
                        "Ondoa toleo la zamani mara hii moja tu; kuanzia toleo hili jipya updates zote zitaingia moja kwa moja bila kufuta app."
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                GitHubAppUpdater.onInstallFailed("Hakuna nafasi ya kutosha kwenye simu (Not enough storage space).")
            }

            else -> {
                val fallbackLaunched = if (!apkPath.isNullOrBlank()) {
                    GitHubAppUpdater.launchSystemPackageInstaller(context, java.io.File(apkPath))
                } else {
                    false
                }
                if (!fallbackLaunched) {
                    val detail = statusMessage.ifBlank { "Android installer returned status $status" }
                    GitHubAppUpdater.onInstallFailed("Update install failed: $detail")
                }
            }
        }
    }
}
