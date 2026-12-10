package com.hmashik.nexacloud.ui.navigation

import android.app.Activity
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import com.hmashik.nexacloud.ui.components.NexaChiselIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.hmashik.nexacloud.data.local.PreferencesDataStore
import com.hmashik.nexacloud.data.repository.TransferRepository
import com.hmashik.nexacloud.domain.model.CloudFile
import com.hmashik.nexacloud.domain.model.SyncState
import com.hmashik.nexacloud.domain.model.TransferStatus
import com.hmashik.nexacloud.domain.model.UserPreferences
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthManager
import com.hmashik.nexacloud.firebase.auth.FirebaseAuthUiState
import com.hmashik.nexacloud.firebase.sync.SyncRepository
import com.hmashik.nexacloud.telegram.auth.TelegramAuthManager
import com.hmashik.nexacloud.telegram.auth.TelegramAuthStep
import com.hmashik.nexacloud.ui.components.ConfirmExitDialog
import com.hmashik.nexacloud.ui.components.FloatingBottomNavBar
import com.hmashik.nexacloud.ui.components.LocalBackdropBlurController
import com.hmashik.nexacloud.ui.components.NexaErrorBanner
import com.hmashik.nexacloud.ui.components.NexaFeedbackController
import com.hmashik.nexacloud.ui.components.NexaFeedbackOverlay
import com.hmashik.nexacloud.ui.components.NexaGlassCard
import com.hmashik.nexacloud.ui.components.TelegramCloudNavIcon
import com.hmashik.nexacloud.ui.i18n.LocalAppStrings
import com.hmashik.nexacloud.ui.screens.auth.FirebaseAuthScreen
import com.hmashik.nexacloud.ui.screens.auth.NexaSplashScreen
import com.hmashik.nexacloud.ui.screens.auth.OnboardingScreen
import com.hmashik.nexacloud.ui.screens.auth.TelegramAuthScreen
import com.hmashik.nexacloud.ui.screens.files.DeviceMediaLibraryScreen
import com.hmashik.nexacloud.ui.screens.files.FilesScreen
import com.hmashik.nexacloud.ui.screens.files.MediaUploadBrowserScreen
import com.hmashik.nexacloud.ui.screens.home.HomeScreen
import com.hmashik.nexacloud.ui.screens.search.SearchScreen
import com.hmashik.nexacloud.domain.model.AppUiStyle
import com.hmashik.nexacloud.ui.components.Material3BottomNavBar
import com.hmashik.nexacloud.ui.screens.settings.AppUiStyleSettingsScreen
import com.hmashik.nexacloud.ui.screens.settings.SettingsScreen
import com.hmashik.nexacloud.ui.screens.settings.TelegramStorageDestinationScreen
import com.hmashik.nexacloud.ui.theme.LocalAppUiStyle
import com.hmashik.nexacloud.ui.screens.telegram.CloudGalleryScreen
import com.hmashik.nexacloud.ui.screens.telegram.LinkedChatBrowserScreen
import com.hmashik.nexacloud.ui.screens.telegram.PrivateVaultScreen
import com.hmashik.nexacloud.ui.screens.telegram.TelegramScreen
import com.hmashik.nexacloud.ui.screens.tools.ActivityTimelineScreen
import com.hmashik.nexacloud.ui.screens.tools.ApkManagerScreen
import com.hmashik.nexacloud.ui.screens.tools.AppStorageManagerScreen
import com.hmashik.nexacloud.ui.screens.tools.AutomationRulesScreen
import com.hmashik.nexacloud.ui.screens.tools.CloudReconciliationScreen
import com.hmashik.nexacloud.ui.screens.tools.DocumentScannerScreen
import com.hmashik.nexacloud.ui.screens.tools.DuplicateFinderScreen
import com.hmashik.nexacloud.ui.screens.tools.HiddenFilesScreen
import com.hmashik.nexacloud.ui.screens.tools.LargeFilesScreen
import com.hmashik.nexacloud.ui.screens.tools.RecentFilesScreen
import com.hmashik.nexacloud.ui.screens.tools.RecycleBinScreen
import com.hmashik.nexacloud.ui.screens.tools.SecurityAndBackupScreen
import com.hmashik.nexacloud.ui.screens.tools.SmartCategoriesScreen
import com.hmashik.nexacloud.ui.screens.tools.StorageAnalyzerScreen
import com.hmashik.nexacloud.ui.screens.tools.ToolsHubScreen
import com.hmashik.nexacloud.ui.screens.tools.TransfersScreen
import com.hmashik.nexacloud.ui.screens.tools.ZipToolsScreen
import com.hmashik.nexacloud.ui.screens.people.PeopleAlbumDetailScreen
import com.hmashik.nexacloud.ui.screens.people.PeopleAlbumsScreen
import com.hmashik.nexacloud.ui.screens.viewer.ImageViewerEditorScreen
import com.hmashik.nexacloud.ui.screens.viewer.InAppFileViewerScreen
import com.hmashik.nexacloud.ui.theme.LocalAnimationsEnabled
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val telegramAuthManager: TelegramAuthManager,
    private val firebaseAuthManager: FirebaseAuthManager,
    private val preferencesDataStore: PreferencesDataStore,
    syncRepository: SyncRepository,
    transferRepository: TransferRepository,
    val feedbackController: NexaFeedbackController
) : ViewModel() {

    private val _splashCompleted = MutableStateFlow(false)
    val splashCompleted: StateFlow<Boolean> = _splashCompleted.asStateFlow()

    private val _openTelegramAuthOnEnter = MutableStateFlow(false)
    val openTelegramAuthOnEnter: StateFlow<Boolean> = _openTelegramAuthOnEnter.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(false)
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private var lastBackgroundedAtMs: Long = 0L
    private var isBiometricPromptRunning: Boolean = false
    private var previousSyncState: SyncState? = null

    init {
        telegramAuthManager.start()
        viewModelScope.launch {
            delay(380L)
            _splashCompleted.value = true
        }
        viewModelScope.launch {
            syncRepository.syncState.collect { current ->
                val prev = previousSyncState
                previousSyncState = current
                if (prev != null) {
                    if (prev != SyncState.OFFLINE && current == SyncState.OFFLINE) {
                        feedbackController.showNetworkToast("You're offline. Changes will sync when reconnected.")
                    } else if (prev == SyncState.OFFLINE && (current == SyncState.SYNCING || current == SyncState.SYNCED)) {
                        feedbackController.showNetworkToast("Back online. Syncing metadata…")
                    }
                }
            }
        }
    }

    val telegramAuthStep: StateFlow<TelegramAuthStep> = telegramAuthManager.authStep

    val preferences: StateFlow<UserPreferences> = preferencesDataStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val isFirebaseConnected: StateFlow<Boolean> = firebaseAuthManager.authStateFlow
        .let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { emit(it is FirebaseAuthUiState.Authenticated) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), firebaseAuthManager.currentUid != null)
        }

    val isDeviceRevoked: StateFlow<Boolean> = syncRepository.isDeviceRevoked

    val activeTransferCount: StateFlow<Int> = transferRepository.observeActiveTransferCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setBiometricPromptRunning(running: Boolean) {
        isBiometricPromptRunning = running
    }

    fun markAppUnlocked() {
        lastBackgroundedAtMs = 0L
        _isAppUnlocked.value = true
    }

    fun onAppBackgrounded() {
        if (!isBiometricPromptRunning && _isAppUnlocked.value) {
            lastBackgroundedAtMs = SystemClock.elapsedRealtime()
        }
    }

    fun evaluateAutoLockOnForeground() {
        val bgTime = lastBackgroundedAtMs
        if (isBiometricPromptRunning || bgTime == 0L) return
        lastBackgroundedAtMs = 0L
        viewModelScope.launch {
            val realPrefs = preferencesDataStore.preferencesFlow.first()
            if (!realPrefs.biometricLockEnabled) {
                _isAppUnlocked.value = true
                return@launch
            }
            val elapsedMs = SystemClock.elapsedRealtime() - bgTime
            val thresholdMs = realPrefs.appLockTimeoutSeconds.coerceAtLeast(0L) * 1000L
            if (elapsedMs >= thresholdMs) {
                _isAppUnlocked.value = false
            }
        }
    }

    fun setOpenTelegramAuthOnEnter(open: Boolean) {
        _openTelegramAuthOnEnter.value = open
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { preferencesDataStore.setLanguageCode(code) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesDataStore.setOnboardingCompleted(true) }
    }

    fun dismissGmailSuggestion() {
        viewModelScope.launch { preferencesDataStore.setGmailSuggestionDismissed(true) }
    }

    fun signOutFirebase() {
        viewModelScope.launch {
            firebaseAuthManager.signOut()
        }
    }
}

