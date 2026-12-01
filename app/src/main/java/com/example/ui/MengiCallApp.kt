package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.AndroidAuthorityManager
import com.example.core.CryptoManager
import com.example.core.HapticVibrationManager
import com.example.data.ContactItem
import com.example.data.DeviceTelecomSync
import com.example.data.SimSelectionMode
import com.example.data.WhatsAppPresence
import com.example.telecom.CallDisplayMode
import com.example.telecom.CallPhase
import com.example.telecom.CallSessionController
import com.example.ui.components.CallConversationPopupDialog
import com.example.ui.components.FullScreenCallOverlay
import com.example.ui.components.MengiLaunchSplashOverlay
import com.example.ui.components.MengiRightOptionsPopup
import com.example.ui.components.MengiSlideBottomBar
import com.example.ui.components.NextGenSheetDragHandle
import com.example.ui.components.OneUiSquircleShape
import com.example.ui.components.OneUiSubScreenScaffold
import com.example.ui.components.SimPickerDialog
import com.example.ui.components.nextGenAuroraBackdrop
import com.example.ui.screens.BackupRestoreSheetContent
import com.example.ui.screens.CallAnalyticsDashboardScreen
import com.example.ui.screens.CallerDetailTarget
import com.example.ui.screens.CallerHistoryDetailSheetContent
import com.example.ui.screens.ContactEditorDialog
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.FavoritesSheetContent
import com.example.ui.screens.PremiumDialpadContent
import com.example.ui.screens.RecentScreen
import com.example.ui.screens.SettingsAndVaultSheetContent
import com.example.ui.theme.LocalMengiColors
import com.example.ui.theme.MengiCallTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MengiCallApp(
    viewModel: MengiCallViewModel,
    initialDialNumber: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val allContacts by viewModel.allContacts.collectAsStateWithLifecycle()
    val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
    val savedNormalizedPhones by viewModel.savedNormalizedPhones.collectAsStateWithLifecycle()
    val emergencyContacts by viewModel.emergencyContacts.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteContacts.collectAsStateWithLifecycle()
    val recentConversations by viewModel.groupedRecentConversations.collectAsStateWithLifecycle()
    val recentFilter by viewModel.recentFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dialInput by viewModel.dialInput.collectAsStateWithLifecycle()
    val dialMatches by viewModel.dialMatches.collectAsStateWithLifecycle()
    val dialCallLogMatches by viewModel.dialCallLogMatches.collectAsStateWithLifecycle()
    val simLines by viewModel.simLines.collectAsStateWithLifecycle()
    val pendingCallRequest by viewModel.pendingCallRequest.collectAsStateWithLifecycle()
    val blockedNumbers by viewModel.blockedNumbers.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val recordings by viewModel.recordings.collectAsStateWithLifecycle()
    val playingRecordingId by viewModel.playingRecordingId.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val cloudUser by viewModel.cloudUser.collectAsStateWithLifecycle()
    val cloudBackups by viewModel.cloudBackups.collectAsStateWithLifecycle()
    val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
    val lastBackupMessage by viewModel.lastBackupMessage.collectAsStateWithLifecycle()
    val allCombinedCalls by viewModel.allCombinedCallLogs.collectAsStateWithLifecycle()
    val callCountsByNormalizedPhone by viewModel.callCountsByNormalizedPhone.collectAsStateWithLifecycle()
    val whatsAppPresenceMap by viewModel.whatsAppPresenceMap.collectAsStateWithLifecycle()
    val analyticsRange by viewModel.analyticsRange.collectAsStateWithLifecycle()
    val callAnalytics by viewModel.callAnalytics.collectAsStateWithLifecycle()
    val activeDestination by viewModel.activeDestination.collectAsStateWithLifecycle()

    var showOptionsPopup by remember { mutableStateOf(false) }

    var activeCallerDetail by remember { mutableStateOf<CallerDetailTarget?>(null) }
    var activeConversationPopup by remember { mutableStateOf<CallerDetailTarget?>(null) }
    var showContactEditor by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactItem?>(null) }
    var editorPrefilledPhone by remember { mutableStateOf("") }
    var editorDefaultEmergency by remember { mutableStateOf(false) }
    var editorDefaultFavorite by remember { mutableStateOf(false) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(activeCall == null) }
    var hasRequestedSystemPermissions by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val corePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshDeviceData()
    }

    val readContactsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceData()
        if (!granted) {
            viewModel.showStatus("Grant Contacts permission in Android System to view all saved contacts")
        }
    }

    val roleRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDeviceData()
        val missing = AndroidAuthorityManager.getMissingRuntimePermissions(context)
        if (missing.isNotEmpty()) {
            corePermissionsLauncher.launch(missing)
        }
    }

    fun requestCoreTelecomPermissions() {
        val missing = AndroidAuthorityManager.getMissingRuntimePermissions(context)
        if (missing.isNotEmpty()) {
            corePermissionsLauncher.launch(missing)
        } else {
            AndroidAuthorityManager.openAppDetailsSettings(context)
        }
    }

    // Request Android OS system default dialer & runtime permissions (including notifications)
    // automatically via native Android system dialogs once launch splash finishes.
    LaunchedEffect(showLaunchSplash, activeCall) {
        if (!showLaunchSplash && activeCall == null && !hasRequestedSystemPermissions) {
            hasRequestedSystemPermissions = true
            val dialerIntent = if (!CallSessionController.isDefaultDialer(context)) {
                CallSessionController.createDefaultDialerRequestIntent(context)
            } else {
                null
            }
            if (dialerIntent != null) {
                roleRequestLauncher.launch(dialerIntent)
            } else {
                val missing = AndroidAuthorityManager.getMissingRuntimePermissions(context)
                if (missing.isNotEmpty()) {
                    corePermissionsLauncher.launch(missing)
                }
            }
        }
    }

    fun toggleOptionsPopup() {
        HapticVibrationManager.vibrateTabSlide(context)
        showOptionsPopup = !showOptionsPopup
    }

    // 3-Tab Samsung One UI 8.5 Pager: 0 = Keypad, 1 = Recents, 2 = Contacts
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    LaunchedEffect(activeCall) {
        if (activeCall != null && showLaunchSplash) {
            showLaunchSplash = false
        }
    }

    // Clear competing overlays immediately on incoming call
    LaunchedEffect(activeCall?.phase) {
        if (activeCall?.phase == CallPhase.INCOMING) {
            showLaunchSplash = false
            showOptionsPopup = false
            viewModel.navigateBackToMain()
            showContactEditor = false
            activeCallerDetail = null
            activeConversationPopup = null
            viewModel.dismissPendingCall()
        }
    }

    BackHandler(enabled = activeCall?.displayMode == CallDisplayMode.FULLSCREEN) {
        CallSessionController.minimizeToPopup(context)
    }

    LaunchedEffect(initialDialNumber) {
        if (!initialDialNumber.isNullOrBlank()) {
            viewModel.setDialNumber(initialDialNumber)
            viewModel.navigateBackToMain()
            pagerState.animateScrollToPage(0)
        }
    }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusBanner()
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        HapticVibrationManager.vibrateTabSlide(context)
    }

    MengiCallTheme(darkTheme = prefs.isDarkMode) {
        val solidModalScrim = if (prefs.isDarkMode) Color(0xFF07080B) else Color(0xFFE3E5EB)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .nextGenAuroraBackdrop(intensity = 1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = 96.dp)
                    )
                },
                topBar = {
                    MengiPremiumTopHeader(
                        currentPage = pagerState.currentPage,
                        searchQuery = searchQuery,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onOpenOptions = { toggleOptionsPopup() }
                    )
                },
                    bottomBar = {
                        MengiSlideBottomBar(
                            currentPage = pagerState.currentPage,
                            pageOffsetFraction = pagerState.currentPageOffsetFraction,
                            onSelectTab = { index ->
                                HapticVibrationManager.vibrateTabSlide(context)
                                scope.launch { pagerState.animateScrollToPage(index) }
                            }
                        )
                    }
                ) { innerPadding ->
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(innerPadding)
                    ) { page ->
                        when (page) {
                            0 -> PremiumDialpadContent(
                                dialInput = dialInput,
                                matches = dialMatches,
                                callLogMatches = dialCallLogMatches,
                                onDigitClick = viewModel::appendDialDigit,
                                onBackspace = viewModel::backspaceDialDigit,
                                onClearAll = viewModel::clearDialInput,
                                onCallDefaultOrAsk = {
                                    if (dialInput.isNotBlank()) {
                                        viewModel.initiateCall(dialInput)
                                    } else {
                                        val lastOutgoing = allCombinedCalls.firstOrNull()
                                        if (lastOutgoing != null) {
                                            viewModel.setDialNumber(lastOutgoing.phoneNumber)
                                        }
                                    }
                                },
                                onCallWithSimSlot = { slot ->
                                    if (dialInput.isNotBlank()) {
                                        viewModel.initiateCall(dialInput, explicitSimSlot = slot)
                                    }
                                },
                                onMessageClick = {
                                    if (dialInput.isNotBlank()) {
                                        viewModel.openSystemSmsDirectly(
                                            phoneNumber = dialInput,
                                            launchContext = context
                                        )
                                    }
                                },
                                onSaveNumberAsContact = { num ->
                                    editingContact = null
                                    editorPrefilledPhone = num
                                    editorDefaultEmergency = false
                                    editorDefaultFavorite = false
                                    showContactEditor = true
                                },
                                onSelectMatch = { contact ->
                                    viewModel.initiateCall(contact.phoneNumber, contact.name)
                                },
                                onCallMatchedHistory = { phone, name ->
                                    viewModel.initiateCall(phone, name)
                                },
                                onOpenCallLogs = { phone, name ->
                                    activeConversationPopup = CallerDetailTarget(
                                        displayName = name,
                                        primaryPhone = phone
                                    )
                                }
                            )

                            1 -> RecentScreen(
                                conversations = recentConversations,
                                savedNormalizedPhones = savedNormalizedPhones,
                                whatsAppPresenceMap = whatsAppPresenceMap,
                                selectedFilter = recentFilter,
                                hasCallLogPermission = DeviceTelecomSync.hasReadCallLogPermission(context),
                                onSelectFilter = viewModel::setRecentFilter,
                                onOpenCallerHistory = { group ->
                                    HapticVibrationManager.vibrateDialKey(context)
                                    activeConversationPopup = CallerDetailTarget(
                                        displayName = group.displayName,
                                        primaryPhone = group.phoneNumber
                                    )
                                },
                                onCallBack = { phone, name -> viewModel.initiateCall(phone, name) },
                                onOpenMessage = { phone, _ ->
                                    viewModel.openSystemSmsDirectly(
                                        phoneNumber = phone,
                                        launchContext = context
                                    )
                                },
                                onSaveNumber = { phone ->
                                    editingContact = null
                                    editorPrefilledPhone = phone
                                    editorDefaultEmergency = false
                                    editorDefaultFavorite = false
                                    showContactEditor = true
                                },
                                onDeleteConversation = { group ->
                                    viewModel.deleteAllCallLogsForNumbers(
                                        phoneNumbers = listOf(group.phoneNumber),
                                        displayName = group.displayName
                                    )
                                },
                                onRequestPermissions = { requestCoreTelecomPermissions() },
                                onOpenDialpad = { scope.launch { pagerState.animateScrollToPage(0) } }
                            )

                            else -> ContactsScreen(
                                contacts = contacts,
                                emergencyContacts = emergencyContacts,
                                callCountsByNormalizedPhone = callCountsByNormalizedPhone,
                                hasContactsPermission = DeviceTelecomSync.hasReadContactsPermission(context),
                                onCallContact = { c -> viewModel.initiateCall(c.phoneNumber, c.name) },
                                onMessageContact = { c ->
                                    viewModel.openSystemSmsDirectly(
                                        phoneNumber = c.phoneNumber,
                                        launchContext = context
                                    )
                                },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenContactDetail = { c ->
                                    HapticVibrationManager.vibrateDialKey(context)
                                    activeCallerDetail = CallerDetailTarget(
                                        displayName = c.name,
                                        primaryPhone = c.phoneNumber
                                    )
                                },
                                onAddContact = { isEmergency ->
                                    editingContact = null
                                    editorPrefilledPhone = ""
                                    editorDefaultEmergency = isEmergency
                                    editorDefaultFavorite = false
                                    showContactEditor = true
                                },
                                onSyncDeviceContacts = { requestCoreTelecomPermissions() }
                            )
                        }
                    }
                }

            // Right-Side Floating One UI 8.5 Pop View Options Menu
            MengiRightOptionsPopup(
                visible = showOptionsPopup && activeDestination == AppDestination.MAIN,
                preferences = prefs,
                favoritesCount = favorites.size,
                cloudUser = cloudUser,
                onDismiss = { showOptionsPopup = false },
                onOpenFavorites = { viewModel.navigateTo(AppDestination.FAVORITES) },
                onOpenAnalytics = { viewModel.navigateTo(AppDestination.ANALYTICS) },
                onOpenBackupHub = { viewModel.navigateTo(AppDestination.BACKUP) },
                onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                onSelectSimMode = viewModel::setSimSelectionMode,
                onToggleVibration = viewModel::setVibrationEnabled,
                onToggleDarkMode = viewModel::setDarkMode
            )

            // Unified One UI 8.5 Full-Screen Sub-Pages
            AnimatedVisibility(
                visible = activeDestination == AppDestination.SETTINGS,
                enter = slideInHorizontally { it / 3 } + fadeIn(),
                exit = slideOutHorizontally { it / 3 } + fadeOut()
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.settings_title),
                    onBack = viewModel::navigateBackToMain
                ) {
                    SettingsAndVaultSheetContent(
                        preferences = prefs,
                        blockedNumbers = blockedNumbers,
                        nowMillis = nowMillis,
                        onToggleAutoBlockUnknown = viewModel::setAutoBlockUnknown,
                        onToggleAutoBlockFiveCalls = viewModel::setAutoBlockFiveCallsEnabled,
                        onTogglePopupStaysPopup = viewModel::setPopupStaysPopup,
                        onToggleScreenShield = viewModel::setScreenShieldEnabled,
                        onBlockManualNumber = { num -> viewModel.blockNumber(num) },
                        onUnblockNumber = viewModel::unblockNumber
                    )
                }
            }

            AnimatedVisibility(
                visible = activeDestination == AppDestination.BACKUP,
                enter = slideInHorizontally { it / 3 } + fadeIn(),
                exit = slideOutHorizontally { it / 3 } + fadeOut()
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.backup_hub_title),
                    onBack = viewModel::navigateBackToMain
                ) {
                    BackupRestoreSheetContent(
                        cloudUser = cloudUser,
                        cloudBackups = cloudBackups,
                        isBusy = isBackupBusy,
                        lastBackupMessage = lastBackupMessage,
                        onGoogleSignIn = { viewModel.signInWithGoogleForBackup(context) },
                        onGoogleSignOut = { viewModel.signOutGoogleBackup(context) },
                        onBackupToCloud = { label -> viewModel.uploadVaultBackupToCloud(label) },
                        onRestoreFromCloud = { snap -> viewModel.restoreFromCloudBackup(snap) },
                        onDeleteCloudBackup = viewModel::deleteCloudBackup,
                        onGenerateBackupBundle = { onReady ->
                            viewModel.generateBackupBundle(onReady)
                        },
                        onRestoreFromBackupBundle = { bundle ->
                            viewModel.restoreFromBackupBundle(bundle, sourceLabel = "Backup")
                        },
                        onShowMessage = viewModel::showStatus
                    )
                }
            }

            AnimatedVisibility(
                visible = activeDestination == AppDestination.FAVORITES,
                enter = slideInHorizontally { it / 3 } + fadeIn(),
                exit = slideOutHorizontally { it / 3 } + fadeOut()
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.tab_favorites),
                    onBack = viewModel::navigateBackToMain
                ) {
                    FavoritesSheetContent(
                        favorites = favorites,
                        emergencyContacts = emergencyContacts,
                        onCallContact = { c ->
                            viewModel.navigateBackToMain()
                            viewModel.initiateCall(c.phoneNumber, c.name)
                        },
                        onMessageContact = { c ->
                            viewModel.openSystemSmsDirectly(
                                phoneNumber = c.phoneNumber,
                                launchContext = context
                            )
                        },
                        onAddFavoriteContact = {
                            editingContact = null
                            editorPrefilledPhone = ""
                            editorDefaultEmergency = false
                            editorDefaultFavorite = true
                            showContactEditor = true
                        }
                    )
                }
            }

            // Full-Screen Call History Analytics Dashboard
            AnimatedVisibility(
                visible = activeDestination == AppDestination.ANALYTICS,
                enter = slideInVertically { it / 4 } + fadeIn(),
                exit = slideOutVertically { it / 4 } + fadeOut()
            ) {
                BackHandler { viewModel.navigateBackToMain() }
                CallAnalyticsDashboardScreen(
                    analytics = callAnalytics,
                    selectedRange = analyticsRange,
                    hasCallLogPermission = DeviceTelecomSync.hasReadCallLogPermission(context),
                    onSelectRange = viewModel::setAnalyticsRange,
                    onCallContact = { phone, name ->
                        viewModel.navigateBackToMain()
                        viewModel.initiateCall(phone, name)
                    },
                    onRequestCallLogSync = { requestCoreTelecomPermissions() },
                    onOpenDialpad = {
                        viewModel.navigateBackToMain()
                        scope.launch { pagerState.animateScrollToPage(0) }
                    },
                    onClose = viewModel::navigateBackToMain
                )
            }

            // 2-Second App Opening Animation Overlay (auto-skips if an incoming/active call is present)
            AnimatedVisibility(
                visible = showLaunchSplash && activeCall == null,
                enter = fadeIn(animationSpec = tween(durationMillis = 80)),
                exit = slideOutVertically(animationSpec = tween(durationMillis = 260)) { -it },
                modifier = Modifier.zIndex(45f)
            ) {
                MengiLaunchSplashOverlay(
                    onAnimationFinished = { showLaunchSplash = false }
                )
            }

            // Pop-up calls are handled natively by the Android System (CallStyle notification & InCallService).
            // Full-Screen Premium In-Call Overlay (lockscreen incoming, outgoing, or expanded from system pop-up)
            AnimatedVisibility(
                visible = activeCall != null && activeCall?.displayMode == CallDisplayMode.FULLSCREEN,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.zIndex(60f)
            ) {
                activeCall?.let { session ->
                    FullScreenCallOverlay(
                        session = session,
                        contacts = allContacts,
                        onAnswer = { CallSessionController.answerCall(context, keepPopupIfPopup = false) },
                        onHangUp = { CallSessionController.endOrRejectCall(context) },
                        onToggleMute = { CallSessionController.toggleMute(context) },
                        onToggleSpeaker = { CallSessionController.toggleSpeaker(context) },
                        onToggleHold = { CallSessionController.toggleHold(context) },
                        onSilenceRinger = { CallSessionController.silenceRinger(context) },
                        onAddCall = { phone, name ->
                            val defaultSlot = when (prefs.simSelectionMode) {
                                SimSelectionMode.SIM_2 -> 1
                                else -> 0
                            }
                            CallSessionController.addCallToConference(
                                context = context,
                                phoneNumber = phone,
                                callerName = name,
                                simSlot = defaultSlot
                            )
                        },
                        onMergeCalls = { CallSessionController.mergeCalls(context) },
                        onSwapCalls = { CallSessionController.swapCalls(context) },
                        onDisconnectParticipant = { id -> CallSessionController.disconnectParticipant(context, id) },
                        onRequestContactsPermission = {
                            readContactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                        },
                        onRefreshContacts = { viewModel.refreshDeviceData() },
                        onOpenMessage = {
                            CallSessionController.silenceRinger(context)
                            CallSessionController.minimizeToPopup(context)
                            viewModel.openSystemSmsDirectly(
                                phoneNumber = session.phoneNumber,
                                launchContext = context
                            )
                        },
                        onSendDtmf = { ch ->
                            HapticVibrationManager.vibrateDialKey(context)
                            CallSessionController.sendDtmfTone(ch)
                        },
                        onMinimizeToPopup = { CallSessionController.minimizeToPopup(context) }
                    )
                }
            }
        }

        // Dual-SIM "Ask Every Time" Calling Line Picker Dialog (Line 1 vs Line 2)
        pendingCallRequest?.let { req ->
            SimPickerDialog(
                callerName = req.callerName,
                phoneNumber = req.phoneNumber,
                simLines = simLines,
                onSelectLine = { slot -> viewModel.confirmPendingCallOnLine(slot) },
                onDismiss = viewModel::dismissPendingCall
            )
        }

        // Floating Call Conversation Pop-up Dialog (shows EVERY individual call log + inline Profile pop-up)
        activeConversationPopup?.let { convTarget ->
            val targetNormalized = CryptoManager.normalizePhone(convTarget.primaryPhone)
            val matchedContact = allContacts.firstOrNull { c ->
                CryptoManager.normalizePhone(c.phoneNumber) == targetNormalized ||
                    c.extraPhoneNumbers.any { CryptoManager.normalizePhone(it) == targetNormalized }
            }
            val allTargetNormalized = buildSet {
                add(targetNormalized)
                matchedContact?.let { c ->
                    add(CryptoManager.normalizePhone(c.phoneNumber))
                    c.extraPhoneNumbers.forEach { add(CryptoManager.normalizePhone(it)) }
                }
            }
            val callerHistory = allCombinedCalls.filter {
                allTargetNormalized.contains(CryptoManager.normalizePhone(it.phoneNumber))
            }
            val blockedEntry = blockedNumbers.firstOrNull { b ->
                allTargetNormalized.contains(CryptoManager.normalizePhone(b.phoneNumber))
            }
            val convWhatsAppPresence = allTargetNormalized.firstNotNullOfOrNull {
                whatsAppPresenceMap[it]
            } ?: WhatsAppPresence()

            CallConversationPopupDialog(
                target = convTarget,
                matchedContact = matchedContact,
                callHistory = callerHistory,
                blockedEntry = blockedEntry,
                simLines = simLines,
                whatsAppPresence = convWhatsAppPresence,
                onCallNumber = { phone, name, slot ->
                    viewModel.initiateCall(phone, name, explicitSimSlot = slot)
                },
                onOpenMessage = { phone, _ ->
                    viewModel.openSystemSmsDirectly(
                        phoneNumber = phone,
                        launchContext = context
                    )
                },
                onOpenWhatsApp = { phone, useBusiness ->
                    viewModel.openWhatsAppChat(
                        phoneNumber = phone,
                        useBusiness = useBusiness,
                        launchContext = context
                    )
                },
                onEditOrSaveContact = { existing, prefilledPhone ->
                    editingContact = existing
                    editorPrefilledPhone = if (existing == null) prefilledPhone else ""
                    editorDefaultEmergency = existing?.isEmergency == true
                    editorDefaultFavorite = existing?.isFavorite == true
                    showContactEditor = true
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onDeleteContact = viewModel::deleteContact,
                onBlockNumber = { phone -> viewModel.blockNumber(phone) },
                onUnblockNumber = viewModel::unblockNumber,
                onDeleteSingleCall = viewModel::deleteCallLog,
                onClearAllCallerHistory = { nums, name ->
                    viewModel.deleteAllCallLogsForNumbers(nums, name)
                },
                onShowMessage = viewModel::showStatus,
                onDismiss = { activeConversationPopup = null }
            )
        }

        // Contact & Full Call History Detail Sheet (opened from Contacts tab)
        activeCallerDetail?.let { detailTarget ->
            val targetNormalized = CryptoManager.normalizePhone(detailTarget.primaryPhone)
            val matchedContact = allContacts.firstOrNull { c ->
                CryptoManager.normalizePhone(c.phoneNumber) == targetNormalized ||
                    c.extraPhoneNumbers.any { CryptoManager.normalizePhone(it) == targetNormalized }
            }
            val allTargetNormalized = buildSet {
                add(targetNormalized)
                matchedContact?.let { c ->
                    add(CryptoManager.normalizePhone(c.phoneNumber))
                    c.extraPhoneNumbers.forEach { add(CryptoManager.normalizePhone(it)) }
                }
            }
            val callerHistory = allCombinedCalls.filter {
                allTargetNormalized.contains(CryptoManager.normalizePhone(it.phoneNumber))
            }
            val callerRecordings = recordings.filter {
                allTargetNormalized.contains(CryptoManager.normalizePhone(it.phoneNumber))
            }
            val blockedEntry = blockedNumbers.firstOrNull { b ->
                allTargetNormalized.contains(CryptoManager.normalizePhone(b.phoneNumber))
            }

            ModalBottomSheet(
                onDismissRequest = { activeCallerDetail = null },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.surface,
                scrimColor = solidModalScrim,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                dragHandle = { NextGenSheetDragHandle() }
            ) {
                CallerHistoryDetailSheetContent(
                    target = detailTarget,
                    matchedContact = matchedContact,
                    callHistory = callerHistory,
                    matchedRecordings = callerRecordings,
                    playingRecordingId = playingRecordingId,
                    blockedEntry = blockedEntry,
                    simLines = simLines,
                    onCallNumber = { phone, name, slot ->
                        activeCallerDetail = null
                        viewModel.initiateCall(phone, name, explicitSimSlot = slot)
                    },
                    onOpenMessage = { phone, _ ->
                        viewModel.openSystemSmsDirectly(
                            phoneNumber = phone,
                            launchContext = context
                        )
                    },
                    onEditOrSaveContact = { existing, prefilledPhone ->
                        editingContact = existing
                        editorPrefilledPhone = if (existing == null) prefilledPhone else ""
                        editorDefaultEmergency = existing?.isEmergency == true
                        editorDefaultFavorite = existing?.isFavorite == true
                        showContactEditor = true
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onDeleteContact = viewModel::deleteContact,
                    onBlockNumber = { phone -> viewModel.blockNumber(phone) },
                    onUnblockNumber = viewModel::unblockNumber,
                    onDeleteSingleCall = viewModel::deleteCallLog,
                    onClearAllCallerHistory = { nums, name ->
                        viewModel.deleteAllCallLogsForNumbers(nums, name)
                    },
                    onTogglePlayRecording = viewModel::toggleRecordingPlayback,
                    onDeleteRecording = viewModel::deleteRecording,
                    onShowMessage = viewModel::showStatus,
                    onClose = { activeCallerDetail = null }
                )
            }
        }

        // Add / Edit Contact Dialog
        if (showContactEditor) {
            ContactEditorDialog(
                initialContact = editingContact,
                prefilledPhone = editorPrefilledPhone,
                defaultEmergency = editorDefaultEmergency,
                defaultFavorite = editorDefaultFavorite,
                onDismiss = { showContactEditor = false },
                onSave = { id, name, phone, extraPhones, note, isFav, isEm ->
                    viewModel.saveContact(id, name, phone, extraPhones, note, isFav, isEm)
                }
            )
        }
    }
}

