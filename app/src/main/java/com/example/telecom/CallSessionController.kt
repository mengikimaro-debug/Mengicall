package com.example.telecom

import android.Manifest
import android.app.KeyguardManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import androidx.core.content.ContextCompat
import com.example.core.CallAudioRecorder
import com.example.core.CallNotificationManager
import com.example.core.CryptoManager
import com.example.core.HapticVibrationManager
import com.example.core.PhoneNumberIntel
import com.example.data.CallDirection
import com.example.data.CallerIdDirectoryRepository
import com.example.data.CallerIdMatch
import com.example.data.DeviceTelecomSync
import com.example.data.MengiDatabase
import com.example.data.MengiRepository
import com.example.data.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

enum class CallPhase {
    INCOMING,
    DIALING,
    ACTIVE,
    HOLDING,
    ENDED
}

enum class CallDisplayMode {
    POPUP,
    FULLSCREEN
}

data class CallParticipantItem(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val phase: CallPhase,
    val isInConference: Boolean = false
)

data class ActiveCallSession(
    val callerName: String,
    val phoneNumber: String,
    val phase: CallPhase,
    val displayMode: CallDisplayMode,
    val simSlotLabel: String = "Line 1",
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isRingerSilenced: Boolean = false,
    val isLockScreenIncoming: Boolean = false,
    val isRecording: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val isRealTelecomCall: Boolean = false,
    val isTestPreview: Boolean = false,
    val isOutgoing: Boolean = false,
    val wasRecorded: Boolean = false,
    val participants: List<CallParticipantItem> = emptyList(),
    val isConferenceActive: Boolean = false,
    val canMergeCalls: Boolean = false,
    val canSwapCalls: Boolean = false,
    val isSavedContact: Boolean = false,
    val callerIdBadge: String = "",
    val callerCarrierRegion: String = "",
    val isSpamCaller: Boolean = false
)

/**
 * Central reactive call session controller bridging Android's InCallService,
 * Dual-SIM TelecomManager routing, CallNotificationManager, CallAudioRecorder, and HapticVibrationManager.
 * USSD / MMI codes are routed directly to Android's native Telecom/Telephony OS system.
 */