private enum class RootFlowStage {
    SPLASH,
    ONBOARDING,
    MAIN
}

private data class TopLevelTab(
    val id: String,
    val route: AppRoute,
    val label: String,
    val icon: ImageVector,
    val filledIcon: ImageVector,
    val testTag: String,
    val matchesDestination: (NavDestination?) -> Boolean
)

@Composable
fun NexaCloudRootShell(
    appViewModel: AppViewModel
) {
    val telegramStep by appViewModel.telegramAuthStep.collectAsStateWithLifecycle()
    val prefs by appViewModel.preferences.collectAsStateWithLifecycle()
    val isFirebaseConnected by appViewModel.isFirebaseConnected.collectAsStateWithLifecycle()
    val isDeviceRevoked by appViewModel.isDeviceRevoked.collectAsStateWithLifecycle()
    val splashMinElapsed by appViewModel.splashCompleted.collectAsStateWithLifecycle()
    val openTelegramAuthOnEnter by appViewModel.openTelegramAuthOnEnter.collectAsStateWithLifecycle()

    val stage = when {
        !splashMinElapsed -> RootFlowStage.SPLASH
        !prefs.onboardingCompleted -> RootFlowStage.ONBOARDING
        else -> RootFlowStage.MAIN
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                fadeIn(animationSpec = tween(280)) togetherWith fadeOut(animationSpec = tween(220))
            },
            label = "root_flow_stage"
        ) { currentStage ->
            when (currentStage) {
                RootFlowStage.SPLASH -> {
                    NexaSplashScreen()
                }

                RootFlowStage.ONBOARDING -> {
                    OnboardingScreen(
                        selectedLanguageCode = prefs.languageCode,
                        onSelectLanguage = { appViewModel.setLanguageCode(it) },
                        onFinishExploreOffline = {
                            appViewModel.setOpenTelegramAuthOnEnter(false)
                            appViewModel.completeOnboarding()
                        },
                        onFinishConnectTelegram = {
                            appViewModel.setOpenTelegramAuthOnEnter(telegramStep !is TelegramAuthStep.Ready)
                            appViewModel.completeOnboarding()
                        }
                    )
                }

                RootFlowStage.MAIN -> {
                    val tgConnected = telegramStep is TelegramAuthStep.Ready
                    val showGmailBanner = tgConnected && !isFirebaseConnected && !prefs.gmailSuggestionDismissed
                    AuthenticatedMainHost(
                        isTelegramConnected = tgConnected,
                        isDeviceRevoked = isDeviceRevoked,
                        showGmailLinkSuggestion = showGmailBanner,
                        openTelegramAuthInitially = openTelegramAuthOnEnter,
                        onConsumedInitialAuth = { appViewModel.setOpenTelegramAuthOnEnter(false) },
                        onDismissGmailSuggestion = { appViewModel.dismissGmailSuggestion() },
                        onSignOutFirebase = { appViewModel.signOutFirebase() }
                    )
                }
            }
        }

        NexaFeedbackOverlay(controller = appViewModel.feedbackController)
    }
}

