package com.example.data

import android.content.Context
import com.example.core.BackupRestoreSummary
import com.example.core.CryptoManager
import com.example.core.VaultBackupPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class AutoBlockResult(
    val triggeredAutoBlock: Boolean,
    val attemptCount: Int,
    val expiresAt: Long? = null
)

/**
 * Encrypted Repository abstracting all Room DAOs through AES-256-GCM encryption,
 * including 5-call / 3-hour auto-block & automatic expiry unblocking, and full backup/restore.
 */
class MengiRepository(private val database: MengiDatabase) {

    private val contactDao = database.contactDao()
    private val callLogDao = database.callLogDao()
    private val blockedDao = database.blockedNumberDao()
    private val attemptDao = database.incomingCallAttemptDao()
    private val messageDao = database.privateMessageDao()
    private val recordingDao = database.callRecordingDao()
    private val topUpDao = database.topUpShortcutDao()

    val encryptedContactsFlow: Flow<List<ContactItem>> = contactDao.observeAll().map { entities ->
        entities.map { entity ->
            val extraRaw = CryptoManager.decrypt(entity.encryptedExtraPhones)
            val extraList = extraRaw.split("\n").map { it.trim() }.filter { it.isNotBlank() }
            ContactItem(
                id = entity.id,
                name = CryptoManager.decrypt(entity.encryptedName),
                phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                extraPhoneNumbers = extraList,
                note = CryptoManager.decrypt(entity.encryptedNote),
                isFavorite = entity.isFavorite,
                isEmergency = entity.isEmergency,
                isFromDevice = false,
                avatarColorIndex = entity.avatarColorIndex
            )
        }
    }.flowOn(Dispatchers.Default)

    val localCallLogsFlow: Flow<List<CallLogItem>> = callLogDao.observeAll().map { entities ->
        entities.map { entity ->
            CallLogItem(
                id = entity.id,
                callerName = CryptoManager.decrypt(entity.encryptedCallerName),
                phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                direction = runCatching { CallDirection.valueOf(entity.direction) }
                    .getOrDefault(CallDirection.OUTGOING),
                timestamp = entity.timestamp,
                durationSec = entity.durationSec,
                wasRecorded = entity.wasRecorded,
                isFromDevice = false,
                simSlot = entity.simSlot
            )
        }
    }.flowOn(Dispatchers.Default)

    val blockedNumbersFlow: Flow<List<BlockedNumberItem>> = blockedDao.observeAll().map { entities ->
        val now = System.currentTimeMillis()
        entities
            .filter { it.expiresAt == null || it.expiresAt > now }
            .map { entity ->
                BlockedNumberItem(
                    phoneHash = entity.phoneHash,
                    phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                    reason = CryptoManager.decrypt(entity.encryptedReason),
                    blockedAt = entity.blockedAt,
                    expiresAt = entity.expiresAt,
                    isAutoBlock = entity.isAutoBlock
                )
            }
    }.flowOn(Dispatchers.Default)

    val recordingsFlow: Flow<List<CallRecordingItem>> = recordingDao.observeAll().map { entities ->
        entities.map { entity ->
            CallRecordingItem(
                id = entity.id,
                callerName = CryptoManager.decrypt(entity.encryptedCallerName),
                phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                filePath = entity.filePath,
                durationSec = entity.durationSec,
                fileSizeBytes = entity.fileSizeBytes,
                createdAt = entity.createdAt
            )
        }
    }.flowOn(Dispatchers.Default)

    val topUpShortcutsFlow: Flow<List<TopUpShortcutItem>> = topUpDao.observeAll().map { entities ->
        entities.map { entity ->
            TopUpShortcutItem(
                id = entity.id,
                label = CryptoManager.decrypt(entity.encryptedLabel),
                code = CryptoManager.decrypt(entity.encryptedCode),
                createdAt = entity.createdAt
            )
        }
    }.flowOn(Dispatchers.Default)

