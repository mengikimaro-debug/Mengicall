package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.core.AppUpdateState
import com.example.core.AuthorityActionType
import com.example.core.CallNotificationManager
import com.example.core.CryptoManager
import com.example.core.GitHubAppUpdater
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
import com.example.ui.components.MengiMotion
import com.example.ui.components.MengiRightOptionsPopup
import com.example.ui.components.MengiSlideBottomBar
import com.example.ui.components.NextGenSheetDragHandle
import com.example.ui.components.OneUiSquircleShape
import com.example.ui.components.OneUiSubScreenScaffold
import com.example.ui.components.SimPickerDialog
import com.example.ui.components.mengiPagerDepthTransition
import com.example.ui.components.nextGenAuroraBackdrop
import com.example.ui.components.nextGenPressScale
import com.example.ui.screens.AppUpdateScreenContent
import com.example.ui.screens.BackupRestoreSheetContent
import com.example.ui.screens.CallAnalyticsDashboardScreen
import com.example.ui.screens.CallerDetailTarget
import com.example.ui.screens.CallerHistoryDetailSheetContent
import com.example.ui.screens.CallerIdLookupScreenContent
import com.example.ui.screens.ContactEditorDialog
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.FavoritesSheetContent
import com.example.ui.screens.PremiumDialpadContent
import com.example.ui.screens.RecentScreen
import com.example.ui.screens.SettingsAndVaultSheetContent
import com.example.ui.theme.LocalMengiColors
import com.example.ui.theme.MengiCallTheme
import com.example.ui.theme.resolveEffectiveDarkTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MengiCallApp(
    viewModel: MengiCallViewModel,
    initialDialNumber: String? = null,
    openRecentsRequestToken: Long = 0L
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val allContacts by viewModel.allContacts.collectAsStateWithLifecycle()
    val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
    val emergencyContacts by viewModel.emergencyContacts.collectAsStateWithLifecycle()
    val favorites by viewModel.favoriteContacts.collectAsStateWithLifecycle()
    val recentConversations by viewModel.groupedRecentConversations.collectAsStateWithLifecycle()
    val recentFilter by viewModel.recentFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val dialInput by viewModel.dialInput.collectAsStateWithLifecycle()
    val dialMatches by viewModel.dialMatches.collectAsStateWithLifecycle()
    val dialCallLogMatches by viewModel.dialCallLogMatches.collectAsStateWithLifecycle()
    val simLines by viewModel.simLines.collectAsStateWithLifecycle()
    val messagingLinkStatus by viewModel.messagingLinkStatus.collectAsStateWithLifecycle()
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
    val needsAddGoogleAccount by viewModel.needsAddGoogleAccount.collectAsStateWithLifecycle()
    val allCombinedCalls by viewModel.allCombinedCallLogs.collectAsStateWithLifecycle()
    val callCountsByNormalizedPhone by viewModel.callCountsByNormalizedPhone.collectAsStateWithLifecycle()
    val whatsAppPresenceMap by viewModel.whatsAppPresenceMap.collectAsStateWithLifecycle()
    val analyticsRange by viewModel.analyticsRange.collectAsStateWithLifecycle()
    val callAnalytics by viewModel.callAnalytics.collectAsStateWithLifecycle()
    val activeDestination by viewModel.activeDestination.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val canInstallUpdates by viewModel.canInstallUpdates.collectAsStateWithLifecycle()
    val authoritySnapshot by viewModel.authoritySnapshot.collectAsStateWithLifecycle()
    val callerIdDirectory by viewModel.callerIdDirectory.collectAsStateWithLifecycle()
    val callerIdLookupQuery by viewModel.callerIdLookupQuery.collectAsStateWithLifecycle()
    val callerIdLookupResult by viewModel.callerIdLookupResult.collectAsStateWithLifecycle()
    val isCallerIdSearching by viewModel.isCallerIdSearching.collectAsStateWithLifecycle()
    val dialCallerIdMatch by viewModel.dialCallerIdMatch.collectAsStateWithLifecycle()
    val isDialCallerIdSearching by viewModel.isDialCallerIdSearching.collectAsStateWithLifecycle()
    val effectiveGithubRepo = remember(prefs.githubRepo) {
        GitHubAppUpdater.resolveEffectiveRepo(prefs.githubRepo)
    }
    val hasPendingUpdate = updateState is AppUpdateState.UpdateAvailable ||
        updateState is AppUpdateState.Downloading ||
        updateState is AppUpdateState.Verifying ||
        updateState is AppUpdateState.PermissionRequired ||
        updateState is AppUpdateState.Installing

    var showOptionsPopup by remember { mutableStateOf(false) }

    var activeCallerDetail by remember { mutableStateOf<CallerDetailTarget?>(null) }
    var activeConversationPopup by remember { mutableStateOf<CallerDetailTarget?>(null) }
    var showContactEditor by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactItem?>(null) }
    var editorPrefilledPhone by remember { mutableStateOf("") }
    var editorDefaultEmergency by remember { mutableStateOf(false) }
    var editorDefaultFavorite by remember { mutableStateOf(false) }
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
            runCatching { corePermissionsLauncher.launch(missing) }
        }
    }

    fun requestCoreTelecomPermissions() {
        val missing = AndroidAuthorityManager.getMissingRuntimePermissions(context)
        if (missing.isNotEmpty()) {
            val launched = runCatching { corePermissionsLauncher.launch(missing) }.isSuccess
            if (!launched) {
                AndroidAuthorityManager.openAppDetailsSettings(context)
            }
        } else {
            AndroidAuthorityManager.openAppDetailsSettings(context)
        }
    }

    fun invokeAuthorityAction(actionType: AuthorityActionType) {
        when (actionType) {
            AuthorityActionType.DEFAULT_DIALER_ROLE -> {
                val intent = CallSessionController.createDefaultDialerRequestIntent(context)
                val launched = if (intent != null) {
                    runCatching { roleRequestLauncher.launch(intent) }.isSuccess
                } else {
                    false
                }
                if (!launched) {
                    AndroidAuthorityManager.openDefaultAppsSettings(context)
                }
            }
            AuthorityActionType.CALL_SCREENING_ROLE -> {
                val intent = CallSessionController.createCallScreeningRequestIntent(context)
                val launched = if (intent != null) {
                    runCatching { roleRequestLauncher.launch(intent) }.isSuccess
                } else {
                    false
                }
                if (!launched) {
                    AndroidAuthorityManager.openDefaultAppsSettings(context)
                }
            }
            AuthorityActionType.RUNTIME_PERMISSIONS -> requestCoreTelecomPermissions()
            AuthorityActionType.FULL_SCREEN_INTENT -> AndroidAuthorityManager.openFullScreenIntentSettings(context)
            AuthorityActionType.DO_NOT_DISTURB_ACCESS -> AndroidAuthorityManager.openDoNotDisturbSettings(context)
            AuthorityActionType.BATTERY_UNRESTRICTED -> AndroidAuthorityManager.openBatteryUnrestrictedSettings(context)
            AuthorityActionType.NOTIFICATIONS_SETTINGS -> AndroidAuthorityManager.openAppNotificationsSettings(context)
        }
    }

    fun upgradeSystemAll() {
        viewModel.refreshDeviceData()
        viewModel.checkForAppUpdatesNow()
        val firstPending = authoritySnapshot.items.firstOrNull { !it.granted }
        if (firstPending != null) {
            invokeAuthorityAction(firstPending.actionType)
        } else {
            viewModel.showStatus("All MengiCall system services & authorities are active and upgraded")
        }
    }

    // Request Android OS system default dialer & runtime permissions (including notifications)
    // immediately via native Android system dialogs with zero opening splash delay.
    LaunchedEffect(activeCall) {
        if (activeCall == null && !hasRequestedSystemPermissions) {
            hasRequestedSystemPermissions = true
            val dialerIntent = if (!CallSessionController.isDefaultDialer(context)) {
                CallSessionController.createDefaultDialerRequestIntent(context)
                    ?.takeIf { intent ->
                        runCatching { intent.resolveActivity(context.packageManager) != null }
                            .getOrDefault(true)
                    }
            } else {
                null
            }
            val roleLaunched = if (dialerIntent != null) {
                runCatching { roleRequestLauncher.launch(dialerIntent) }.isSuccess
            } else {
                false
            }
            if (!roleLaunched) {
                val missing = AndroidAuthorityManager.getMissingRuntimePermissions(context)
                if (missing.isNotEmpty()) {
                    runCatching { corePermissionsLauncher.launch(missing) }
                }
            }
        }
    }

    // Silently reconnect previously authorized Google account for returning users (never interrupts calls)
    LaunchedEffect(Unit) {
        if (activeCall == null) {
            viewModel.trySilentGoogleSignIn(context)
        }
    }

    fun toggleOptionsPopup() {
        HapticVibrationManager.vibrateTabSlide(context)
        showOptionsPopup = !showOptionsPopup
    }

    // 3-Tab Samsung One UI 8.5 Pager: 0 = Keypad, 1 = Recents, 2 = Contacts
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    // Clear competing overlays immediately on incoming call
    LaunchedEffect(activeCall?.phase) {
        if (activeCall?.phase == CallPhase.INCOMING) {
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

    LaunchedEffect(openRecentsRequestToken) {
        if (openRecentsRequestToken > 0L) {
            showOptionsPopup = false
            viewModel.navigateBackToMain()
            viewModel.refreshDeviceData()
            CallNotificationManager.dismissMissedCallNotifications(context)
            pagerState.animateScrollToPage(1)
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
        if (pagerState.settledPage == 1) {
            CallNotificationManager.dismissMissedCallNotifications(context)
        }
    }

    val effectiveDarkTheme = resolveEffectiveDarkTheme(prefs.themeMode)

    MengiCallTheme(
        darkTheme = effectiveDarkTheme,
        dynamicSystemColors = prefs.useDynamicSystemColors
    ) {
        val solidModalScrim = if (effectiveDarkTheme) Color(0xFF07080B) else Color(0xFFE3E5EB)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isSubScreenOpen = activeDestination != AppDestination.MAIN
            val mainDepthScale by animateFloatAsState(
                targetValue = if (isSubScreenOpen) 0.935f else 1f,
                animationSpec = MengiMotion.heroSpring(),
                label = "main_spatial_depth_scale"
            )
            val mainDepthShiftX by animateFloatAsState(
                targetValue = if (isSubScreenOpen) -44f else 0f,
                animationSpec = MengiMotion.heroSpring(),
                label = "main_spatial_depth_shift"
            )
            val mainDepthAlpha by animateFloatAsState(
                targetValue = if (isSubScreenOpen) 0.62f else 1f,
                animationSpec = tween(220),
                label = "main_spatial_depth_alpha"
            )

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = mainDepthScale
                        scaleY = mainDepthScale
                        translationX = mainDepthShiftX
                        alpha = mainDepthAlpha
                    }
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
                    Column(modifier = Modifier.fillMaxWidth()) {
                        MengiPremiumTopHeader(
                            currentPage = pagerState.currentPage,
                            searchQuery = searchQuery,
                            isOptionsOpen = showOptionsPopup && activeDestination == AppDestination.MAIN,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onOpenOptions = { toggleOptionsPopup() }
                        )
                        LiveAutoUpdateStatusStrip(
                            updateState = updateState,
                            onOpenUpdates = { viewModel.navigateTo(AppDestination.UPDATES) },
                            onAllowInstallPermission = {
                                runCatching {
                                    context.startActivity(
                                        GitHubAppUpdater.createUnknownSourcesSettingsIntent(context)
                                    )
                                }.onFailure {
                                    AndroidAuthorityManager.openAppDetailsSettings(context)
                                }
                            }
                        )
                    }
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
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .mengiPagerDepthTransition(pageOffset)
                        ) {
                        when (page) {
                            0 -> PremiumDialpadContent(
                                dialInput = dialInput,
                                matches = dialMatches,
                                callLogMatches = dialCallLogMatches,
                                dialCallerIdMatch = dialCallerIdMatch,
                                isDialCallerIdSearching = isDialCallerIdSearching,
                                onLookupDialCallerId = viewModel::lookupDialInputCallerId,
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
                }

            // Right-Side Floating One UI 8.5 Pop View Options Menu
            MengiRightOptionsPopup(
                visible = showOptionsPopup && activeDestination == AppDestination.MAIN,
                preferences = prefs,
                favoritesCount = favorites.size,
                cloudUser = cloudUser,
                hasPendingUpdate = hasPendingUpdate,
                onDismiss = { showOptionsPopup = false },
                onOpenFavorites = { viewModel.navigateTo(AppDestination.FAVORITES) },
                onOpenCallerId = { viewModel.navigateTo(AppDestination.CALLER_ID) },
                onOpenAnalytics = { viewModel.navigateTo(AppDestination.ANALYTICS) },
                onOpenBackupHub = { viewModel.navigateTo(AppDestination.BACKUP) },
                onOpenUpdates = { viewModel.navigateTo(AppDestination.UPDATES) },
                onOpenSettings = { viewModel.navigateTo(AppDestination.SETTINGS) },
                onSelectSimMode = viewModel::setSimSelectionMode,
                onSelectThemeMode = viewModel::setThemeMode,
                onToggleVibration = viewModel::setVibrationEnabled
            )

            // Unified Expressive Spatial-Depth Spring Full-Screen Sub-Pages
            val subScreenEnter = slideInHorizontally(
                animationSpec = MengiMotion.heroSpring()
            ) { (it * 0.34f).toInt() } + scaleIn(
                initialScale = 0.93f,
                animationSpec = MengiMotion.heroSpring()
            ) + fadeIn(animationSpec = tween(220))
            val subScreenExit = slideOutHorizontally(
                animationSpec = tween(210)
            ) { (it * 0.28f).toInt() } + scaleOut(
                targetScale = 0.95f,
                animationSpec = tween(210)
            ) + fadeOut(animationSpec = tween(170))

            AnimatedVisibility(
                visible = activeDestination == AppDestination.SETTINGS,
                enter = subScreenEnter,
                exit = subScreenExit
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.settings_title),
                    onBack = viewModel::navigateBackToMain
                ) {
                    SettingsAndVaultSheetContent(
                        preferences = prefs,
                        blockedNumbers = blockedNumbers,
                        nowMillis = nowMillis,
                        onSelectThemeMode = viewModel::setThemeMode,
                        onToggleDynamicSystemColors = viewModel::setUseDynamicSystemColors,
                        onToggleAutoBlockUnknown = viewModel::setAutoBlockUnknown,
                        onToggleAutoBlockFiveCalls = viewModel::setAutoBlockFiveCallsEnabled,
                        onToggleScreenShield = viewModel::setScreenShieldEnabled,
                        onToggleHideSavedCallerNumber = viewModel::setHideSavedCallerNumberInCalls,
                        onToggleAutoCallerIdLookup = viewModel::setAutoCallerIdLookupEnabled,
                        onBlockManualNumber = { num -> viewModel.blockNumber(num) },
                        onUnblockNumber = viewModel::unblockNumber
                    )
                }
            }

            AnimatedVisibility(
                visible = activeDestination == AppDestination.BACKUP,
                enter = subScreenEnter,
                exit = subScreenExit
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
                        needsAddGoogleAccount = needsAddGoogleAccount,
                        onGoogleSignIn = { viewModel.signInWithGoogleForBackup(context) },
                        onSwitchGoogleAccount = { viewModel.switchGoogleAccountForBackup(context) },
                        onAddGoogleAccountOnDevice = { viewModel.openAddGoogleAccountOnDevice(context) },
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
                visible = activeDestination == AppDestination.UPDATES,
                enter = subScreenEnter,
                exit = subScreenExit
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.app_updates_title),
                    onBack = viewModel::navigateBackToMain
                ) {
                    AppUpdateScreenContent(
                        updateState = updateState,
                        autoUpdateEnabled = prefs.autoUpdateEnabled,
                        effectiveRepo = effectiveGithubRepo,
                        canInstallPackages = canInstallUpdates,
                        authoritySnapshot = authoritySnapshot,
                        onToggleAutoUpdate = viewModel::setAutoUpdateEnabled,
                        onSaveGithubRepo = viewModel::saveGithubRepoAndCheck,
                        onCheckNow = viewModel::checkForAppUpdatesNow,
                        onInstallReleaseNow = viewModel::installReleaseNow,
                        onRequestInstallPermission = {
                            runCatching {
                                context.startActivity(
                                    GitHubAppUpdater.createUnknownSourcesSettingsIntent(context)
                                )
                            }.onFailure {
                                AndroidAuthorityManager.openAppDetailsSettings(context)
                            }
                        },
                        onUpgradeSystemAll = ::upgradeSystemAll,
                        onInvokeAuthorityAction = ::invokeAuthorityAction
                    )
                }
            }

            AnimatedVisibility(
                visible = activeDestination == AppDestination.FAVORITES,
                enter = subScreenEnter,
                exit = subScreenExit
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

            AnimatedVisibility(
                visible = activeDestination == AppDestination.CALLER_ID,
                enter = subScreenEnter,
                exit = subScreenExit
            ) {
                OneUiSubScreenScaffold(
                    title = stringResource(R.string.caller_id_title),
                    onBack = viewModel::navigateBackToMain
                ) {
                    CallerIdLookupScreenContent(
                        query = callerIdLookupQuery,
                        lookupResult = callerIdLookupResult,
                        isSearching = isCallerIdSearching,
                        isAuthBusy = isBackupBusy,
                        authStatusMessage = lastBackupMessage,
                        needsAddGoogleAccount = needsAddGoogleAccount,
                        autoCallerIdEnabled = prefs.autoCallerIdLookupEnabled,
                        cloudUser = cloudUser,
                        knownCallers = callerIdDirectory,
                        onQueryChange = viewModel::updateCallerIdLookupQuery,
                        onSearchNumber = { num -> viewModel.lookupPhoneNumberCallerId(num) },
                        onToggleAutoCallerId = viewModel::setAutoCallerIdLookupEnabled,
                        onSignInGoogle = { viewModel.signInWithGoogleForBackup(context) },
                        onSwitchGoogleAccount = { viewModel.switchGoogleAccountForBackup(context) },
                        onAddGoogleAccountOnDevice = { viewModel.openAddGoogleAccountOnDevice(context) },
                        onIdentifyCaller = { phone, name, cat, spam ->
                            viewModel.identifyUnknownCaller(phone, name, cat, spam)
                        },
                        onCallNumber = { phone, name ->
                            viewModel.navigateBackToMain()
                            viewModel.initiateCall(phone, name)
                        },
                        onMessageNumber = { phone ->
                            viewModel.openSystemSmsDirectly(
                                phoneNumber = phone,
                                launchContext = context
                            )
                        },
                        onSaveAsContact = { phone ->
                            editingContact = null
                            editorPrefilledPhone = phone
                            editorDefaultEmergency = false
                            editorDefaultFavorite = false
                            showContactEditor = true
                        }
                    )
                }
            }

            // Full-Screen Call History Analytics Dashboard
            AnimatedVisibility(
                visible = activeDestination == AppDestination.ANALYTICS,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) { it / 5 } + scaleIn(initialScale = 0.96f) + fadeIn(tween(200)),
                exit = slideOutVertically(animationSpec = tween(190)) { it / 5 } + scaleOut(targetScale = 0.97f) + fadeOut(tween(160))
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

            // Zero opening splash animation — MengiCall opens directly into the Phone workspace.

            // Enrich activeCall with live matched contact names + Multi-Layer Caller ID directory
            val resolvedActiveCall = remember(activeCall, allContacts, callerIdDirectory) {
                activeCall?.let { rawSession ->
                    val contactMap = buildMap {
                        allContacts.forEach { c ->
                            val k1 = CryptoManager.normalizePhone(c.phoneNumber)
                            if (k1.isNotBlank() && c.name.isNotBlank()) put(k1, c.name)
                            c.extraPhoneNumbers.forEach { extra ->
                                val k2 = CryptoManager.normalizePhone(extra)
                                if (k2.isNotBlank() && c.name.isNotBlank()) put(k2, c.name)
                            }
                        }
                    }
                    val primaryNorm = CryptoManager.normalizePhone(rawSession.phoneNumber)
                    val savedPrimaryName = if (!rawSession.isConferenceActive && primaryNorm.isNotBlank()) {
                        contactMap[primaryNorm]
                    } else null
                    val callerIdMeta = if (savedPrimaryName == null && !rawSession.isConferenceActive && primaryNorm.isNotBlank()) {
                        callerIdDirectory[primaryNorm]
                    } else null
                    val isSaved = savedPrimaryName != null || rawSession.isSavedContact
                    val matchedPrimaryName = if (!rawSession.isConferenceActive && primaryNorm.isNotBlank()) {
                        savedPrimaryName
                            ?: callerIdMeta?.takeIf { it.hasIdentifiedName }?.displayName
                            ?: rawSession.callerName.takeIf {
                                it.isNotBlank() && CryptoManager.normalizePhone(it) != primaryNorm
                            }
                            ?: rawSession.phoneNumber
                    } else {
                        rawSession.callerName
                    }
                    val resolvedBadge = when {
                        isSaved -> ""
                        callerIdMeta?.isSpam == true || rawSession.isSpamCaller -> "Spam / Scam"
                        callerIdMeta?.hasIdentifiedName == true -> callerIdMeta.source.badgeLabel
                        else -> rawSession.callerIdBadge
                    }
                    val resolvedCarrier = when {
                        isSaved -> ""
                        !callerIdMeta?.carrierOrRegion.isNullOrBlank() -> callerIdMeta!!.carrierOrRegion
                        else -> rawSession.callerCarrierRegion
                    }
                    val enrichedParticipants = rawSession.participants.map { p ->
                        val pNorm = CryptoManager.normalizePhone(p.phoneNumber)
                        val pName = if (pNorm.isNotBlank()) {
                            contactMap[pNorm]
                                ?: callerIdDirectory[pNorm]?.takeIf { it.hasIdentifiedName }?.displayName
                                ?: p.displayName.takeIf {
                                    it.isNotBlank() && CryptoManager.normalizePhone(it) != pNorm
                                }
                                ?: p.phoneNumber
                        } else {
                            p.displayName
                        }
                        p.copy(displayName = pName)
                    }
                    rawSession.copy(
                        callerName = matchedPrimaryName,
                        participants = enrichedParticipants,
                        isSavedContact = isSaved,
                        callerIdBadge = resolvedBadge,
                        callerCarrierRegion = resolvedCarrier,
                        isSpamCaller = !isSaved && (callerIdMeta?.isSpam == true || rawSession.isSpamCaller)
                    )
                }
            }

            // Floating In-App Pop-up Call Card (when call is in POPUP mode while inside MengiCall)
            AnimatedVisibility(
                visible = resolvedActiveCall != null && resolvedActiveCall.displayMode == CallDisplayMode.POPUP,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) { -it } + fadeIn(tween(180)),
                exit = slideOutVertically(animationSpec = tween(160)) { -it } + fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(58f)
            ) {
                resolvedActiveCall?.let { session ->
                    com.example.ui.components.PopupCallOverlayCard(
                        session = session,
                        hideSavedNumberOnCall = prefs.hideSavedCallerNumberInCalls,
                        onAnswerPopup = { CallSessionController.answerCall(context, keepPopupIfPopup = true) },
                        onHangUp = { CallSessionController.endOrRejectCall(context) },
                        onToggleMute = { CallSessionController.toggleMute(context) },
                        onToggleSpeaker = { CallSessionController.toggleSpeaker(context) },
                        onToggleHold = { CallSessionController.toggleHold(context) },
                        onSilenceRinger = { CallSessionController.silenceRinger(context) },
                        onQuickMessage = {
                            CallSessionController.silenceRinger(context)
                            viewModel.openSystemSmsDirectly(
                                phoneNumber = session.phoneNumber,
                                launchContext = context
                            )
                        },
                        onExpand = { CallSessionController.expandToFullScreen(context) }
                    )
                }
            }

            // Full-Screen Premium In-Call Overlay (lockscreen incoming, outgoing, or expanded from pop-up)
            AnimatedVisibility(
                visible = resolvedActiveCall != null && resolvedActiveCall.displayMode == CallDisplayMode.FULLSCREEN,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.zIndex(60f)
            ) {
                resolvedActiveCall?.let { session ->
                    FullScreenCallOverlay(
                        session = session,
                        contacts = allContacts,
                        hideSavedNumberOnCall = prefs.hideSavedCallerNumberInCalls,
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
                            runCatching { readContactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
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
            val convCallerIdMatch = if (matchedContact == null) callerIdDirectory[targetNormalized] else null

            CallConversationPopupDialog(
                target = convTarget,
                matchedContact = matchedContact,
                callHistory = callerHistory,
                blockedEntry = blockedEntry,
                simLines = simLines,
                whatsAppPresence = convWhatsAppPresence,
                callerIdMatch = convCallerIdMatch,
                isLookingUpCallerId = isCallerIdSearching,
                onLookupCallerId = { phone -> viewModel.lookupPhoneNumberCallerId(phone) },
                onIdentifyCaller = { phone, name, category, markAsSpam ->
                    viewModel.identifyUnknownCaller(phone, name, category, markAsSpam)
                },
                onCallNumber = { phone, name, slot ->
                    viewModel.initiateCall(phone, name, explicitSimSlot = slot)
                },
                onOpenMessage = { phone, _ ->
                    activeConversationPopup = null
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
                        activeCallerDetail = null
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
    isOptionsOpen: Boolean,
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
    val optionsIconRotation by animateFloatAsState(
        targetValue = if (isOptionsOpen) 90f else 0f,
        animationSpec = MengiMotion.elasticSpring(),
        label = "options_btn_rotation"
    )
    val optionsBgColor by animateColorAsState(
        targetValue = if (isOptionsOpen) colorScheme.primaryContainer else colorScheme.surface,
        animationSpec = tween(200),
        label = "options_btn_bg"
    )
    val optionsIconTint by animateColorAsState(
        targetValue = if (isOptionsOpen) colorScheme.onPrimaryContainer else colorScheme.onSurface,
        animationSpec = tween(200),
        label = "options_btn_tint"
    )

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
            AnimatedContent(
                targetState = pageTitle,
                transitionSpec = {
                    (slideInVertically(
                        animationSpec = MengiMotion.spatialSpring()
                    ) { it / 2 } + scaleIn(
                        initialScale = 0.92f,
                        animationSpec = MengiMotion.spatialSpring()
                    ) + fadeIn(tween(210))) togetherWith
                        (slideOutVertically(tween(150)) { -it / 2 } + scaleOut(
                            targetScale = 0.94f,
                            animationSpec = tween(150)
                        ) + fadeOut(tween(130)))
                },
                label = "header_page_title"
            ) { animatedTitle ->
                Text(
                    text = animatedTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = colorScheme.onBackground,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            Surface(
                modifier = Modifier
                    .clip(OneUiSquircleShape)
                    .nextGenPressScale(pressedScale = 0.88f, onClick = onOpenOptions)
                    .testTag("header_right_options_btn"),
                shape = OneUiSquircleShape,
                color = optionsBgColor,
                shadowElevation = 0.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isOptionsOpen) colorScheme.primary else extendedColors.cardBorder
                )
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_open_options),
                        tint = optionsIconTint,
                        modifier = Modifier
                            .size(23.dp)
                            .graphicsLayer { rotationZ = optionsIconRotation }
                    )
                }
            }
        }

        // Kinetic Floating Pill Search Bar (Recents & Contacts)
        AnimatedVisibility(
            visible = currentPage != 0,
            enter = expandVertically(
                animationSpec = MengiMotion.spatialSpring()
            ) + scaleIn(
                initialScale = 0.94f,
                animationSpec = MengiMotion.spatialSpring()
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = tween(170)
            ) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(150)
            ) + fadeOut(tween(140))
        ) {
            Column {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = BorderStroke(1.dp, extendedColors.cardBorder)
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

@Composable
private fun LiveAutoUpdateStatusStrip(
    updateState: AppUpdateState,
    onOpenUpdates: () -> Unit,
    onAllowInstallPermission: () -> Unit
) {
    val label = when (updateState) {
        is AppUpdateState.Downloading -> "Downloading ${updateState.release.tagName}"
        is AppUpdateState.Verifying -> "Verifying ${updateState.release.tagName}..."
        is AppUpdateState.Installing -> "Installing ${updateState.release.tagName}..."
        is AppUpdateState.PermissionRequired -> "Allow auto-install for ${updateState.release.tagName}"
        is AppUpdateState.UpdateAvailable -> "New update ${updateState.release.tagName} ready"
        else -> null
    }

    val extendedColors = LocalMengiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val accent = when (updateState) {
        is AppUpdateState.PermissionRequired -> colorScheme.tertiary
        else -> extendedColors.messageIconBlue
    }

    val badgeText = when (updateState) {
        is AppUpdateState.Downloading -> "${updateState.progressPercent}%"
        is AppUpdateState.PermissionRequired -> "Allow"
        is AppUpdateState.UpdateAvailable -> "Update"
        is AppUpdateState.Verifying -> "Verify"
        is AppUpdateState.Installing -> "Install"
        else -> ""
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (updateState as? AppUpdateState.Downloading)
            ?.let { (it.progressPercent / 100f).coerceIn(0f, 1f) } ?: 0f,
        animationSpec = MengiMotion.spatialSpring(),
        label = "strip_update_progress"
    )

    AnimatedVisibility(
        visible = label != null,
        enter = expandVertically(MengiMotion.spatialSpring()) + fadeIn(tween(220)),
        exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
    ) {
        if (label != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .nextGenPressScale {
                        if (updateState is AppUpdateState.PermissionRequired) {
                            onAllowInstallPermission()
                        } else {
                            onOpenUpdates()
                        }
                    }
                    .testTag("live_auto_update_strip"),
                shape = RoundedCornerShape(20.dp),
                color = colorScheme.surface,
                shadowElevation = if (extendedColors.isDark) 4.dp else 2.dp,
                border = BorderStroke(1.dp, accent.copy(alpha = if (extendedColors.isDark) 0.40f else 0.28f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(accent.copy(alpha = if (extendedColors.isDark) 0.22f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = stringResource(R.string.app_updates_title),
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        if (badgeText.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = accent.copy(alpha = if (extendedColors.isDark) 0.22f else 0.14f)
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    if (updateState is AppUpdateState.Downloading) {
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f)
                        )
                    } else if (updateState is AppUpdateState.Verifying || updateState is AppUpdateState.Installing) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f)
                        )
                    }
                }
            }
        }
    }
}
