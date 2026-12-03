package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.core.CryptoManager
import com.example.core.PhoneNumberIntel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

enum class CallerIdCategory(val label: String) {
    PERSONAL("Personal"),
    BUSINESS("Business"),
    DELIVERY("Delivery"),
    SERVICE("Service"),
    SPAM("Spam / Scam");

    companion object {
        fun fromRaw(raw: String?): CallerIdCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PERSONAL
    }
}

enum class CallerIdSource(val badgeLabel: String) {
    SAVED_CONTACT("Saved Contact"),
    CARRIER_CNAP("Network Caller ID"),
    CLOUD_COMMUNITY("MengiCall ID"),
    LOCAL_TAG("Identified"),
    PHONE_LOOKUP("Directory"),
    CARRIER_INTEL("Network Info")
}

@Keep
@IgnoreExtraProperties
data class CloudCallerDirectoryDoc(
    val phoneHash: String = "",
    val displayName: String = "",
    val category: String = "PERSONAL",
    val carrierOrRegion: String = "",
    val spamScore: Int = 0,
    val reportCount: Int = 1,
    val contributorUid: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

data class CallerIdMatch(
    val normalizedPhone: String,
    val phoneNumber: String,
    val displayName: String,
    val category: CallerIdCategory = CallerIdCategory.PERSONAL,
    val source: CallerIdSource = CallerIdSource.CLOUD_COMMUNITY,
    val carrierOrRegion: String = "",
    val reportCount: Int = 1,
    val spamScore: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val isSpam: Boolean
        get() = category == CallerIdCategory.SPAM || spamScore >= 2

    val hasIdentifiedName: Boolean
        get() {
            val clean = displayName.trim()
            if (clean.length < 2) return false
            if (clean.equals("Unknown Number", ignoreCase = true) ||
                clean.equals("Unknown Caller", ignoreCase = true) ||
                clean.equals("Unknown", ignoreCase = true)
            ) return false
            return CryptoManager.normalizePhone(clean) != normalizedPhone && clean != phoneNumber.trim()
        }
}

/**
 * Multi-Layer Real Caller ID Engine for Unsaved Phone Numbers:
 * 1. Instant local persistent Caller ID cache (offline-ready, reactive StateFlow).
 * 2. Android system ContactsContract.PhoneLookup & CallLog CACHED_NAME (picks up synced/carrier names).
 * 3. Carrier Network CNAP (`Call.Details.callerDisplayName`).
 * 4. Privacy-preserving Firebase Firestore Community Caller ID Directory (`/callerDirectory/{phoneHash}`,
 *    keyed strictly by SHA-256 hash, single-doc O(1) lookup, zero raw phone storage, zero list scraping).
 * 5. Real ITU-T E.164 / East African & Global carrier & country prefix intelligence (`PhoneNumberIntel`).
 */
object CallerIdDirectoryRepository {

    private const val CACHE_FILE_NAME = "mengicall_caller_id_cache_v1.json"
    private const val COLLECTION_CALLER_DIRECTORY = "callerDirectory"
    private const val MAX_CACHE_ENTRIES = 600

    private val _knownCallers = MutableStateFlow<Map<String, CallerIdMatch>>(emptyMap())
    val knownCallers: StateFlow<Map<String, CallerIdMatch>> = _knownCallers.asStateFlow()

    @Volatile
    private var cacheLoaded = false
    private val cacheLock = Any()

    fun ensureLoaded(context: Context) {
        if (cacheLoaded) return
        val appContext = context.applicationContext
        synchronized(cacheLock) {
            if (cacheLoaded) return
            val loaded = readCacheFromDisk(appContext)
            if (loaded.isNotEmpty()) {
                _knownCallers.value = loaded
            }
            cacheLoaded = true
        }
    }

    fun getCachedMatch(context: Context, phoneNumber: String): CallerIdMatch? {
        ensureLoaded(context)
        val norm = CryptoManager.normalizePhone(phoneNumber)
        if (norm.isBlank()) return null
        return _knownCallers.value[norm]
    }

    fun getCachedName(context: Context, phoneNumber: String): String? {
        return getCachedMatch(context, phoneNumber)?.takeIf { it.hasIdentifiedName }?.displayName
    }

    /**
     * Multi-source live Caller ID lookup for an unsaved phone number.
     * Safe to invoke during ringing calls, outgoing calls, dialpad typing, or Recents inspection.
     */
    suspend fun lookupCaller(
        context: Context,
        phoneNumber: String,
        carrierCnapHint: String? = null,
        allowCloudLookup: Boolean = true,
        cloudTimeoutMs: Long = 2800L
    ): CallerIdMatch? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)

        val cleanPhone = phoneNumber.trim()
        val norm = CryptoManager.normalizePhone(cleanPhone)
        if (norm.length < 6) return@withContext null

        val intelSummary = PhoneNumberIntel.resolve(cleanPhone)?.formattedSummary.orEmpty()

        // 1. Check existing persistent local cache (local user tag or recent cloud match)
        val cached = _knownCallers.value[norm]

        // 2. Check Android PhoneLookup (directory/WhatsApp/synced accounts) & CallLog CACHED_NAME
        val systemDirectoryName = queryAndroidPhoneLookupAndCallLogName(appContext, cleanPhone, norm)
        if (!systemDirectoryName.isNullOrBlank()) {
            val match = CallerIdMatch(
                normalizedPhone = norm,
                phoneNumber = cleanPhone,
                displayName = systemDirectoryName,
                category = cached?.category ?: CallerIdCategory.PERSONAL,
                source = CallerIdSource.PHONE_LOOKUP,
                carrierOrRegion = intelSummary.ifBlank { cached?.carrierOrRegion.orEmpty() },
                reportCount = cached?.reportCount ?: 1,
                spamScore = cached?.spamScore ?: 0
            )
            saveMatchToCache(appContext, match)
            return@withContext match
        }

        // 3. Check Carrier CNAP hint from Telecom Call.Details
        val validCnap = carrierCnapHint?.trim()?.takeIf {
            it.length >= 2 &&
                CryptoManager.normalizePhone(it) != norm &&
                !it.equals("Unknown", ignoreCase = true) &&
                !it.equals("Unknown Number", ignoreCase = true)
        }
        if (!validCnap.isNullOrBlank()) {
            val match = CallerIdMatch(
                normalizedPhone = norm,
                phoneNumber = cleanPhone,
                displayName = validCnap,
                category = cached?.category ?: CallerIdCategory.PERSONAL,
                source = CallerIdSource.CARRIER_CNAP,
                carrierOrRegion = intelSummary.ifBlank { cached?.carrierOrRegion.orEmpty() },
                reportCount = cached?.reportCount ?: 1,
                spamScore = cached?.spamScore ?: 0
            )
            saveMatchToCache(appContext, match)
            return@withContext match
        }

        // 4. Query MengiCall Cloud Community Caller ID Directory (when Google Signed-In)
        if (allowCloudLookup) {
            val cloudMatch = withTimeoutOrNull(cloudTimeoutMs) {
                fetchFromCloudDirectory(appContext, cleanPhone, norm, intelSummary)
            }
            if (cloudMatch != null && cloudMatch.hasIdentifiedName) {
                saveMatchToCache(appContext, cloudMatch)
                return@withContext cloudMatch
            }
        }

        // 5. Return previously cached name if present
        if (cached != null && cached.hasIdentifiedName) {
            return@withContext cached
        }

        // 6. Fallback to real carrier / country prefix intelligence (never fabricates a person's name)
        if (intelSummary.isNotBlank()) {
            return@withContext CallerIdMatch(
                normalizedPhone = norm,
                phoneNumber = cleanPhone,
                displayName = "",
                category = CallerIdCategory.PERSONAL,
                source = CallerIdSource.CARRIER_INTEL,
                carrierOrRegion = intelSummary,
                reportCount = 0,
                spamScore = 0
            )
        }

        null
    }

    /**
     * Identifies an unsaved number locally (instant offline persistence) AND publishes/updates
     * its hashed entry in the MengiCall Cloud Community Caller ID Directory when signed in.
     */
    suspend fun identifyAndPublishCaller(
        context: Context,
        phoneNumber: String,
        displayName: String,
        category: CallerIdCategory = CallerIdCategory.PERSONAL,
        markAsSpam: Boolean = category == CallerIdCategory.SPAM
    ): Result<CallerIdMatch> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)

        val cleanPhone = phoneNumber.trim()
        val norm = CryptoManager.normalizePhone(cleanPhone)
        if (norm.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid phone number."))
        }
        val cleanName = displayName.trim().take(64)
        if (cleanName.length < 2) {
            return@withContext Result.failure(IllegalArgumentException("Name must be at least 2 characters."))
        }

        val resolvedCategory = if (markAsSpam) CallerIdCategory.SPAM else category
        val intelSummary = PhoneNumberIntel.resolve(cleanPhone)?.formattedSummary.orEmpty().take(64)
        val existingLocal = _knownCallers.value[norm]

        // Always save locally first so Caller ID works immediately everywhere on this device
        val localMatch = CallerIdMatch(
            normalizedPhone = norm,
            phoneNumber = cleanPhone,
            displayName = cleanName,
            category = resolvedCategory,
            source = CallerIdSource.LOCAL_TAG,
            carrierOrRegion = intelSummary.ifBlank { existingLocal?.carrierOrRegion.orEmpty() },
            reportCount = ((existingLocal?.reportCount ?: 0) + 1).coerceAtLeast(1),
            spamScore = if (markAsSpam) ((existingLocal?.spamScore ?: 0) + 1) else (existingLocal?.spamScore ?: 0),
            updatedAtMillis = System.currentTimeMillis()
        )
        saveMatchToCache(appContext, localMatch)

        // Publish to Firestore Cloud Caller ID Directory when authenticated with Google
        val auth = safeAuth(appContext)
        val uid = auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
        val db = safeFirestore(appContext)
        if (uid == null || db == null) {
            return@withContext Result.success(localMatch)
        }

        val phoneHash = CryptoManager.hashPhoneNumber(cleanPhone)
        val path = "$COLLECTION_CALLER_DIRECTORY/$phoneHash"

        return@withContext try {
            val docRef = db.collection(COLLECTION_CALLER_DIRECTORY).document(phoneHash)
            val existingSnap = docRef.get().await()

            val finalReportCount: Int
            val finalSpamScore: Int
            if (existingSnap.exists()) {
                val prevReports = (existingSnap.get("reportCount") as? Number)?.toInt() ?: 1
                val prevSpam = (existingSnap.get("spamScore") as? Number)?.toInt() ?: 0
                finalReportCount = (prevReports + 1).coerceIn(1, 100_000)
                finalSpamScore = (if (markAsSpam) prevSpam + 1 else prevSpam).coerceIn(0, 100_000)

                val updatePayload = hashMapOf<String, Any>(
                    "displayName" to cleanName,
                    "category" to resolvedCategory.name,
                    "spamScore" to finalSpamScore,
                    "reportCount" to finalReportCount,
                    "contributorUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (intelSummary.isNotBlank()) {
                    updatePayload["carrierOrRegion"] = intelSummary
                }
                docRef.update(updatePayload).await()
            } else {
                finalReportCount = 1
                finalSpamScore = if (markAsSpam) 1 else 0

                val createPayload = hashMapOf<String, Any>(
                    "phoneHash" to phoneHash,
                    "displayName" to cleanName,
                    "category" to resolvedCategory.name,
                    "spamScore" to finalSpamScore,
                    "reportCount" to finalReportCount,
                    "contributorUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (intelSummary.isNotBlank()) {
                    createPayload["carrierOrRegion"] = intelSummary
                }
                docRef.set(createPayload).await()
            }

            val cloudSynced = localMatch.copy(
                source = CallerIdSource.CLOUD_COMMUNITY,
                reportCount = finalReportCount,
                spamScore = finalSpamScore
            )
            saveMatchToCache(appContext, cloudSynced)
            Result.success(cloudSynced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(appContext, e, FirestoreOperationType.UPDATE, path)
            // Local identification still succeeded cleanly; return localMatch so user never loses work
            Result.success(localMatch)
        }
    }

    /**
     * Batch-enriches a list of unsaved recent call numbers against Cloud Caller ID (throttled & cached)
     * so Recents automatically reveal names of unsaved callers!
     */
    suspend fun batchLookupUnsavedNumbers(
        context: Context,
        unsavedPhones: List<String>,
        maxLookups: Int = 15
    ) = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureLoaded(appContext)
        val uid = safeAuth(appContext)?.currentUser?.uid
        val distinctPhones = unsavedPhones
            .map { it.trim() }
            .filter { CryptoManager.normalizePhone(it).length >= 6 }
            .distinctBy { CryptoManager.normalizePhone(it) }
            .take(maxLookups)

        for (phone in distinctPhones) {
            val norm = CryptoManager.normalizePhone(phone)
            val existing = _knownCallers.value[norm]
            // Skip if we already resolved a real name recently (within 6 hours)
            val isFresh = existing != null &&
                existing.hasIdentifiedName &&
                (System.currentTimeMillis() - existing.updatedAtMillis) < 6 * 60 * 60 * 1000L
            if (isFresh) continue

            lookupCaller(
                context = appContext,
                phoneNumber = phone,
                allowCloudLookup = !uid.isNullOrBlank(),
                cloudTimeoutMs = 2200L
            )
        }
    }

    private suspend fun fetchFromCloudDirectory(
        appContext: Context,
        cleanPhone: String,
        norm: String,
        intelSummary: String
    ): CallerIdMatch? {
        val auth = safeAuth(appContext) ?: return null
        if (auth.currentUser?.uid.isNullOrBlank()) return null
        val db = safeFirestore(appContext) ?: return null

        val phoneHash = CryptoManager.hashPhoneNumber(cleanPhone)
        val path = "$COLLECTION_CALLER_DIRECTORY/$phoneHash"
        return try {
            val snap = db.collection(COLLECTION_CALLER_DIRECTORY)
                .document(phoneHash)
                .get()
                .await()
            if (!snap.exists()) return null

            val doc = snap.toObject(
                CloudCallerDirectoryDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return null
            val name = doc.displayName.trim()
            if (name.length < 2) return null

            val rawReports = (snap.get("reportCount") as? Number)?.toInt() ?: doc.reportCount
            val rawSpam = (snap.get("spamScore") as? Number)?.toInt() ?: doc.spamScore

            CallerIdMatch(
                normalizedPhone = norm,
                phoneNumber = cleanPhone,
                displayName = name,
                category = CallerIdCategory.fromRaw(doc.category),
                source = CallerIdSource.CLOUD_COMMUNITY,
                carrierOrRegion = doc.carrierOrRegion.ifBlank { intelSummary },
                reportCount = rawReports.coerceAtLeast(1),
                spamScore = rawSpam.coerceAtLeast(0),
                updatedAtMillis = System.currentTimeMillis()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logFirestoreError(appContext, e, FirestoreOperationType.GET, path)
            null
        }
    }

    private fun queryAndroidPhoneLookupAndCallLogName(
        context: Context,
        rawPhone: String,
        norm: String
    ): String? {
        // 1. ContactsContract.PhoneLookup (includes synced accounts, WhatsApp profiles, SIM/enterprise directories)
        if (DeviceTelecomSync.hasReadContactsPermission(context)) {
            runCatching {
                val uri = Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    Uri.encode(rawPhone)
                )
                context.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val candidate = cursor.getString(0).orEmpty().trim()
                        if (isUsablePersonName(candidate, norm, rawPhone)) {
                            return candidate
                        }
                    }
                }
            }
        }

        // 2. Android CallLog.Calls.CACHED_NAME (carrier-cached or telecom-cached caller name)
        if (DeviceTelecomSync.hasReadCallLogPermission(context)) {
            runCatching {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME),
                    "${CallLog.Calls.CACHED_NAME} IS NOT NULL AND ${CallLog.Calls.CACHED_NAME} != ''",
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )?.use { cursor ->
                    val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    var scanned = 0
                    while (cursor.moveToNext() && scanned < 200) {
                        scanned++
                        val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                        if (CryptoManager.normalizePhone(num) == norm) {
                            val cachedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                            if (isUsablePersonName(cachedName, norm, rawPhone)) {
                                return cachedName
                            }
                        }
                    }
                }
            }
        }
        return null
    }

    private fun isUsablePersonName(candidate: String, normPhone: String, rawPhone: String): Boolean {
        if (candidate.length < 2) return false
        if (candidate == rawPhone.trim()) return false
        if (candidate.equals("Unknown", ignoreCase = true) ||
            candidate.equals("Unknown Number", ignoreCase = true) ||
            candidate.equals("Unknown Caller", ignoreCase = true)
        ) return false
        val candNorm = CryptoManager.normalizePhone(candidate)
        if (candNorm.isNotBlank() && candNorm == normPhone) return false
        return true
    }

    private fun saveMatchToCache(appContext: Context, match: CallerIdMatch) {
        if (!match.hasIdentifiedName) return
        val updated = LinkedHashMap(_knownCallers.value)
        updated[match.normalizedPhone] = match
        val trimmed = if (updated.size > MAX_CACHE_ENTRIES) {
            updated.entries
                .sortedByDescending { it.value.updatedAtMillis }
                .take(MAX_CACHE_ENTRIES)
                .associate { it.key to it.value }
        } else {
            updated
        }
        _knownCallers.value = trimmed
        writeCacheToDisk(appContext, trimmed)
    }

    private fun readCacheFromDisk(appContext: Context): Map<String, CallerIdMatch> {
        return runCatching {
            val file = File(appContext.filesDir, CACHE_FILE_NAME)
            if (!file.exists()) return@runCatching emptyMap()
            val arr = JSONArray(file.readText())
            buildMap {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val norm = obj.optString("norm").trim()
                    val name = obj.optString("name").trim()
                    if (norm.isBlank() || name.length < 2) continue
                    put(
                        norm,
                        CallerIdMatch(
                            normalizedPhone = norm,
                            phoneNumber = obj.optString("phone", norm),
                            displayName = name,
                            category = CallerIdCategory.fromRaw(obj.optString("category")),
                            source = CallerIdSource.entries.firstOrNull {
                                it.name == obj.optString("source")
                            } ?: CallerIdSource.LOCAL_TAG,
                            carrierOrRegion = obj.optString("carrier", ""),
                            reportCount = obj.optInt("reports", 1).coerceAtLeast(1),
                            spamScore = obj.optInt("spam", 0).coerceAtLeast(0),
                            updatedAtMillis = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeCacheToDisk(appContext: Context, map: Map<String, CallerIdMatch>) {
        runCatching {
            val arr = JSONArray()
            map.values.forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("norm", m.normalizedPhone)
                        put("phone", m.phoneNumber)
                        put("name", m.displayName)
                        put("category", m.category.name)
                        put("source", m.source.name)
                        put("carrier", m.carrierOrRegion)
                        put("reports", m.reportCount)
                        put("spam", m.spamScore)
                        put("updatedAt", m.updatedAtMillis)
                    }
                )
            }
            val file = File(appContext.filesDir, CACHE_FILE_NAME)
            file.writeText(arr.toString())
        }
    }

    private fun safeAuth(appContext: Context): FirebaseAuth? = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        Firebase.auth
    }.getOrNull()

    private fun safeFirestore(appContext: Context): FirebaseFirestore? = runCatching {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        val dbId = appContext.getString(R.string.firestore_database_id)
        if (dbId.isNotBlank()) FirebaseFirestore.getInstance(dbId) else null
    }.getOrNull()

    private fun logFirestoreError(
        appContext: Context,
        error: Exception,
        operationType: FirestoreOperationType,
        path: String
    ) {
        val user = runCatching { safeAuth(appContext)?.currentUser }.getOrNull()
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
