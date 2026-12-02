package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.BackupCryptoEngine
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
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
import java.security.SecureRandom
import java.util.Date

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
            val dbId = appContext.getString(R.string.firestore_database_id)
            if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId)
            else FirebaseFirestore.getInstance()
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
     * Interactive Google Sign-In using Jetpack Credential Manager (GetSignInWithGoogleOption).
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<CloudUser> {
        return try {
            val firebaseAuth = safeAuth()
                ?: return Result.failure(IllegalStateException("Cloud sign-in is unavailable on this device."))
            val webClientId = appContext.getString(R.string.default_web_client_id).trim()
            if (webClientId.isBlank()) {
                return Result.failure(IllegalStateException("Google Sign-In client ID is not configured."))
            }
            val credentialManager = CredentialManager.create(activityContext)
            val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                val authResult = firebaseAuth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Google Sign-In returned empty user"))
                Result.success(
                    CloudUser(
                        uid = user.uid,
                        displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "MengiCall User",
                        email = user.email.orEmpty()
                    )
                )
            } else {
                Result.failure(IllegalStateException("Unexpected credential type received"))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(e)
        } catch (e: NoCredentialException) {
            Result.failure(IllegalStateException("No Google account found on this device. Add a Google account in Android Settings."))
        } catch (e: GetCredentialException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Silent auto-sign-in attempt for returning users using GetGoogleIdOption in its own request.
     */
    suspend fun trySilentGoogleSignIn(activityContext: Context): Result<CloudUser?> {
        val firebaseAuth = safeAuth() ?: return Result.success(null)
        if (firebaseAuth.currentUser != null) return Result.success(null)
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id).trim()
            if (webClientId.isBlank()) return Result.success(null)
            val credentialManager = CredentialManager.create(activityContext)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                val user = authResult.user
                Result.success(
                    user?.let {
                        CloudUser(
                            uid = it.uid,
                            displayName = it.displayName ?: "MengiCall User",
                            email = it.email.orEmpty()
                        )
                    }
                )
            } else {
                Result.success(null)
            }
        } catch (_: Throwable) {
            Result.success(null)
        }
    }

    suspend fun signOut(activityContext: Context) {
        withContext(NonCancellable) {
            runCatching { safeAuth()?.signOut() }
            runCatching {
                CredentialManager.create(activityContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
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
}