    fun observePrivateMessages(phoneNumber: String): Flow<List<PrivateMessageItem>> {
        val hash = CryptoManager.hashPhoneNumber(phoneNumber)
        return messageDao.observeForPhone(hash).map { entities ->
            entities.map { entity ->
                PrivateMessageItem(
                    id = entity.id,
                    phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                    contactName = CryptoManager.decrypt(entity.encryptedContactName),
                    body = CryptoManager.decrypt(entity.encryptedBody),
                    isOutgoing = entity.isOutgoing,
                    timestamp = entity.timestamp
                )
            }
        }.flowOn(Dispatchers.Default)
    }

    suspend fun saveContact(
        context: Context,
        id: Long = 0L,
        name: String,
        phone: String,
        extraPhones: List<String> = emptyList(),
        note: String = "",
        isFavorite: Boolean = false,
        isEmergency: Boolean = false,
        alsoSaveToDevice: Boolean = true
    ) {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isBlank() || cleanPhone.isBlank()) return
        val cleanExtras = extraPhones.map { it.trim() }.filter { it.isNotBlank() && it != cleanPhone }.distinct()
        val hash = CryptoManager.hashPhoneNumber(cleanPhone)
        val existing = if (id > 0L) null else contactDao.findByPhoneHash(hash)
        val targetId = if (id > 0L) id else (existing?.id ?: 0L)
        val entity = ContactEntity(
            id = targetId,
            encryptedName = CryptoManager.encrypt(cleanName),
            encryptedPhone = CryptoManager.encrypt(cleanPhone),
            encryptedExtraPhones = CryptoManager.encrypt(cleanExtras.joinToString("\n")),
            phoneHash = hash,
            encryptedNote = CryptoManager.encrypt(note.trim()),
            isFavorite = isFavorite,
            isEmergency = isEmergency,
            avatarColorIndex = kotlin.math.abs(cleanName.hashCode()) % 6,
            updatedAt = System.currentTimeMillis()
        )
        contactDao.insert(entity)
        if (alsoSaveToDevice && targetId == 0L) {
            DeviceTelecomSync.saveContactToDevice(context, cleanName, cleanPhone, cleanExtras)
        }
    }

    suspend fun toggleFavorite(contact: ContactItem) {
        val hash = CryptoManager.hashPhoneNumber(contact.phoneNumber)
        val existing = contactDao.findByPhoneHash(hash)
        if (existing != null) {
            contactDao.update(
                existing.copy(
                    isFavorite = !existing.isFavorite,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            contactDao.insert(
                ContactEntity(
                    encryptedName = CryptoManager.encrypt(contact.name),
                    encryptedPhone = CryptoManager.encrypt(contact.phoneNumber),
                    encryptedExtraPhones = CryptoManager.encrypt(contact.extraPhoneNumbers.joinToString("\n")),
                    phoneHash = hash,
                    encryptedNote = CryptoManager.encrypt(contact.note),
                    isFavorite = !contact.isFavorite,
                    isEmergency = contact.isEmergency,
                    avatarColorIndex = contact.avatarColorIndex
                )
            )
        }
    }

    suspend fun deleteContact(id: Long) {
        if (id > 0L) contactDao.deleteById(id)
    }

    suspend fun findContactNameByPhone(phoneNumber: String): String? {
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return null
        val hash = CryptoManager.hashPhoneNumber(cleaned)
        val directEntity = contactDao.findByPhoneHash(hash)
        if (directEntity != null) {
            val decrypted = CryptoManager.decrypt(directEntity.encryptedName).trim()
            if (decrypted.isNotBlank()) return decrypted
        }

        val targetNormalized = CryptoManager.normalizePhone(cleaned)
        if (targetNormalized.isBlank()) return null

        val allEntities = runCatching { contactDao.getAllOnce() }.getOrDefault(emptyList())
        for (entity in allEntities) {
            val primary = CryptoManager.decrypt(entity.encryptedPhone)
            val extras = CryptoManager.decrypt(entity.encryptedExtraPhones)
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
            val matchesPrimary = CryptoManager.normalizePhone(primary) == targetNormalized
            val matchesExtra = extras.any { CryptoManager.normalizePhone(it) == targetNormalized }
            if (matchesPrimary || matchesExtra) {
                val name = CryptoManager.decrypt(entity.encryptedName).trim()
                if (name.isNotBlank()) return name
            }
        }
        return null
    }

    suspend fun isKnownInVault(phoneNumber: String): Boolean {
        return !findContactNameByPhone(phoneNumber).isNullOrBlank()
    }

    suspend fun logCall(
        callerName: String,
        phoneNumber: String,
        direction: CallDirection,
        durationSec: Long = 0L,
        wasRecorded: Boolean = false,
        simSlot: Int? = null
    ) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) return
        val resolvedName = callerName.ifBlank { findContactNameByPhone(cleanPhone) ?: cleanPhone }
        callLogDao.insert(
            CallLogEntity(
                encryptedCallerName = CryptoManager.encrypt(resolvedName),
                encryptedPhone = CryptoManager.encrypt(cleanPhone),
                phoneHash = CryptoManager.hashPhoneNumber(cleanPhone),
                direction = direction.name,
                timestamp = System.currentTimeMillis(),
                durationSec = durationSec,
                wasRecorded = wasRecorded,
                simSlot = simSlot
            )
        )
    }

    suspend fun deleteCallLog(id: Long) {
        if (id > 0L) callLogDao.deleteById(id)
    }

    suspend fun deleteCallLogsForNumbers(phoneNumbers: List<String>) {
        val hashes = phoneNumbers
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { CryptoManager.hashPhoneNumber(it) }
            .distinct()
        if (hashes.isNotEmpty()) {
            callLogDao.deleteByPhoneHashes(hashes)
        }
    }

    suspend fun clearAllLocalCallLogs() {
        callLogDao.clearAll()
    }

    suspend fun blockNumber(
        phoneNumber: String,
        reason: String = "Blocked by user",
        expiresAt: Long? = null,
        isAutoBlock: Boolean = false
    ) {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) return
        val hash = CryptoManager.hashPhoneNumber(cleanPhone)
        blockedDao.insert(
            BlockedNumberEntity(
                phoneHash = hash,
                encryptedPhone = CryptoManager.encrypt(cleanPhone),
                encryptedReason = CryptoManager.encrypt(reason),
                blockedAt = System.currentTimeMillis(),
                expiresAt = expiresAt,
                isAutoBlock = isAutoBlock
            )
        )
    }

    suspend fun unblockNumber(phoneHash: String) {
        blockedDao.deleteByHash(phoneHash)
        attemptDao.clearForHash(phoneHash)
    }

    /**
     * Automatically removes any temporary 3-hour blocks whose cooldown has expired,
     * and prunes stale incoming call attempt records older than the rolling window.
     */
    suspend fun purgeExpiredBlocks(nowMs: Long = System.currentTimeMillis()): Int {
        attemptDao.pruneOlderThan(nowMs - AUTO_BLOCK_WINDOW_MS)
        return blockedDao.deleteExpired(nowMs)
    }

    suspend fun isNumberBlocked(phoneNumber: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (phoneNumber.isBlank()) return false
        purgeExpiredBlocks(nowMs)
        return blockedDao.isActivelyBlocked(CryptoManager.hashPhoneNumber(phoneNumber), nowMs)
    }

    /**
     * Records an incoming call attempt and checks if the number has reached the
     * 5-call threshold. On the 5th call, automatically blocks the number for 3 hours
     * (with automatic unblock once expiresAt is reached).
     */
    suspend fun recordIncomingAttemptAndEvaluateAutoBlock(
        phoneNumber: String,
        callerName: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): AutoBlockResult {
        val cleanPhone = phoneNumber.trim()
        if (cleanPhone.isBlank()) {
            return AutoBlockResult(triggeredAutoBlock = false, attemptCount = 0)
        }
        purgeExpiredBlocks(nowMs)
        val hash = CryptoManager.hashPhoneNumber(cleanPhone)
        attemptDao.insert(IncomingCallAttemptEntity(phoneHash = hash, timestamp = nowMs))
        val count = attemptDao.countSince(hash, nowMs - AUTO_BLOCK_WINDOW_MS)
        if (count >= AUTO_BLOCK_CALL_THRESHOLD) {
            val expiresAt = nowMs + AUTO_BLOCK_DURATION_MS
            blockNumber(
                phoneNumber = cleanPhone,
                reason = "Auto-blocked (5 calls) • 3h cooldown",
                expiresAt = expiresAt,
                isAutoBlock = true
            )
            attemptDao.clearForHash(hash)
            logCall(
                callerName = callerName.ifBlank { "Auto-Blocked (5x)" },
                phoneNumber = cleanPhone,
                direction = CallDirection.BLOCKED,
                durationSec = 0L
            )
            return AutoBlockResult(
                triggeredAutoBlock = true,
                attemptCount = count,
                expiresAt = expiresAt
            )
        }
        return AutoBlockResult(triggeredAutoBlock = false, attemptCount = count)
    }

    suspend fun savePrivateMessage(
        phoneNumber: String,
        contactName: String,
        body: String,
        isOutgoing: Boolean = true,
        timestamp: Long = System.currentTimeMillis()
    ) {
        val cleanBody = body.trim()
        val cleanPhone = phoneNumber.trim()
        if (cleanBody.isBlank() || cleanPhone.isBlank()) return
        messageDao.insert(
            PrivateMessageEntity(
                phoneHash = CryptoManager.hashPhoneNumber(cleanPhone),
                encryptedPhone = CryptoManager.encrypt(cleanPhone),
                encryptedContactName = CryptoManager.encrypt(contactName.ifBlank { cleanPhone }),
                encryptedBody = CryptoManager.encrypt(cleanBody),
                isOutgoing = isOutgoing,
                timestamp = timestamp
            )
        )
    }

    suspend fun saveRecording(
        callerName: String,
        phoneNumber: String,
        filePath: String,
        durationSec: Long,
        fileSizeBytes: Long
    ) {
        recordingDao.insert(
            CallRecordingEntity(
                encryptedCallerName = CryptoManager.encrypt(callerName.ifBlank { phoneNumber }),
                encryptedPhone = CryptoManager.encrypt(phoneNumber),
                filePath = filePath,
                durationSec = durationSec,
                fileSizeBytes = fileSizeBytes
            )
        )
    }

    suspend fun deleteRecording(id: Long) {
        recordingDao.deleteById(id)
    }

    suspend fun saveTopUpShortcut(label: String, code: String) {
        val cleanLabel = label.trim()
        val cleanCode = code.trim()
        if (cleanLabel.isBlank() || cleanCode.isBlank()) return
        topUpDao.insert(
            TopUpShortcutEntity(
                encryptedLabel = CryptoManager.encrypt(cleanLabel),
                encryptedCode = CryptoManager.encrypt(cleanCode)
            )
        )
    }

    suspend fun deleteTopUpShortcut(id: Long) {
        topUpDao.deleteById(id)
    }

    /**
     * Captures a decrypted in-memory snapshot of all MengiCall vault data ready to be
     * encrypted into a portable PBKDF2 + AES-256-GCM backup bundle.
     */
    suspend fun exportBackupSnapshot(preferences: MengiPreferences): VaultBackupPayload {
        purgeExpiredBlocks()
        val contacts = contactDao.getAllOnce().map { entity ->
            val extraRaw = CryptoManager.decrypt(entity.encryptedExtraPhones)
            val extraList = extraRaw.split("\n").map { it.trim() }.filter { it.isNotBlank() }
            ContactItem(
                id = entity.id,
                name = CryptoManager.decrypt(entity.encryptedName),
                phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                extraPhoneNumbers = extraList,
                note = CryptoManager.decrypt(entity.encryptedNote),
                isFavorite = entity.isFavorite,
                isEmergency = entity.isEmergency,
                avatarColorIndex = entity.avatarColorIndex
            )
        }

        val now = System.currentTimeMillis()
        val blocked = blockedDao.getAllOnce()
            .filter { it.expiresAt == null || it.expiresAt > now }
            .map { entity ->
                BlockedNumberItem(
                    phoneHash = entity.phoneHash,
                    phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                    reason = CryptoManager.decrypt(entity.encryptedReason),
                    blockedAt = entity.blockedAt,
                    expiresAt = entity.expiresAt,
                    isAutoBlock = entity.isAutoBlock
                )
            }

        val messages = messageDao.getAllOnce().map { entity ->
            PrivateMessageItem(
                id = entity.id,
                phoneNumber = CryptoManager.decrypt(entity.encryptedPhone),
                contactName = CryptoManager.decrypt(entity.encryptedContactName),
                body = CryptoManager.decrypt(entity.encryptedBody),
                isOutgoing = entity.isOutgoing,
                timestamp = entity.timestamp
            )
        }

        val shortcuts = topUpDao.getAllOnce().map { entity ->
            TopUpShortcutItem(
                id = entity.id,
                label = CryptoManager.decrypt(entity.encryptedLabel),
                code = CryptoManager.decrypt(entity.encryptedCode),
                createdAt = entity.createdAt
            )
        }

        return VaultBackupPayload(
            exportedAt = now,
            contacts = contacts,
            blockedNumbers = blocked,
            privateMessages = messages,
            topUpShortcuts = shortcuts,
            preferences = preferences
        )
    }

    /**
     * Restores a decrypted VaultBackupPayload back into MengiCall's AES-256-GCM local vault
     * and user settings, deduplicating existing contacts and shortcuts cleanly.
     */
    suspend fun importBackupSnapshot(
        context: Context,
        payload: VaultBackupPayload,
        prefsRepo: UserPreferencesRepository
    ): BackupRestoreSummary {
        var contactsRestored = 0
        payload.contacts.forEach { contact ->
            if (contact.name.isNotBlank() && contact.phoneNumber.isNotBlank()) {
                saveContact(
                    context = context,
                    id = 0L,
                    name = contact.name,
                    phone = contact.phoneNumber,
                    extraPhones = contact.extraPhoneNumbers,
                    note = contact.note,
                    isFavorite = contact.isFavorite,
                    isEmergency = contact.isEmergency,
                    alsoSaveToDevice = false
                )
                contactsRestored++
            }
        }

        val now = System.currentTimeMillis()
        var blockedRestored = 0
        payload.blockedNumbers.forEach { b ->
            if (b.phoneNumber.isNotBlank() && (b.expiresAt == null || b.expiresAt > now)) {
                blockNumber(
                    phoneNumber = b.phoneNumber,
                    reason = b.reason,
                    expiresAt = b.expiresAt,
                    isAutoBlock = b.isAutoBlock
                )
                blockedRestored++
            }
        }

        val existingMsgs = messageDao.getAllOnce().map {
            "${it.phoneHash}_${it.timestamp}_${CryptoManager.decrypt(it.encryptedBody)}"
        }.toHashSet()
        var messagesRestored = 0
        payload.privateMessages.forEach { msg ->
            val key = "${CryptoManager.hashPhoneNumber(msg.phoneNumber)}_${msg.timestamp}_${msg.body}"
            if (msg.body.isNotBlank() && msg.phoneNumber.isNotBlank() && existingMsgs.add(key)) {
                savePrivateMessage(
                    phoneNumber = msg.phoneNumber,
                    contactName = msg.contactName,
                    body = msg.body,
                    isOutgoing = msg.isOutgoing,
                    timestamp = msg.timestamp
                )
                messagesRestored++
            }
        }

        val existingShortcuts = topUpDao.getAllOnce().map {
            "${CryptoManager.decrypt(it.encryptedLabel)}|${CryptoManager.decrypt(it.encryptedCode)}"
        }.toHashSet()
        var shortcutsRestored = 0
        payload.topUpShortcuts.forEach { sc ->
            val key = "${sc.label.trim()}|${sc.code.trim()}"
            if (sc.label.isNotBlank() && sc.code.isNotBlank() && existingShortcuts.add(key)) {
                saveTopUpShortcut(sc.label, sc.code)
                shortcutsRestored++
            }
        }

        prefsRepo.restoreFromBackup(payload.preferences)

        return BackupRestoreSummary(
            contactsRestored = contactsRestored,
            blockedRestored = blockedRestored,
            messagesRestored = messagesRestored,
            shortcutsRestored = shortcutsRestored
        )
    }

    companion object {
        const val AUTO_BLOCK_CALL_THRESHOLD = 5
        const val AUTO_BLOCK_DURATION_MS = 3L * 60L * 60L * 1000L // 3 Hours
        const val AUTO_BLOCK_WINDOW_MS = 60L * 60L * 1000L // Rolling 60-minute call window
    }
}
