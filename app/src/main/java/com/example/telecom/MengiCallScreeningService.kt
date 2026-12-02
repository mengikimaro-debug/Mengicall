package com.example.telecom

import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.data.CallDirection
import com.example.data.DeviceTelecomSync
import com.example.data.MengiDatabase
import com.example.data.MengiRepository
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Real Android CallScreeningService that:
 * 1. Automatically unblocks expired 3-hour temporary blocks before evaluating each call.
 * 2. Blocks blacklisted or currently cooled-down numbers.
 * 3. Automatically blocks any number that calls 5 times for a 3-hour cooldown (auto-unblocks after 3h).
 * 4. Optionally auto-blocks unknown callers not in MengiCall Vault or Device Contacts.
 */
class MengiCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        serviceScope.launch {
            try {
                val prefs = UserPreferencesRepository(applicationContext).getSnapshot()
                val repo = MengiRepository(MengiDatabase.getInstance(applicationContext))

                // 1. Automatically expire any 3-hour blocks whose timer has finished
                repo.purgeExpiredBlocks()

                // 2. Check active manual or 3-hour auto-blocks
                val isExplicitlyBlocked = repo.isNumberBlocked(number)

                // 3. Evaluate 5-call automatic 3-hour block rule
                var triggeredFiveCallBlock = false
                if (!isExplicitlyBlocked && prefs.autoBlockFiveCallsEnabled && number.isNotBlank()) {
                    val result = repo.recordIncomingAttemptAndEvaluateAutoBlock(phoneNumber = number)
                    triggeredFiveCallBlock = result.triggeredAutoBlock
                }

                // 4. Evaluate unknown caller protection
                val isKnownCaller = number.isNotBlank() && (
                    repo.isKnownInVault(number) ||
                        DeviceTelecomSync.isNumberInDeviceContacts(applicationContext, number)
                    )
                val shouldBlockUnknown = !isExplicitlyBlocked && !triggeredFiveCallBlock &&
                    prefs.autoBlockUnknown && !isKnownCaller

                val shouldDisallow = isExplicitlyBlocked || triggeredFiveCallBlock || shouldBlockUnknown
                if (shouldDisallow && !triggeredFiveCallBlock) {
                    repo.logCall(
                        callerName = if (isExplicitlyBlocked) "Blocked Number" else "Unknown Caller",
                        phoneNumber = number.ifBlank { "Private Number" },
                        direction = CallDirection.BLOCKED,
                        durationSec = 0L
                    )
                }

                val response = CallResponse.Builder()
                    .setDisallowCall(shouldDisallow)
                    .setRejectCall(shouldDisallow)
                    .setSkipCallLog(false)
                    .setSkipNotification(shouldDisallow)
                    .build()

                respondToCall(callDetails, response)
            } catch (_: Throwable) {
                runCatching { respondToCall(callDetails, CallResponse.Builder().build()) }
            }
        }
    }
}
