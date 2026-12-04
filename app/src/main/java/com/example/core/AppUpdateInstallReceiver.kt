package com.example.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Receives Android PackageInstaller session results for MengiCall's automatic GitHub Release updates.
 * Hands confirmation intents to the active foreground Activity (preventing Android 10–16 Background
 * Activity Launch blocks) and distinguishes version downgrade vs signing certificate mismatch.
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
                    if (GitHubAppUpdater.isForegroundUiActive) {
                        // Foreground Activity launches this immediately (100% immune to Android 14/15/16 BAL blocks)
                        GitHubAppUpdater.onPendingUserAction(confirmIntent, apkPath)
                    } else {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        val launched = runCatching {
                            context.startActivity(confirmIntent)
                            true
                        }.getOrDefault(false)
                        if (!launched) {
                            GitHubAppUpdater.onPendingUserAction(confirmIntent, apkPath)
                            val label = versionName.ifBlank { "latest" }
                            CallNotificationManager.showAppUpdateNotification(
                                context = context,
                                title = "MengiCall $label Update Ready",
                                body = "Tap to install in-place without losing your data.",
                                tapIntent = confirmIntent
                            )
                        }
                    }
                } else if (!apkPath.isNullOrBlank()) {
                    GitHubAppUpdater.launchSystemPackageInstaller(context, java.io.File(apkPath))
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                CallNotificationManager.dismissAppUpdateNotification(context)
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
                val upper = statusMessage.uppercase()
                val msg = if (upper.contains("DOWNGRADE")) {
                    "Toleo hili lina Build Code ndogo kuliko lililopo kwenye simu (Version downgrade). " +
                        "Weka toleo lenye namba kubwa zaidi ya toleo."
                } else {
                    "Toleo la zamani kwenye simu lilitumia saini tofauti ya APK (Signing key conflict). " +
                        "Ondoa app ya zamani mara hii moja tu kisha weka toleo hili; baada ya hapo updates zote zijazo kutoka chanzo kimoja zitaingia moja kwa moja bila kufuta app."
                }
                GitHubAppUpdater.onInstallFailed(msg)
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                GitHubAppUpdater.onInstallFailed("Hakuna nafasi ya kutosha kwenye simu (Not enough storage space).")
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                GitHubAppUpdater.onInstallFailed("Faili ya APK ya toleo jipya haikukamilika au imeharibika. Tafadhali jaribu kupakua tena.")
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                GitHubAppUpdater.onInstallFailed("Toleo hili la APK haliendani na mfumo wa simu hii.")
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE -> {
                val fallbackLaunched = if (!apkPath.isNullOrBlank()) {
                    GitHubAppUpdater.launchSystemPackageInstaller(context, java.io.File(apkPath))
                } else {
                    false
                }
                if (!fallbackLaunched) {
                    val detail = statusMessage.ifBlank { "Android installer blocked session ($status)" }
                    GitHubAppUpdater.onInstallFailed("Update install failed: $detail")
                }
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
