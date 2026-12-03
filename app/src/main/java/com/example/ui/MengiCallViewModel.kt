package com.example.ui

import android.app.Application
import android.content.Context
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AndroidAuthorityManager
import com.example.core.AndroidAuthoritySnapshot
import com.example.core.AppUpdateState
import com.example.core.BackupCryptoEngine
import com.example.core.CallAudioRecorder
import com.example.core.CallNotificationManager
import com.example.core.CryptoManager
import com.example.core.GitHubAppUpdater
import com.example.core.GitHubReleaseInfo
import com.example.core.HapticVibrationManager
import com.example.core.PhoneNumberIntel
import com.example.data.BlockedNumberItem
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.data.CallRecordingItem
import com.example.data.CallerIdCategory
import com.example.data.CallerIdDirectoryRepository
import com.example.data.CallerIdMatch
import com.example.data.CloudBackupRepository
import com.example.data.CloudUser
import com.example.data.CloudVaultBackup
import com.example.data.ContactItem
import com.example.data.DeviceTelecomSync
import com.example.data.MengiDatabase
import com.example.data.MengiPreferences
import com.example.data.MengiRepository
import com.example.data.MessagingLinkStatus
import com.example.data.SimLineInfo
import com.example.data.SimSelectionMode
import com.example.data.TopUpShortcutItem
import com.example.data.UserPreferencesRepository
import com.example.data.WhatsAppPresence
import com.example.telecom.ActiveCallSession
import com.example.telecom.CallSessionController
import com.example.ui.screens.AnalyticsTimeRange
import com.example.ui.screens.CallAnalyticsSummary
import com.example.ui.screens.computeCallAnalytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RecentFilter {
    ALL,
    INCOMING,
    OUTGOING,
    MISSED,
    BLOCKED
}

enum class AppDestination {
    MAIN,
    SETTINGS,
    BACKUP,
    ANALYTICS,
    FAVORITES,
    UPDATES,
    CALLER_ID
}

/**
 * Conversation-style call group aggregating all Incoming, Outgoing, Missed, and Blocked calls
 * for a single unique phone number into one thread row.
 */
data class CallConversationGroup(
    val normalizedPhone: String,
    val displayName: String,
    val phoneNumber: String,
    val latestCall: CallLogItem,
    val calls: List<CallLogItem>,
    val totalCount: Int,
    val incomingCount: Int,
    val outgoingCount: Int,
    val missedCount: Int,
    val blockedCount: Int,
    val recentDirections: List<CallDirection>,
    val isSavedContact: Boolean = false,
    val callerIdBadge: String = "",
    val carrierOrRegion: String = "",
    val isSpamCaller: Boolean = false
)