@Composable
private fun MengiPremiumTopHeader(
    currentPage: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenOptions: () -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val pageTitle = when (currentPage) {
        0 -> stringResource(R.string.tab_keypad)
        1 -> stringResource(R.string.tab_recent)
        else -> stringResource(R.string.tab_contacts)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    letterSpacing = (-0.4).sp
                ),
                color = colorScheme.onBackground,
                modifier = Modifier.padding(start = 4.dp)
            )

            Surface(
                shape = OneUiSquircleShape,
                color = colorScheme.surface,
                shadowElevation = if (extendedColors.isDark) 0.dp else 2.dp,
                border = BorderStroke(0.9.dp, extendedColors.cardBorder)
            ) {
                IconButton(
                    onClick = onOpenOptions,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("header_right_options_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_open_options),
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Samsung One UI 8.5 Floating Pill Search Bar (Recents & Contacts)
        AnimatedVisibility(visible = currentPage != 0) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = colorScheme.surface,
                    shadowElevation = if (extendedColors.isDark) 0.dp else 2.dp,
                    border = BorderStroke(0.75.dp, extendedColors.cardBorder)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.search_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(28.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colorScheme.surface,
                            unfocusedContainerColor = colorScheme.surface,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_search_bar")
                    )
                }
            }
        }
    }
}
