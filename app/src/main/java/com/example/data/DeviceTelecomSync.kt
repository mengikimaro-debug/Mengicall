package com.example.data

import android.Manifest
import android.app.ActivityOptions
import android.content.ContentProviderOperation
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.core.CryptoManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
        if (!hasReadContactsPermission(context) || phoneNumber.isBlank()) return false
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return try {
            context.contentResolver.query(
                lookupUri,
                arrayOf(ContactsContract.PhoneLookup._ID),
                null,
                null,
                null
            )?.use { it.moveToFirst() } ?: false
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Automatically detects Mengitex if installed on the device (via Play-compliant Android intent
     * resolution over smsto:/sms:/SEND intents — no broad package permissions needed).
     */
    private fun findMengitexPackage(context: Context): String? {
        val pm = context.packageManager
        val probeIntents = listOf(
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("sms:")),
            Intent(Intent.ACTION_SEND).apply { type = "text/plain" }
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
     * Hands messaging off directly and automatically to the Android System:
     * - Automatically works with Mengitex when installed on the device.
     * - Otherwise automatically opens whatever default Messages / SMS app is active on the phone
     *   using standard Android System ACTION_SENDTO (smsto:) / ACTION_VIEW (sms:) intents.
     */
    fun openSystemMessagingApp(
        context: Context,
        phoneNumber: String,
        initialText: String = ""
    ): Boolean {
        val cleaned = phoneNumber.trim()
        val encodedNumber = Uri.encode(cleaned)
        val mengitexPkg = findMengitexPackage(context)
        val defaultSmsPkg = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != context.packageName }

        fun buildSmsIntent(action: String, scheme: String, targetPackage: String?): Intent {
            return Intent(action, Uri.parse("$scheme:$encodedNumber")).apply {
                putExtra("address", cleaned)
                if (initialText.isNotBlank()) {
                    putExtra("sms_body", initialText)
                    putExtra(Intent.EXTRA_TEXT, initialText)
                }
                if (!targetPackage.isNullOrBlank()) {
                    setPackage(targetPackage)
                }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }

        // 1. If Mengitex is installed on the phone, launch it directly with standard SMS/text handoff
        if (!mengitexPkg.isNullOrBlank()) {
            val mengitexCandidates = listOf(
                buildSmsIntent(Intent.ACTION_SENDTO, "smsto", mengitexPkg),
                buildSmsIntent(Intent.ACTION_VIEW, "sms", mengitexPkg),
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(mengitexPkg)
                    putExtra("address", cleaned)
                    putExtra(Intent.EXTRA_PHONE_NUMBER, cleaned)
                    if (initialText.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, initialText)
                        putExtra("sms_body", initialText)
                    }
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            )
            for (intent in mengitexCandidates) {
                try {
                    if (intent.resolveActivity(context.packageManager) != null) {
                        context.startActivity(intent)
                        return true
                    }
                } catch (_: Throwable) {
                    // Try next Mengitex intent variant
                }
            }
        }

        // 2. Automatic Android System default Messages / SMS app handoff
        val systemCandidates = buildList {
            if (!defaultSmsPkg.isNullOrBlank()) {
                add(buildSmsIntent(Intent.ACTION_SENDTO, "smsto", defaultSmsPkg))
                add(buildSmsIntent(Intent.ACTION_VIEW, "sms", defaultSmsPkg))
            }
            add(buildSmsIntent(Intent.ACTION_SENDTO, "smsto", null))
            add(buildSmsIntent(Intent.ACTION_VIEW, "sms", null))
        }

        for (intent in systemCandidates) {
            try {
                context.startActivity(intent)
                return true
            } catch (_: Throwable) {
                // Continue to next automatic Android System fallback
            }
        }
        return false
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