data class PendingCallRequest(
    val phoneNumber: String,
    val callerName: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class MengiCallViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = MengiRepository(MengiDatabase.getInstance(appContext))
    private val prefsRepo = UserPreferencesRepository(appContext)
    private val cloudBackupRepo = CloudBackupRepository(appContext)
    private val playbackController = CallAudioRecorder(appContext)

    val preferences: StateFlow<MengiPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MengiPreferences())

    private val _deviceContacts = MutableStateFlow<List<ContactItem>>(emptyList())
    private val _deviceCallLogs = MutableStateFlow<List<CallLogItem>>(emptyList())
    private val _whatsAppPresenceMap = MutableStateFlow<Map<String, WhatsAppPresence>>(emptyMap())
    val whatsAppPresenceMap: StateFlow<Map<String, WhatsAppPresence>> = _whatsAppPresenceMap.asStateFlow()

    private val safeScopeHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) throw throwable
    }

    private val _simLines = MutableStateFlow(
        listOf(
            SimLineInfo(slotIndex = 0, label = "Line 1", carrierName = "SIM 1"),
            SimLineInfo(slotIndex = 1, label = "Line 2", carrierName = "SIM 2")
        )
    )
    val simLines: StateFlow<List<SimLineInfo>> = _simLines.asStateFlow()

    private val _messagingLinkStatus = MutableStateFlow(MessagingLinkStatus())
    val messagingLinkStatus: StateFlow<MessagingLinkStatus> = _messagingLinkStatus.asStateFlow()

    private val _pendingCallRequest = MutableStateFlow<PendingCallRequest?>(null)
    val pendingCallRequest: StateFlow<PendingCallRequest?> = _pendingCallRequest.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _recentFilter = MutableStateFlow(RecentFilter.ALL)
    val recentFilter: StateFlow<RecentFilter> = _recentFilter.asStateFlow()

    private val _dialInput = MutableStateFlow("")
    val dialInput: StateFlow<String> = _dialInput.asStateFlow()

    private val _isDefaultDialer = MutableStateFlow(false)
    val isDefaultDialer: StateFlow<Boolean> = _isDefaultDialer.asStateFlow()

    private val _isCallScreeningActive = MutableStateFlow(false)
    val isCallScreeningActive: StateFlow<Boolean> = _isCallScreeningActive.asStateFlow()

    private val _authoritySnapshot = MutableStateFlow(AndroidAuthoritySnapshot())
    val authoritySnapshot: StateFlow<AndroidAuthoritySnapshot> = _authoritySnapshot.asStateFlow()

    private val _playingRecordingId = MutableStateFlow<Long?>(null)
    val playingRecordingId: StateFlow<Long?> = _playingRecordingId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Authenticated Cloud Backup & Restore state
    val cloudUser: StateFlow<CloudUser?> = cloudBackupRepo.currentUserFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cloudBackups: StateFlow<List<CloudVaultBackup>> = cloudUser
        .flatMapLatest { user ->
            if (user == null || user.uid.isBlank()) flowOf(emptyList())
            else cloudBackupRepo.observeCloudBackups(user.uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _lastBackupMessage = MutableStateFlow<String?>(null)
    val lastBackupMessage: StateFlow<String?> = _lastBackupMessage.asStateFlow()

    private val _needsAddGoogleAccount = MutableStateFlow(false)
    val needsAddGoogleAccount: StateFlow<Boolean> = _needsAddGoogleAccount.asStateFlow()

    private val _activeDestination = MutableStateFlow(AppDestination.MAIN)
    val activeDestination: StateFlow<AppDestination> = _activeDestination.asStateFlow()

    val updateState: StateFlow<AppUpdateState> = GitHubAppUpdater.state

    private val _canInstallUpdates = MutableStateFlow(false)
    val canInstallUpdates: StateFlow<Boolean> = _canInstallUpdates.asStateFlow()

    // Live ticker for 3-hour auto-block countdown UI updates
    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    // Multi-Layer Real Caller ID Directory & Lookup Studio state
    val callerIdDirectory: StateFlow<Map<String, CallerIdMatch>> = CallerIdDirectoryRepository.knownCallers

    private val _callerIdLookupQuery = MutableStateFlow("")
    val callerIdLookupQuery: StateFlow<String> = _callerIdLookupQuery.asStateFlow()

    private val _callerIdLookupResult = MutableStateFlow<CallerIdMatch?>(null)
    val callerIdLookupResult: StateFlow<CallerIdMatch?> = _callerIdLookupResult.asStateFlow()

    private val _isCallerIdSearching = MutableStateFlow(false)
    val isCallerIdSearching: StateFlow<Boolean> = _isCallerIdSearching.asStateFlow()

    private val _dialCallerIdMatch = MutableStateFlow<CallerIdMatch?>(null)
    val dialCallerIdMatch: StateFlow<CallerIdMatch?> = _dialCallerIdMatch.asStateFlow()

    private val _isDialCallerIdSearching = MutableStateFlow(false)
    val isDialCallerIdSearching: StateFlow<Boolean> = _isDialCallerIdSearching.asStateFlow()

    private var unregisterTelecomObservers: (() -> Unit)? = null

    val activeCall: StateFlow<ActiveCallSession?> = CallSessionController.session

    val allContacts: StateFlow<List<ContactItem>> = combine(
        repository.encryptedContactsFlow,
        _deviceContacts
    ) { vaultContacts, systemContacts ->
        val merged = LinkedHashMap<String, ContactItem>()
        for (c in vaultContacts) {
            merged[CryptoManager.normalizePhone(c.phoneNumber)] = c
            CallSessionController.cacheKnownCallerName(c.phoneNumber, c.name)
            c.extraPhoneNumbers.forEach { extra ->
                CallSessionController.cacheKnownCallerName(extra, c.name)
            }
        }
        for (c in systemContacts) {
            val key = CryptoManager.normalizePhone(c.phoneNumber)
            if (!merged.containsKey(key)) {
                merged[key] = c
            }
            CallSessionController.cacheKnownCallerName(c.phoneNumber, c.name)
            c.extraPhoneNumbers.forEach { extra ->
                CallSessionController.cacheKnownCallerName(extra, c.name)
            }
        }
        merged.values.sortedWith(
            compareByDescending<ContactItem> { it.isEmergency }
                .thenByDescending { it.isFavorite }
                .thenBy { it.name.lowercase() }
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedNormalizedPhones: StateFlow<Set<String>> = allContacts.map { list ->
        buildSet {
            list.forEach { contact ->
                add(CryptoManager.normalizePhone(contact.phoneNumber))
                contact.extraPhoneNumbers.forEach { extra ->
                    add(CryptoManager.normalizePhone(extra))
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val filteredContacts: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _searchQuery
    ) { contacts, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) contacts
        else contacts.filter { c ->
            c.name.lowercase().contains(q) ||
                c.phoneNumber.replace(" ", "").contains(q.replace(" ", "")) ||
                c.extraPhoneNumbers.any { it.replace(" ", "").contains(q.replace(" ", "")) } ||
                c.note.lowercase().contains(q)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val emergencyContacts: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _searchQuery
    ) { contacts, query ->
        val q = query.trim().lowercase()
        contacts.filter {
            it.isEmergency && (q.isEmpty() || it.name.lowercase().contains(q) || it.phoneNumber.contains(q))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteContacts: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _searchQuery
    ) { contacts, query ->
        val q = query.trim().lowercase()
        contacts.filter {
            it.isFavorite && (q.isEmpty() || it.name.lowercase().contains(q) || it.phoneNumber.contains(q))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCombinedCallLogs: StateFlow<List<CallLogItem>> = combine(
        repository.localCallLogsFlow,
        _deviceCallLogs,
        prefsRepo.hiddenCallLogKeysFlow
    ) { localLogs, systemLogs, hiddenKeys ->
        (localLogs + systemLogs)
            .filterNot { hiddenKeys.contains(callLogSignature(it)) }
            .sortedByDescending { it.timestamp }
            .distinctBy { "${CryptoManager.normalizePhone(it.phoneNumber)}_${it.timestamp / 3000L}_${it.direction}" }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val callCountsByNormalizedPhone: StateFlow<Map<String, Int>> = allCombinedCallLogs.map { logs ->
        logs.groupingBy { CryptoManager.normalizePhone(it.phoneNumber) }.eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _analyticsRange = MutableStateFlow(AnalyticsTimeRange.LAST_30_DAYS)
    val analyticsRange: StateFlow<AnalyticsTimeRange> = _analyticsRange.asStateFlow()

    val callAnalytics: StateFlow<CallAnalyticsSummary> = combine(
        allCombinedCallLogs,
        _analyticsRange
    ) { logs, range ->
        computeCallAnalytics(logs, range)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CallAnalyticsSummary())

    val filteredRecentCalls: StateFlow<List<CallLogItem>> = combine(
        allCombinedCallLogs,
        _recentFilter,
        _searchQuery
    ) { combined, filter, query ->
        val byFilter = when (filter) {
            RecentFilter.ALL -> combined
            RecentFilter.INCOMING -> combined.filter { it.direction == CallDirection.INCOMING }
            RecentFilter.OUTGOING -> combined.filter { it.direction == CallDirection.OUTGOING }
            RecentFilter.MISSED -> combined.filter { it.direction == CallDirection.MISSED }
            RecentFilter.BLOCKED -> combined.filter { it.direction == CallDirection.BLOCKED }
        }

        val q = query.trim().lowercase()
        if (q.isEmpty()) byFilter
        else byFilter.filter {
            it.callerName.lowercase().contains(q) ||
                it.phoneNumber.replace(" ", "").contains(q.replace(" ", ""))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Conversation-style Recent Call list: groups all Incoming, Outgoing, Missed, and Blocked calls
     * per unique phone number (strictly 1 conversation thread row per phone number, newest first),
     * automatically enriched with Saved Contacts + Multi-Layer MengiCall Caller ID + Carrier Intel.
     */
    val groupedRecentConversations: StateFlow<List<CallConversationGroup>> = combine(
        filteredRecentCalls,
        allContacts,
        callerIdDirectory
    ) { calls, contacts, callerDirectory ->
        val contactNameByNormalized = buildMap {
            contacts.forEach { c ->
                val primaryKey = CryptoManager.normalizePhone(c.phoneNumber)
                if (primaryKey.isNotBlank() && c.name.isNotBlank()) {
                    put(primaryKey, c.name)
                }
                c.extraPhoneNumbers.forEach { extra ->
                    val extraKey = CryptoManager.normalizePhone(extra)
                    if (extraKey.isNotBlank() && c.name.isNotBlank()) {
                        put(extraKey, c.name)
                    }
                }
            }
        }

        calls
            .groupBy { call ->
                CryptoManager.normalizePhone(call.phoneNumber)
                    .ifBlank { call.phoneNumber.trim().ifBlank { "unknown_${call.id}" } }
            }
            .map { (normalizedKey, threadCallsRaw) ->
                val threadCalls = threadCallsRaw.sortedByDescending { it.timestamp }
                val latest = threadCalls.first()
                val savedName = contactNameByNormalized[normalizedKey]
                val callerMatch = if (savedName == null) callerDirectory[normalizedKey] else null
                val logCachedName = threadCalls.firstOrNull {
                    it.callerName.isNotBlank() &&
                        CryptoManager.normalizePhone(it.callerName) != normalizedKey &&
                        !it.callerName.equals("Unknown", ignoreCase = true) &&
                        !it.callerName.equals("Unknown Number", ignoreCase = true)
                }?.callerName

                val bestName = savedName
                    ?: callerMatch?.takeIf { it.hasIdentifiedName }?.displayName
                    ?: logCachedName
                    ?: latest.callerName.ifBlank { latest.phoneNumber }

                val carrierIntel = if (savedName == null) {
                    callerMatch?.carrierOrRegion?.ifBlank { null }
                        ?: PhoneNumberIntel.resolve(latest.phoneNumber)?.formattedSummary.orEmpty()
                } else {
                    ""
                }
                val idBadge = when {
                    savedName != null -> ""
                    callerMatch?.isSpam == true -> "Spam / Scam"
                    callerMatch?.hasIdentifiedName == true -> callerMatch.source.badgeLabel
                    !logCachedName.isNullOrBlank() -> "Caller ID"
                    else -> ""
                }

                var inCount = 0
                var outCount = 0
                var missedCount = 0
                var blockedCount = 0
                threadCalls.forEach { item ->
                    when (item.direction) {
                        CallDirection.INCOMING -> inCount++
                        CallDirection.OUTGOING -> outCount++
                        CallDirection.MISSED -> missedCount++
                        CallDirection.BLOCKED -> blockedCount++
                    }
                }

                CallConversationGroup(
                    normalizedPhone = normalizedKey,
                    displayName = bestName,
                    phoneNumber = latest.phoneNumber,
                    latestCall = latest,
                    calls = threadCalls,
                    totalCount = threadCalls.size,
                    incomingCount = inCount,
                    outgoingCount = outCount,
                    missedCount = missedCount,
                    blockedCount = blockedCount,
                    recentDirections = threadCalls.take(4).map { it.direction },
                    isSavedContact = savedName != null,
                    callerIdBadge = idBadge,
                    carrierOrRegion = carrierIntel,
                    isSpamCaller = callerMatch?.isSpam == true
                )
            }
            .sortedByDescending { it.latestCall.timestamp }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dialCallLogMatches: StateFlow<List<CallConversationGroup>> = combine(
        allCombinedCallLogs,
        allContacts,
        callerIdDirectory,
        _dialInput
    ) { calls, contacts, callerDirectory, input ->
        val rawDigits = input.filter { it.isDigit() }
        if (rawDigits.isEmpty()) return@combine emptyList()
        val localCore = if (rawDigits.startsWith("0") && rawDigits.length >= 2) rawDigits.drop(1) else ""

        val contactNameByNormalized = buildMap {
            contacts.forEach { c ->
                val primaryKey = CryptoManager.normalizePhone(c.phoneNumber)
                if (primaryKey.isNotBlank() && c.name.isNotBlank()) put(primaryKey, c.name)
                c.extraPhoneNumbers.forEach { extra ->
                    val extraKey = CryptoManager.normalizePhone(extra)
                    if (extraKey.isNotBlank() && c.name.isNotBlank()) put(extraKey, c.name)
                }
            }
        }

        calls
            .groupBy { call ->
                CryptoManager.normalizePhone(call.phoneNumber)
                    .ifBlank { call.phoneNumber.trim().ifBlank { "unknown_${call.id}" } }
            }
            .mapNotNull { (normalizedKey, threadCallsRaw) ->
                val threadCalls = threadCallsRaw.sortedByDescending { it.timestamp }
                val latest = threadCalls.first()
                val savedName = contactNameByNormalized[normalizedKey]
                val callerMatch = if (savedName == null) callerDirectory[normalizedKey] else null
                val logCachedName = threadCalls.firstOrNull {
                    it.callerName.isNotBlank() &&
                        CryptoManager.normalizePhone(it.callerName) != normalizedKey &&
                        !it.callerName.equals("Unknown", ignoreCase = true)
                }?.callerName
                val bestName = savedName
                    ?: callerMatch?.takeIf { it.hasIdentifiedName }?.displayName
                    ?: logCachedName
                    ?: latest.callerName.ifBlank { latest.phoneNumber }

                val phoneDigits = latest.phoneNumber.filter { it.isDigit() }
                val numberMatches = phoneDigits.contains(rawDigits) ||
                    (localCore.isNotEmpty() && phoneDigits.contains(localCore)) ||
                    normalizedKey.contains(rawDigits) ||
                    (localCore.isNotEmpty() && normalizedKey.contains(localCore))
                val nameMatches = matchesT9(bestName, rawDigits)
                if (!numberMatches && !nameMatches) return@mapNotNull null

                var inCount = 0
                var outCount = 0
                var missedCount = 0
                var blockedCount = 0
                threadCalls.forEach { item ->
                    when (item.direction) {
                        CallDirection.INCOMING -> inCount++
                        CallDirection.OUTGOING -> outCount++
                        CallDirection.MISSED -> missedCount++
                        CallDirection.BLOCKED -> blockedCount++
                    }
                }

                CallConversationGroup(
                    normalizedPhone = normalizedKey,
                    displayName = bestName,
                    phoneNumber = latest.phoneNumber,
                    latestCall = latest,
                    calls = threadCalls,
                    totalCount = threadCalls.size,
                    incomingCount = inCount,
                    outgoingCount = outCount,
                    missedCount = missedCount,
                    blockedCount = blockedCount,
                    recentDirections = threadCalls.take(4).map { it.direction },
                    isSavedContact = savedName != null,
                    callerIdBadge = if (savedName == null && callerMatch?.hasIdentifiedName == true) {
                        if (callerMatch.isSpam) "Spam / Scam" else callerMatch.source.badgeLabel
                    } else "",
                    carrierOrRegion = if (savedName == null) {
                        callerMatch?.carrierOrRegion?.ifBlank { null }
                            ?: PhoneNumberIntel.resolve(latest.phoneNumber)?.formattedSummary.orEmpty()
                    } else "",
                    isSpamCaller = savedName == null && callerMatch?.isSpam == true
                )
            }
            .sortedByDescending { it.latestCall.timestamp }
            .take(8)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dialMatches: StateFlow<List<ContactItem>> = combine(
        allContacts,
        _dialInput
    ) { contacts, input ->
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) emptyList()
        else {
            val localCore = if (digits.startsWith("0") && digits.length >= 2) digits.drop(1) else ""
            contacts.filter { contact ->
                val phoneDigits = contact.phoneNumber.filter { it.isDigit() }
                val extraMatch = contact.extraPhoneNumbers.any { extra ->
                    val ed = extra.filter { ch -> ch.isDigit() }
                    ed.contains(digits) || (localCore.isNotEmpty() && ed.contains(localCore))
                }
                phoneDigits.contains(digits) ||
                    (localCore.isNotEmpty() && phoneDigits.contains(localCore)) ||
                    extraMatch ||
                    matchesT9(contact.name, digits)
            }.take(6)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val blockedNumbers: StateFlow<List<BlockedNumberItem>> = combine(
        repository.blockedNumbersFlow,
        _nowMillis
    ) { items, now ->
        items.filter { it.expiresAt == null || it.expiresAt > now }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordings: StateFlow<List<CallRecordingItem>> = repository.recordingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val topUpShortcuts: StateFlow<List<TopUpShortcutItem>> = repository.topUpShortcutsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        runCatching { CallNotificationManager.ensureChannels(appContext) }
        viewModelScope.launch(Dispatchers.IO + safeScopeHandler) {
            CallerIdDirectoryRepository.ensureLoaded(appContext)
        }
        viewModelScope.launch(safeScopeHandler) {
            prefsRepo.preferencesFlow.collect { prefs ->
                HapticVibrationManager.setEnabled(prefs.vibrationEnabled)
                CallNotificationManager.setHideSavedCallerNumber(prefs.hideSavedCallerNumberInCalls)
                CallSessionController.setAutoCallerIdLookupEnabled(prefs.autoCallerIdLookupEnabled)
            }
        }

        // Automatically enrich unsaved recent call numbers with real Caller ID (PhoneLookup + MengiCall Cloud ID)
        viewModelScope.launch(safeScopeHandler) {
            combine(allCombinedCallLogs, savedNormalizedPhones, cloudUser) { logs, savedSet, _ ->
                logs.asSequence()
                    .map { it.phoneNumber.trim() }
                    .filter { it.isNotBlank() && !savedSet.contains(CryptoManager.normalizePhone(it)) }
                    .distinctBy { CryptoManager.normalizePhone(it) }
                    .take(15)
                    .toList()
            }.collect { unsavedList ->
                if (unsavedList.isNotEmpty() && preferences.value.autoCallerIdLookupEnabled) {
                    delay(650L)
                    runCatching {
                        CallerIdDirectoryRepository.batchLookupUnsavedNumbers(
                            context = appContext,
                            unsavedPhones = unsavedList,
                            maxLookups = 15
                        )
                    }
                }
            }
        }

        // Live Dialpad Caller ID resolver when typing an unsaved 7+ digit number
        viewModelScope.launch(safeScopeHandler) {
            _dialInput.collect { raw ->
                val digits = raw.filter { it.isDigit() }
                if (digits.length < 7 || CallSessionController.isUssdCode(raw)) {
                    _dialCallerIdMatch.value = null
                    _isDialCallerIdSearching.value = false
                    return@collect
                }
                val norm = CryptoManager.normalizePhone(raw)
                if (savedNormalizedPhones.value.contains(norm)) {
                    _dialCallerIdMatch.value = null
                    _isDialCallerIdSearching.value = false
                    return@collect
                }
                // Show instant cached or carrier info immediately
                val cached = CallerIdDirectoryRepository.getCachedMatch(appContext, raw)
                if (cached != null && cached.hasIdentifiedName) {
                    _dialCallerIdMatch.value = cached
                    _isDialCallerIdSearching.value = false
                    return@collect
                }
                val intel = PhoneNumberIntel.resolve(raw)?.formattedSummary.orEmpty()
                if (intel.isNotBlank()) {
                    _dialCallerIdMatch.value = CallerIdMatch(
                        normalizedPhone = norm,
                        phoneNumber = raw,
                        displayName = "",
                        source = com.example.data.CallerIdSource.CARRIER_INTEL,
                        carrierOrRegion = intel,
                        reportCount = 0
                    )
                }
                if (preferences.value.autoCallerIdLookupEnabled && digits.length >= 9) {
                    delay(450L)
                    if (_dialInput.value != raw) return@collect
                    _isDialCallerIdSearching.value = true
                    val found = runCatching {
                        CallerIdDirectoryRepository.lookupCaller(
                            context = appContext,
                            phoneNumber = raw,
                            allowCloudLookup = true,
                            cloudTimeoutMs = 2400L
                        )
                    }.getOrNull()
                    if (_dialInput.value == raw) {
                        if (found != null) {
                            _dialCallerIdMatch.value = found
                            if (found.hasIdentifiedName) CallSessionController.cacheCallerIdMatch(found)
                        }
                        _isDialCallerIdSearching.value = false
                    }
                }
            }
        }

        // Automatic background sweep every 30s to lift expired 3-hour auto-blocks and refresh countdowns
        viewModelScope.launch(safeScopeHandler) {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMillis.value = now
                val removed = runCatching {
                    withContext(Dispatchers.IO) {
                        repository.purgeExpiredBlocks(now)
                    }
                }.getOrDefault(0)
                if (removed > 0) {
                    showStatus("Auto-unblocked $removed number(s) after 3-hour cooldown")
                }
                delay(30_000L)
            }
        }

        // Observe real-time CallSessionController call completion events
        viewModelScope.launch(safeScopeHandler) {
            CallSessionController.callHistoryRevision.drop(1).collect {
                runCatching {
                    _deviceCallLogs.value = DeviceTelecomSync.loadDeviceCallLogs(appContext)
                }
            }
        }

        registerSystemObservers()
        refreshDeviceData()

        // Automatic GitHub Releases update watcher: checks shortly after launch and every 15 minutes,
        // automatically downloading, verifying SHA-256, and launching Android PackageInstaller.
        viewModelScope.launch(safeScopeHandler) {
            delay(4_000L)
            while (isActive) {
                runCatching {
                    val snapshot = prefsRepo.getSnapshot()
                    val repo = GitHubAppUpdater.resolveEffectiveRepo(snapshot.githubRepo)
                    if (snapshot.autoUpdateEnabled && repo.isNotBlank()) {
                        GitHubAppUpdater.checkAndAutoInstallIfAvailable(
                            context = appContext,
                            repoSlug = repo,
                            autoDownloadAndInstall = true,
                            silentIfUnconfigured = true
                        )
                    }
                }
                delay(15 * 60 * 1000L)
            }
        }
    }

    private fun registerSystemObservers() {
        runCatching {
            unregisterTelecomObservers?.invoke()
            unregisterTelecomObservers = DeviceTelecomSync.registerTelecomObservers(
                context = appContext,
                onContactsChanged = {
                    viewModelScope.launch(safeScopeHandler) {
                        runCatching {
                            _deviceContacts.value = DeviceTelecomSync.loadDeviceContacts(appContext)
                            _whatsAppPresenceMap.value = DeviceTelecomSync.loadWhatsAppPresenceMap(appContext)
                        }
                    }
                },
                onCallLogsChanged = {
                    viewModelScope.launch(safeScopeHandler) {
                        runCatching {
                            _deviceCallLogs.value = DeviceTelecomSync.loadDeviceCallLogs(appContext)
                        }
                    }
                }
            )
        }
    }

    private data class DeviceRefreshSnapshot(
        val defaultDialer: Boolean,
        val screeningHeld: Boolean,
        val authority: AndroidAuthoritySnapshot,
        val canInstall: Boolean,
        val simList: List<SimLineInfo>,
        val linkStatus: MessagingLinkStatus
    )

    fun refreshDeviceData() {
        registerSystemObservers()
        viewModelScope.launch(safeScopeHandler) {
            val snapshot = withContext(Dispatchers.IO) {
                DeviceRefreshSnapshot(
                    defaultDialer = runCatching { CallSessionController.isDefaultDialer(appContext) }.getOrDefault(false),
                    screeningHeld = runCatching { CallSessionController.isCallScreeningHeld(appContext) }.getOrDefault(false),
                    authority = runCatching { AndroidAuthorityManager.inspectAuthority(appContext) }.getOrDefault(AndroidAuthoritySnapshot()),
                    canInstall = runCatching { GitHubAppUpdater.canRequestPackageInstalls(appContext) }.getOrDefault(false),
                    simList = runCatching { DeviceTelecomSync.getSimLines(appContext) }.getOrDefault(_simLines.value),
                    linkStatus = runCatching { DeviceTelecomSync.inspectMessagingLinkStatus(appContext) }.getOrDefault(MessagingLinkStatus())
                )
            }
            _isDefaultDialer.value = snapshot.defaultDialer
            _isCallScreeningActive.value = snapshot.screeningHeld
            _authoritySnapshot.value = snapshot.authority
            _canInstallUpdates.value = snapshot.canInstall
            _simLines.value = snapshot.simList
            _messagingLinkStatus.value = snapshot.linkStatus
            runCatching { withContext(Dispatchers.IO) { repository.purgeExpiredBlocks() } }
            _nowMillis.value = System.currentTimeMillis()
            runCatching { _deviceContacts.value = DeviceTelecomSync.loadDeviceContacts(appContext) }
            runCatching { _deviceCallLogs.value = DeviceTelecomSync.loadDeviceCallLogs(appContext) }
            runCatching { _whatsAppPresenceMap.value = DeviceTelecomSync.loadWhatsAppPresenceMap(appContext) }
        }
    }

    fun navigateTo(destination: AppDestination) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        if (destination == AppDestination.SETTINGS) {
            refreshDeviceData()
        }
        _activeDestination.value = destination
    }

    fun navigateBackToMain() {
        HapticVibrationManager.vibrateTabSlide(appContext)
        _activeDestination.value = AppDestination.MAIN
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setRecentFilter(filter: RecentFilter) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        _recentFilter.value = filter
    }

    fun setAnalyticsRange(range: AnalyticsTimeRange) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        _analyticsRange.value = range
    }

    fun appendDialDigit(digit: String) {
        HapticVibrationManager.vibrateDialKey(appContext)
        if (_dialInput.value.length < 24) {
            _dialInput.value += digit
        }
    }

    fun backspaceDialDigit() {
        HapticVibrationManager.vibrateDialKey(appContext)
        if (_dialInput.value.isNotEmpty()) {
            _dialInput.value = _dialInput.value.dropLast(1)
        }
    }

    fun clearDialInput() {
        HapticVibrationManager.vibrateDialKey(appContext)
        _dialInput.value = ""
    }

    fun setDialNumber(number: String) {
        _dialInput.value = number
    }

    fun initiateCall(phoneNumber: String, callerName: String = "", explicitSimSlot: Int? = null) {
        val clean = phoneNumber.trim()
        if (clean.isBlank()) return
        val normalized = CryptoManager.normalizePhone(clean)
        val matchedContactName = if (callerName.isNotBlank() && callerName != clean) {
            callerName
        } else {
            allContacts.value.firstOrNull { c ->
                CryptoManager.normalizePhone(c.phoneNumber) == normalized ||
                    c.extraPhoneNumbers.any { CryptoManager.normalizePhone(it) == normalized }
            }?.name
                ?: CallSessionController.getCachedCallerName(clean)
                ?: callerName
        }

        if (explicitSimSlot != null) {
            executeCallOnLine(clean, matchedContactName, explicitSimSlot)
            return
        }

        when (preferences.value.simSelectionMode) {
            SimSelectionMode.ASK_EVERY_TIME -> {
                HapticVibrationManager.vibrateTabSlide(appContext)
                _simLines.value = DeviceTelecomSync.getSimLines(appContext)
                _pendingCallRequest.value = PendingCallRequest(
                    phoneNumber = clean,
                    callerName = matchedContactName.ifBlank { clean }
                )
            }
            SimSelectionMode.SIM_1 -> executeCallOnLine(clean, matchedContactName, 0)
            SimSelectionMode.SIM_2 -> executeCallOnLine(clean, matchedContactName, 1)
        }
    }

    fun confirmPendingCallOnLine(simSlot: Int) {
        val pending = _pendingCallRequest.value ?: return
        _pendingCallRequest.value = null
        executeCallOnLine(pending.phoneNumber, pending.callerName, simSlot)
    }

    fun dismissPendingCall() {
        _pendingCallRequest.value = null
    }

    private fun executeCallOnLine(phoneNumber: String, callerName: String, simSlot: Int) {
        val lineLabel = if (simSlot == 1) "Line 2" else "Line 1"
        val isUssd = CallSessionController.isUssdCode(phoneNumber)
        val ok = CallSessionController.placeOutgoingCall(
            context = appContext,
            phoneNumber = phoneNumber,
            callerName = callerName,
            simSlot = simSlot
        )
        if (ok) {
            if (!isUssd) {
                showStatus("Calling $phoneNumber via $lineLabel")
            }
        } else {
            showStatus("Unable to place call. Please grant Phone permission.")
        }
    }

    fun saveContact(
        id: Long = 0L,
        name: String,
        phone: String,
        extraPhones: List<String> = emptyList(),
        note: String,
        isFavorite: Boolean,
        isEmergency: Boolean
    ) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.saveContact(
                context = appContext,
                id = id,
                name = name,
                phone = phone,
                extraPhones = extraPhones,
                note = note,
                isFavorite = isFavorite,
                isEmergency = isEmergency
            )
            refreshDeviceData()
            showStatus("Contact saved")
        }
    }

    fun toggleFavorite(contact: ContactItem) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.toggleFavorite(contact)
        }
    }

    fun deleteContact(contact: ContactItem) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.deleteContact(contact.id)
            showStatus("Contact deleted")
        }
    }

    fun deleteCallLog(item: CallLogItem) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            val sig = callLogSignature(item)
            prefsRepo.addHiddenCallLogKeys(setOf(sig))
            if (!item.isFromDevice && item.id > 0L) {
                repository.deleteCallLog(item.id)
            }
            if (item.isFromDevice && item.deviceCallLogId != null) {
                DeviceTelecomSync.deleteDeviceCallLog(appContext, item.deviceCallLogId)
            }
            _deviceCallLogs.value = _deviceCallLogs.value.filterNot { callLogSignature(it) == sig }
            showStatus("Call log deleted")
        }
    }

    fun deleteAllCallLogsForNumbers(phoneNumbers: List<String>, displayName: String) {
        val cleanNumbers = phoneNumbers.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanNumbers.isEmpty()) return
        val normalizedSet = cleanNumbers.map { CryptoManager.normalizePhone(it) }.toSet()
        HapticVibrationManager.vibrateCallEnded(appContext)
        viewModelScope.launch {
            val matchingKeys = allCombinedCallLogs.value
                .filter { normalizedSet.contains(CryptoManager.normalizePhone(it.phoneNumber)) }
                .map { callLogSignature(it) }
                .toSet()
            prefsRepo.addHiddenCallLogKeys(matchingKeys)
            repository.deleteCallLogsForNumbers(cleanNumbers)
            DeviceTelecomSync.deleteDeviceCallLogsByNumbers(appContext, normalizedSet)
            _deviceCallLogs.value = _deviceCallLogs.value.filterNot {
                normalizedSet.contains(CryptoManager.normalizePhone(it.phoneNumber))
            }
            showStatus("Cleared call history for $displayName")
        }
    }

    private fun callLogSignature(item: CallLogItem): String =
        "${CryptoManager.normalizePhone(item.phoneNumber)}_${item.timestamp / 3000L}_${item.direction.name}"

    fun blockNumber(phoneNumber: String, reason: String = "Blocked by user") {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.blockNumber(phoneNumber, reason)
            showStatus("$phoneNumber has been blocked")
        }
    }

    fun unblockNumber(phoneHash: String) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.unblockNumber(phoneHash)
            showStatus("Number unblocked")
        }
    }

    fun saveTopUpShortcut(label: String, code: String) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.saveTopUpShortcut(label, code)
            showStatus("Top-Up shortcut saved")
        }
    }

    fun deleteTopUpShortcut(id: Long) {
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch {
            repository.deleteTopUpShortcut(id)
        }
    }

    fun openSystemSmsDirectly(
        phoneNumber: String,
        initialText: String = "",
        launchContext: Context = appContext
    ) {
        HapticVibrationManager.vibrateDialKey(appContext)
        // Driven 100% automatically under Android System (no manual Settings switches required)
        val launched = DeviceTelecomSync.openSystemMessagingApp(
            context = launchContext,
            phoneNumber = phoneNumber,
            initialText = initialText,
            launchInPopupView = true,
            preferMengitex = true
        )
        if (!launched) {
            showStatus("No Messages or Mengitex app found on this device")
        }
    }

    fun openMengitexDirect(launchContext: Context = appContext) {
        HapticVibrationManager.vibrateDialKey(appContext)
        val launched = DeviceTelecomSync.openMengitexDirect(
            context = launchContext,
            launchInPopupView = true
        )
        if (!launched) {
            showStatus("Mengitex is not installed yet — using device Messages app")
        }
    }

    fun openWhatsAppChat(
        phoneNumber: String,
        initialText: String = "",
        useBusiness: Boolean = false,
        launchContext: Context = appContext
    ) {
        HapticVibrationManager.vibrateDialKey(appContext)
        val normalized = CryptoManager.normalizePhone(phoneNumber)
        val presence = _whatsAppPresenceMap.value[normalized]
        val launched = DeviceTelecomSync.openWhatsAppChat(
            context = launchContext,
            phoneNumber = phoneNumber,
            initialText = initialText,
            useBusiness = useBusiness,
            presence = presence
        )
        if (!launched) {
            val appLabel = if (useBusiness) "WhatsApp Business" else "WhatsApp"
            showStatus("Unable to open $appLabel for this number")
        }
    }

    fun toggleRecordingPlayback(recording: CallRecordingItem) {
        HapticVibrationManager.vibrateDialKey(appContext)
        if (_playingRecordingId.value == recording.id) {
            playbackController.stopPlayback()
            _playingRecordingId.value = null
        } else {
            val started = playbackController.playRecording(recording.filePath) {
                _playingRecordingId.value = null
            }
            if (started) {
                _playingRecordingId.value = recording.id
            } else {
                showStatus("Recording file not found")
            }
        }
    }

    fun deleteRecording(recording: CallRecordingItem) {
        HapticVibrationManager.vibrateDialKey(appContext)
        if (_playingRecordingId.value == recording.id) {
            playbackController.stopPlayback()
            _playingRecordingId.value = null
        }
        playbackController.deleteRecordingFile(recording.filePath)
        viewModelScope.launch {
            repository.deleteRecording(recording.id)
            showStatus("Recording deleted")
        }
    }

    // --- High-Level Security & Preferences ---

    fun setDarkMode(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setDarkMode(enabled) }
    }

    fun setThemeMode(mode: com.example.data.AppThemeMode) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setUseDynamicSystemColors(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setUseDynamicSystemColors(enabled) }
    }

    fun setAutoBlockUnknown(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setAutoBlockUnknown(enabled) }
    }

    fun setAutoBlockFiveCallsEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setAutoBlockFiveCallsEnabled(enabled) }
    }

    fun setInstantIncomingScreenEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setInstantIncomingScreenEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        HapticVibrationManager.setEnabled(enabled)
        if (enabled) HapticVibrationManager.vibrateCallAnswered(appContext)
        viewModelScope.launch { prefsRepo.setVibrationEnabled(enabled) }
    }

    fun setPopupStaysPopup(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setPopupStaysPopup(enabled) }
    }

    fun setHighQualityRecording(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setHighQualityRecording(enabled) }
    }

    fun setScreenShieldEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setScreenShieldEnabled(enabled) }
    }

    fun setHideSavedCallerNumberInCalls(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        CallNotificationManager.setHideSavedCallerNumber(enabled)
        viewModelScope.launch { prefsRepo.setHideSavedCallerNumberInCalls(enabled) }
    }

    fun setAutoCallerIdLookupEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        CallSessionController.setAutoCallerIdLookupEnabled(enabled)
        viewModelScope.launch { prefsRepo.setAutoCallerIdLookupEnabled(enabled) }
    }

    fun updateCallerIdLookupQuery(query: String) {
        _callerIdLookupQuery.value = query
    }

    fun lookupPhoneNumberCallerId(phoneNumber: String, showFeedback: Boolean = true) {
        val cleaned = phoneNumber.trim()
        val norm = CryptoManager.normalizePhone(cleaned)
        if (norm.length < 6) {
            if (showFeedback) showStatus("Enter a valid phone number to search Caller ID")
            return
        }
        _callerIdLookupQuery.value = cleaned
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch(safeScopeHandler) {
            _isCallerIdSearching.value = true
            // Check saved contacts first
            val savedContact = allContacts.value.firstOrNull { c ->
                CryptoManager.normalizePhone(c.phoneNumber) == norm ||
                    c.extraPhoneNumbers.any { CryptoManager.normalizePhone(it) == norm }
            }
            if (savedContact != null) {
                val intel = PhoneNumberIntel.resolve(cleaned)?.formattedSummary.orEmpty()
                _callerIdLookupResult.value = CallerIdMatch(
                    normalizedPhone = norm,
                    phoneNumber = cleaned,
                    displayName = savedContact.name,
                    category = CallerIdCategory.PERSONAL,
                    source = com.example.data.CallerIdSource.SAVED_CONTACT,
                    carrierOrRegion = intel,
                    reportCount = 1
                )
                _isCallerIdSearching.value = false
                return@launch
            }

            val found = CallerIdDirectoryRepository.lookupCaller(
                context = appContext,
                phoneNumber = cleaned,
                allowCloudLookup = true,
                cloudTimeoutMs = 3500L
            )
            _callerIdLookupResult.value = found
            _isCallerIdSearching.value = false
            if (found != null && found.hasIdentifiedName) {
                CallSessionController.cacheCallerIdMatch(found)
                if (showFeedback) showStatus("Identified: ${found.displayName}")
            } else if (showFeedback) {
                val hint = if (cloudUser.value == null) {
                    "Not identified yet — sign in with Google to search Cloud Caller ID or tag this number"
                } else {
                    "No name found yet — you can identify & tag this number"
                }
                showStatus(hint)
            }
        }
    }

    fun lookupDialInputCallerId(phoneNumber: String) {
        val cleaned = phoneNumber.trim()
        if (CryptoManager.normalizePhone(cleaned).length < 6) return
        HapticVibrationManager.vibrateDialKey(appContext)
        viewModelScope.launch(safeScopeHandler) {
            _isDialCallerIdSearching.value = true
            val found = CallerIdDirectoryRepository.lookupCaller(
                context = appContext,
                phoneNumber = cleaned,
                allowCloudLookup = true,
                cloudTimeoutMs = 3200L
            )
            if (_dialInput.value.trim() == cleaned) {
                _dialCallerIdMatch.value = found
            }
            _isDialCallerIdSearching.value = false
            if (found != null && found.hasIdentifiedName) {
                CallSessionController.cacheCallerIdMatch(found)
                showStatus("Caller ID: ${found.displayName}")
            } else {
                showStatus(
                    if (cloudUser.value == null) "Sign in with Google in Caller ID to search the online directory"
                    else "No Caller ID name found yet for $cleaned"
                )
            }
        }
    }

    fun identifyUnknownCaller(
        phoneNumber: String,
        displayName: String,
        category: CallerIdCategory = CallerIdCategory.PERSONAL,
        markAsSpam: Boolean = category == CallerIdCategory.SPAM
    ) {
        HapticVibrationManager.vibrateCallAnswered(appContext)
        viewModelScope.launch(safeScopeHandler) {
            _isCallerIdSearching.value = true
            val res = CallerIdDirectoryRepository.identifyAndPublishCaller(
                context = appContext,
                phoneNumber = phoneNumber,
                displayName = displayName,
                category = category,
                markAsSpam = markAsSpam
            )
            _isCallerIdSearching.value = false
            res.onSuccess { match ->
                CallSessionController.cacheCallerIdMatch(match)
                if (CryptoManager.normalizePhone(_callerIdLookupQuery.value) == match.normalizedPhone ||
                    _callerIdLookupResult.value?.normalizedPhone == match.normalizedPhone
                ) {
                    _callerIdLookupResult.value = match
                }
                if (CryptoManager.normalizePhone(_dialInput.value) == match.normalizedPhone) {
                    _dialCallerIdMatch.value = match
                }
                val cloudNote = if (match.source == com.example.data.CallerIdSource.CLOUD_COMMUNITY) {
                    " & shared to MengiCall Caller ID"
                } else {
                    ""
                }
                showStatus("Saved Caller ID: ${match.displayName}$cloudNote")
            }.onFailure { err ->
                showStatus(err.message ?: "Could not save Caller ID")
            }
        }
    }

    fun setSimSelectionMode(mode: SimSelectionMode) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setSimSelectionMode(mode) }
    }

    fun setMessagePopupViewEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setMessagePopupViewEnabled(enabled) }
    }

    fun setPreferMengitexApp(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch { prefsRepo.setPreferMengitexApp(enabled) }
    }

    // --- Automatic GitHub Releases Update System ---

    fun setAutoUpdateEnabled(enabled: Boolean) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch {
            prefsRepo.setAutoUpdateEnabled(enabled)
            if (enabled) {
                val repo = GitHubAppUpdater.resolveEffectiveRepo(preferences.value.githubRepo)
                if (repo.isNotBlank()) {
                    GitHubAppUpdater.checkAndAutoInstallIfAvailable(
                        context = appContext,
                        repoSlug = repo,
                        autoDownloadAndInstall = true,
                        silentIfUnconfigured = false
                    )
                }
            }
        }
    }

    fun saveGithubRepoAndCheck(rawRepo: String) {
        val normalized = GitHubAppUpdater.normalizeRepoSlug(rawRepo)
        if (normalized.isEmpty()) {
            showStatus("Enter a valid GitHub repository (owner/repo)")
            return
        }
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch {
            prefsRepo.setGithubRepo(normalized)
            showStatus("Saved $normalized — checking latest release...")
            GitHubAppUpdater.checkAndAutoInstallIfAvailable(
                context = appContext,
                repoSlug = normalized,
                autoDownloadAndInstall = preferences.value.autoUpdateEnabled,
                silentIfUnconfigured = false
            )
        }
    }

    fun checkForAppUpdatesNow() {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch {
            val prefsSnapshot = prefsRepo.getSnapshot()
            val repo = GitHubAppUpdater.resolveEffectiveRepo(prefsSnapshot.githubRepo)
            GitHubAppUpdater.checkAndAutoInstallIfAvailable(
                context = appContext,
                repoSlug = repo,
                autoDownloadAndInstall = prefsSnapshot.autoUpdateEnabled,
                silentIfUnconfigured = false
            )
        }
    }

    fun installReleaseNow(release: GitHubReleaseInfo) {
        HapticVibrationManager.vibrateTabSlide(appContext)
        viewModelScope.launch {
            GitHubAppUpdater.downloadVerifyAndInstall(appContext, release)
        }
    }

    fun resumePendingUpdateInstallIfReady() {
        _canInstallUpdates.value = GitHubAppUpdater.canRequestPackageInstalls(appContext)
        viewModelScope.launch(safeScopeHandler) {
            runCatching { GitHubAppUpdater.resumeInstallIfPermissionGranted(appContext) }
        }
    }

    // --- Backup & Restore (Cloud, Local File, Share, Recovery Code) ---

    fun trySilentGoogleSignIn(activityContext: Context) {
        if (cloudUser.value != null || _isBackupBusy.value) return
        viewModelScope.launch(safeScopeHandler) {
            cloudBackupRepo.trySilentGoogleSignIn(activityContext)
        }
    }

    fun signInWithGoogleForBackup(activityContext: Context) {
        if (_isBackupBusy.value) return
        viewModelScope.launch(safeScopeHandler) {
            _isBackupBusy.value = true
            _lastBackupMessage.value = null
            _needsAddGoogleAccount.value = false
            val res = cloudBackupRepo.signInWithGoogle(activityContext)
            _isBackupBusy.value = false
            res.onSuccess { user ->
                _needsAddGoogleAccount.value = false
                val accountLabel = user.email.ifBlank { user.displayName }
                _lastBackupMessage.value = "Signed in as $accountLabel"
                showStatus("Signed in with Google ($accountLabel)")
            }.onFailure { err ->
                val signInErr = err as? com.example.data.GoogleSignInException
                val isUserCancel = signInErr?.isUserCancelled == true ||
                    (signInErr == null && err is GetCredentialCancellationException)
                if (!isUserCancel) {
                    _needsAddGoogleAccount.value = signInErr?.needsAddGoogleAccount == true
                    val msg = err.message ?: "Google Sign-In failed"
                    _lastBackupMessage.value = msg
                    showStatus(msg)
                }
            }
        }
    }

    fun switchGoogleAccountForBackup(activityContext: Context) {
        if (_isBackupBusy.value) return
        viewModelScope.launch(safeScopeHandler) {
            _isBackupBusy.value = true
            _lastBackupMessage.value = null
            _needsAddGoogleAccount.value = false
            val res = cloudBackupRepo.switchGoogleAccount(activityContext)
            _isBackupBusy.value = false
            res.onSuccess { user ->
                _needsAddGoogleAccount.value = false
                val accountLabel = user.email.ifBlank { user.displayName }
                _lastBackupMessage.value = "Switched account to $accountLabel"
                showStatus("Switched to $accountLabel")
            }.onFailure { err ->
                val signInErr = err as? com.example.data.GoogleSignInException
                val isUserCancel = signInErr?.isUserCancelled == true ||
                    (signInErr == null && err is GetCredentialCancellationException)
                if (!isUserCancel) {
                    _needsAddGoogleAccount.value = signInErr?.needsAddGoogleAccount == true
                    val msg = err.message ?: "Could not switch Google account"
                    _lastBackupMessage.value = msg
                    showStatus(msg)
                }
            }
        }
    }

    fun openAddGoogleAccountOnDevice(context: Context) {
        val opened = CloudBackupRepository.openAddGoogleAccountSettings(context)
        if (!opened) {
            showStatus("Open Android Settings -> Accounts -> Add Google account")
        }
    }

    fun signOutGoogleBackup(activityContext: Context) {
        viewModelScope.launch(safeScopeHandler) {
            _isBackupBusy.value = true
            _needsAddGoogleAccount.value = false
            cloudBackupRepo.signOut(activityContext)
            _isBackupBusy.value = false
            _lastBackupMessage.value = "Signed out of Google Account"
            showStatus("Signed out of Google Account")
        }
    }

    fun uploadVaultBackupToCloud(label: String) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            _lastBackupMessage.value = null
            try {
                val (payload, bundle) = withContext(Dispatchers.Default) {
                    val snapshot = repository.exportBackupSnapshot(preferences.value)
                    val encoded = BackupCryptoEngine.encodeBackup(snapshot)
                    snapshot to encoded
                }
                val result = cloudBackupRepo.uploadEncryptedBackup(
                    label = label,
                    encryptedBundle = bundle,
                    contactCount = payload.contacts.size,
                    blockedCount = payload.blockedNumbers.size,
                    messageCount = payload.privateMessages.size,
                    shortcutCount = payload.topUpShortcuts.size
                )
                result.onSuccess {
                    HapticVibrationManager.vibrateCallAnswered(appContext)
                    val msg = "Cloud backup saved (${payload.contacts.size} contacts, ${payload.blockedNumbers.size} blocked)"
                    _lastBackupMessage.value = msg
                    showStatus(msg)
                }.onFailure { err ->
                    val msg = "Cloud backup failed: ${err.message}"
                    _lastBackupMessage.value = msg
                    showStatus(msg)
                }
            } catch (e: Exception) {
                val msg = "Backup failed: ${e.message}"
                _lastBackupMessage.value = msg
                showStatus(msg)
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun restoreFromCloudBackup(backup: CloudVaultBackup) {
        restoreFromBackupBundle(backup.encryptedPayload, sourceLabel = "Cloud")
    }

    fun deleteCloudBackup(backupId: String) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            val res = cloudBackupRepo.deleteCloudBackup(backupId)
            _isBackupBusy.value = false
            res.onSuccess {
                _lastBackupMessage.value = "Cloud snapshot deleted"
            }.onFailure { err ->
                _lastBackupMessage.value = "Delete failed: ${err.message}"
            }
        }
    }

    fun generateBackupBundle(onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBackupBusy.value = true
            _lastBackupMessage.value = null
            try {
                val bundle = withContext(Dispatchers.Default) {
                    val snapshot = repository.exportBackupSnapshot(preferences.value)
                    BackupCryptoEngine.encodeBackup(snapshot)
                }
                _isBackupBusy.value = false
                onReady(bundle)
            } catch (e: Exception) {
                _isBackupBusy.value = false
                val msg = "Could not create backup: ${e.message}"
                _lastBackupMessage.value = msg
                showStatus(msg)
            }
        }
    }

    fun restoreFromBackupBundle(bundle: String, sourceLabel: String = "Backup") {
        viewModelScope.launch {
            _isBackupBusy.value = true
            _lastBackupMessage.value = null
            try {
                val summary = withContext(Dispatchers.Default) {
                    val payload = BackupCryptoEngine.decodeBackup(bundle)
                    repository.importBackupSnapshot(appContext, payload, prefsRepo)
                }
                refreshDeviceData()
                HapticVibrationManager.vibrateCallAnswered(appContext)
                val msg = "$sourceLabel restored: ${summary.contactsRestored} contacts, ${summary.blockedRestored} blocked"
                _lastBackupMessage.value = msg
                showStatus(msg)
            } catch (e: Exception) {
                val msg = "Restore failed — invalid backup format."
                _lastBackupMessage.value = msg
                showStatus(msg)
            } finally {
                _isBackupBusy.value = false
            }
        }
    }

    fun triggerPopupCallVerification() {
        val sampleTarget = allContacts.value.firstOrNull()
        CallSessionController.triggerInteractivePopupTest(
            context = appContext,
            callerName = sampleTarget?.name ?: "MengiCall Test Call",
            phoneNumber = sampleTarget?.phoneNumber ?: "+255 712 000 111",
            simSlotLabel = "Line 1"
        )
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(message: String) {
        _statusBanner.value = message
    }

    override fun onCleared() {
        unregisterTelecomObservers?.invoke()
        unregisterTelecomObservers = null
        playbackController.stopPlayback()
        super.onCleared()
    }

    private fun matchesT9(name: String, digits: String): Boolean {
        val mapped = buildString {
            for (ch in name.lowercase()) {
                when (ch) {
                    in 'a'..'c' -> append('2')
                    in 'd'..'f' -> append('3')
                    in 'g'..'i' -> append('4')
                    in 'j'..'l' -> append('5')
                    in 'm'..'o' -> append('6')
                    in 'p'..'s' -> append('7')
                    in 't'..'v' -> append('8')
                    in 'w'..'z' -> append('9')
                }
            }
        }
        return mapped.contains(digits)
    }
}
