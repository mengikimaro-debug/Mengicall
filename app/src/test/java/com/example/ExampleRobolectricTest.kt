package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.BackupCryptoEngine
import com.example.core.CryptoManager
import com.example.core.VaultBackupPayload
import com.example.data.AppThemeMode
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.data.ContactItem
import com.example.data.MengiDatabase
import com.example.data.MengiPreferences
import com.example.data.MengiRepository
import com.example.telecom.CallDisplayMode
import com.example.telecom.CallPhase
import com.example.telecom.CallSessionController
import com.example.ui.screens.AnalyticsTimeRange
import com.example.ui.screens.computeCallAnalytics
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches MengiCall`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("MengiCall", appName)
    }

    @Test
    fun `crypto manager encrypts and decrypts private contact data`() {
        val original = "+255 712 345 678"
        val encrypted = CryptoManager.encrypt(original)
        assertNotEquals(original, encrypted)
        val decrypted = CryptoManager.decrypt(encrypted)
        assertEquals(original, decrypted)
    }

    @Test
    fun `popup incoming call starts in popup mode`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        CallSessionController.triggerInteractivePopupTest(context, "Amina", "+255 755 000 123")
        val session = CallSessionController.session.value
        assertNotNull(session)
        assertEquals(CallPhase.INCOMING, session?.phase)
        assertEquals(CallDisplayMode.POPUP, session?.displayMode)
        CallSessionController.endOrRejectCall(context)
    }

    @Test
    fun `backup engine encodes and decodes payload without password`() {
        val payload = VaultBackupPayload(
            contacts = listOf(
                ContactItem(id = 1L, name = "Amina", phoneNumber = "+255 712 000 111", isFavorite = true)
            ),
            blockedNumbers = emptyList(),
            privateMessages = emptyList(),
            topUpShortcuts = emptyList(),
            preferences = MengiPreferences()
        )
        val bundle = BackupCryptoEngine.encodeBackup(payload)
        assertTrue(bundle.startsWith(BackupCryptoEngine.BACKUP_PREFIX))

        val restored = BackupCryptoEngine.decodeBackup(bundle)
        assertEquals(1, restored.contacts.size)
        assertEquals("Amina", restored.contacts.first().name)
        assertEquals(AppThemeMode.SYSTEM, restored.preferences.themeMode)
    }

    @Test
    fun `theme mode resolves system light and dark accurately`() {
        assertTrue(AppThemeMode.SYSTEM.resolveIsDark(systemIsDark = true))
        assertFalse(AppThemeMode.SYSTEM.resolveIsDark(systemIsDark = false))
        assertFalse(AppThemeMode.LIGHT.resolveIsDark(systemIsDark = true))
        assertTrue(AppThemeMode.DARK.resolveIsDark(systemIsDark = false))
    }

    @Test
    fun `five calls trigger 3 hour auto block and auto unblock after 3 hours`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MengiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MengiRepository(db)
            val phone = "+255 755 999 005"
            val baseTime = 1_750_000_000_000L

            // First 4 calls do not trigger block
            for (i in 1..4) {
                val r = repo.recordIncomingAttemptAndEvaluateAutoBlock(phone, nowMs = baseTime + i * 1000L)
                assertFalse("Call $i should not block yet", r.triggeredAutoBlock)
                assertFalse(repo.isNumberBlocked(phone, nowMs = baseTime + i * 1000L))
            }

            // 5th call triggers 3-hour auto-block
            val fifthTime = baseTime + 5_000L
            val fifthResult = repo.recordIncomingAttemptAndEvaluateAutoBlock(phone, nowMs = fifthTime)
            assertTrue("5th call must trigger auto-block", fifthResult.triggeredAutoBlock)
            assertEquals(fifthTime + MengiRepository.AUTO_BLOCK_DURATION_MS, fifthResult.expiresAt)

            // Blocked during the 3-hour window (e.g., 2 hours 59 minutes later)
            assertTrue(repo.isNumberBlocked(phone, nowMs = fifthTime + MengiRepository.AUTO_BLOCK_DURATION_MS - 60_000L))

            // Automatically unblocked once 3 hours pass
            assertFalse(repo.isNumberBlocked(phone, nowMs = fifthTime + MengiRepository.AUTO_BLOCK_DURATION_MS + 1_000L))
        } finally {
            db.close()
        }
    }

    @Test
    fun `call analytics aggregates total duration per contact and respects time range`() {
        val nowMs = 1_750_000_000_000L
        val oneDayMs = 86_400_000L
        val calls = listOf(
            CallLogItem(1L, "Amina", "+255 712 111 222", CallDirection.OUTGOING, nowMs - oneDayMs, 300L),
            CallLogItem(2L, "Amina", "+255712111222", CallDirection.INCOMING, nowMs - 2 * oneDayMs, 180L),
            CallLogItem(3L, "Juma", "+255 755 333 444", CallDirection.OUTGOING, nowMs - 3 * oneDayMs, 600L),
            CallLogItem(4L, "Unknown", "+255 700 999 888", CallDirection.BLOCKED, nowMs - oneDayMs, 0L),
            CallLogItem(5L, "Amina", "+255 712 111 222", CallDirection.MISSED, nowMs - 10 * oneDayMs, 0L),
            CallLogItem(6L, "Neema", "+255 766 555 666", CallDirection.INCOMING, nowMs - 20 * oneDayMs, 900L)
        )

        val last7 = computeCallAnalytics(calls, AnalyticsTimeRange.LAST_7_DAYS, nowMs)
        assertEquals(4, last7.totalCalls)
        assertEquals(1080L, last7.totalDurationSec)
        assertEquals(360L, last7.averageDurationSec)
        assertEquals(1, last7.incomingCount)
        assertEquals(2, last7.outgoingCount)
        assertEquals(0, last7.missedCount)
        assertEquals(1, last7.blockedCount)
        assertEquals("Juma", last7.topContactsByDuration.first().displayName)
        assertEquals(600L, last7.topContactsByDuration.first().totalDurationSec)
        assertEquals("Amina", last7.topContactsByDuration[1].displayName)
        assertEquals(480L, last7.topContactsByDuration[1].totalDurationSec)
        assertEquals(7, last7.last7Days.size)

        val allTime = computeCallAnalytics(calls, AnalyticsTimeRange.ALL_TIME, nowMs)
        assertEquals(6, allTime.totalCalls)
        assertEquals(1980L, allTime.totalDurationSec)
        assertEquals(1, allTime.missedCount)
        assertEquals("Neema", allTime.topContactsByDuration.first().displayName)
        assertEquals(900L, allTime.topContactsByDuration.first().totalDurationSec)
    }
}
