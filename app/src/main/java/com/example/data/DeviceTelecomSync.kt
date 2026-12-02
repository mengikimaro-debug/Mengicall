package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityOptions
import android.content.ContentProviderOperation
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SubscriptionManager
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.example.core.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Real Android WhatsApp / WhatsApp Business registration status for a phone number,
 * resolved via ContactsContract.Data profile MIME types synced by WhatsApp apps.
 */
data class WhatsAppPresence(
    val hasWhatsApp: Boolean = false,
    val hasWhatsAppBusiness: Boolean = false,
    val whatsAppDataId: Long? = null,
    val whatsAppBusinessDataId: Long? = null,
    val whatsAppInternationalDigits: String? = null
) {
    val hasAny: Boolean get() = hasWhatsApp || hasWhatsAppBusiness
}

/**
 * Real device link status for Mengitex companion messaging + Android System default SMS app.
 */
data class MessagingLinkStatus(
    val mengitexPackage: String? = null,
    val mengitexAppName: String? = null,
    val defaultSmsPackage: String? = null,
    val defaultSmsAppName: String? = null
) {
    val isMengitexInstalled: Boolean get() = !mengitexPackage.isNullOrBlank()
}

/**
 * Integrates MengiCall directly with Android's system ContactsContract, CallLog,
 * Dual-SIM SubscriptionManager, WhatsApp / WhatsApp Business, and Messaging apps.
 */
object DeviceTelecomSync {

    const val WHATSAPP_PACKAGE = "com.whatsapp"
    const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    private const val MIME_WHATSAPP_PROFILE = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
    private const val MIME_WHATSAPP_BUSINESS_PROFILE = "vnd.android.cursor.item/vnd.com.whatsapp.w4b.profile"

    fun hasReadContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasWriteContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun hasReadCallLogPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun hasWriteCallLogPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    fun hasReadPhoneStatePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    /**
     * Returns Line 1 and Line 2 info enriched with real active SIM carrier names when available.
     */
    @Suppress("MissingPermission")
    fun getSimLines(context: Context): List<SimLineInfo> {
        var line1Carrier = "SIM 1"
        var line2Carrier = "SIM 2"

        if (hasReadPhoneStatePermission(context)) {
            try {
                val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                val activeSubs = subManager?.activeSubscriptionInfoList.orEmpty()
                for (sub in activeSubs) {
                    val carrier = sub.carrierName?.toString().orEmpty()
                        .ifBlank { sub.displayName?.toString().orEmpty() }
                        .ifBlank { "SIM ${sub.simSlotIndex + 1}" }
                    if (sub.simSlotIndex == 0) line1Carrier = carrier
                    if (sub.simSlotIndex == 1) line2Carrier = carrier
                }
            } catch (_: Throwable) {
                // Fallback to default SIM 1 / SIM 2 labels
            }
        }

        return listOf(
            SimLineInfo(slotIndex = 0, label = "Line 1", carrierName = line1Carrier),
            SimLineInfo(slotIndex = 1, label = "Line 2", carrierName = line2Carrier)
        )
    }

