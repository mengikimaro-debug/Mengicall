package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CallDirection {
    INCOMING,
    OUTGOING,
    MISSED,
    BLOCKED
}

enum class SimSelectionMode {
    ASK_EVERY_TIME,
    SIM_1,
    SIM_2
}

data class SimLineInfo(
    val slotIndex: Int, // 0 = Line 1, 1 = Line 2
    val label: String,
    val carrierName: String
)

@Entity(tableName = "encrypted_contacts")
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val encryptedName: String,
    val encryptedPhone: String,
    val encryptedExtraPhones: String = "",
    val phoneHash: String,
    val encryptedNote: String = "",
    val isFavorite: Boolean = false,
    val isEmergency: Boolean = false,
    val avatarColorIndex: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "encrypted_call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val encryptedCallerName: String,
    val encryptedPhone: String,
    val phoneHash: String,
    val direction: String,
    val timestamp: Long = System.currentTimeMillis(),
    val durationSec: Long = 0L,
    val wasRecorded: Boolean = false,
    val simSlot: Int? = null
)

@Entity(tableName = "blocked_numbers")
data class BlockedNumberEntity(
    @PrimaryKey val phoneHash: String,
    val encryptedPhone: String,
    val encryptedReason: String,
    val blockedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val isAutoBlock: Boolean = false
)

@Entity(tableName = "incoming_call_attempts")
data class IncomingCallAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneHash: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "private_messages")
data class PrivateMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneHash: String,
    val encryptedPhone: String,
    val encryptedContactName: String,
    val encryptedBody: String,
    val isOutgoing: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_recordings")
data class CallRecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val encryptedCallerName: String,
    val encryptedPhone: String,
    val filePath: String,
    val durationSec: Long,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "top_up_shortcuts")
data class TopUpShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val encryptedLabel: String,
    val encryptedCode: String,
    val createdAt: Long = System.currentTimeMillis()
)

// Decrypted UI-safe Domain Models

data class ContactItem(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val extraPhoneNumbers: List<String> = emptyList(),
    val note: String = "",
    val isFavorite: Boolean = false,
    val isEmergency: Boolean = false,
    val isFromDevice: Boolean = false,
    val avatarColorIndex: Int = 0
)

data class CallLogItem(
    val id: Long,
    val callerName: String,
    val phoneNumber: String,
    val direction: CallDirection,
    val timestamp: Long,
    val durationSec: Long,
    val wasRecorded: Boolean = false,
    val isFromDevice: Boolean = false,
    val deviceCallLogId: Long? = null,
    val simSlot: Int? = null
)

data class BlockedNumberItem(
    val phoneHash: String,
    val phoneNumber: String,
    val reason: String,
    val blockedAt: Long,
    val expiresAt: Long? = null,
    val isAutoBlock: Boolean = false
)

data class PrivateMessageItem(
    val id: Long,
    val phoneNumber: String,
    val contactName: String,
    val body: String,
    val isOutgoing: Boolean,
    val timestamp: Long
)

data class CallRecordingItem(
    val id: Long,
    val callerName: String,
    val phoneNumber: String,
    val filePath: String,
    val durationSec: Long,
    val fileSizeBytes: Long,
    val createdAt: Long
)

data class TopUpShortcutItem(
    val id: Long,
    val label: String,
    val code: String,
    val createdAt: Long
)
