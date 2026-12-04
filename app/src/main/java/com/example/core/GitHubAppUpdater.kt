package com.example.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256AssetUrl: String?,
    val publishedAt: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object RepoNotConfigured : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String, val checkedAtMs: Long) : AppUpdateState
    data class UpdateAvailable(val release: GitHubReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class Verifying(val release: GitHubReleaseInfo) : AppUpdateState
    data class PermissionRequired(
        val release: GitHubReleaseInfo,
        val apkPath: String
    ) : AppUpdateState
    data class Installing(val release: GitHubReleaseInfo) : AppUpdateState
    data class Installed(val versionName: String) : AppUpdateState
    data class Error(
        val message: String,
        val release: GitHubReleaseInfo? = null
    ) : AppUpdateState
}

/**
 * Automatic GitHub Releases updater for MengiCall.
 * Checks the latest published GitHub Release, downloads the signed release APK,
 * verifies SHA-256 integrity against SHA256SUMS.txt when present, and commits
 * an Android PackageInstaller session configured for unattended self-updates on Android 12+.
 */
object GitHubAppUpdater {

    const val ACTION_INSTALL_RESULT = "com.example.action.MENGICALL_UPDATE_INSTALL_RESULT"
    const val EXTRA_VERSION_NAME = "extra_update_version_name"
    const val EXTRA_APK_PATH = "extra_update_apk_path"

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000

    data class PendingInstallConfirmation(
        val intent: Intent,
        val apkPath: String?,
        val id: Long = System.nanoTime()
    )

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val _pendingConfirmIntent = MutableStateFlow<PendingInstallConfirmation?>(null)
    val pendingConfirmIntent: StateFlow<PendingInstallConfirmation?> = _pendingConfirmIntent.asStateFlow()

    @Volatile
    var isForegroundUiActive: Boolean = false

    @Volatile
    private var activeDownloadTag: String? = null

    @Volatile
    private var userDismissedInstallTag: String? = null

    fun consumePendingConfirmIntent(id: Long) {
        if (_pendingConfirmIntent.value?.id == id) {
            _pendingConfirmIntent.value = null
        }
    }

    internal fun onPendingUserAction(confirmIntent: Intent, apkPath: String?) {
        _pendingConfirmIntent.value = PendingInstallConfirmation(
            intent = confirmIntent,
            apkPath = apkPath
        )
    }

    fun getInstalledSigningKeyShortId(context: Context): String {
        val installedInfo = getInstalledPackageInfoWithSignatures(context) ?: return "UNKNOWN"
        val firstCert = extractSigningCertSha256Set(installedInfo).firstOrNull() ?: return "UNKNOWN"
        return firstCert.take(8).uppercase()
    }

    fun resolveEffectiveRepo(savedRepo: String): String {
        val cleanedSaved = normalizeRepoSlug(savedRepo)
        if (cleanedSaved.isNotEmpty()) return cleanedSaved
        return normalizeRepoSlug(BuildConfig.GITHUB_REPO)
    }

