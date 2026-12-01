package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM encrypted_contacts ORDER BY isEmergency DESC, isFavorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM encrypted_contacts ORDER BY isEmergency DESC, isFavorite DESC, updatedAt DESC")
    suspend fun getAllOnce(): List<ContactEntity>

    @Query("SELECT * FROM encrypted_contacts WHERE phoneHash = :phoneHash LIMIT 1")
    suspend fun findByPhoneHash(phoneHash: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ContactEntity): Long

    @Update
    suspend fun update(entity: ContactEntity)

    @Query("DELETE FROM encrypted_contacts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM encrypted_contacts")
    suspend fun count(): Int
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM encrypted_call_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<CallLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CallLogEntity): Long

    @Query("DELETE FROM encrypted_call_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM encrypted_call_logs WHERE phoneHash IN (:phoneHashes)")
    suspend fun deleteByPhoneHashes(phoneHashes: List<String>)

    @Query("DELETE FROM encrypted_call_logs")
    suspend fun clearAll()
}

@Dao
interface BlockedNumberDao {
    @Query("SELECT * FROM blocked_numbers ORDER BY blockedAt DESC")
    fun observeAll(): Flow<List<BlockedNumberEntity>>

    @Query("SELECT * FROM blocked_numbers ORDER BY blockedAt DESC")
    suspend fun getAllOnce(): List<BlockedNumberEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_numbers WHERE phoneHash = :phoneHash AND (expiresAt IS NULL OR expiresAt > :nowMs))")
    suspend fun isActivelyBlocked(phoneHash: String, nowMs: Long): Boolean

    @Query("DELETE FROM blocked_numbers WHERE expiresAt IS NOT NULL AND expiresAt <= :nowMs")
    suspend fun deleteExpired(nowMs: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BlockedNumberEntity)

    @Query("DELETE FROM blocked_numbers WHERE phoneHash = :phoneHash")
    suspend fun deleteByHash(phoneHash: String)
}

@Dao
interface IncomingCallAttemptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IncomingCallAttemptEntity): Long

    @Query("SELECT COUNT(*) FROM incoming_call_attempts WHERE phoneHash = :phoneHash AND timestamp >= :sinceMs")
    suspend fun countSince(phoneHash: String, sinceMs: Long): Int

    @Query("DELETE FROM incoming_call_attempts WHERE phoneHash = :phoneHash")
    suspend fun clearForHash(phoneHash: String)

    @Query("DELETE FROM incoming_call_attempts WHERE timestamp < :cutoffMs")
    suspend fun pruneOlderThan(cutoffMs: Long)
}

@Dao
interface PrivateMessageDao {
    @Query("SELECT * FROM private_messages WHERE phoneHash = :phoneHash ORDER BY timestamp ASC")
    fun observeForPhone(phoneHash: String): Flow<List<PrivateMessageEntity>>

    @Query("SELECT * FROM private_messages ORDER BY timestamp DESC LIMIT 200")
    fun observeRecent(): Flow<List<PrivateMessageEntity>>

    @Query("SELECT * FROM private_messages ORDER BY timestamp ASC")
    suspend fun getAllOnce(): List<PrivateMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PrivateMessageEntity): Long

    @Query("DELETE FROM private_messages WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CallRecordingDao {
    @Query("SELECT * FROM call_recordings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CallRecordingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CallRecordingEntity): Long

    @Query("DELETE FROM call_recordings WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface TopUpShortcutDao {
    @Query("SELECT * FROM top_up_shortcuts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TopUpShortcutEntity>>

    @Query("SELECT * FROM top_up_shortcuts ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<TopUpShortcutEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TopUpShortcutEntity): Long

    @Query("DELETE FROM top_up_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