    suspend fun loadDeviceContacts(context: Context): List<ContactItem> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission(context)) return@withContext emptyList()
        val byContactId = LinkedHashMap<Long, ContactItem>()
        val seenPrimaryNormalized = HashSet<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone._ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED
        )
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC"
            )?.use { cursor ->
                val cidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val starIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.STARRED)
                while (cursor.moveToNext()) {
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    if (rawNumber.isBlank()) continue
                    val normalized = CryptoManager.normalizePhone(rawNumber)
                    if (normalized.isBlank()) continue

                    val rowId = if (idIdx >= 0) cursor.getLong(idIdx) else normalized.hashCode().toLong()
                    val contactId = if (cidIdx >= 0) cursor.getLong(cidIdx) else rowId
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().ifBlank { rawNumber } else rawNumber
                    val starred = if (starIdx >= 0) cursor.getInt(starIdx) == 1 else false

                    val existing = byContactId[contactId]
                    if (existing == null) {
                        if (!seenPrimaryNormalized.add(normalized)) continue
                        byContactId[contactId] = ContactItem(
                            id = -kotlin.math.abs(contactId) - 1000L,
                            name = name,
                            phoneNumber = rawNumber,
                            isFavorite = starred,
                            isEmergency = false,
                            isFromDevice = true,
                            avatarColorIndex = kotlin.math.abs(name.hashCode()) % 6
                        )
                    } else {
                        val existingNums = (listOf(existing.phoneNumber) + existing.extraPhoneNumbers)
                            .map { CryptoManager.normalizePhone(it) }
                        if (!existingNums.contains(normalized)) {
                            byContactId[contactId] = existing.copy(
                                extraPhoneNumbers = existing.extraPhoneNumbers + rawNumber,
                                isFavorite = existing.isFavorite || starred
                            )
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Safe ignore if provider restricted
        }
        byContactId.values.toList()
    }

    /**
     * Registers debounced ContentObservers for system Contacts & Call Logs so UI updates automatically
     * whenever calls finish or device contacts change. Returns an unregister callback.
     */
    fun registerTelecomObservers(
        context: Context,
        onContactsChanged: () -> Unit,
        onCallLogsChanged: () -> Unit
    ): () -> Unit {
        val resolver = context.contentResolver
        val handler = Handler(Looper.getMainLooper())
        var pendingContactsTask: Runnable? = null
        var pendingLogsTask: Runnable? = null

        val contactsObserver = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                pendingContactsTask?.let { handler.removeCallbacks(it) }
                val task = Runnable { onContactsChanged() }
                pendingContactsTask = task
                handler.postDelayed(task, 350L)
            }
        }
        val callLogObserver = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                pendingLogsTask?.let { handler.removeCallbacks(it) }
                val task = Runnable { onCallLogsChanged() }
                pendingLogsTask = task
                handler.postDelayed(task, 300L)
            }
        }

        if (hasReadContactsPermission(context)) {
            runCatching {
                resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, contactsObserver)
            }
        }
        if (hasReadCallLogPermission(context)) {
            runCatching {
                resolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, callLogObserver)
            }
        }

        return {
            pendingContactsTask?.let { handler.removeCallbacks(it) }
            pendingLogsTask?.let { handler.removeCallbacks(it) }
            runCatching { resolver.unregisterContentObserver(contactsObserver) }
            runCatching { resolver.unregisterContentObserver(callLogObserver) }
        }
    }

    @Suppress("MissingPermission")
    suspend fun loadDeviceCallLogs(context: Context): List<CallLogItem> = withContext(Dispatchers.IO) {
        if (!hasReadCallLogPermission(context)) return@withContext emptyList()
        val list = mutableListOf<CallLogItem>()

        // Map active SIM subscription IDs & ICCIDs -> slotIndex (0 = Line 1, 1 = Line 2)
        val accountIdToSlot = mutableMapOf<String, Int>()
        if (hasReadPhoneStatePermission(context)) {
            try {
                val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                val activeSubs = subManager?.activeSubscriptionInfoList.orEmpty()
                for (sub in activeSubs) {
                    val slot = sub.simSlotIndex
                    if (slot == 0 || slot == 1) {
                        accountIdToSlot[sub.subscriptionId.toString()] = slot
                        val icc = sub.iccId.orEmpty().trim()
                        if (icc.isNotBlank()) {
                            accountIdToSlot[icc.lowercase()] = slot
                        }
                    }
                }
            } catch (_: Throwable) {
                // Safe ignore
            }
        }

        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.NUMBER,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.PHONE_ACCOUNT_ID
        )
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
                val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
                val acctIdx = cursor.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                var rowIndex = 0L
                while (cursor.moveToNext()) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (number.isBlank()) continue
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else rowIndex
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val type = if (typeIdx >= 0) cursor.getInt(typeIdx) else CallLog.Calls.INCOMING_TYPE
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val rawAcctId = if (acctIdx >= 0) cursor.getString(acctIdx).orEmpty().trim() else ""

                    val resolvedSlot: Int? = if (rawAcctId.isBlank()) {
                        null
                    } else {
                        val lower = rawAcctId.lowercase()
                        accountIdToSlot[rawAcctId]
                            ?: accountIdToSlot[lower]
                            ?: accountIdToSlot.entries.firstOrNull { (k, _) ->
                                k.length >= 4 && (lower.contains(k) || k.contains(lower))
                            }?.value
                            ?: when {
                                lower == "0" || lower.endsWith("_0") || lower.contains("sim1") || lower.contains("slot0") -> 0
                                lower == "1" || lower.endsWith("_1") || lower.contains("sim2") || lower.contains("slot1") -> 1
                                else -> null
                            }
                    }

                    val direction = when (type) {
                        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                        CallLog.Calls.BLOCKED_TYPE, CallLog.Calls.REJECTED_TYPE -> CallDirection.BLOCKED
                        else -> CallDirection.INCOMING
                    }

                    list.add(
                        CallLogItem(
                            id = -kotlin.math.abs(id) - 1000L,
                            callerName = name.ifBlank { number },
                            phoneNumber = number,
                            direction = direction,
                            timestamp = date,
                            durationSec = duration,
                            isFromDevice = true,
                            deviceCallLogId = id,
                            simSlot = resolvedSlot
                        )
                    )
                    rowIndex++
                }
            }
        } catch (_: Throwable) {
            // Ignore
        }
        list
    }

    suspend fun deleteDeviceCallLog(context: Context, deviceCallLogId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasWriteCallLogPermission(context)) return@withContext false
        try {
            val rows = context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(deviceCallLogId.toString())
            )
            rows > 0
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun deleteDeviceCallLogsByNumbers(
        context: Context,
        normalizedNumbers: Set<String>
    ): Int = withContext(Dispatchers.IO) {
        if (!hasWriteCallLogPermission(context) || !hasReadCallLogPermission(context) || normalizedNumbers.isEmpty()) {
            return@withContext 0
        }
        var deletedCount = 0
        try {
            val idsToDelete = mutableListOf<Long>()
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
                val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                while (cursor.moveToNext()) {
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (number.isNotBlank() && normalizedNumbers.contains(CryptoManager.normalizePhone(number))) {
                        if (idIdx >= 0) idsToDelete.add(cursor.getLong(idIdx))
                    }
                }
            }
            for (callId in idsToDelete) {
                deletedCount += context.contentResolver.delete(
                    CallLog.Calls.CONTENT_URI,
                    "${CallLog.Calls._ID} = ?",
                    arrayOf(callId.toString())
                )
            }
        } catch (_: Throwable) {
            // Safe ignore if device restricts deletion
        }
        deletedCount
    }

    suspend fun saveContactToDevice(
        context: Context,
        name: String,
        phone: String,
        extraPhones: List<String> = emptyList()
    ): Boolean = withContext(Dispatchers.IO) {
        if (!hasWriteContactsPermission(context)) return@withContext false
        try {
            val ops = arrayListOf<ContentProviderOperation>()
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
                    .build()
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                    .withValue(
                        ContactsContract.CommonDataKinds.Phone.TYPE,
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    )
                    .build()
            )
            extraPhones.filter { it.isNotBlank() }.forEach { extra ->
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                        )
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, extra.trim())
                        .withValue(
                            ContactsContract.CommonDataKinds.Phone.TYPE,
                            ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
                        )
                        .build()
                )
            }
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isNumberInDeviceContacts(context: Context, phoneNumber: String): Boolean {
        return !findDeviceContactNameByPhone(context, phoneNumber).isNullOrBlank()
    }

    /**
     * Resolves a caller's saved display name directly from Android's system phonebook
     * using ContactsContract.PhoneLookup (instant native suffix/country-code matching),
     * with a normalized CommonDataKinds.Phone fallback so every saved device contact
     * is recognized in Pop-up Call and Full-Screen Call modes.
     */
    fun findDeviceContactNameByPhone(context: Context, phoneNumber: String): String? {
        val cleaned = phoneNumber.trim()
        if (!hasReadContactsPermission(context) || cleaned.isBlank()) return null

        // 1. Primary fast native lookup via ContactsContract.PhoneLookup.CONTENT_FILTER_URI
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(cleaned)
        )
        try {
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    if (name.isNotBlank()) return name
                }
            }
        } catch (_: Throwable) {
            // Fall through to normalized phone scan
        }

        // 2. Normalized 9-digit suffix match across ContactsContract.CommonDataKinds.Phone
        val targetNormalized = CryptoManager.normalizePhone(cleaned)
        if (targetNormalized.isBlank()) return null
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (rawNum.isNotBlank() && CryptoManager.normalizePhone(rawNum) == targetNormalized) {
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                        if (name.isNotBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {
            // Safe ignore
        }

        // 3. Fallback to Android CallLog cached caller name if available
        if (hasReadCallLogPermission(context)) {
            try {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls.CACHED_NAME, CallLog.Calls.NUMBER),
                    "${CallLog.Calls.CACHED_NAME} IS NOT NULL AND ${CallLog.Calls.CACHED_NAME} != ''",
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
                    val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
                    var checked = 0
                    while (cursor.moveToNext() && checked < 150) {
                        checked++
                        val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                        if (rawNum.isNotBlank() && CryptoManager.normalizePhone(rawNum) == targetNormalized) {
                            val cachedName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                            if (cachedName.isNotBlank() && CryptoManager.normalizePhone(cachedName) != targetNormalized) {
                                return cachedName
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // Safe ignore
            }
        }
        return null
    }

    private val KNOWN_MENGITEX_PACKAGES = listOf(
        "com.mengitex",
        "com.mengitex.app",
        "com.mengitex.sms",
        "com.aistudio.mengitex"
    )

    private tailrec fun findActivity(context: Context): Activity? = when (context) {
        is Activity -> context
        is ContextWrapper -> findActivity(context.baseContext)
        else -> null
    }

    private fun resolveAppLabel(context: Context, packageName: String): String? {
        return try {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo)?.toString()?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Automatically detects Mengitex if installed on the device via Play-compliant Android
     * `<queries>` intent resolution (smsto:, sms:, mmsto:, mms:, mengitex:, SEND, LAUNCHER)
     * plus well-known Mengitex package identifiers.
     */
    fun findMengitexPackage(context: Context): String? {
        for (knownPkg in KNOWN_MENGITEX_PACKAGES) {
            if (knownPkg != context.packageName && isPackageInstalled(context, knownPkg)) {
                return knownPkg
            }
        }

        val pm = context.packageManager
        val probeIntents = listOf(
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mengitex:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("sms:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("mengitex://")),
            Intent(Intent.ACTION_SENDTO, Uri.parse("mmsto:")),
            Intent(Intent.ACTION_SEND).apply { type = "text/plain" },
            Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        )
        for (probe in probeIntents) {
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        probe,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrNull().orEmpty()

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName.orEmpty()
                if (pkg.isBlank() || pkg == context.packageName) continue
                val label = runCatching { info.loadLabel(pm)?.toString().orEmpty() }.getOrDefault("")
                if (pkg.contains("mengitex", ignoreCase = true) ||
                    label.contains("mengitex", ignoreCase = true)
                ) {
                    return pkg
                }
            }
        }
        return null
    }

    /**
     * Inspects live Mengitex installation + Android System default SMS package status.
     */
    fun inspectMessagingLinkStatus(context: Context): MessagingLinkStatus {
        val mengitexPkg = findMengitexPackage(context)
        val mengitexName = mengitexPkg?.let { resolveAppLabel(context, it) ?: "Mengitex" }
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != context.packageName }
        val defaultSmsName = defaultSmsPkg?.let { resolveAppLabel(context, it) }
        return MessagingLinkStatus(
            mengitexPackage = mengitexPkg,
            mengitexAppName = mengitexName,
            defaultSmsPackage = defaultSmsPkg,
            defaultSmsAppName = defaultSmsName
        )
    }

    /**
     * Computes balanced floating Pop-up View window coordinates (Rect in screen pixels)
     * so external Messages / Mengitex launches directly as a floating pop-up window over MengiCall.
     */
    private fun computePopupViewBounds(context: Context): Rect {
        val (screenW, screenH) = try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            if (wm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val b = wm.currentWindowMetrics.bounds
                b.width() to b.height()
            } else {
                val dm = context.resources.displayMetrics
                dm.widthPixels to dm.heightPixels
            }
        } catch (_: Throwable) {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }

        val safeW = screenW.coerceAtLeast(360)
        val safeH = screenH.coerceAtLeast(640)
        val density = context.resources.displayMetrics.density.coerceAtLeast(1f)
        val maxTabletPopupW = (440f * density).roundToInt()
        val minPopupW = (320f * density).roundToInt().coerceAtMost(safeW)
        val minPopupH = (420f * density).roundToInt().coerceAtMost(safeH)
        val popupW = minOf((safeW * 0.88f).roundToInt(), maxTabletPopupW).coerceIn(minPopupW, safeW)
        val popupH = (safeH * 0.62f).roundToInt().coerceIn(minPopupH, safeH)

        // Position slightly toward the top-right on wide displays, centered cleanly on phones
        val marginPx = (20f * density).roundToInt()
        val left = if (safeW > maxTabletPopupW + marginPx * 2) {
            (safeW - popupW - marginPx).coerceAtLeast(0)
        } else {
            ((safeW - popupW) / 2).coerceAtLeast(0)
        }
        val top = (safeH * 0.12f).roundToInt().coerceIn(marginPx, (safeH - popupH).coerceAtLeast(0))
        val right = (left + popupW).coerceAtMost(safeW)
        val bottom = (top + popupH).coerceAtMost((safeH - marginPx).coerceAtLeast(top + 1))
        return Rect(left, top, right, bottom)
    }

    /**
     * Builds Android Pop-up View (Freeform windowing) ActivityOptions bundle.
     * WindowConfiguration.WINDOWING_MODE_FREEFORM = 5.
     * Never uses FLAG_ACTIVITY_LAUNCH_ADJACENT so Android/One UI does not enter Split-Screen Multitask.
     */
    @SuppressLint("PrivateApi")
    private fun buildPopupWindowOptionsBundle(
        context: Context,
        bounds: Rect,
        applyFreeformMode: Boolean
    ): Bundle? {
        return try {
            val options = ActivityOptions.makeBasic()
            options.setLaunchBounds(bounds)
            val callerActivity = findActivity(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && callerActivity != null) {
                val displayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    callerActivity.display?.displayId
                } else {
                    @Suppress("DEPRECATION")
                    callerActivity.windowManager?.defaultDisplay?.displayId
                }
                if (displayId != null) {
                    runCatching { options.setLaunchDisplayId(displayId) }
                }
            }
            if (applyFreeformMode) {
                // Standard Android ActivityOptions.setLaunchWindowingMode(WINDOWING_MODE_FREEFORM = 5)
                runCatching {
                    val m = ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    m.invoke(options, 5)
                }
                // Samsung One UI extension if available on Galaxy devices
                runCatching {
                    val sem = ActivityOptions::class.java.getMethod("semSetLaunchWindowingMode", Int::class.javaPrimitiveType)
                    sem.invoke(options, 5)
                }
            }
            options.toBundle()
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Launches an external Intent in floating Pop-up View (Freeform bounds) when enabled,
     * deliberately avoiding FLAG_ACTIVITY_LAUNCH_ADJACENT so the device never opens Split-Screen Multitask.
     */
    private fun launchExternalActivity(
        context: Context,
        baseIntent: Intent,
        launchInPopupView: Boolean
    ): Boolean {
        val callerActivity = findActivity(context)
        val launcherContext: Context = callerActivity ?: context

        fun cloneWithFlags(flagsValue: Int): Intent = Intent(baseIntent).apply {
            flags = flagsValue
        }

        if (launchInPopupView) {
            val bounds = computePopupViewBounds(launcherContext)
            val popupFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP

            // Tier 1: Freeform Windowing Mode (5) + LaunchBounds (Pop-up View, no split-screen multitask)
            val freeformBundle = buildPopupWindowOptionsBundle(launcherContext, bounds, applyFreeformMode = true)
            if (freeformBundle != null) {
                try {
                    launcherContext.startActivity(cloneWithFlags(popupFlags), freeformBundle)
                    return true
                } catch (_: Throwable) {
                    // Fall through to standard public launchBounds
                }
            }

            // Tier 2: Standard public ActivityOptions.setLaunchBounds (no split-screen multitask)
            val publicBoundsBundle = buildPopupWindowOptionsBundle(launcherContext, bounds, applyFreeformMode = false)
            if (publicBoundsBundle != null) {
                try {
                    launcherContext.startActivity(cloneWithFlags(popupFlags), publicBoundsBundle)
                    return true
                } catch (_: Throwable) {
                    // Fall through to clean single-window external launch
                }
            }
        }

        // Tier 3: Clean external launch without FLAG_ACTIVITY_LAUNCH_ADJACENT (never enters split-screen multitask)
        val fallbackFlags = if (callerActivity != null) {
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        } else {
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return try {
            launcherContext.startActivity(cloneWithFlags(fallbackFlags))
            true
        } catch (_: Throwable) {
            if (callerActivity != null) {
                try {
                    launcherContext.startActivity(
                        cloneWithFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    )
                    true
                } catch (_: Throwable) {
                    false
                }
            } else {
                false
            }
        }
    }

    /**
     * Opens the external Messaging app directly (NEVER inside the Call app) and requests
     * floating Pop-up View (never split-screen multitask) by default:
     * - Automatically links with Mengitex when installed & preferred.
     * - Otherwise automatically opens the Android System default Messages / SMS app.
     */
    fun openSystemMessagingApp(
        context: Context,
        phoneNumber: String,
        initialText: String = "",
        launchInPopupView: Boolean = true,
        preferMengitex: Boolean = true
    ): Boolean {
        val cleaned = phoneNumber.trim()
        val encodedNumber = Uri.encode(cleaned)
        val linkStatus = inspectMessagingLinkStatus(context)
        val mengitexPkg = linkStatus.mengitexPackage
        val defaultSmsPkg = linkStatus.defaultSmsPackage

        fun applyRecipientExtras(intent: Intent) {
            intent.putExtra("address", cleaned)
            intent.putExtra("phone", cleaned)
            intent.putExtra("phone_number", cleaned)
            intent.putExtra(Intent.EXTRA_PHONE_NUMBER, cleaned)
            intent.putExtra("mengicall_linked", true)
            intent.putExtra("mengicall_popup_view", launchInPopupView)
            intent.putExtra("popup_view", launchInPopupView)
            if (initialText.isNotBlank()) {
                intent.putExtra("sms_body", initialText)
                intent.putExtra(Intent.EXTRA_TEXT, initialText)
            }
        }

        fun buildSmsIntent(action: String, scheme: String, targetPackage: String?): Intent {
            return Intent(action, Uri.parse("$scheme:$encodedNumber")).apply {
                applyRecipientExtras(this)
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
            }
        }

        fun buildMengitexCandidates(pkg: String): List<Intent> = buildList {
            add(buildSmsIntent(Intent.ACTION_SENDTO, "smsto", pkg))
            add(buildSmsIntent(Intent.ACTION_VIEW, "sms", pkg))
            val mengitexDeepUri = buildString {
                append("mengitex://chat?phone=").append(encodedNumber)
                if (launchInPopupView) {
                    append("&popup=1")
                }
                if (initialText.isNotBlank()) {
                    append("&text=").append(Uri.encode(initialText))
                }
            }
            add(Intent(Intent.ACTION_VIEW, Uri.parse(mengitexDeepUri)).apply {
                setPackage(pkg)
                applyRecipientExtras(this)
            })
            add(buildSmsIntent(Intent.ACTION_SENDTO, "mengitex", pkg))
            add(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                setPackage(pkg)
                applyRecipientExtras(this)
            })
            context.packageManager.getLaunchIntentForPackage(pkg)?.let { launchIntent ->
                applyRecipientExtras(launchIntent)
                add(launchIntent)
            }
        }

        // 1. If Mengitex is installed and linked, open Mengitex directly in Pop-up View
        if (preferMengitex && !mengitexPkg.isNullOrBlank()) {
            for (intent in buildMengitexCandidates(mengitexPkg)) {
                try {
                    if (intent.resolveActivity(context.packageManager) != null &&
                        launchExternalActivity(context, intent, launchInPopupView)
                    ) {
                        return true
                    }
                } catch (_: Throwable) {
                    // Try next Mengitex intent variant
                }
            }
        }

        // 2. Automatic Android System default Messages / SMS app handoff directly in Pop-up View
        val systemCandidates = buildList {
            if (!defaultSmsPkg.isNullOrBlank()) {
                add(buildSmsIntent(Intent.ACTION_SENDTO, "smsto", defaultSmsPkg))
                add(buildSmsIntent(Intent.ACTION_VIEW, "sms", defaultSmsPkg))
            }
            add(buildSmsIntent(Intent.ACTION_SENDTO, "smsto", null))
            add(buildSmsIntent(Intent.ACTION_VIEW, "sms", null))
            // Secondary Mengitex fallback if default SMS app was missing or failed
            if (!mengitexPkg.isNullOrBlank()) {
                addAll(buildMengitexCandidates(mengitexPkg))
            }
        }

        for (intent in systemCandidates) {
            try {
                if (intent.resolveActivity(context.packageManager) != null &&
                    launchExternalActivity(context, intent, launchInPopupView)
                ) {
                    return true
                }
            } catch (_: Throwable) {
                // Continue to next automatic Android System fallback
            }
        }
        return false
    }

    /**
     * Opens Mengitex directly in Pop-up View (without requiring a recipient phone number).
     */
    fun openMengitexDirect(
        context: Context,
        launchInPopupView: Boolean = true
    ): Boolean {
        val pkg = findMengitexPackage(context) ?: return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            ?: Intent(Intent.ACTION_VIEW, Uri.parse("mengitex://")).setPackage(pkg)
        launchIntent.putExtra("mengicall_linked", true)
        launchIntent.putExtra("mengicall_popup_view", launchInPopupView)
        launchIntent.putExtra("popup_view", launchInPopupView)
        return launchExternalActivity(context, launchIntent, launchInPopupView)
    }

    fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Queries Android's real ContactsContract.Data table for numbers registered on
     * WhatsApp (`com.whatsapp`) and/or WhatsApp Business (`com.whatsapp.w4b`).
     * Only marks channels whose app is actually installed on this device.
     */
    suspend fun loadWhatsAppPresenceMap(context: Context): Map<String, WhatsAppPresence> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission(context)) return@withContext emptyMap()
        val waInstalled = isPackageInstalled(context, WHATSAPP_PACKAGE)
        val waBizInstalled = isPackageInstalled(context, WHATSAPP_BUSINESS_PACKAGE)
        if (!waInstalled && !waBizInstalled) return@withContext emptyMap()

        val map = LinkedHashMap<String, WhatsAppPresence>()
        val projection = arrayOf(
            ContactsContract.Data._ID,
            ContactsContract.Data.MIMETYPE,
            ContactsContract.Data.DATA1,
            ContactsContract.Data.DATA3
        )
        val selection = "${ContactsContract.Data.MIMETYPE} = ? OR ${ContactsContract.Data.MIMETYPE} = ?"
        val selectionArgs = arrayOf(MIME_WHATSAPP_PROFILE, MIME_WHATSAPP_BUSINESS_PROFILE)

        try {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.Data._ID)
                val mimeIdx = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                val data1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                val data3Idx = cursor.getColumnIndex(ContactsContract.Data.DATA3)

                while (cursor.moveToNext()) {
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val dataId = if (idIdx >= 0) cursor.getLong(idIdx) else null
                    val data1 = if (data1Idx >= 0) cursor.getString(data1Idx).orEmpty() else ""
                    val data3 = if (data3Idx >= 0) cursor.getString(data3Idx).orEmpty() else ""

                    val digitsFromJid = data1.substringBefore("@").filter { it.isDigit() }
                    val digitsFromLabel = data3.filter { it.isDigit() }
                    val bestDigits = if (digitsFromJid.length >= 7) digitsFromJid else digitsFromLabel
                    if (bestDigits.length < 7) continue

                    val key = CryptoManager.normalizePhone(bestDigits)
                    if (key.isBlank()) continue

                    val prev = map[key] ?: WhatsAppPresence()
                    val isRegularRow = mime == MIME_WHATSAPP_PROFILE
                    val isBusinessRow = mime == MIME_WHATSAPP_BUSINESS_PROFILE

                    map[key] = prev.copy(
                        hasWhatsApp = waInstalled,
                        hasWhatsAppBusiness = waBizInstalled,
                        whatsAppDataId = if (isRegularRow && dataId != null) dataId else prev.whatsAppDataId,
                        whatsAppBusinessDataId = if (isBusinessRow && dataId != null) dataId else prev.whatsAppBusinessDataId,
                        whatsAppInternationalDigits = prev.whatsAppInternationalDigits ?: bestDigits
                    )
                }
            }
        } catch (_: Throwable) {
            // Safe ignore if contacts provider restricts query
        }
        map
    }

    /**
     * Opens a direct chat with the contact in WhatsApp or WhatsApp Business.
     * Uses the synced ContactsContract data row URI when no prefilled draft is needed,
     * and falls back to the official WhatsApp deep-link URI with optional prefilled text.
     */
    fun openWhatsAppChat(
        context: Context,
        phoneNumber: String,
        initialText: String = "",
        useBusiness: Boolean = false,
        presence: WhatsAppPresence? = null
    ): Boolean {
        val targetPackage = if (useBusiness) WHATSAPP_BUSINESS_PACKAGE else WHATSAPP_PACKAGE
        if (!isPackageInstalled(context, targetPackage)) return false

        val dataId = if (useBusiness) presence?.whatsAppBusinessDataId else presence?.whatsAppDataId
        if (initialText.isBlank() && dataId != null) {
            try {
                val directIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("content://com.android.contacts/data/$dataId")
                ).apply {
                    setPackage(targetPackage)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(directIntent)
                return true
            } catch (_: Throwable) {
                // Fall through to api.whatsapp.com deep link
            }
        }

        val internationalDigits = presence?.whatsAppInternationalDigits
            ?.filter { it.isDigit() }
            ?.takeIf { it.length >= 7 }
            ?: phoneNumber.filter { it.isDigit() }

        if (internationalDigits.length < 6) return false

        val webUri = buildString {
            append("https://api.whatsapp.com/send?phone=")
            append(Uri.encode(internationalDigits))
            if (initialText.isNotBlank()) {
                append("&text=")
                append(Uri.encode(initialText))
            }
        }

        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(webUri)).apply {
                setPackage(targetPackage)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return true
        } catch (_: Throwable) {
            // Fallback to whatsapp:// scheme
        }

        return try {
            val schemeUri = buildString {
                append("whatsapp://send?phone=")
                append(Uri.encode(internationalDigits))
                if (initialText.isNotBlank()) {
                    append("&text=")
                    append(Uri.encode(initialText))
                }
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(schemeUri)).apply {
                setPackage(targetPackage)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