    /**
     * Accepts "owner/repo", "https://github.com/owner/repo", or "https://github.com/owner/repo.git".
     */
    fun normalizeRepoSlug(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = trimmed.split('/').filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        }.getOrDefault(false)
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remoteParts = parseNumericVersionParts(remoteVersion)
        val currentParts = parseNumericVersionParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseNumericVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').mapNotNull { segment ->
            segment.filter { it.isDigit() }.toIntOrNull()
        }
    }

    suspend fun checkAndAutoInstallIfAvailable(
        context: Context,
        repoSlug: String,
        autoDownloadAndInstall: Boolean,
        silentIfUnconfigured: Boolean = false
    ) {
        val normalizedRepo = normalizeRepoSlug(repoSlug)
        if (normalizedRepo.isEmpty()) {
            if (!silentIfUnconfigured) {
                _state.value = AppUpdateState.RepoNotConfigured
            }
            return
        }

        // Do not interrupt an active download or install
        val current = _state.value
        if (current is AppUpdateState.Downloading ||
            current is AppUpdateState.Verifying ||
            current is AppUpdateState.Installing
        ) {
            return
        }

        _state.value = AppUpdateState.Checking
        val releaseResult = fetchLatestRelease(normalizedRepo)
        releaseResult.onFailure { err ->
            if (!silentIfUnconfigured) {
                _state.value = AppUpdateState.Error(err.message ?: "Could not check GitHub Releases")
            } else {
                _state.value = AppUpdateState.Idle
            }
        }.onSuccess { release ->
            val currentVersion = BuildConfig.VERSION_NAME
            if (!isNewerVersion(release.versionName, currentVersion)) {
                _state.value = AppUpdateState.UpToDate(
                    currentVersion = currentVersion,
                    checkedAtMs = System.currentTimeMillis()
                )
                return
            }

            _state.value = AppUpdateState.UpdateAvailable(release)
            if (autoDownloadAndInstall) {
                downloadVerifyAndInstall(context, release)
            }
        }
    }

    suspend fun downloadVerifyAndInstall(context: Context, release: GitHubReleaseInfo) {
        if (activeDownloadTag == release.tagName &&
            (_state.value is AppUpdateState.Downloading || _state.value is AppUpdateState.Installing)
        ) {
            return
        }

        activeDownloadTag = release.tagName
        if (userDismissedInstallTag == release.tagName) {
            userDismissedInstallTag = null
        }
        try {
            val apkFile = downloadApk(context, release)
            _state.value = AppUpdateState.Verifying(release)
            verifySha256IfAvailable(apkFile, release)
            installApkAutomatically(context, apkFile, release)
        } catch (e: Exception) {
            _state.value = AppUpdateState.Error(
                message = e.message ?: "Automatic update failed",
                release = release
            )
        } finally {
            activeDownloadTag = null
        }
    }

    suspend fun resumeInstallIfPermissionGranted(
        context: Context,
        autoUpdateEnabled: Boolean = true
    ): Boolean {
        if (!canRequestPackageInstalls(context)) return false
        return when (val current = _state.value) {
            is AppUpdateState.PermissionRequired -> {
                runCatching {
                    val apkFile = File(current.apkPath)
                    if (!apkFile.exists()) {
                        downloadVerifyAndInstall(context, current.release)
                    } else {
                        _state.value = AppUpdateState.Verifying(current.release)
                        verifySha256IfAvailable(apkFile, current.release)
                        installApkAutomatically(context, apkFile, current.release)
                    }
                    true
                }.getOrElse { err ->
                    _state.value = AppUpdateState.Error(
                        message = err.message ?: "Could not resume update install",
                        release = current.release
                    )
                    false
                }
            }
            is AppUpdateState.UpdateAvailable -> {
                if (!autoUpdateEnabled || userDismissedInstallTag == current.release.tagName) return false
                downloadVerifyAndInstall(context, current.release)
                true
            }
            else -> false
        }
    }

    internal fun onConfirmUiDismissedIfStillInstalling(wasCanceledByUser: Boolean = true) {
        val current = _state.value as? AppUpdateState.Installing ?: return
        if (_pendingConfirmIntent.value != null) return
        if (wasCanceledByUser) {
            userDismissedInstallTag = current.release.tagName
        }
        _state.value = AppUpdateState.UpdateAvailable(current.release)
    }

    suspend fun fetchLatestRelease(normalizedRepo: String): Result<GitHubReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL("https://api.github.com/repos/$normalizedRepo/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "MengiCall-Android/${BuildConfig.VERSION_NAME}")
                }
                try {
                    val code = conn.responseCode
                    if (code == 404) {
                        throw IllegalStateException("No published GitHub Release found for $normalizedRepo")
                    }
                    if (code == 403) {
                        throw IllegalStateException("GitHub API rate limit reached. Try again shortly.")
                    }
                    if (code !in 200..299) {
                        throw IllegalStateException("GitHub Releases returned HTTP $code")
                    }

                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name").trim()
                    if (tagName.isBlank()) {
                        throw IllegalStateException("Latest release has no tag name")
                    }
                    val versionName = tagName.removePrefix("v").removePrefix("V")
                    val title = json.optString("name").ifBlank { "MengiCall $tagName" }
                    val notes = json.optString("body").trim()
                    val htmlUrl = json.optString("html_url").trim()
                    val publishedAt = json.optString("published_at").trim()

                    val assets = json.optJSONArray("assets")
                    var chosenApkName = ""
                    var chosenApkUrl = ""
                    var chosenApkSize = 0L
                    var sha256Url: String? = null

                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name")
                            val dlUrl = asset.optString("browser_download_url")
                            val size = asset.optLong("size", 0L)
                            if (name.equals("SHA256SUMS.txt", ignoreCase = true) && dlUrl.isNotBlank()) {
                                sha256Url = dlUrl
                            } else if (name.endsWith(".apk", ignoreCase = true) && dlUrl.isNotBlank()) {
                                val isReleaseApk = name.contains("release", ignoreCase = true)
                                if (chosenApkUrl.isEmpty() || isReleaseApk) {
                                    chosenApkName = name
                                    chosenApkUrl = dlUrl
                                    chosenApkSize = size
                                }
                            }
                        }
                    }

                    if (chosenApkUrl.isBlank()) {
                        throw IllegalStateException("Release $tagName has no APK file attached")
                    }

                    GitHubReleaseInfo(
                        tagName = tagName,
                        versionName = versionName,
                        title = title,
                        releaseNotes = notes,
                        htmlUrl = htmlUrl,
                        apkName = chosenApkName,
                        apkDownloadUrl = chosenApkUrl,
                        apkSizeBytes = chosenApkSize,
                        sha256AssetUrl = sha256Url,
                        publishedAt = publishedAt
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    private suspend fun downloadApk(context: Context, release: GitHubReleaseInfo): File =
        withContext(Dispatchers.IO) {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val safeName = release.apkName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "mengicall-${release.versionName}.apk" }
            val tempFile = File(updatesDir, "$safeName.part")
            val targetFile = File(updatesDir, safeName)

            // Clean up any stale/unrelated APKs or partial downloads
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".part")) && old.name != safeName) {
                    old.delete()
                }
            }

            // Reuse previously downloaded APK if its exact file size and package structure are valid
            if (targetFile.exists() &&
                targetFile.length() > 0L &&
                release.apkSizeBytes > 0L &&
                targetFile.length() == release.apkSizeBytes &&
                getArchivePackageInfoWithSignatures(context, targetFile) != null
            ) {
                return@withContext targetFile
            }
            if (targetFile.exists()) targetFile.delete()
            if (tempFile.exists()) tempFile.delete()

            val conn = openFollowingRedirects(release.apkDownloadUrl)
            try {
                val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
                var downloaded = 0L
                var lastPct = -1

                _state.value = AppUpdateState.Downloading(
                    release = release,
                    progressPercent = 0,
                    downloadedBytes = 0L,
                    totalBytes = totalBytes
                )

                BufferedInputStream(conn.inputStream).use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val pct = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                0
                            }
                            if (pct != lastPct) {
                                lastPct = pct
                                _state.value = AppUpdateState.Downloading(
                                    release = release,
                                    progressPercent = pct,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes
                                )
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                conn.disconnect()
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            targetFile
        }

    private suspend fun verifySha256IfAvailable(apkFile: File, release: GitHubReleaseInfo) =
        withContext(Dispatchers.IO) {
            val shaUrl = release.sha256AssetUrl ?: return@withContext
            val sumsText = runCatching {
                val conn = openFollowingRedirects(shaUrl)
                try {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull() ?: return@withContext

            val expectedHash = sumsText.lineSequence()
                .map { it.trim() }
                .firstOrNull { line ->
                    line.contains(release.apkName, ignoreCase = true)
                }
                ?.split(Regex("\\s+"))
                ?.firstOrNull()
                ?.lowercase()
                ?.takeIf { it.length == 64 }
                ?: return@withContext

            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(apkFile).use { fis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = fis.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                apkFile.delete()
                throw SecurityException("APK SHA-256 verification failed. Update aborted for safety.")
            }
        }

    suspend fun installApkAutomatically(
        context: Context,
        apkFile: File,
        release: GitHubReleaseInfo
    ) = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            throw IllegalStateException("Downloaded APK file is missing or empty.")
        }

        // Verify the downloaded file is a complete, valid APK archive and check in-place compatibility
        val archiveInfo = getArchivePackageInfoWithSignatures(context, apkFile)
        if (archiveInfo == null) {
            apkFile.delete()
            throw IllegalStateException("Downloaded APK package is incomplete or corrupted. Please try again.")
        }

        if (archiveInfo.packageName != context.packageName) {
            apkFile.delete()
            throw IllegalStateException(
                "APK mpya ina Package ID tofauti (${archiveInfo.packageName}) na MengiCall (${context.packageName})."
            )
        }

        val installedInfo = getInstalledPackageInfoWithSignatures(context)
        if (installedInfo != null) {
            val installedCode = getLongVersionCodeCompat(installedInfo)
            val newCode = getLongVersionCodeCompat(archiveInfo)
            if (newCode < installedCode) {
                apkFile.delete()
                throw IllegalStateException(
                    "Toleo hili lina Build Code ndogo ($newCode) kuliko iliyopo kwenye simu ($installedCode). " +
                        "Android hairuhusu kushusha toleo (version downgrade). Pakia toleo jipya lenye Build Code kubwa zaidi."
                )
            }

            val installedCerts = extractSigningCertSha256Set(installedInfo)
            val newCerts = extractSigningCertSha256Set(archiveInfo)
            if (installedCerts.isNotEmpty() && newCerts.isNotEmpty() && installedCerts.intersect(newCerts).isEmpty()) {
                val oldKey = installedCerts.first().take(8).uppercase()
                val newKey = newCerts.first().take(8).uppercase()
                throw IllegalStateException(
                    "Saini ya APK mpya ($newKey) inatofautiana na app iliyopo kwenye simu ($oldKey). " +
                        "Hii hutokea ukichanganya APK ya AI Studio na APK ya GitHub au toleo la zamani. " +
                        "Ondoa app ya zamani mara hii moja tu kisha weka toleo hili; kuanzia hapo updates zote zijazo kutoka chanzo hicho kimoja zitaingia moja kwa moja bila kufuta app."
                )
            }
        }

        if (!canRequestPackageInstalls(context)) {
            _state.value = AppUpdateState.PermissionRequired(
                release = release,
                apkPath = apkFile.absolutePath
            )
            if (!isForegroundUiActive) {
                CallNotificationManager.showAppUpdateNotification(
                    context = context,
                    title = "MengiCall ${release.tagName} Ready",
                    body = "Tap to allow in-place updates once and install automatically.",
                    tapIntent = createUnknownSourcesSettingsIntent(context)
                )
            }
            return@withContext
        }

        _state.value = AppUpdateState.Installing(release)

        val sessionCommitted = runCatching {
            val installer = context.packageManager.packageInstaller
            // Abandon any leftover/stale sessions from earlier attempts so they never block in-place upgrades
            runCatching {
                installer.mySessions.forEach { oldSession ->
                    runCatching { installer.abandonSession(oldSession.sessionId) }
                }
            }

            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apkFile.length())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    setInstallReason(PackageManager.INSTALL_REASON_USER)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    runCatching { setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    runCatching { setRequestUpdateOwnership(true) }
                    runCatching { setDontKillApp(false) }
                }
            }

            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                FileInputStream(apkFile).use { input ->
                    session.openWrite("mengicall_update.apk", 0L, apkFile.length()).use { out ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                        }
                        session.fsync(out)
                    }
                }

                val callbackIntent = Intent(context, AppUpdateInstallReceiver::class.java).apply {
                    action = ACTION_INSTALL_RESULT
                    setPackage(context.packageName)
                    putExtra(EXTRA_VERSION_NAME, release.versionName)
                    putExtra(EXTRA_APK_PATH, apkFile.absolutePath)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val statusIntent = PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    callbackIntent,
                    flags
                )
                session.commit(statusIntent.intentSender)
            }
            true
        }.getOrElse { false }

        if (!sessionCommitted) {
            // Clean fallback to system APK installer intent via FileProvider for direct in-place upgrade
            launchSystemPackageInstaller(context, apkFile)
        }
    }

    private fun getLongVersionCodeCompat(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun getInstalledPackageInfoWithSignatures(context: Context): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNATURES
            )
        }
    }.getOrNull()

    private fun getArchivePackageInfoWithSignatures(context: Context, apkFile: File): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.GET_SIGNATURES
            )
        }
    }.getOrNull()

    private fun extractSigningCertSha256Set(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners.orEmpty()
                else -> signingInfo.signingCertificateHistory.orEmpty()
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures.orEmpty()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        return signatures.mapNotNull { sig ->
            runCatching {
                digest.reset()
                digest.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    fun launchSystemPackageInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, context.packageName)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun openFollowingRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                useCaches = false
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "MengiCall-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing Location header")
                }
                currentUrl = location
            } else if (code in 200..299) {
                return conn
            } else {
                conn.disconnect()
                throw IllegalStateException("Download failed with HTTP $code")
            }
        }
        throw IllegalStateException("Too many redirects while downloading update")
    }

    internal fun onInstallSucceeded(context: Context, versionName: String, apkPath: String?) {
        userDismissedInstallTag = null
        if (!apkPath.isNullOrBlank()) {
            runCatching { File(apkPath).delete() }
        }
        CallNotificationManager.dismissAppUpdateNotification(context)
        cleanupCachedApks(context)
        _state.value = AppUpdateState.Installed(versionName)
    }

    internal fun onInstallFailed(message: String) {
        val currentRelease = when (val s = _state.value) {
            is AppUpdateState.Installing -> s.release
            is AppUpdateState.PermissionRequired -> s.release
            is AppUpdateState.UpdateAvailable -> s.release
            is AppUpdateState.Error -> s.release
            else -> null
        }
        _state.value = AppUpdateState.Error(message = message, release = currentRelease)
    }

    fun cleanupCachedApks(context: Context) {
        runCatching {
            File(context.cacheDir, "updates").listFiles()?.forEach { file ->
                if (file.isFile) file.delete()
            }
        }
    }
}
