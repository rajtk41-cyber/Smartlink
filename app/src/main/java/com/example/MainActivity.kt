package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.AiAutomationService
import com.example.data.SmartLinkDatabase
import com.example.data.SmartLinkRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.SmartLinkViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.BrowserAgentScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.VpnNetworkScreen
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.SmartLinkProTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    AGENT("agent", "Agent", Icons.Rounded.Layers, Icons.Outlined.Layers),
    AUTOMATE("automate", "Automate", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
    VPN("vpn", "VPN", Icons.Rounded.Public, Icons.Outlined.Public),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Step 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            SmartLinkProRoot()
        }
    }
}

@Composable
private fun SmartLinkProRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        SmartLinkProTheme(themeMode = ThemeMode.DARK) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        }
    } else {
        val uid = user.uid
        key(uid) {
            val context = LocalContext.current
            val app = context.applicationContext as android.app.Application
            val vm: SmartLinkViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        SmartLinkViewModel(
                            appContext = app,
                            userId = uid,
                            repository = SmartLinkRepository(app),
                            localDb = SmartLinkDatabase.getInstance(app),
                            aiService = AiAutomationService()
                        )
                    }
                }
            )
            AuthenticatedAppShell(
                vm = vm,
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Operator",
                email = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    vm: SmartLinkViewModel,
    displayName: String,
    email: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val workflowsState by vm.workflowsState.collectAsStateWithLifecycle()
    val campaignsState by vm.campaignsState.collectAsStateWithLifecycle()
    val vpnProfilesState by vm.vpnProfilesState.collectAsStateWithLifecycle()
    val logsState by vm.activityLogsState.collectAsStateWithLifecycle()
    val tabs by vm.tabs.collectAsStateWithLifecycle()
    val selectedTabId by vm.selectedTabId.collectAsStateWithLifecycle()
    val sessionState by vm.sessionState.collectAsStateWithLifecycle()
    val networkSnapshot by vm.networkSnapshot.collectAsStateWithLifecycle()
    val pinging by vm.pingingNetwork.collectAsStateWithLifecycle()
    val vpnPerm by vm.vpnPermissionGranted.collectAsStateWithLifecycle()
    val storageStats by vm.storageStats.collectAsStateWithLifecycle()
    val aiWorkflowState by vm.aiWorkflowState.collectAsStateWithLifecycle()
    val aiDiagState by vm.aiDiagnosticsState.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val workflows = (workflowsState as? UiState.Success)?.data.orEmpty()
    val campaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val vpnProfiles = (vpnProfilesState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()

    val activeTheme = ThemeMode.fromRaw(profile?.themeMode ?: ThemeMode.DARK.name)
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showMonetization by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    SmartLinkProTheme(themeMode = activeTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail && !showMonetization) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = CobaltPrimary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !showMonetization) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (showMonetization) {
                            MonetizationScreen(
                                campaigns = campaigns,
                                onBack = { showMonetization = false },
                                onSaveCampaign = vm::saveCampaign,
                                onDeleteCampaign = vm::deleteCampaign,
                                onCopyNotice = vm::postBanner,
                                onInspectUrlInBrowser = { url ->
                                    vm.addTab(url)
                                    showMonetization = false
                                    currentTab = AppTab.AGENT
                                }
                            )
                        } else {
                            when (currentTab) {
                                AppTab.HOME -> DashboardScreen(
                                    displayName = profile?.displayName ?: displayName,
                                    tabCount = tabs.size,
                                    sessionState = sessionState,
                                    networkSnapshot = networkSnapshot,
                                    workflows = workflows,
                                    campaigns = campaigns,
                                    logs = logs,
                                    onNewAutomation = { currentTab = AppTab.AUTOMATE },
                                    onOpenAgent = { currentTab = AppTab.AGENT },
                                    onOpenVpn = { currentTab = AppTab.VPN },
                                    onOpenMonetization = { showMonetization = true },
                                    onOpenProfile = { currentTab = AppTab.PROFILE },
                                    onStartWorkflow = { wf ->
                                        vm.startAgentSession(
                                            mode = com.example.data.TestingMode.fromRaw(wf.mode),
                                            durationSec = wf.sessionDurationSec.toInt(),
                                            scrollRefreshEnabled = true,
                                            refreshIntervalSec = wf.refreshIntervalSec.toInt(),
                                            scrollIntervalSec = wf.scrollIntervalSec.toInt(),
                                            workflow = wf
                                        )
                                        currentTab = AppTab.AGENT
                                    }
                                )
                                AppTab.AGENT -> BrowserAgentScreen(
                                    tabs = tabs,
                                    selectedTabId = selectedTabId,
                                    sessionState = sessionState,
                                    commands = vm.browserCommands,
                                    onAddTab = { vm.addTab() },
                                    onRemoveTab = vm::removeTab,
                                    onSelectTab = vm::selectTab,
                                    onUpdateUrl = { id, url -> vm.updateTabUrl(id, url, navigate = true) },
                                    onSelectDevice = vm::updateTabDevice,
                                    onSelectViewport = vm::updateTabViewportMode,
                                    onReload = vm::emitReload,
                                    onGoBack = vm::emitGoBack,
                                    onGoForward = vm::emitGoForward,
                                    onStopLoad = vm::emitStop,
                                    onExtractMetadata = vm::emitExtractMetadata,
                                    onScrollOnce = { id -> vm.emitScroll(id, 340) },
                                    onStartAgent = { duration, scrollRefresh ->
                                        vm.startAgentSession(
                                            mode = com.example.data.TestingMode.SCROLL_REFRESH,
                                            durationSec = duration,
                                            scrollRefreshEnabled = scrollRefresh
                                        )
                                    },
                                    onTogglePause = vm::togglePauseSession,
                                    onStopAgent = vm::stopSession,
                                    onTabProgress = vm::onTabProgress,
                                    onTabFinished = vm::onTabPageFinished,
                                    onTabPopup = vm::onTabPopupDetected,
                                    onTabError = vm::onTabError,
                                    onTabMetadata = vm::onTabMetadataExtracted
                                )
                                AppTab.AUTOMATE -> AutomationScreen(
                                    workflows = workflows,
                                    logs = logs,
                                    sessionState = sessionState,
                                    aiWorkflowState = aiWorkflowState,
                                    aiDiagnosticsState = aiDiagState,
                                    onSaveWorkflow = vm::saveWorkflow,
                                    onDeleteWorkflow = vm::deleteWorkflow,
                                    onStartWorkflow = { wf ->
                                        vm.startAgentSession(
                                            mode = com.example.data.TestingMode.fromRaw(wf.mode),
                                            durationSec = wf.sessionDurationSec.toInt(),
                                            scrollRefreshEnabled = true,
                                            refreshIntervalSec = wf.refreshIntervalSec.toInt(),
                                            scrollIntervalSec = wf.scrollIntervalSec.toInt(),
                                            workflow = wf
                                        )
                                        currentTab = AppTab.AGENT
                                    },
                                    onTogglePause = vm::togglePauseSession,
                                    onStopSession = vm::stopSession,
                                    onGenerateAiWorkflow = vm::generateAiWorkflow,
                                    onClearAiWorkflow = vm::clearAiWorkflowState,
                                    onAnalyzeLogs = vm::analyzeLogsWithAi,
                                    onClearDiagnostics = vm::clearAiDiagnostics
                                )
                                AppTab.VPN -> VpnNetworkScreen(
                                    networkSnapshot = networkSnapshot,
                                    vpnPermissionGranted = vpnPerm,
                                    pinging = pinging,
                                    profiles = vpnProfiles,
                                    onRefreshNetwork = vm::refreshNetworkSnapshot,
                                    onRunLatencyCheck = vm::runLatencyCheck,
                                    onPermissionResult = { granted ->
                                        vm.refreshVpnPermissionStatus()
                                        vm.postBanner(if (granted) "VPN permission granted." else "VPN permission denied.")
                                    },
                                    onSaveProfile = vm::saveVpnProfile,
                                    onTestEndpoint = vm::testVpnEndpoint,
                                    onDeleteProfile = vm::deleteVpnProfile
                                )
                                AppTab.PROFILE -> ProfileScreen(
                                    displayName = profile?.displayName ?: displayName,
                                    email = profile?.email ?: email,
                                    profile = profile,
                                    storageStats = storageStats,
                                    vpnPermissionGranted = vpnPerm,
                                    totalRuns = workflows.sumOf { it.runsCount },
                                    totalRefreshes = workflows.sumOf { it.refreshesCount },
                                    totalScrolls = workflows.sumOf { it.scrollsCount },
                                    onUpdatePreferences = vm::updatePreferences,
                                    onVpnPermissionResult = { granted ->
                                        vm.refreshVpnPermissionStatus()
                                        vm.postBanner(if (granted) "VPN permission granted." else "VPN permission denied.")
                                    },
                                    onOpenMonetization = { showMonetization = true },
                                    onClearCache = vm::clearWebCache,
                                    onClearLogs = vm::clearLogs,
                                    onExportBackupJson = vm::exportBackupJson,
                                    onSignOut = {
                                        vm.stopSession()
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
