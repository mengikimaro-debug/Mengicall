package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.BackupCryptoEngine
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date
import java.util.UUID

enum class FirestoreOperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET
}

data class CloudUser(
    val uid: String,
    val displayName: String,
    val email: String
)

class GoogleSignInException(
    override val message: String,
    val isUserCancelled: Boolean = false,
    val needsAddGoogleAccount: Boolean = false,
    cause: Throwable? = null
) : Exception(message, cause)

@Keep
@IgnoreExtraProperties
data class CloudVaultBackup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val deviceName: String = "",
    val encryptedPayload: String = "",
    val contactCount: Int = 0,
    val blockedCount: Int = 0,
    val messageCount: Int = 0,
    val shortcutCount: Int = 0,
    val checksumSha256: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

/**
 * Authenticated Cloud Backup & Restore Repository backed by Firebase Auth (Google Sign-In via
 * Jetpack Credential Manager) and Firebase Firestore using the provisioned named database.
 */
class CloudBackupRepository(private val appContext: Context) {

    private fun safeAuth(): FirebaseAuth? {
        return runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            Firebase.auth
        }.getOrNull()
    }

    private fun safeFirestore(): FirebaseFirestore? {
        return runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            val dbId = appContext.getString(R.string.firestore_database_id).trim()
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
        }.getOrNull()
    }

    private val secureRandom = SecureRandom()

    val currentUserFlow: Flow<CloudUser?> = callbackFlow {
        val firebaseAuth = safeAuth()
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { authInstance ->
            val user = runCatching { authInstance.currentUser }.getOrNull()
            trySend(
                user?.let {
                    CloudUser(
                        uid = it.uid,
                        displayName = it.displayName?.takeIf { n -> n.isNotBlank() } ?: "MengiCall User",
                        email = it.email.orEmpty()
                    )
                }
            )
        }
        val registered = runCatching {
            firebaseAuth.addAuthStateListener(listener)
        }.isSuccess
        if (!registered) {
            trySend(null)
        }
        awaitClose {
            if (registered) {
                runCatching { firebaseAuth.removeAuthStateListener(listener) }
            }
        }
    }

    private fun requireUserId(): String =
        safeAuth()?.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to use Cloud Backup & Restore.")

    private fun userBackupsPath(uid: String): String = "users/$uid/vaultBackups"

    fun observeCloudBackups(uid: String): Flow<List<CloudVaultBackup>> {
        val firebaseAuth = safeAuth()
        val db = safeFirestore()
        if (uid.isBlank() || firebaseAuth == null || db == null || firebaseAuth.currentUser?.uid != uid) {
            return flowOf(emptyList())
        }
        val path = userBackupsPath(uid)
        return db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            CloudVaultBackup::class.java,
                            com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }
            }
            .catch { cause ->
                val firestoreError = generateSequence(cause) { it.cause }
                    .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
                    .firstOrNull()
                if (cause is CancellationException && firestoreError == null) {
                    throw cause
                }
                logFirestoreError(
                    firestoreError ?: (cause as? Exception ?: Exception(cause)),
                    FirestoreOperationType.LIST,
                    path
                )
                emit(emptyList())
            }
    }

    suspend fun uploadEncryptedBackup(
        label: String,
        encryptedBundle: String,
        contactCount: Int,
        blockedCount: Int,
        messageCount: Int,
        shortcutCount: Int
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanLabel = label.trim().ifBlank { "MengiCall Vault Backup" }.take(80)
        val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().ifBlank { "Android Device" }.take(80)
        val checksum = BackupCryptoEngine.sha256Hex(encryptedBundle)
        val backupId = generateValidDocId()
        val path = "${userBackupsPath(uid)}/$backupId"

        val data = hashMapOf<String, Any>(
            "userId" to uid,
            "label" to cleanLabel,
            "deviceName" to deviceLabel,
            "encryptedPayload" to encryptedBundle,
            "contactCount" to contactCount.coerceAtLeast(0),
            "blockedCount" to blockedCount.coerceAtLeast(0),
            "messageCount" to messageCount.coerceAtLeast(0),
            "shortcutCount" to shortcutCount.coerceAtLeast(0),
            "checksumSha256" to checksum,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            val db = safeFirestore()
                ?: return Result.failure(IllegalStateException("Cloud backup service is not ready on this device."))
            db.document(path).set(data).await()
            Result.success(backupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, FirestoreOperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(backupId: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanId = backupId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid backup ID"))
        val path = "${userBackupsPath(uid)}/$cleanId"
        return try {
            val db = safeFirestore()
                ?: return Result.failure(IllegalStateException("Cloud backup service is not ready on this device."))
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(e, FirestoreOperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Universal interactive Google (Gmail) Sign-In using Jetpack Credential Manager.
     *
     * Reliability architecture across all Android OEMs & Gmail accounts:
     * 1. Unwraps the true Activity context (prevents ContextWrapper crashes on OEM overlays).
     * 2. Verifies Google Play Services availability with actionable diagnostics.
     * 3. Primary request: GetSignInWithGoogleOption (strictly 1 option per request) with SHA-256 nonce
     *    so every Gmail account on the phone (plus "Add another account") is selectable.
     * 4. Fallback request: If the device/OEM throws NoCredentialException or unsupported/provider error
     *    on the primary sheet, automatically executes a separate 1-option GetGoogleIdOption request
     *    with filterByAuthorizedAccounts = false (strictly 1 option per request for API 36 safety).
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<CloudUser> {
        val activity = activityContext.findActivity()
            ?: return Result.failure(
                GoogleSignInException("Could not open Google Sign-In on this screen. Return to MengiCall and try again.")
            )

        val firebaseAuth = safeAuth()
            ?: return Result.failure(
                GoogleSignInException("Google Sign-In service is not initialized on this device.")
            )

        val webClientId = runCatching {
            appContext.getString(R.string.default_web_client_id).trim()
        }.getOrDefault("")
        if (webClientId.isBlank()) {
            return Result.failure(
                GoogleSignInException("Google Sign-In client configuration is missing in this build.")
            )
        }

        val playServicesError = checkGooglePlayServicesAvailability(activity)
        if (playServicesError != null) {
            return Result.failure(GoogleSignInException(playServicesError))
        }

        val credentialManager = CredentialManager.create(activity)
        val hashedNonce = generateHashedNonce()

        // Stage 1: Primary interactive Google Account picker (works for any Gmail account on phone)
        val primaryResponse: GetCredentialResponse? = try {
            val googleSignInOption = GetSignInWithGoogleOption.Builder(webClientId)
                .setNonce(hashedNonce)
                .build()
            val primaryRequest = GetCredentialRequest.Builder()
                .addCredentialOption(googleSignInOption)
                .build()
            credentialManager.getCredential(
                context = activity,
                request = primaryRequest
            )
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            if (isGenuineUserCancellation(e)) {
                return Result.failure(
                    GoogleSignInException(
                        message = "Google Sign-In cancelled",
                        isUserCancelled = true,
                        cause = e
                    )
                )
            }
            // Play Services occasionally wraps reauth/provider errors as cancellation; try Stage 2 fallback
            null
        } catch (e: NoCredentialException) {
            Log.w("Auth", "Primary Google Sign-In returned NoCredentialException; trying universal account picker fallback", e)
            null
        } catch (e: GetCredentialUnsupportedException) {
            Log.w("Auth", "Primary Google Sign-In unsupported on this OEM; trying universal Google ID fallback", e)
            null
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w("Auth", "Primary Google Sign-In provider error; trying universal Google ID fallback", e)
            null
        } catch (e: GetCredentialException) {
            Log.w("Auth", "Primary Google Sign-In failed (${e.javaClass.simpleName}: ${e.message}); trying fallback", e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("Auth", "Unexpected primary Google Sign-In failure: ${e.message}", e)
            return Result.failure(mapSignInError(e))
        }

        // Stage 2: Separate 1-option fallback request showing all Gmail accounts on the phone
        val finalResponse: GetCredentialResponse = primaryResponse ?: try {
            val fallbackNonce = generateHashedNonce()
            val universalGoogleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .setNonce(fallbackNonce)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(universalGoogleIdOption)
                .build()
            credentialManager.getCredential(
                context = activity,
                request = fallbackRequest
            )
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In fallback cancelled or dismissed: ${e.message}", e)
            if (isGenuineUserCancellation(e)) {
                return Result.failure(
                    GoogleSignInException(
                        message = "Google Sign-In cancelled",
                        isUserCancelled = true,
                        cause = e
                    )
                )
            }
            return Result.failure(mapSignInError(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In fallback failed: ${e.message}", e)
            return Result.failure(mapSignInError(e))
        }

        return exchangeCredentialWithFirebase(firebaseAuth, finalResponse)
    }

    /**
     * Clears the current Google account session and immediately opens the account chooser
     * so the user can switch to any other Gmail account on their device.
     */
    suspend fun switchGoogleAccount(activityContext: Context): Result<CloudUser> {
        signOut(activityContext)
        return signInWithGoogle(activityContext)
    }

    /**
     * Silent auto-sign-in attempt for returning users using GetGoogleIdOption in its own request.
     * Never prompts new users or interrupts active calls.
     */
    suspend fun trySilentGoogleSignIn(activityContext: Context): Result<CloudUser?> {
        val activity = activityContext.findActivity() ?: return Result.success(null)
        val firebaseAuth = safeAuth() ?: return Result.success(null)
        if (firebaseAuth.currentUser != null) return Result.success(null)
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id).trim()
            if (webClientId.isBlank()) return Result.success(null)
            if (checkGooglePlayServicesAvailability(activity) != null) return Result.success(null)

            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(generateHashedNonce())
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val exchange = exchangeCredentialWithFirebase(firebaseAuth, result)
            Result.success(exchange.getOrNull())
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Silent Google Sign-In skipped/cancelled: ${e.message}")
            Result.success(null)
        } catch (_: Throwable) {
            Result.success(null)
        }
    }

    suspend fun signOut(activityContext: Context) {
        withContext(NonCancellable) {
            runCatching { safeAuth()?.signOut() }
            runCatching {
                val targetContext = activityContext.findActivity() ?: activityContext
                CredentialManager.create(targetContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }

    private suspend fun exchangeCredentialWithFirebase(
        firebaseAuth: FirebaseAuth,
        response: GetCredentialResponse
    ): Result<CloudUser> {
        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return Result.failure(
                GoogleSignInException("Unexpected credential returned. Please pick a Google (Gmail) account.")
            )
        }

        return try {
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
            val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
                ?: return Result.failure(GoogleSignInException("Google Sign-In returned an empty account."))
            Result.success(
                CloudUser(
                    uid = user.uid,
                    displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "MengiCall User",
                    email = user.email.orEmpty()
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            Log.e("Auth", "Google ID token parsing failed", e)
            Result.failure(
                GoogleSignInException("Could not verify your Google account token. Please try again.", cause = e)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Firebase signInWithCredential failed", e)
            Result.failure(mapSignInError(e))
        }
    }

    private fun checkGooglePlayServicesAvailability(activity: Activity): String? {
        return runCatching {
            val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity)
            when (status) {
                ConnectionResult.SUCCESS,
                ConnectionResult.SERVICE_UPDATING -> null
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED ->
                    "Google Play Services on this phone needs an update before Gmail Sign-In can work."
                ConnectionResult.SERVICE_DISABLED ->
                    "Google Play Services is disabled on this phone. Enable it in Android Settings to sign in with Gmail."
                ConnectionResult.SERVICE_MISSING,
                ConnectionResult.SERVICE_INVALID ->
                    "Google Play Services is not available on this phone. Gmail Sign-In requires Google Play Services."
                else -> null
            }
        }.getOrNull()
    }

    private fun isGenuineUserCancellation(e: GetCredentialCancellationException): Boolean {
        val raw = "${e.errorMessage ?: ""} ${e.message ?: ""}".lowercase()
        val suspiciousSystemTokens = listOf(
            "reauth",
            "developer",
            "caller",
            "whitelisted",
            "temporarily blocked",
            "28436",
            "28444",
            "[16]",
            "sha",
            "configuration",
            "package"
        )
        if (suspiciousSystemTokens.any { raw.contains(it) }) {
            return false
        }
        return true
    }

    private fun mapSignInError(error: Throwable): GoogleSignInException {
        val raw = "${error.message.orEmpty()} ${(error as? GetCredentialException)?.errorMessage?.toString().orEmpty()}"
        val lower = raw.lowercase()
        return when {
            error is NoCredentialException -> GoogleSignInException(
                message = "No Gmail account found on this phone. Tap 'Add Gmail on Phone' to add one in Android Settings, then try again.",
                needsAddGoogleAccount = true,
                cause = error
            )
            error is FirebaseNetworkException || lower.contains("network") || lower.contains("unable to resolve host") ->
                GoogleSignInException(
                    message = "No internet connection. Connect to Wi-Fi or mobile data and try signing in again.",
                    cause = error
                )
            error is GetCredentialProviderConfigurationException || error is GetCredentialUnsupportedException ->
                GoogleSignInException(
                    message = "Google Sign-In service is unavailable or outdated on this phone. Update Google Play Services in Play Store and retry.",
                    cause = error
                )
            lower.contains("28436") || lower.contains("temporarily blocked") ->
                GoogleSignInException(
                    message = "Google Sign-In was dismissed too many times recently. Wait a moment or add your Gmail in Android Settings and try again.",
                    needsAddGoogleAccount = true,
                    cause = error
                )
            lower.contains("reauth") || lower.contains("developer") || lower.contains("[16]") || lower.contains("sha") || lower.contains("whitelisted") ->
                GoogleSignInException(
                    message = "Google account verification failed for this phone/account. Make sure Google Play Services is updated, your date/time is Automatic, and the account is active on this device.",
                    cause = error
                )
            error is FirebaseAuthException ->
                GoogleSignInException(
                    message = error.localizedMessage ?: "Firebase authentication failed (${error.errorCode}). Please try again.",
                    cause = error
                )
            else ->
                GoogleSignInException(
                    message = raw.trim().ifBlank { "Google Sign-In failed. Please check your internet and Google Play Services." },
                    cause = error
                )
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun generateHashedNonce(): String {
        val rawNonce = "${UUID.randomUUID()}-${System.nanoTime()}"
        val digest = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun generateValidDocId(): String {
        val randomBytes = ByteArray(4).also { secureRandom.nextBytes(it) }
        val suffix = randomBytes.joinToString("") { "%02x".format(it) }
        return "bk_${System.currentTimeMillis()}_$suffix"
    }

    private fun logFirestoreError(
        error: Exception,
        operationType: FirestoreOperationType,
        path: String
    ) {
        val user = runCatching { safeAuth()?.currentUser }.getOrNull()
        val json = JSONObject().apply {
            put("error", error.message ?: error.javaClass.simpleName)
            put("operationType", operationType.name.lowercase())
            put("path", path)
            put("authInfo", JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
            })
        }
        Log.e("FirestoreError", json.toString(), error)
    }

    companion object {
        /**
         * Opens Android's native "Add Google Account" settings screen so users on phones
         * without a signed-in Gmail account can add any Gmail account in one tap.
         */
        fun openAddGoogleAccountSettings(context: Context): Boolean {
            val intents = listOf(
                Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                    putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent(Settings.ACTION_SYNC_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            for (intent in intents) {
                val launched = runCatching { context.startActivity(intent) }.isSuccess
                if (launched) return true
            }
            return false
        }
    }
}