@Composable
private fun AuthenticatedMainHost(
    isTelegramConnected: Boolean,
    isDeviceRevoked: Boolean,
    showGmailLinkSuggestion: Boolean,
    openTelegramAuthInitially: Boolean,
    onConsumedInitialAuth: () -> Unit,
    onDismissGmailSuggestion: () -> Unit,
    onSignOutFirebase: () -> Unit
) {
    val navController = rememberNavController()
    val strings = LocalAppStrings.current
    LaunchedEffect(openTelegramAuthInitially) {
        if (openTelegramAuthInitially) {
            onConsumedInitialAuth()
            navController.navigate(AppRoute.TelegramAuth)
        }
    }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val blurController = LocalBackdropBlurController.current
    val isBackdropBlurred = blurController?.isBlurred == true
    val animationsEnabled = LocalAnimationsEnabled.current

    val topLevelTabs = listOf(
        TopLevelTab(
            id = "home",
            route = AppRoute.Home,
            label = strings.navHome,
            icon = NexaChiselIcons.House,
            filledIcon = NexaChiselIcons.HouseFilled,
            testTag = "nav_home",
            matchesDestination = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.Home>() } == true }
        ),
        TopLevelTab(
            id = "files",
            route = AppRoute.Files(),
            label = strings.navFiles,
            icon = NexaChiselIcons.Folder,
            filledIcon = NexaChiselIcons.FolderFilled,
            testTag = "nav_files",
            matchesDestination = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.Files>() } == true }
        ),
        TopLevelTab(
            id = "cloud",
            route = AppRoute.Telegram(),
            label = strings.navCloud,
            icon = Icons.AutoMirrored.Outlined.Send,
            filledIcon = Icons.AutoMirrored.Outlined.Send,
            testTag = "nav_telegram",
            matchesDestination = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.Telegram>() } == true }
        ),
        TopLevelTab(
            id = "search",
            route = AppRoute.Search(),
            label = strings.navSearch,
            icon = NexaChiselIcons.Search,
            filledIcon = NexaChiselIcons.SearchFilled,
            testTag = "nav_search",
            matchesDestination = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.Search>() } == true }
        ),
        TopLevelTab(
            id = "tools",
            route = AppRoute.ToolsHub,
            label = strings.navTools,
            icon = NexaChiselIcons.GridTools,
            filledIcon = NexaChiselIcons.GridToolsFilled,
            testTag = "nav_tools",
            matchesDestination = { dest -> dest?.hierarchy?.any { it.hasRoute<AppRoute.ToolsHub>() } == true }
        )
    )

    val activeTab = topLevelTabs.firstOrNull { it.matchesDestination(currentDestination) }
    val isTopLevelRoute = activeTab != null

    fun navigateTopLevel(route: AppRoute, preserveTabState: Boolean = true) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = preserveTabState
        }
    }

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isBackdropBlurred) {
        Modifier.blur(18.dp)
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().then(blurModifier)) {
            val useNavigationRail = maxWidth >= 600.dp

            if (useNavigationRail) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isTopLevelRoute) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            topLevelTabs.forEach { tab ->
                                val selected = activeTab?.id == tab.id
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route, preserveTabState = true) },
                                    icon = {
                                        if (tab.id == "cloud") {
                                            TelegramCloudNavIcon(
                                                selected = selected,
                                                tint = LocalContentColor.current,
                                                modifier = Modifier.size(23.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.filledIcon else tab.icon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (isDeviceRevoked) {
                            RevokedDeviceBanner(onSignOut = onSignOutFirebase)
                        } else if (showGmailLinkSuggestion) {
                            GmailLinkSuggestionBanner(
                                onConnectGmail = {
                                    onDismissGmailSuggestion()
                                    navController.navigate(AppRoute.Settings)
                                },
                                onDismiss = onDismissGmailSuggestion
                            )
                        }
                        NexaNavHostContent(
                            navController = navController,
                            onNavigateTopLevel = { r -> navigateTopLevel(r, preserveTabState = false) },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (isDeviceRevoked) {
                            RevokedDeviceBanner(onSignOut = onSignOutFirebase)
                        } else if (showGmailLinkSuggestion) {
                            GmailLinkSuggestionBanner(
                                onConnectGmail = {
                                    onDismissGmailSuggestion()
                                    navController.navigate(AppRoute.Settings)
                                },
                                onDismiss = onDismissGmailSuggestion
                            )
                        }
                        NexaNavHostContent(
                            navController = navController,
                            onNavigateTopLevel = { r -> navigateTopLevel(r, preserveTabState = false) },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }

                    AnimatedVisibility(
                        visible = isTopLevelRoute,
                        enter = if (animationsEnabled) {
                            slideInVertically(initialOffsetY = { it }) + fadeIn()
                        } else {
                            fadeIn(tween(0))
                        },
                        exit = if (animationsEnabled) {
                            slideOutVertically(targetOffsetY = { it }) + fadeOut()
                        } else {
                            fadeOut(tween(0))
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        val currentAppUiStyle = LocalAppUiStyle.current
                        if (currentAppUiStyle == AppUiStyle.MATERIAL_3) {
                            Material3BottomNavBar(
                                selectedTabId = activeTab?.id ?: "home",
                                onSelectTab = { tabId ->
                                    val tab = topLevelTabs.firstOrNull { it.id == tabId } ?: return@Material3BottomNavBar
                                    navigateTopLevel(tab.route, preserveTabState = true)
                                }
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.36f),
                                                MaterialTheme.colorScheme.background.copy(alpha = 0.68f)
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                FloatingBottomNavBar(
                                    selectedTabId = activeTab?.id ?: "home",
                                    isTelegramConnected = isTelegramConnected,
                                    onSelectTab = { tabId ->
                                        val tab = topLevelTabs.firstOrNull { it.id == tabId } ?: return@FloatingBottomNavBar
                                        navigateTopLevel(tab.route, preserveTabState = true)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isBackdropBlurred) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.14f))
            )
        }
    }
}

@Composable
private fun RevokedDeviceBanner(onSignOut: () -> Unit) {
    val strings = LocalAppStrings.current
    NexaErrorBanner(
        message = strings.connectGmailSubtitle,
        actionLabel = strings.cancelLabel,
        onAction = onSignOut,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun GmailLinkSuggestionBanner(
    onConnectGmail: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    NexaGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        elevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.gmailSyncSection,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = strings.connectGmailSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(strings.notNow)
            }
            androidx.compose.material3.Button(onClick = onConnectGmail) {
                Text(strings.continueLabel)
            }
        }
    }
}

@Composable
private fun NexaNavHostContent(
    navController: androidx.navigation.NavHostController,
    onNavigateTopLevel: (AppRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showExitDialog by remember { mutableStateOf(false) }

    val openInAppViewer: (String, String, String, String) -> Unit = { filePath, title, mimeType, cloudFileUuid ->
        navController.navigate(AppRoute.InAppFileViewer(filePath, title, mimeType, cloudFileUuid))
    }
    val openImageViewer: (String, String, String) -> Unit = { filePath, title, cloudFileUuid ->
        navController.navigate(AppRoute.ImageViewer(filePath, title, cloudFileUuid))
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Home,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(220)) + slideInHorizontally(tween(220)) { it / 18 }
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(220)) + slideInHorizontally(tween(220)) { -it / 18 }
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(180))
        }
    ) {
        composable<AppRoute.Home> {
            BackHandler {
                showExitDialog = true
            }
            HomeScreen(
                onOpenSettings = { navController.navigate(AppRoute.Settings) },
                onOpenSearch = { filter ->
                    onNavigateTopLevel(AppRoute.Search(initialFilter = filter))
                },
                onOpenCloudFolder = { folderId ->
                    onNavigateTopLevel(AppRoute.Telegram(folderId = folderId))
                },
                onOpenPrivateVault = { navController.navigate(AppRoute.PrivateVault) },
                onOpenDeviceLibrary = { mode ->
                    navController.navigate(AppRoute.DeviceMediaLibrary(mode = mode))
                },
                onOpenStorageAnalyzer = { navController.navigate(AppRoute.StorageAnalyzer) },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer,
                onOpenMediaUploadBrowser = { targetFolderId ->
                    navController.navigate(AppRoute.MediaUploadBrowser(targetFolderId = targetFolderId))
                },
                onOpenTransfers = { navController.navigate(AppRoute.Transfers) },
                onOpenPeopleAlbums = { navController.navigate(AppRoute.PeopleAlbums) },
                onOpenPeopleAlbumDetail = { albumId ->
                    navController.navigate(AppRoute.PeopleAlbumDetail(albumId = albumId))
                }
            )
        }

        composable<AppRoute.Files> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.Files>()
            FilesScreen(
                initialPath = args.initialPath,
                onOpenSearch = { onNavigateTopLevel(AppRoute.Search()) },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer,
                onOpenTransfers = { navController.navigate(AppRoute.Transfers) }
            )
        }

        composable<AppRoute.Telegram> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.Telegram>()
            TelegramScreen(
                initialFolderId = args.folderId,
                onOpenAuth = { navController.navigate(AppRoute.TelegramAuth) },
                onOpenSearch = { cloudOnly ->
                    onNavigateTopLevel(AppRoute.Search(cloudOnly = cloudOnly))
                },
                onOpenCloudGallery = { navController.navigate(AppRoute.CloudGallery) },
                onOpenPrivateVault = { navController.navigate(AppRoute.PrivateVault) },
                onOpenTransfers = { navController.navigate(AppRoute.Transfers) },
                onOpenDocumentScanner = { navController.navigate(AppRoute.DocumentScanner) },
                onOpenLinkedChats = { chatId ->
                    navController.navigate(AppRoute.LinkedChatBrowser(initialChatId = chatId))
                },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer,
                onOpenMediaUploadBrowser = { targetFolderId ->
                    navController.navigate(AppRoute.MediaUploadBrowser(targetFolderId = targetFolderId))
                }
            )
        }

        composable<AppRoute.Search> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.Search>()
            SearchScreen(
                initialFilter = args.initialFilter,
                cloudOnly = args.cloudOnly,
                onBack = { onNavigateTopLevel(AppRoute.Home) },
                onOpenCloudFolder = { folderId ->
                    onNavigateTopLevel(AppRoute.Telegram(folderId = folderId))
                },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.ToolsHub> {
            ToolsHubScreen(
                onOpenStorageAnalyzer = { navController.navigate(AppRoute.StorageAnalyzer) },
                onOpenLargeFiles = { navController.navigate(AppRoute.LargeFiles) },
                onOpenDuplicateFinder = { navController.navigate(AppRoute.DuplicateFinder) },
                onOpenHiddenFiles = { navController.navigate(AppRoute.HiddenFiles) },
                onOpenRecycleBin = { navController.navigate(AppRoute.RecycleBin) },
                onOpenDownloads = { navController.navigate(AppRoute.RecentFiles) },
                onOpenCompress = { navController.navigate(AppRoute.ZipTools(initialTab = 0)) },
                onOpenExtract = { navController.navigate(AppRoute.ZipTools(initialTab = 1)) },
                onOpenApkManager = { navController.navigate(AppRoute.ApkManager) },
                onOpenTransfers = { navController.navigate(AppRoute.Transfers) },
                onOpenDocumentScanner = { navController.navigate(AppRoute.DocumentScanner) },
                onOpenSmartCategories = { navController.navigate(AppRoute.SmartCategories) },
                onOpenActivityTimeline = { navController.navigate(AppRoute.ActivityTimeline) },
                onOpenCloudReconciliation = { navController.navigate(AppRoute.CloudReconciliation) },
                onOpenAutomationRules = { navController.navigate(AppRoute.AutomationRules) },
                onOpenAppStorageManager = { navController.navigate(AppRoute.AppStorageManager) }
            )
        }

        composable<AppRoute.CloudGallery> {
            CloudGalleryScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.PrivateVault> {
            PrivateVaultScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.ImageViewer> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.ImageViewer>()
            ImageViewerEditorScreen(
                filePath = args.filePath,
                title = args.title,
                cloudFileUuid = args.cloudFileUuid,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.InAppFileViewer> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.InAppFileViewer>()
            InAppFileViewerScreen(
                filePath = args.filePath,
                title = args.title,
                mimeType = args.mimeType,
                cloudFileUuid = args.cloudFileUuid,
                onBack = { navController.popBackStack() },
                onOpenImageEditor = openImageViewer
            )
        }

        composable<AppRoute.MediaUploadBrowser> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.MediaUploadBrowser>()
            MediaUploadBrowserScreen(
                targetFolderId = args.targetFolderId,
                onBack = { navController.popBackStack() },
                onUploadsQueued = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.DeviceMediaLibrary> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.DeviceMediaLibrary>()
            DeviceMediaLibraryScreen(
                mode = args.mode,
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenTelegramTab = {
                    navController.popBackStack()
                    onNavigateTopLevel(AppRoute.Telegram(CloudFile.ROOT_FOLDER_ID))
                },
                onOpenTelegramAuth = {
                    navController.navigate(AppRoute.TelegramAuth)
                },
                onOpenFirebaseAuth = {
                    navController.navigate(AppRoute.FirebaseAuth)
                },
                onOpenSecurityAndBackup = {
                    navController.navigate(AppRoute.SecurityAndBackup)
                },
                onOpenTransfers = {
                    navController.navigate(AppRoute.Transfers)
                },
                onOpenStorageDestination = {
                    navController.navigate(AppRoute.StorageDestination)
                },
                onOpenAppUiStyle = {
                    navController.navigate(AppRoute.AppUiStyleSettings)
                },
                onOpenAppStorageManager = {
                    navController.navigate(AppRoute.AppStorageManager)
                }
            )
        }

        composable<AppRoute.AppUiStyleSettings> {
            AppUiStyleSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.StorageDestination> {
            TelegramStorageDestinationScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.Transfers> {
            TransfersScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.StorageAnalyzer> {
            StorageAnalyzerScreen(
                onBack = { navController.popBackStack() },
                onOpenDeviceFolder = { path ->
                    navController.popBackStack()
                    onNavigateTopLevel(AppRoute.Files(initialPath = path))
                },
                onOpenAppStorageManager = { navController.navigate(AppRoute.AppStorageManager) }
            )
        }

        composable<AppRoute.LargeFiles> {
            LargeFilesScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.DuplicateFinder> {
            DuplicateFinderScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.HiddenFiles> {
            HiddenFilesScreen(
                onBack = { navController.popBackStack() },
                onOpenDeviceFolder = { path ->
                    navController.popBackStack()
                    onNavigateTopLevel(AppRoute.Files(initialPath = path))
                },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.RecycleBin> {
            RecycleBinScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.ZipTools> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.ZipTools>()
            ZipToolsScreen(
                initialTab = args.initialTab,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.ApkManager> {
            ApkManagerScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.RecentFiles> {
            RecentFilesScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.DocumentScanner> {
            DocumentScannerScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.LinkedChatBrowser> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.LinkedChatBrowser>()
            LinkedChatBrowserScreen(
                initialChatId = args.initialChatId,
                onBack = { navController.popBackStack() }
            )
        }

        composable<AppRoute.SmartCategories> {
            SmartCategoriesScreen(
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer,
                onOpenInAppFileViewer = openInAppViewer
            )
        }

        composable<AppRoute.ActivityTimeline> {
            ActivityTimelineScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.CloudReconciliation> {
            CloudReconciliationScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.AutomationRules> {
            AutomationRulesScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.SecurityAndBackup> {
            SecurityAndBackupScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.PeopleAlbums> {
            PeopleAlbumsScreen(
                onBack = { navController.popBackStack() },
                onOpenAlbumDetail = { albumId ->
                    navController.navigate(AppRoute.PeopleAlbumDetail(albumId = albumId))
                }
            )
        }

        composable<AppRoute.PeopleAlbumDetail> { backStackEntry ->
            val args = backStackEntry.toRoute<AppRoute.PeopleAlbumDetail>()
            PeopleAlbumDetailScreen(
                albumId = args.albumId,
                onBack = { navController.popBackStack() },
                onOpenImageViewer = openImageViewer
            )
        }

        composable<AppRoute.AppStorageManager> {
            AppStorageManagerScreen(onBack = { navController.popBackStack() })
        }

        composable<AppRoute.TelegramAuth> {
            TelegramAuthScreen(
                onBack = { navController.popBackStack() },
                onAuthenticated = { navController.popBackStack() },
                showBackButton = true
            )
        }

        composable<AppRoute.FirebaseAuth> {
            FirebaseAuthScreen(
                onBack = { navController.popBackStack() },
                onAuthenticated = { navController.popBackStack() }
            )
        }
    }

    if (showExitDialog) {
        ConfirmExitDialog(
            onDismiss = { showExitDialog = false },
            onConfirmExit = {
                showExitDialog = false
                (context as? Activity)?.finish()
            }
        )
    }
}
