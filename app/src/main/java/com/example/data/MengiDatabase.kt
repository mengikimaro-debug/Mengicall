package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ContactEntity::class,
        CallLogEntity::class,
        BlockedNumberEntity::class,
        IncomingCallAttemptEntity::class,
        PrivateMessageEntity::class,
        CallRecordingEntity::class,
        TopUpShortcutEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class MengiDatabase : RoomDatabase() {
    abstract fun contactDao(): ContactDao
    abstract fun callLogDao(): CallLogDao
    abstract fun blockedNumberDao(): BlockedNumberDao
    abstract fun incomingCallAttemptDao(): IncomingCallAttemptDao
    abstract fun privateMessageDao(): PrivateMessageDao
    abstract fun callRecordingDao(): CallRecordingDao
    abstract fun topUpShortcutDao(): TopUpShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: MengiDatabase? = null

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                var hasSimSlot = false
                db.query("PRAGMA table_info(encrypted_call_logs)").use { cursor ->
                    val nameIdx = cursor.getColumnIndex("name")
                    while (cursor.moveToNext()) {
                        if (nameIdx >= 0 && cursor.getString(nameIdx) == "simSlot") {
                            hasSimSlot = true
                            break
                        }
                    }
                }
                if (!hasSimSlot) {
                    db.execSQL("ALTER TABLE encrypted_call_logs ADD COLUMN simSlot INTEGER")
                }
            }
        }

        fun getInstance(context: Context): MengiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MengiDatabase::class.java,
                    "mengicall_encrypted_vault.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