object CallSessionController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _session = MutableStateFlow<ActiveCallSession?>(null)
    val session: StateFlow<ActiveCallSession?> = _session.asStateFlow()

    private val _callHistoryRevision = MutableStateFlow(0L)
    val callHistoryRevision: StateFlow<Long> = _callHistoryRevision.asStateFlow()

    fun isUssdCode(input: String): Boolean {
        val t = input.trim()
        return t.length >= 3 && (t.startsWith("*") || t.startsWith("#")) && t.endsWith("#")
    }

    @Volatile
    private var activeTelecomCall: Call? = null

    private val telecomCalls = CopyOnWriteArrayList<Call>()
    private val resolvedNamesByPhone = ConcurrentHashMap<String, String>()
    private val savedContactFlagByPhone = ConcurrentHashMap<String, Boolean>()
    private val callerIdMatchesByPhone = ConcurrentHashMap<String, CallerIdMatch>()
    private val callDirectionsById = ConcurrentHashMap<String, CallDirection>()
    private val callSimSlotsById = ConcurrentHashMap<String, Int>()
    private val callWasConnectedById = ConcurrentHashMap<String, Boolean>()
    private val callWasRejectedLocallyById = ConcurrentHashMap<String, Boolean>()

    @Volatile
    private var autoCallerIdLookupEnabled: Boolean = true

    fun setAutoCallerIdLookupEnabled(enabled: Boolean) {
        autoCallerIdLookupEnabled = enabled
    }

    fun hasRingingCall(): Boolean {
        val hasTelecomRinging = telecomCalls.any {
            val st = runCatching { it.details?.state }.getOrNull()
            st == Call.STATE_RINGING
        }
        if (hasTelecomRinging) return true
        val cur = _session.value ?: return false
        return cur.phase == CallPhase.INCOMING && !cur.isRingerSilenced
    }

    fun cacheKnownCallerName(
        phoneNumber: String,
        callerName: String,
        isSavedContact: Boolean = true
    ) {
        val raw = phoneNumber.trim()
        val cleanName = callerName.trim()
        if (raw.isBlank() || cleanName.isBlank()) return
        val norm = CryptoManager.normalizePhone(raw)
        if (CryptoManager.normalizePhone(cleanName) == norm && cleanName == raw) return
        resolvedNamesByPhone[raw] = cleanName
        savedContactFlagByPhone[raw] = isSavedContact
        if (norm.isNotBlank()) {
            resolvedNamesByPhone[norm] = cleanName
            savedContactFlagByPhone[norm] = isSavedContact
        }
    }

    fun cacheCallerIdMatch(match: CallerIdMatch) {
        val norm = match.normalizedPhone
        if (norm.isBlank()) return
        callerIdMatchesByPhone[norm] = match
        if (match.phoneNumber.isNotBlank()) {
            callerIdMatchesByPhone[match.phoneNumber.trim()] = match
        }
        if (match.hasIdentifiedName && savedContactFlagByPhone[norm] != true) {
            cacheKnownCallerName(match.phoneNumber.ifBlank { norm }, match.displayName, isSavedContact = false)
        }
    }

    fun getCachedCallerName(phoneNumber: String): String? {
        val raw = phoneNumber.trim()
        if (raw.isBlank()) return null
        resolvedNamesByPhone[raw]?.takeIf { it.isNotBlank() && it != raw }?.let { return it }
        val norm = CryptoManager.normalizePhone(raw)
        if (norm.isNotBlank()) {
            resolvedNamesByPhone[norm]?.takeIf { it.isNotBlank() && CryptoManager.normalizePhone(it) != norm }?.let { return it }
            callerIdMatchesByPhone[norm]?.takeIf { it.hasIdentifiedName }?.let { return it.displayName }
        }
        return null
    }

    private fun isCachedSavedContact(phoneNumber: String): Boolean {
        val raw = phoneNumber.trim()
        if (raw.isBlank()) return false
        if (savedContactFlagByPhone[raw] == true) return true
        val norm = CryptoManager.normalizePhone(raw)
        return norm.isNotBlank() && savedContactFlagByPhone[norm] == true
    }

    private fun getCachedCallerIdMeta(phoneNumber: String): CallerIdMatch? {
        val raw = phoneNumber.trim()
        val norm = CryptoManager.normalizePhone(raw)
        return callerIdMatchesByPhone[norm]
            ?: callerIdMatchesByPhone[raw]
            ?: CallerIdDirectoryRepository.knownCallers.value[norm]
    }

    @Volatile
    private var pendingOutgoingSimSlot: Int = 0

    @Volatile
    private var pendingOutgoingNumber: String = ""

    @Volatile
    private var boundInCallService: MengiInCallService? = null

    @Volatile
    private var isAppInForeground: Boolean = false

    @Volatile
    private var incomingWakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var audioRecorder: CallAudioRecorder? = null

    private var timerJob: Job? = null

    fun attachInCallService(service: MengiInCallService?) {
        boundInCallService = service
    }

    fun syncPrivacyPreferenceFromStorage(context: Context) {
        val appContext = context.applicationContext
        scope.launch(Dispatchers.IO) {
            CallerIdDirectoryRepository.ensureLoaded(appContext)
            val prefs = runCatching { UserPreferencesRepository(appContext).getSnapshot() }.getOrNull()
            if (prefs != null) {
                CallNotificationManager.setHideSavedCallerNumber(prefs.hideSavedCallerNumberInCalls)
                autoCallerIdLookupEnabled = prefs.autoCallerIdLookupEnabled
            }
        }
    }

    /**
     * Synchronizes call notification state with MainActivity visibility.
     * - When Full-Screen call UI is visible in foreground: uses quiet FGS indicator.
     * - Whenever a call is in POPUP mode (foreground or background): Android System CallStyle handles it natively.
     */
    fun setAppInForeground(context: Context, inForeground: Boolean) {
        val appContext = context.applicationContext
        isAppInForeground = inForeground
        if (inForeground) {
            releaseIncomingWakeLock()
            // If an incoming call is ringing while the device is locked, enforce FULLSCREEN mode
            if (isDeviceLockedOrScreenOff(appContext)) {
                _session.update { cur ->
                    if (cur != null && cur.phase == CallPhase.INCOMING) {
                        cur.copy(
                            displayMode = CallDisplayMode.FULLSCREEN,
                            isLockScreenIncoming = true
                        )
                    } else {
                        cur
                    }
                }
            }
        }
        val current = _session.value ?: return
        syncSingleCallNotification(
            appContext = appContext,
            session = current,
            useFullScreenIntent = false
        )
    }

    fun onSystemCallAudioStateChanged(isMuted: Boolean, isSpeakerOn: Boolean) {
        _session.update { current ->
            current?.copy(isMuted = isMuted, isSpeakerOn = isSpeakerOn)
        }
    }

    private fun isScreenInteractive(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return pm == null || pm.isInteractive
    }

    private fun isDeviceLockedOrScreenOff(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val screenOff = !isScreenInteractive(context)
        val locked = km?.isKeyguardLocked == true
        return screenOff || locked
    }

    @Suppress("DEPRECATION")
    private fun acquireIncomingWakeLock(context: Context) {
        releaseIncomingWakeLock()
        try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "MengiCall:IncomingCallWake"
            )
            wl.setReferenceCounted(false)
            wl.acquire(15_000L)
            incomingWakeLock = wl
        } catch (_: Throwable) {
            // WakeLock optional if OS restricts; showWhenLocked/turnScreenOn still wakes Activity
        }
    }

    private fun releaseIncomingWakeLock() {
        try {
            incomingWakeLock?.let { wl ->
                if (wl.isHeld) wl.release()
            }
        } catch (_: Throwable) {
            // Ignore
        } finally {
            incomingWakeLock = null
        }
    }

    @Suppress("MissingPermission")
    private fun resolveSimLabelForHandle(context: Context, handle: PhoneAccountHandle?): String {
        if (handle == null) return "Line 1"
        return try {
            val hasPhoneState = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPhoneState) return "Line 1"
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                ?: return "Line 1"
            val accounts = telecomManager.callCapablePhoneAccounts
            val index = accounts.indexOfFirst { it == handle }
            if (index >= 0) "Line ${index + 1}" else "Line 1"
        } catch (_: Throwable) {
            "Line 1"
        }
    }

    /**
     * Android System Call Coordinator:
     * - When MengiCall is open in the foreground (either Full-Screen Call or in-app Pop-up Call Card),
     *   posts a persistent minimized CallStyle notification in the notification shade (without a duplicate heads-up pop-up)
     *   so opening or closing the phone's notification bar never loses the call and always provides Answer / Decline / Hang Up controls.
     * - When MengiCall is in the background or screen is locked, uses native Android System heads-up / full-screen [NotificationCompat.CallStyle].
     */
    private fun syncSingleCallNotification(
        appContext: Context,
        session: ActiveCallSession,
        useFullScreenIntent: Boolean
    ) {
        val inAppCallUiVisible = isAppInForeground &&
            isScreenInteractive(appContext) &&
            !useFullScreenIntent

        val hideNumber = CallNotificationManager.shouldHideCallerNumber(
            hideSetting = CallNotificationManager.isHideSavedCallerNumberEnabled(),
            callerName = session.callerName,
            phoneNumber = session.phoneNumber,
            isSavedContact = session.isSavedContact
        )
        val badgePrefix = when {
            session.isSpamCaller -> "Spam / Scam"
            !session.isSavedContact && session.callerIdBadge.isNotBlank() -> session.callerIdBadge
            else -> ""
        }
        val statusText = when (session.phase) {
            CallPhase.INCOMING -> buildString {
                append(if (badgePrefix.isNotBlank()) badgePrefix else "Incoming call")
                append(" • ")
                append(session.simSlotLabel)
                if (!hideNumber && session.phoneNumber.isNotBlank() && session.callerName != session.phoneNumber) {
                    append(" • ")
                    append(session.phoneNumber)
                }
            }
            CallPhase.DIALING -> "Dialing • ${session.simSlotLabel}"
            CallPhase.HOLDING -> "Call on hold • ${session.simSlotLabel}"
            CallPhase.ACTIVE -> "Ongoing call • ${session.simSlotLabel}"
            CallPhase.ENDED -> "Call ended"
        }
        val isIncomingPhase = session.phase == CallPhase.INCOMING

        if (!session.isRealTelecomCall) {
            if (inAppCallUiVisible) {
                CallNotificationManager.showSilentInAppCallNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    statusLabel = statusText,
                    isIncoming = isIncomingPhase,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn
                )
            } else if (isIncomingPhase) {
                CallNotificationManager.showIncomingCallPopupNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    simSlotLabel = session.simSlotLabel,
                    useFullScreenIntent = useFullScreenIntent,
                    isSavedContact = session.isSavedContact,
                    callerBadge = badgePrefix
                )
            } else {
                CallNotificationManager.showActiveCallPopupNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn,
                    simSlotLabel = session.simSlotLabel
                )
            }
            return
        }

        // Real Android Telecom call: keep MengiInCallService promoted as Foreground phoneCall service
        // using NOTIFICATION_ID_CALL.
        val notification = when {
            inAppCallUiVisible -> {
                CallNotificationManager.buildSilentInAppCallNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    statusLabel = statusText,
                    isIncoming = isIncomingPhase,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn
                )
            }
            isIncomingPhase -> {
                CallNotificationManager.buildIncomingCallNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    simSlotLabel = session.simSlotLabel,
                    useFullScreenIntent = useFullScreenIntent,
                    isSavedContact = session.isSavedContact,
                    callerBadge = badgePrefix
                )
            }
            else -> {
                CallNotificationManager.buildActiveCallNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn,
                    simSlotLabel = session.simSlotLabel
                )
            }
        }

        val service = boundInCallService
        if (service != null) {
            service.promoteOrUpdateForeground(notification)
        } else {
            if (inAppCallUiVisible) {
                CallNotificationManager.showSilentInAppCallNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    statusLabel = statusText,
                    isIncoming = isIncomingPhase,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn
                )
            } else if (isIncomingPhase) {
                CallNotificationManager.showIncomingCallPopupNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    simSlotLabel = session.simSlotLabel,
                    useFullScreenIntent = useFullScreenIntent,
                    isSavedContact = session.isSavedContact,
                    callerBadge = badgePrefix
                )
            } else {
                CallNotificationManager.showActiveCallPopupNotification(
                    context = appContext,
                    callerName = session.callerName,
                    phoneNumber = session.phoneNumber,
                    isMuted = session.isMuted,
                    isSpeakerOn = session.isSpeakerOn,
                    simSlotLabel = session.simSlotLabel
                )
            }
        }
    }

    private fun callId(call: Call): String = System.identityHashCode(call).toString()

    private fun extractNumber(call: Call): String =
        call.details?.handle?.schemeSpecificPart.orEmpty().trim().ifBlank { "Unknown Number" }

    private fun extractTelecomCnapName(call: Call?, rawNumber: String): String? {
        val details = call?.details ?: return null
        val callerCnap = runCatching { details.callerDisplayName?.trim() }.getOrNull()
        if (!callerCnap.isNullOrBlank() && callerCnap != rawNumber) {
            return callerCnap
        }
        return null
    }

    private fun extractTelecomDisplayName(call: Call, rawNumber: String): String? {
        val details = call.details ?: return null
        val contactName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { details.contactDisplayName?.trim() }.getOrNull()
        } else {
            null
        }
        if (!contactName.isNullOrBlank() && contactName != rawNumber) {
            return contactName
        }
        return extractTelecomCnapName(call, rawNumber)
    }

    private fun resolveBestDisplayName(call: Call, rawNumber: String): String {
        getCachedCallerName(rawNumber)?.let { return it }
        val details = call.details
        val contactName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { details?.contactDisplayName?.trim() }.getOrNull()
        } else {
            null
        }
        if (!contactName.isNullOrBlank() && contactName != rawNumber) {
            cacheKnownCallerName(rawNumber, contactName, isSavedContact = true)
            return contactName
        }
        extractTelecomCnapName(call, rawNumber)?.let { cnap ->
            cacheKnownCallerName(rawNumber, cnap, isSavedContact = false)
            return cnap
        }
        return rawNumber
    }

    private data class ResolvedCallerIdentity(
        val displayName: String,
        val isSavedContact: Boolean,
        val callerIdBadge: String = "",
        val carrierOrRegion: String = "",
        val isSpamCaller: Boolean = false
    )

    private fun resolveInstantIdentity(call: Call?, rawNumber: String): ResolvedCallerIdentity {
        val cleaned = rawNumber.trim()
        val intelSummary = PhoneNumberIntel.resolve(cleaned)?.formattedSummary.orEmpty()
        val saved = isCachedSavedContact(cleaned)
        if (saved) {
            val name = getCachedCallerName(cleaned) ?: cleaned
            return ResolvedCallerIdentity(
                displayName = name,
                isSavedContact = true,
                callerIdBadge = "",
                carrierOrRegion = intelSummary,
                isSpamCaller = false
            )
        }
        val cachedMatch = getCachedCallerIdMeta(cleaned)
        if (cachedMatch != null && cachedMatch.hasIdentifiedName) {
            return ResolvedCallerIdentity(
                displayName = cachedMatch.displayName,
                isSavedContact = false,
                callerIdBadge = if (cachedMatch.isSpam) "Spam / Scam" else cachedMatch.source.badgeLabel,
                carrierOrRegion = cachedMatch.carrierOrRegion.ifBlank { intelSummary },
                isSpamCaller = cachedMatch.isSpam
            )
        }
        val bestName = if (call != null) resolveBestDisplayName(call, cleaned) else (getCachedCallerName(cleaned) ?: cleaned)
        val hasCnap = call != null && !extractTelecomCnapName(call, cleaned).isNullOrBlank()
        val isContactFromTelecom = isCachedSavedContact(cleaned)
        return ResolvedCallerIdentity(
            displayName = bestName,
            isSavedContact = isContactFromTelecom,
            callerIdBadge = if (!isContactFromTelecom && hasCnap && bestName != cleaned) "Network Caller ID" else "",
            carrierOrRegion = intelSummary,
            isSpamCaller = false
        )
    }

    private suspend fun lookupAndCacheCallerName(appContext: Context, call: Call?, rawNumber: String): String {
        val cleaned = rawNumber.trim()
        if (cleaned.isBlank() || cleaned == "Unknown Number") {
            return call?.let { extractTelecomDisplayName(it, cleaned) } ?: cleaned
        }

        // 1. Check saved Vault & Device Contacts first (marks isSavedContact = true)
        val savedName = kotlinx.coroutines.withContext(Dispatchers.IO) {
            val repo = MengiRepository(MengiDatabase.getInstance(appContext))
            repo.findContactNameByPhone(cleaned)
                ?: DeviceTelecomSync.findDeviceContactNameByPhone(appContext, cleaned)
        }
        if (!savedName.isNullOrBlank() && savedName != cleaned) {
            cacheKnownCallerName(cleaned, savedName, isSavedContact = true)
            return savedName
        }

        // 2. Unsaved number -> Run Real Multi-Layer Caller ID (Local Cache + PhoneLookup + Carrier CNAP + MengiCall Cloud Directory + Carrier Intel)
        val cnapHint = extractTelecomCnapName(call, cleaned)
        val match = CallerIdDirectoryRepository.lookupCaller(
            context = appContext,
            phoneNumber = cleaned,
            carrierCnapHint = cnapHint,
            allowCloudLookup = autoCallerIdLookupEnabled
        )
        if (match != null) {
            cacheCallerIdMatch(match)
            if (match.hasIdentifiedName) {
                return match.displayName
            }
        }

        val telecomFallback = call?.let { extractTelecomDisplayName(it, cleaned) }
        if (!telecomFallback.isNullOrBlank() && telecomFallback != cleaned) {
            cacheKnownCallerName(cleaned, telecomFallback, isSavedContact = false)
            return telecomFallback
        }
        return getCachedCallerName(cleaned) ?: cleaned
    }

    private fun isConferenceParent(call: Call): Boolean {
        val props = call.details?.callProperties ?: 0
        return (props and Call.Details.PROPERTY_CONFERENCE) != 0 || call.children.isNotEmpty()
    }

    private fun rebuildTelecomMultiCallState(appContext: Context) {
        val liveCalls = telecomCalls.filter {
            val st = it.details?.state ?: Call.STATE_DISCONNECTED
            st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
        }
        if (liveCalls.isEmpty()) return

        // Top-level calls (exclude conference children which are grouped under their conference parent)
        val childIds = liveCalls.flatMap { it.children }.map { callId(it) }.toSet()
        val topLevelCalls = liveCalls.filterNot { childIds.contains(callId(it)) }

        val primary = topLevelCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.INCOMING }
            ?: topLevelCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.DIALING }
            ?: topLevelCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.ACTIVE }
            ?: topLevelCalls.firstOrNull()
            ?: liveCalls.first()

        activeTelecomCall = primary

        val conferenceParent = topLevelCalls.firstOrNull { isConferenceParent(it) }
        val isConf = conferenceParent != null

        val participantList = mutableListOf<CallParticipantItem>()
        if (conferenceParent != null && conferenceParent.children.isNotEmpty()) {
            conferenceParent.children.forEach { child ->
                val num = extractNumber(child)
                participantList.add(
                    CallParticipantItem(
                        id = callId(child),
                        displayName = resolveBestDisplayName(child, num),
                        phoneNumber = num,
                        phase = mapTelecomState(child.details.state),
                        isInConference = true
                    )
                )
            }
            topLevelCalls.filter { it != conferenceParent }.forEach { other ->
                val num = extractNumber(other)
                participantList.add(
                    CallParticipantItem(
                        id = callId(other),
                        displayName = resolveBestDisplayName(other, num),
                        phoneNumber = num,
                        phase = mapTelecomState(other.details.state),
                        isInConference = false
                    )
                )
            }
        } else {
            topLevelCalls.forEach { c ->
                val num = extractNumber(c)
                participantList.add(
                    CallParticipantItem(
                        id = callId(c),
                        displayName = resolveBestDisplayName(c, num),
                        phoneNumber = num,
                        phase = mapTelecomState(c.details.state),
                        isInConference = isConferenceParent(c)
                    )
                )
            }
        }

        val hasActive = topLevelCalls.any { mapTelecomState(it.details.state) == CallPhase.ACTIVE }
        val hasHolding = topLevelCalls.any { mapTelecomState(it.details.state) == CallPhase.HOLDING }
        val canSwap = topLevelCalls.size >= 2 && hasActive && hasHolding
        val canMerge = topLevelCalls.size >= 2 || topLevelCalls.any {
            it.conferenceableCalls.isNotEmpty() ||
                it.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)
        }

        val primaryNum = extractNumber(primary)
        val primaryIdentity = resolveInstantIdentity(primary, primaryNum)
        val primaryName = if (isConf && participantList.size >= 2) {
            "Conference Call (${participantList.size})"
        } else {
            primaryIdentity.displayName
        }
        val primaryPhase = mapTelecomState(primary.details.state)

        _session.update { cur ->
            cur?.copy(
                callerName = primaryName,
                phoneNumber = if (isConf) "${participantList.size} connected callers" else primaryNum,
                phase = primaryPhase,
                participants = participantList,
                isConferenceActive = isConf,
                canMergeCalls = canMerge && !(isConf && topLevelCalls.size == 1),
                canSwapCalls = canSwap,
                isSavedContact = if (isConf) false else primaryIdentity.isSavedContact,
                callerIdBadge = if (isConf) "" else primaryIdentity.callerIdBadge,
                callerCarrierRegion = if (isConf) "" else primaryIdentity.carrierOrRegion,
                isSpamCaller = if (isConf) false else primaryIdentity.isSpamCaller
            )
        }
        _session.value?.let { updated ->
            syncSingleCallNotification(
                appContext = appContext,
                session = updated,
                useFullScreenIntent = false
            )
        }
    }

    fun onSystemCallDetailsChanged(context: Context, call: Call) {
        val appContext = context.applicationContext
        val number = extractNumber(call)
        extractTelecomDisplayName(call, number)?.let { telecomName ->
            val isContact = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                !runCatching { call.details?.contactDisplayName?.trim() }.getOrNull().isNullOrBlank()
            cacheKnownCallerName(number, telecomName, isSavedContact = isContact)
        }
        rebuildTelecomMultiCallState(appContext)
        scope.launch {
            lookupAndCacheCallerName(appContext, call, number)
            rebuildTelecomMultiCallState(appContext)
        }
    }

    fun onSystemConferenceChanged(context: Context) {
        rebuildTelecomMultiCallState(context.applicationContext)
    }

    fun onSystemCallAdded(context: Context, call: Call) {
        if (!telecomCalls.contains(call)) {
            telecomCalls.add(call)
        }
        val isAdditionalCall = telecomCalls.size > 1 && _session.value != null
        activeTelecomCall = call
        val number = extractNumber(call)
        val cid = callId(call)
        val appContext = context.applicationContext
        val initialPhase = mapTelecomState(call.details.state)
        val isIncoming = initialPhase == CallPhase.INCOMING
        val resolvedDirection = if (isIncoming) CallDirection.INCOMING else CallDirection.OUTGOING
        callDirectionsById[cid] = resolvedDirection
        callWasConnectedById[cid] = (initialPhase == CallPhase.ACTIVE)

        val simLabelFromHandle = resolveSimLabelForHandle(appContext, call.details?.accountHandle)
        val resolvedSimSlot = if (!isIncoming && com.example.core.CryptoManager.normalizePhone(pendingOutgoingNumber) == com.example.core.CryptoManager.normalizePhone(number)) {
            pendingOutgoingSimSlot
        } else if (simLabelFromHandle.contains("2")) 1 else 0
        callSimSlotsById[cid] = resolvedSimSlot
        val simLabel = if (resolvedSimSlot == 1) "Line 2" else "Line 1"

        val lockedOrOff = isDeviceLockedOrScreenOff(appContext)
        // Lockscreen or screen-off incoming calls ALWAYS launch directly in FULLSCREEN mode with Slide-to-Answer
        val initialMode = when {
            !isIncoming -> CallDisplayMode.FULLSCREEN
            lockedOrOff -> CallDisplayMode.FULLSCREEN
            else -> CallDisplayMode.POPUP
        }

        if (isAdditionalCall) {
            // Second/multi-call added while already in a call: keep session active & show both callers
            rebuildTelecomMultiCallState(appContext)
            if (isIncoming) {
                HapticVibrationManager.startIncomingCallVibration(appContext) { hasRingingCall() }
            }
        } else {
            // Publish call session synchronously (0ms delay) so incoming/outgoing calls appear immediately
            val instantIdentity = resolveInstantIdentity(call, number)
            val bestInitialName = instantIdentity.displayName
            val initialParticipant = CallParticipantItem(
                id = cid,
                displayName = bestInitialName,
                phoneNumber = number,
                phase = initialPhase,
                isInConference = isConferenceParent(call)
            )
            val initialSession = ActiveCallSession(
                callerName = bestInitialName,
                phoneNumber = number,
                phase = initialPhase,
                displayMode = initialMode,
                simSlotLabel = simLabel,
                isLockScreenIncoming = isIncoming && lockedOrOff,
                isRealTelecomCall = true,
                isTestPreview = false,
                isOutgoing = !isIncoming,
                participants = listOf(initialParticipant),
                isSavedContact = instantIdentity.isSavedContact,
                callerIdBadge = instantIdentity.callerIdBadge,
                callerCarrierRegion = instantIdentity.carrierOrRegion,
                isSpamCaller = instantIdentity.isSpamCaller
            )
            _session.value = initialSession

            if (isIncoming) {
                HapticVibrationManager.startIncomingCallVibration(appContext) { hasRingingCall() }
                if (lockedOrOff) {
                    // Screen is locked/off -> wake screen & surface single lockscreen call screen
                    acquireIncomingWakeLock(appContext)
                    syncSingleCallNotification(
                        appContext = appContext,
                        session = initialSession,
                        useFullScreenIntent = true
                    )
                    surfaceIncomingCallScreenNow(appContext)
                } else {
                    // In-app -> silent FGS; Background unlocked -> single native CallStyle heads-up popup
                    syncSingleCallNotification(
                        appContext = appContext,
                        session = initialSession,
                        useFullScreenIntent = false
                    )
                }
            } else {
                syncSingleCallNotification(
                    appContext = appContext,
                    session = initialSession,
                    useFullScreenIntent = false
                )
                if (initialPhase == CallPhase.ACTIVE) {
                    startCallTimer()
                }
            }
        }

        // Resolve encrypted Vault + Device Phonebook + Live MengiCall Caller ID asynchronously and update in-place
        scope.launch {
            val resolvedName = lookupAndCacheCallerName(appContext, call, number)
            val refreshedIdentity = resolveInstantIdentity(call, number)
            if (telecomCalls.isNotEmpty()) {
                rebuildTelecomMultiCallState(appContext)
            } else {
                var updatedSession: ActiveCallSession? = null
                val normTarget = CryptoManager.normalizePhone(number)
                _session.update { cur ->
                    if (cur != null && (cur.phoneNumber == number || CryptoManager.normalizePhone(cur.phoneNumber) == normTarget)) {
                        cur.copy(
                            callerName = resolvedName.ifBlank { refreshedIdentity.displayName },
                            isSavedContact = refreshedIdentity.isSavedContact,
                            callerIdBadge = refreshedIdentity.callerIdBadge,
                            callerCarrierRegion = refreshedIdentity.carrierOrRegion,
                            isSpamCaller = refreshedIdentity.isSpamCaller,
                            participants = cur.participants.map { p ->
                                if (p.phoneNumber == number || CryptoManager.normalizePhone(p.phoneNumber) == normTarget) {
                                    p.copy(displayName = resolvedName.ifBlank { refreshedIdentity.displayName })
                                } else {
                                    p
                                }
                            }
                        ).also { updatedSession = it }
                    } else {
                        cur
                    }
                }
                updatedSession?.let { updated ->
                    syncSingleCallNotification(
                        appContext = appContext,
                        session = updated,
                        useFullScreenIntent = false
                    )
                }
            }
        }
    }

    private fun surfaceIncomingCallScreenNow(appContext: Context) {
        try {
            val intent = Intent(appContext, com.example.MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                putExtra(com.example.MainActivity.EXTRA_OPEN_CALL_POPUP, true)
            }
            appContext.startActivity(intent)
        } catch (_: Throwable) {
            // FullScreenIntent notification still guarantees wake-up when background starts are restricted
        }
    }

    private fun resolveFinalDirection(call: Call?, snapshot: ActiveCallSession?): CallDirection {
        if (call != null) {
            val cid = callId(call)
            val initialDir = callDirectionsById[cid]
            val wasConnected = callWasConnectedById[cid] == true
            return when (initialDir) {
                CallDirection.OUTGOING -> CallDirection.OUTGOING
                CallDirection.INCOMING -> if (wasConnected) CallDirection.INCOMING else CallDirection.MISSED
                else -> if (snapshot?.isOutgoing == true) CallDirection.OUTGOING
                else if (snapshot?.phase == CallPhase.INCOMING) CallDirection.MISSED
                else CallDirection.INCOMING
            }
        }
        return when {
            snapshot == null -> CallDirection.INCOMING
            snapshot.isOutgoing -> CallDirection.OUTGOING
            snapshot.phase == CallPhase.INCOMING && snapshot.elapsedSeconds == 0L -> CallDirection.MISSED
            else -> CallDirection.INCOMING
        }
    }

    private fun isCallMissed(call: Call?, snapshot: ActiveCallSession?): Boolean {
        if (call != null) {
            val disconnectCode = runCatching { call.details?.disconnectCause?.code }.getOrNull()
            if (disconnectCode == DisconnectCause.MISSED) return true
            if (disconnectCode == DisconnectCause.REJECTED || disconnectCode == DisconnectCause.LOCAL) return false

            val cid = callId(call)
            val initialDir = callDirectionsById[cid]
            val wasConnected = callWasConnectedById[cid] == true
            val wasRejectedLocally = callWasRejectedLocallyById[cid] == true
            if (initialDir == CallDirection.INCOMING && !wasConnected && !wasRejectedLocally) {
                return true
            }
            return false
        }
        return snapshot != null &&
            !snapshot.isOutgoing &&
            snapshot.phase == CallPhase.INCOMING &&
            snapshot.elapsedSeconds == 0L
    }

    private fun postMissedCallNotificationWithResolvedName(
        appContext: Context,
        initialName: String,
        phoneNumber: String,
        simSlotLabel: String? = null,
        explicitCount: Int? = null
    ) {
        val cleanPhone = phoneNumber.trim()
        val cachedOrInitial = getCachedCallerName(cleanPhone) ?: initialName.ifBlank { cleanPhone }
        val savedInitially = isCachedSavedContact(cleanPhone)
        CallNotificationManager.showMissedCallNotification(
            context = appContext,
            callerName = cachedOrInitial,
            phoneNumber = cleanPhone,
            simSlotLabel = simSlotLabel,
            explicitCount = explicitCount,
            isSilentUpdate = false,
            isSavedContact = savedInitially
        )
        // If we don't yet have a saved contact or Caller ID name, resolve from Vault + Contacts + Cloud Caller ID and update silently
        if (cleanPhone.isNotBlank() && cleanPhone != "Unknown Number" &&
            (cachedOrInitial.isBlank() || CryptoManager.normalizePhone(cachedOrInitial) == CryptoManager.normalizePhone(cleanPhone))
        ) {
            scope.launch {
                val resolved = lookupAndCacheCallerName(appContext, null, cleanPhone)
                if (resolved.isNotBlank() && resolved != cleanPhone) {
                    CallNotificationManager.showMissedCallNotification(
                        context = appContext,
                        callerName = resolved,
                        phoneNumber = cleanPhone,
                        simSlotLabel = simSlotLabel,
                        explicitCount = explicitCount,
                        isSilentUpdate = true,
                        isSavedContact = isCachedSavedContact(cleanPhone)
                    )
                }
            }
        }
    }

    /**
     * Handles Android Telecom's official [TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION]
     * broadcast sent to the Default Phone App whenever missed calls occur or are cleared.
     */
    fun handleSystemMissedCallsBroadcast(
        context: Context,
        missedCount: Int,
        phoneNumber: String?
    ) {
        val appContext = context.applicationContext
        // Ensure no lingering ringing vibration can ever survive a missed-call broadcast
        if (!hasRingingCall()) {
            HapticVibrationManager.stopIncomingCallVibration(appContext)
        }
        if (missedCount <= 0) {
            CallNotificationManager.dismissMissedCallNotifications(appContext)
            return
        }
        val cleanPhone = phoneNumber.orEmpty().trim()
        val displayInitial = if (cleanPhone.isNotBlank()) {
            getCachedCallerName(cleanPhone) ?: cleanPhone
        } else {
            if (missedCount == 1) "Unknown Caller" else "$missedCount missed calls"
        }
        postMissedCallNotificationWithResolvedName(
            appContext = appContext,
            initialName = displayInitial,
            phoneNumber = cleanPhone,
            simSlotLabel = null,
            explicitCount = missedCount
        )
        _callHistoryRevision.value = _callHistoryRevision.value + 1L
    }

    fun onSystemCallStateChanged(context: Context, call: Call, state: Int) {
        if (!telecomCalls.contains(call)) return
        val appContext = context.applicationContext
        val cid = callId(call)
        val mappedPhase = mapTelecomState(state)
        val wasAlreadyConnected = callWasConnectedById[cid] == true

        if (mappedPhase == CallPhase.ACTIVE) {
            callWasConnectedById[cid] = true
        }

        if (mappedPhase == CallPhase.ENDED) {
            val missed = isCallMissed(call, _session.value)
            val finalDirection = if (missed) CallDirection.MISSED else resolveFinalDirection(call, _session.value)
            val callerNumber = extractNumber(call)
            val callerName = resolveBestDisplayName(call, callerNumber)
            val simSlotLabel = if (callSimSlotsById[cid] == 1) "Line 2" else "Line 1"

            callDirectionsById.remove(cid)
            callSimSlotsById.remove(cid)
            callWasConnectedById.remove(cid)
            callWasRejectedLocallyById.remove(cid)
            telecomCalls.remove(call)

            // Always halt incoming ring vibration immediately before emitting the finite end pulse
            if (!hasRingingCall()) {
                HapticVibrationManager.stopIncomingCallVibration(appContext)
            }
            HapticVibrationManager.vibrateCallEnded(appContext)

            if (telecomCalls.isEmpty()) {
                activeTelecomCall = null
                finalizeCallSession(appContext, finalDirection)
            } else {
                // Keep remaining multi-call participant(s) alive and unhold if needed
                rebuildTelecomMultiCallState(appContext)
            }

            if (missed) {
                postMissedCallNotificationWithResolvedName(
                    appContext = appContext,
                    initialName = callerName,
                    phoneNumber = callerNumber,
                    simSlotLabel = simSlotLabel
                )
            }
            return
        }

        if (!hasRingingCall()) {
            HapticVibrationManager.stopIncomingCallVibration(appContext)
        }
        rebuildTelecomMultiCallState(appContext)

        if (mappedPhase == CallPhase.ACTIVE) {
            // Mandatory vibration the moment a call connects/answers (stops ring loop cleanly first)
            if (!wasAlreadyConnected) {
                HapticVibrationManager.vibrateCallAnswered(appContext)
            }
            releaseIncomingWakeLock()
            startCallTimer()
        }
    }

    fun onSystemCallRemoved(context: Context, call: Call) {
        val cid = callId(call)
        val appContext = context.applicationContext
        val missed = isCallMissed(call, _session.value)
        val finalDirection = if (missed) CallDirection.MISSED else resolveFinalDirection(call, _session.value)
        val callerNumber = extractNumber(call)
        val callerName = resolveBestDisplayName(call, callerNumber)
        val simSlotLabel = if (callSimSlotsById[cid] == 1) "Line 2" else "Line 1"

        callDirectionsById.remove(cid)
        callSimSlotsById.remove(cid)
        callWasConnectedById.remove(cid)
        callWasRejectedLocallyById.remove(cid)
        val wasTracked = telecomCalls.remove(call)

        if (!hasRingingCall()) {
            HapticVibrationManager.stopIncomingCallVibration(appContext)
        }
        if (wasTracked) {
            HapticVibrationManager.vibrateCallEnded(appContext)
        }
        if (telecomCalls.isEmpty()) {
            activeTelecomCall = null
            if (_session.value != null) {
                finalizeCallSession(appContext, finalDirection)
            } else {
                boundInCallService?.demoteForeground()
                CallNotificationManager.dismissCallNotification(appContext)
            }
        } else {
            rebuildTelecomMultiCallState(appContext)
        }

        if (wasTracked && missed) {
            postMissedCallNotificationWithResolvedName(
                appContext = appContext,
                initialName = callerName,
                phoneNumber = callerNumber,
                simSlotLabel = simSlotLabel
            )
        }
    }

    @Suppress("MissingPermission")
    private fun resolvePhoneAccountHandleForSlot(context: Context, simSlot: Int): PhoneAccountHandle? {
        return try {
            val hasPhoneState = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPhoneState) return null
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager ?: return null
            val accounts = telecomManager.callCapablePhoneAccounts
            if (simSlot in accounts.indices) accounts[simSlot] else accounts.firstOrNull()
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Places a real outgoing phone call or USSD top-up dial on the selected SIM line (0 = Line 1, 1 = Line 2).
     */
    fun placeOutgoingCall(
        context: Context,
        phoneNumber: String,
        callerName: String = "",
        simSlot: Int = 0
    ): Boolean {
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return false
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateDialKey(appContext)
        val isUssd = isUssdCode(cleaned)
        if (!isUssd) {
            pendingOutgoingSimSlot = simSlot
            pendingOutgoingNumber = cleaned
            if (callerName.isNotBlank() && callerName != cleaned) {
                cacheKnownCallerName(cleaned, callerName)
            } else {
                scope.launch(Dispatchers.IO) {
                    lookupAndCacheCallerName(appContext, null, cleaned)
                }
            }

            val defaultDialer = isDefaultDialer(appContext)
            val hasReadCallLog = com.example.data.DeviceTelecomSync.hasReadCallLogPermission(appContext)
            if (!defaultDialer && !hasReadCallLog) {
                scope.launch(Dispatchers.IO) {
                    val repo = MengiRepository(MengiDatabase.getInstance(appContext))
                    repo.logCall(
                        callerName = callerName,
                        phoneNumber = cleaned,
                        direction = CallDirection.OUTGOING,
                        durationSec = 0L,
                        simSlot = simSlot
                    )
                    _callHistoryRevision.value = _callHistoryRevision.value + 1L
                }
            }
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val phoneAccountHandle = resolvePhoneAccountHandleForSlot(appContext, simSlot)

        return try {
            val uri = Uri.fromParts("tel", cleaned, null)
            if (hasCallPermission) {
                val telecomManager = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                if (telecomManager != null && isDefaultDialer(appContext)) {
                    val extras = Bundle().apply {
                        if (phoneAccountHandle != null) {
                            putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                        }
                    }
                    telecomManager.placeCall(uri, extras)
                } else {
                    val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        if (phoneAccountHandle != null) {
                            putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                        }
                        // Dual-SIM OEM slot hint extras for wide Android device compatibility
                        putExtra("com.android.phone.extra.slot", simSlot)
                        putExtra("simSlot", simSlot)
                        putExtra("slot", simSlot)
                    }
                    appContext.startActivity(callIntent)
                }
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    if (phoneAccountHandle != null) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                    }
                }
                appContext.startActivity(dialIntent)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Triggers an interactive local Pop-up Call verification session.
     * Shows STRICTLY ONE single Call Pop-up card (never posting a duplicate heads-up banner).
     */
    fun triggerInteractivePopupTest(
        context: Context,
        callerName: String,
        phoneNumber: String,
        simSlotLabel: String = "Line 1"
    ) {
        val appContext = context.applicationContext
        val initialParticipant = CallParticipantItem(
            id = "preview_1",
            displayName = callerName,
            phoneNumber = phoneNumber,
            phase = CallPhase.INCOMING,
            isInConference = false
        )
        val previewSession = ActiveCallSession(
            callerName = callerName,
            phoneNumber = phoneNumber,
            phase = CallPhase.INCOMING,
            displayMode = CallDisplayMode.POPUP,
            simSlotLabel = simSlotLabel,
            isRealTelecomCall = false,
            isTestPreview = true,
            participants = listOf(initialParticipant)
        )
        _session.value = previewSession
        HapticVibrationManager.startIncomingCallVibration(appContext) { hasRingingCall() }
        // Strictly cancel any duplicate system heads-up banner while app is open
        syncSingleCallNotification(
            appContext = appContext,
            session = previewSession,
            useFullScreenIntent = false
        )
    }

    @Suppress("MissingPermission")
    fun silenceRinger(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.stopVibration(appContext)
        try {
            val telecomManager = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isDefaultDialer(appContext)) {
                @Suppress("DEPRECATION")
                telecomManager?.silenceRinger()
            }
        } catch (_: Throwable) {
            // Safe fallback: vibration already stopped
        }
        _session.update { it?.copy(isRingerSilenced = true) }
    }

    fun answerCall(context: Context, keepPopupIfPopup: Boolean = true) {
        val appContext = context.applicationContext
        val current = _session.value ?: return
        HapticVibrationManager.vibrateCallAnswered(appContext)
        releaseIncomingWakeLock()

        activeTelecomCall?.answer(VideoProfile.STATE_AUDIO_ONLY)

        scope.launch {
            val nextMode = if (current.displayMode == CallDisplayMode.POPUP && keepPopupIfPopup) {
                CallDisplayMode.POPUP
            } else {
                current.displayMode
            }

            _session.update { session ->
                session?.copy(
                    phase = CallPhase.ACTIVE,
                    displayMode = nextMode,
                    isRingerSilenced = false
                )
            }
            startCallTimer()
            val updated = _session.value
            if (updated != null) {
                if (nextMode == CallDisplayMode.FULLSCREEN && !isAppInForeground) {
                    surfaceIncomingCallScreenNow(appContext)
                }
                syncSingleCallNotification(
                    appContext = appContext,
                    session = updated,
                    useFullScreenIntent = false
                )
            }
        }
    }

    fun endOrRejectCall(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.stopIncomingCallVibration(appContext)
        HapticVibrationManager.vibrateCallEnded(appContext)
        val current = _session.value
        val activeCallRef = activeTelecomCall
        val callsSnapshot = telecomCalls.toList()
        if (callsSnapshot.isNotEmpty()) {
            callsSnapshot.forEach { call ->
                try {
                    if (mapTelecomState(call.details.state) == CallPhase.INCOMING) {
                        callWasRejectedLocallyById[callId(call)] = true
                        call.reject(false, null)
                    } else {
                        call.disconnect()
                    }
                } catch (_: Throwable) {
                    // Ignore already-disconnected call
                }
            }
        } else {
            val call = activeTelecomCall
            if (call != null) {
                if (current?.phase == CallPhase.INCOMING) {
                    callWasRejectedLocallyById[callId(call)] = true
                    call.reject(false, null)
                } else {
                    call.disconnect()
                }
            }
        }
        val direction = resolveFinalDirection(activeCallRef, current)
        finalizeCallSession(appContext, direction)
    }

    /**
     * Multi-Call: places current call on hold and dials another number to connect into a conference/multi-call.
     */
    fun addCallToConference(
        context: Context,
        phoneNumber: String,
        callerName: String = "",
        simSlot: Int = 0
    ) {
        val cleaned = phoneNumber.trim()
        if (cleaned.isBlank()) return
        val appContext = context.applicationContext
        val current = _session.value ?: return
        val display = callerName.ifBlank { cleaned }
        HapticVibrationManager.vibrateDialKey(appContext)

        if (current.isRealTelecomCall && telecomCalls.isNotEmpty()) {
            // Put currently active real Telecom call on hold, then place the additional outgoing call
            val activeLeg = telecomCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.ACTIVE }
                ?: activeTelecomCall
            try {
                activeLeg?.hold()
            } catch (_: Throwable) {
                // Carrier may auto-hold when placing second call
            }
            cacheKnownCallerName(cleaned, display)
            placeOutgoingCall(
                context = appContext,
                phoneNumber = cleaned,
                callerName = display,
                simSlot = simSlot
            )
            return
        }

        // Interactive local multi-call preview so user can test Add Call -> Swap -> Merge immediately
        val existingParticipants = current.participants.ifEmpty {
            listOf(
                CallParticipantItem(
                    id = "preview_primary",
                    displayName = current.callerName,
                    phoneNumber = current.phoneNumber,
                    phase = CallPhase.ACTIVE
                )
            )
        }.map { it.copy(phase = CallPhase.HOLDING, isInConference = false) }

        val newLeg = CallParticipantItem(
            id = "preview_${System.currentTimeMillis()}",
            displayName = display,
            phoneNumber = cleaned,
            phase = CallPhase.ACTIVE,
            isInConference = false
        )
        val updatedParticipants = existingParticipants + newLeg

        _session.update {
            it?.copy(
                callerName = display,
                phoneNumber = cleaned,
                phase = CallPhase.ACTIVE,
                participants = updatedParticipants,
                isConferenceActive = false,
                canMergeCalls = updatedParticipants.size >= 2,
                canSwapCalls = updatedParticipants.size >= 2
            )
        }
        startCallTimer()
    }

    /**
     * Multi-Call: swaps between the currently active call and a held call.
     */
    fun swapCalls(context: Context) {
        val appContext = context.applicationContext
        val current = _session.value ?: return
        HapticVibrationManager.vibrateTabSlide(appContext)

        if (current.isRealTelecomCall && telecomCalls.size >= 2) {
            val activeLeg = telecomCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.ACTIVE }
            val heldCall = telecomCalls.firstOrNull { mapTelecomState(it.details.state) == CallPhase.HOLDING }
            if (heldCall != null) {
                try {
                    heldCall.unhold()
                } catch (_: Throwable) {
                    try {
                        activeLeg?.hold()
                    } catch (_: Throwable) {
                        // Ignore
                    }
                }
            } else if (activeLeg != null) {
                try {
                    activeLeg.hold()
                } catch (_: Throwable) {
                    // Ignore
                }
            }
            rebuildTelecomMultiCallState(appContext)
            return
        }

        // Local preview swap
        val list = current.participants
        if (list.size < 2) return
        val swapped = list.map { p ->
            when (p.phase) {
                CallPhase.ACTIVE -> p.copy(phase = CallPhase.HOLDING)
                CallPhase.HOLDING -> p.copy(phase = CallPhase.ACTIVE)
                else -> p
            }
        }
        val activeNow = swapped.firstOrNull { it.phase == CallPhase.ACTIVE } ?: swapped.first()
        _session.update {
            it?.copy(
                callerName = activeNow.displayName,
                phoneNumber = activeNow.phoneNumber,
                phase = CallPhase.ACTIVE,
                participants = swapped,
                canSwapCalls = true,
                canMergeCalls = true
            )
        }
    }

    /**
     * Multi-Call: merges active and held calls into a single multi-party Conference Call.
     */
    fun mergeCalls(context: Context) {
        val appContext = context.applicationContext
        val current = _session.value ?: return
        HapticVibrationManager.vibrateCallAnswered(appContext)

        if (current.isRealTelecomCall && telecomCalls.isNotEmpty()) {
            val topLevel = telecomCalls.filter {
                val st = it.details?.state ?: Call.STATE_DISCONNECTED
                st != Call.STATE_DISCONNECTED && st != Call.STATE_DISCONNECTING
            }
            val primary = activeTelecomCall ?: topLevel.firstOrNull()
            if (primary != null) {
                try {
                    val confTarget = primary.conferenceableCalls.firstOrNull()
                    when {
                        confTarget != null -> primary.conference(confTarget)
                        primary.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE) -> primary.mergeConference()
                        topLevel.size >= 2 -> {
                            val secondary = topLevel.firstOrNull { it != primary }
                            if (secondary != null) primary.conference(secondary)
                        }
                    }
                } catch (_: Throwable) {
                    // Carrier rejected or already merging
                }
            }
            rebuildTelecomMultiCallState(appContext)
            return
        }

        // Local preview merge into conference
        if (current.participants.size < 2) return
        val merged = current.participants.map {
            it.copy(phase = CallPhase.ACTIVE, isInConference = true)
        }
        _session.update {
            it?.copy(
                callerName = "Conference Call (${merged.size})",
                phoneNumber = "${merged.size} connected callers",
                phase = CallPhase.ACTIVE,
                participants = merged,
                isConferenceActive = true,
                canMergeCalls = false,
                canSwapCalls = false
            )
        }
    }

    /**
     * Multi-Call: disconnects a single caller leg while keeping other connected participants on the call.
     */
    fun disconnectParticipant(context: Context, participantId: String) {
        val appContext = context.applicationContext
        val current = _session.value ?: return
        HapticVibrationManager.vibrateDialKey(appContext)

        if (current.isRealTelecomCall && telecomCalls.isNotEmpty()) {
            val allCallsAndChildren = telecomCalls + telecomCalls.flatMap { it.children }
            val match = allCallsAndChildren.firstOrNull { callId(it) == participantId }
            if (match != null) {
                try {
                    match.disconnect()
                } catch (_: Throwable) {
                    // Ignore
                }
            }
            return
        }

        val remaining = current.participants.filterNot { it.id == participantId }
        if (remaining.isEmpty()) {
            finalizeCallSession(appContext, CallDirection.INCOMING)
        } else if (remaining.size == 1) {
            val sole = remaining.first().copy(phase = CallPhase.ACTIVE, isInConference = false)
            _session.update {
                it?.copy(
                    callerName = sole.displayName,
                    phoneNumber = sole.phoneNumber,
                    phase = CallPhase.ACTIVE,
                    participants = listOf(sole),
                    isConferenceActive = false,
                    canMergeCalls = false,
                    canSwapCalls = false
                )
            }
        } else {
            val updated = if (current.isConferenceActive) {
                remaining.map { it.copy(phase = CallPhase.ACTIVE, isInConference = true) }
            } else {
                remaining
            }
            val primary = updated.firstOrNull { it.phase == CallPhase.ACTIVE } ?: updated.first()
            _session.update {
                it?.copy(
                    callerName = if (current.isConferenceActive) "Conference Call (${updated.size})" else primary.displayName,
                    phoneNumber = if (current.isConferenceActive) "${updated.size} connected callers" else primary.phoneNumber,
                    participants = updated,
                    canMergeCalls = !current.isConferenceActive && updated.size >= 2,
                    canSwapCalls = !current.isConferenceActive && updated.any { p -> p.phase == CallPhase.HOLDING }
                )
            }
        }
    }

    fun toggleMute(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateDialKey(appContext)
        val nextMuted = !(_session.value?.isMuted ?: false)
        boundInCallService?.setMuted(nextMuted)
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.isMicrophoneMute = nextMuted
        } catch (_: Throwable) {
            // Ignore
        }
        _session.update { it?.copy(isMuted = nextMuted) }
        val cur = _session.value
        if (cur != null && cur.phase == CallPhase.ACTIVE) {
            syncSingleCallNotification(
                appContext = appContext,
                session = cur,
                useFullScreenIntent = false
            )
        }
    }

    @Suppress("DEPRECATION")
    fun toggleSpeaker(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateDialKey(appContext)
        val nextSpeaker = !(_session.value?.isSpeakerOn ?: false)
        val route = if (nextSpeaker) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        boundInCallService?.setAudioRoute(route)
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.isSpeakerphoneOn = nextSpeaker
        } catch (_: Throwable) {
            // Ignore
        }
        _session.update { it?.copy(isSpeakerOn = nextSpeaker) }
        val cur = _session.value
        if (cur != null && cur.phase == CallPhase.ACTIVE) {
            syncSingleCallNotification(
                appContext = appContext,
                session = cur,
                useFullScreenIntent = false
            )
        }
    }

    fun toggleHold(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateDialKey(appContext)
        val cur = _session.value ?: return
        val nextPhase = if (cur.phase == CallPhase.HOLDING) {
            activeTelecomCall?.unhold()
            CallPhase.ACTIVE
        } else {
            activeTelecomCall?.hold()
            CallPhase.HOLDING
        }
        _session.update { it?.copy(phase = nextPhase) }
        _session.value?.let { updated ->
            syncSingleCallNotification(
                appContext = appContext,
                session = updated,
                useFullScreenIntent = false
            )
        }
    }

    fun toggleRecording(context: Context): Boolean {
        val appContext = context.applicationContext
        val cur = _session.value ?: return false
        HapticVibrationManager.vibrateDialKey(appContext)
        val recorder = audioRecorder ?: CallAudioRecorder(appContext).also { audioRecorder = it }

        if (cur.isRecording) {
            val result = recorder.stopRecording()
            _session.update { it?.copy(isRecording = false) }
            if (result != null) {
                scope.launch(Dispatchers.IO) {
                    val repo = MengiRepository(MengiDatabase.getInstance(appContext))
                    repo.saveRecording(
                        callerName = cur.callerName,
                        phoneNumber = cur.phoneNumber,
                        filePath = result.filePath,
                        durationSec = result.durationSec,
                        fileSizeBytes = result.fileSizeBytes
                    )
                }
            }
            return true
        } else {
            if (!recorder.hasRecordPermission()) return false
            val started = recorder.startRecording(cur.callerName, highQuality = true)
            if (started) {
                _session.update { it?.copy(isRecording = true, wasRecorded = true) }
            }
            return started
        }
    }

    fun sendDtmfTone(digit: Char) {
        activeTelecomCall?.playDtmfTone(digit)
        scope.launch {
            delay(150L)
            activeTelecomCall?.stopDtmfTone()
        }
    }

    fun expandToFullScreen(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateTabSlide(appContext)
        _session.update { it?.copy(displayMode = CallDisplayMode.FULLSCREEN) }
        _session.value?.let { updated ->
            syncSingleCallNotification(
                appContext = appContext,
                session = updated,
                useFullScreenIntent = false
            )
        }
    }

    fun minimizeToPopup(context: Context) {
        val appContext = context.applicationContext
        HapticVibrationManager.vibrateTabSlide(appContext)
        _session.update { it?.copy(displayMode = CallDisplayMode.POPUP) }
        _session.value?.let { updated ->
            syncSingleCallNotification(
                appContext = appContext,
                session = updated,
                useFullScreenIntent = false
            )
        }
    }

    private fun finalizeCallSession(context: Context, fallbackDirection: CallDirection) {
        val appContext = context.applicationContext
        val snapshot = _session.value
        // Always stop any incoming ringing vibration and dismiss ongoing call notification
        // even if session was already cleared by an earlier Telecom callback.
        HapticVibrationManager.stopIncomingCallVibration(appContext)
        if (snapshot == null) {
            boundInCallService?.demoteForeground()
            CallNotificationManager.dismissCallNotification(appContext)
            return
        }
        _session.value = null
        timerJob?.cancel()
        timerJob = null
        telecomCalls.clear()
        callDirectionsById.clear()
        callSimSlotsById.clear()
        callWasConnectedById.clear()
        callWasRejectedLocallyById.clear()
        activeTelecomCall = null
        releaseIncomingWakeLock()

        HapticVibrationManager.vibrateCallEnded(appContext)
        boundInCallService?.demoteForeground()
        CallNotificationManager.dismissCallNotification(appContext)

        val rec = audioRecorder?.stopRecording()
        val hasDeviceCallLogAccess = com.example.data.DeviceTelecomSync.hasReadCallLogPermission(context)
        val shouldPersistLocalCallLog = !snapshot.isRealTelecomCall ||
            snapshot.wasRecorded ||
            rec != null ||
            !hasDeviceCallLogAccess

        scope.launch(Dispatchers.IO) {
            val repo = MengiRepository(MengiDatabase.getInstance(context))
            if (rec != null) {
                repo.saveRecording(
                    callerName = snapshot.callerName,
                    phoneNumber = snapshot.phoneNumber,
                    filePath = rec.filePath,
                    durationSec = rec.durationSec,
                    fileSizeBytes = rec.fileSizeBytes
                )
            }
            if (shouldPersistLocalCallLog) {
                val resolvedSimSlot = if (snapshot.simSlotLabel.contains("2")) 1 else 0
                repo.logCall(
                    callerName = snapshot.callerName,
                    phoneNumber = snapshot.phoneNumber,
                    direction = fallbackDirection,
                    durationSec = snapshot.elapsedSeconds,
                    wasRecorded = snapshot.wasRecorded || rec != null,
                    simSlot = resolvedSimSlot
                )
            }
            _callHistoryRevision.value = _callHistoryRevision.value + 1L
            delay(750L)
            _callHistoryRevision.value = _callHistoryRevision.value + 1L
            delay(1200L)
            _callHistoryRevision.value = _callHistoryRevision.value + 1L
        }
    }

    private fun startCallTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _session.update { current ->
                    if (current != null && current.phase == CallPhase.ACTIVE) {
                        current.copy(elapsedSeconds = current.elapsedSeconds + 1L)
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun mapTelecomState(state: Int): CallPhase = when (state) {
        Call.STATE_RINGING -> CallPhase.INCOMING
        Call.STATE_DIALING, Call.STATE_CONNECTING -> CallPhase.DIALING
        Call.STATE_ACTIVE -> CallPhase.ACTIVE
        Call.STATE_HOLDING -> CallPhase.HOLDING
        Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> CallPhase.ENDED
        else -> CallPhase.ACTIVE
    }

    fun isDefaultDialer(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                telecom?.defaultDialerPackage == context.packageName
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun isCallScreeningHeld(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun createDefaultDialerRequestIntent(context: Context): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else {
                    null
                }
            } else {
                Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                    putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun createCallScreeningRequestIntent(context: Context): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                } else {
                    null
                }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
