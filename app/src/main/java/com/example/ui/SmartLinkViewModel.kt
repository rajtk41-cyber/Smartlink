package com.example.ui

import android.app.Application
import android.net.VpnService
import android.webkit.WebStorage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DeviceProfiles
import com.example.core.NetworkDiagnostics
import com.example.core.NetworkSnapshot
import com.example.core.SafeWebUtils
import com.example.data.ActiveSessionState
import com.example.data.ActivityLog
import com.example.data.AiAutomationService
import com.example.data.BrowserTabState
import com.example.data.GeneratedWorkflowDraft
import com.example.data.LogCategory
import com.example.data.MonetizationCampaign
import com.example.data.PageMetadata
import com.example.data.SavedTabEntity
import com.example.data.SmartLinkDatabase
import com.example.data.SmartLinkRepository
import com.example.data.TabLogEntry
import com.example.data.TestingMode
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.ViewportMode
import com.example.data.VpnProfile
import com.example.data.Workflow
import com.example.data.WorkflowStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface BrowserCommand {
    data class LoadUrl(val tabId: String, val url: String) : BrowserCommand
    data class Reload(val tabId: String) : BrowserCommand
    data class Scroll(val tabId: String, val deltaPx: Int) : BrowserCommand
    data class GoBack(val tabId: String) : BrowserCommand
    data class GoForward(val tabId: String) : BrowserCommand
    data class Stop(val tabId: String) : BrowserCommand
    data class ExtractMetadata(val tabId: String) : BrowserCommand
}

data class StorageStats(
    val dbBytes: Long = 0L,
    val cacheBytes: Long = 0L
)

class SmartLinkViewModel(
    private val appContext: Application,
    private val userId: String,
    private val repository: SmartLinkRepository,
    private val localDb: SmartLinkDatabase,
    private val aiService: AiAutomationService
) : ViewModel() {

    private fun unwrapFirestoreError(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return (firestoreError ?: error).localizedMessage ?: fallback
    }

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(unwrapFirestoreError(e, "Failed to load profile"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val workflowsState: StateFlow<UiState<List<Workflow>>> = repository.observeWorkflows(userId)
        .map<List<Workflow>, UiState<List<Workflow>>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(unwrapFirestoreError(e, "Failed to load workflows"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val campaignsState: StateFlow<UiState<List<MonetizationCampaign>>> = repository.observeCampaigns(userId)
        .map<List<MonetizationCampaign>, UiState<List<MonetizationCampaign>>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(unwrapFirestoreError(e, "Failed to load campaigns"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val vpnProfilesState: StateFlow<UiState<List<VpnProfile>>> = repository.observeVpnProfiles(userId)
        .map<List<VpnProfile>, UiState<List<VpnProfile>>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(unwrapFirestoreError(e, "Failed to load VPN profiles"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> = repository.observeActivityLogs(userId)
        .map<List<ActivityLog>, UiState<List<ActivityLog>>> { UiState.Success(it) }
        .catch { e -> emit(UiState.Error(unwrapFirestoreError(e, "Failed to load logs"))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    // Multi-Tab Browser State
    private val _tabs = MutableStateFlow<List<BrowserTabState>>(emptyList())
    val tabs: StateFlow<List<BrowserTabState>> = _tabs.asStateFlow()

    private val _selectedTabId = MutableStateFlow("")
    val selectedTabId: StateFlow<String> = _selectedTabId.asStateFlow()

    private val _browserCommands = MutableSharedFlow<BrowserCommand>(extraBufferCapacity = 32)
    val browserCommands: SharedFlow<BrowserCommand> = _browserCommands.asSharedFlow()

    // Live QA Session State
    private val _sessionState = MutableStateFlow(ActiveSessionState())
    val sessionState: StateFlow<ActiveSessionState> = _sessionState.asStateFlow()

    // Network & Device Telemetry
    private val _networkSnapshot = MutableStateFlow(NetworkDiagnostics.readSnapshot(appContext))
    val networkSnapshot: StateFlow<NetworkSnapshot> = _networkSnapshot.asStateFlow()

    private val _pingingNetwork = MutableStateFlow(false)
    val pingingNetwork: StateFlow<Boolean> = _pingingNetwork.asStateFlow()

    private val _vpnPermissionGranted = MutableStateFlow(false)
    val vpnPermissionGranted: StateFlow<Boolean> = _vpnPermissionGranted.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    // AI States
    private val _aiWorkflowState = MutableStateFlow<UiState<GeneratedWorkflowDraft>?>(null)
    val aiWorkflowState: StateFlow<UiState<GeneratedWorkflowDraft>?> = _aiWorkflowState.asStateFlow()

    private val _aiDiagnosticsState = MutableStateFlow<UiState<String>?>(null)
    val aiDiagnosticsState: StateFlow<UiState<String>?> = _aiDiagnosticsState.asStateFlow()

    // Snackbar / Status feedback
    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var runnerJob: Job? = null

    init {
        val currentUser = Firebase.auth.currentUser
        viewModelScope.launch {
            repository.ensureProfileExists(
                displayName = currentUser?.displayName ?: currentUser?.email?.substringBefore("@") ?: "Operator",
                email = currentUser?.email
            )
            loadInitialTabs()
            refreshNetworkSnapshot()
            refreshVpnPermissionStatus()
            refreshStorageStats()
        }
    }

    private suspend fun loadInitialTabs() {
        val stored = localDb.savedTabDao().observeTabs().first()
        if (stored.isNotEmpty()) {
            val loaded = stored.mapIndexed { idx, entity ->
                BrowserTabState(
                    tabId = entity.tabId,
                    label = entity.label.ifBlank { "T${idx + 1}" },
                    url = entity.url,
                    deviceProfileId = entity.deviceProfileId,
                    viewportMode = ViewportMode.entries.firstOrNull { it.name == entity.viewportMode }
                        ?: ViewportMode.MOBILE
                )
            }
            _tabs.value = loaded
            _selectedTabId.value = loaded.first().tabId
        } else {
            val defaultTab = BrowserTabState(
                tabId = "tab_${UUID.randomUUID().toString().take(8)}",
                label = "T1",
                url = "https://example.com",
                deviceProfileId = DeviceProfiles.DEFAULT.id,
                viewportMode = ViewportMode.MIXED
            )
            _tabs.value = listOf(defaultTab)
            _selectedTabId.value = defaultTab.tabId
            persistTab(defaultTab)
        }
    }

    private fun persistTab(tab: BrowserTabState) {
        viewModelScope.launch {
            localDb.savedTabDao().upsertTab(
                SavedTabEntity(
                    tabId = tab.tabId,
                    label = tab.label,
                    url = tab.url,
                    deviceProfileId = tab.deviceProfileId,
                    viewportMode = tab.viewportMode.name
                )
            )
            refreshStorageStats()
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun postBanner(message: String) {
        _bannerMessage.value = message
    }

    // --- Tab Management ---
    fun addTab(initialUrl: String = "https://example.com", deviceProfileId: String? = null) {
        val current = _tabs.value
        if (current.size >= 10) {
            postBanner("Maximum 10 browser tabs reached.")
            return
        }
        val normalized = SafeWebUtils.normalizeUrl(initialUrl).ifBlank { "https://example.com" }
        val nextIndex = current.size + 1
        val resolvedDevice = deviceProfileId
            ?: (profileState.value as? UiState.Success)?.data?.selectedDeviceId
            ?: DeviceProfiles.DEFAULT.id
        val newTab = BrowserTabState(
            tabId = "tab_${UUID.randomUUID().toString().take(8)}",
            label = "T$nextIndex",
            url = normalized,
            deviceProfileId = resolvedDevice,
            viewportMode = ViewportMode.MOBILE
        )
        _tabs.value = current + newTab
        _selectedTabId.value = newTab.tabId
        persistTab(newTab)
        logLocalTab(newTab.tabId, LogCategory.INFO, "Tab ${newTab.label} opened -> $normalized")
    }

    fun removeTab(tabId: String) {
        val current = _tabs.value
        if (current.size <= 1) {
            postBanner("At least one browser tab must remain open.")
            return
        }
        val updated = current.filterNot { it.tabId == tabId }.mapIndexed { idx, tab ->
            tab.copy(label = "T${idx + 1}")
        }
        _tabs.value = updated
        if (_selectedTabId.value == tabId) {
            _selectedTabId.value = updated.first().tabId
        }
        viewModelScope.launch {
            localDb.savedTabDao().deleteTab(tabId)
            refreshStorageStats()
        }
    }

    fun selectTab(tabId: String) {
        if (_tabs.value.any { it.tabId == tabId }) {
            _selectedTabId.value = tabId
        }
    }

    fun updateTabUrl(tabId: String, rawUrl: String, navigate: Boolean = true) {
        val normalized = SafeWebUtils.normalizeUrl(rawUrl)
        if (!SafeWebUtils.isSafeHttpUrl(normalized)) {
            postBanner("Enter a valid https:// or http:// URL.")
            return
        }
        var updatedTab: BrowserTabState? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    val next = tab.copy(url = normalized, statusText = "Loading")
                    updatedTab = next
                    next
                } else tab
            }
        }
        updatedTab?.let { persistTab(it) }
        if (navigate) {
            _browserCommands.tryEmit(BrowserCommand.LoadUrl(tabId, normalized))
            logLocalTab(tabId, LogCategory.INFO, "Navigating to $normalized")
        }
    }

    fun updateTabDevice(tabId: String, deviceProfileId: String) {
        val device = DeviceProfiles.byId(deviceProfileId)
        var updatedTab: BrowserTabState? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    val mode = if (device.isDesktop) ViewportMode.DESKTOP else ViewportMode.MOBILE
                    val next = tab.copy(deviceProfileId = device.id, viewportMode = mode)
                    updatedTab = next
                    next
                } else tab
            }
        }
        updatedTab?.let { persistTab(it) }
        logLocalTab(tabId, LogCategory.INFO, "Preview profile -> ${device.name} (${device.widthDp}x${device.heightDp})")
        _browserCommands.tryEmit(BrowserCommand.Reload(tabId))
    }

    fun updateTabViewportMode(tabId: String, mode: ViewportMode) {
        var updatedTab: BrowserTabState? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    val next = tab.copy(viewportMode = mode)
                    updatedTab = next
                    next
                } else tab
            }
        }
        updatedTab?.let { persistTab(it) }
        _browserCommands.tryEmit(BrowserCommand.Reload(tabId))
    }

    fun emitReload(tabId: String) {
        _browserCommands.tryEmit(BrowserCommand.Reload(tabId))
        _tabs.update { list ->
            list.map { if (it.tabId == tabId) it.copy(refreshes = it.refreshes + 1, statusText = "Reloading") else it }
        }
        logLocalTab(tabId, LogCategory.REFRESH, "Page reload triggered")
    }

    fun emitGoBack(tabId: String) { _browserCommands.tryEmit(BrowserCommand.GoBack(tabId)) }
    fun emitGoForward(tabId: String) { _browserCommands.tryEmit(BrowserCommand.GoForward(tabId)) }
    fun emitStop(tabId: String) { _browserCommands.tryEmit(BrowserCommand.Stop(tabId)) }
    fun emitExtractMetadata(tabId: String) { _browserCommands.tryEmit(BrowserCommand.ExtractMetadata(tabId)) }
    fun emitScroll(tabId: String, px: Int = 360) {
        _browserCommands.tryEmit(BrowserCommand.Scroll(tabId, px))
        _tabs.update { list ->
            list.map { if (it.tabId == tabId) it.copy(scrolls = it.scrolls + 1) else it }
        }
        logLocalTab(tabId, LogCategory.SCROLL, "QA scroll ${px}px")
    }

    // WebView Event Callbacks
    fun onTabProgress(tabId: String, progress: Int, loading: Boolean, canBack: Boolean, canForward: Boolean) {
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(
                        progress = progress,
                        loading = loading,
                        canGoBack = canBack,
                        canGoForward = canForward,
                        statusText = if (loading) "Loading $progress%" else tab.statusText
                    )
                } else tab
            }
        }
    }

    fun onTabPageFinished(tabId: String, url: String, title: String, loadTimeMs: Int) {
        val tabLabel = _tabs.value.firstOrNull { it.tabId == tabId }?.label ?: "T1"
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(
                        url = url.ifBlank { tab.url },
                        title = title.ifBlank { SafeWebUtils.extractHost(url) },
                        loading = false,
                        progress = 100,
                        lastLoadTimeMs = loadTimeMs,
                        lastHttpStatus = if (tab.lastHttpStatus == 0) 200 else tab.lastHttpStatus,
                        statusText = "Loaded (${loadTimeMs}ms)"
                    )
                } else tab
            }
        }
        logLocalTab(tabId, LogCategory.INFO, "Loaded '${title.ifBlank { url }}' in ${loadTimeMs}ms")
        recordCloudLog(
            category = LogCategory.INFO,
            tabLabel = tabLabel,
            url = url,
            message = "Page loaded cleanly (${loadTimeMs}ms)",
            pageTitle = title,
            httpStatus = 200,
            loadTimeMs = loadTimeMs
        )
    }

    fun onTabPopupDetected(tabId: String, url: String) {
        val tabLabel = _tabs.value.firstOrNull { it.tabId == tabId }?.label ?: "T1"
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(popupsBlocked = tab.popupsBlocked + 1, statusText = "Popup blocked")
                } else tab
            }
        }
        logLocalTab(tabId, LogCategory.POPUP, "Popup request blocked (no auto-click)")
        recordCloudLog(
            category = LogCategory.POPUP,
            tabLabel = tabLabel,
            url = url,
            message = "Browser popup window detected and blocked during QA inspection.",
            popupDetected = true
        )
    }

    fun onTabError(tabId: String, url: String, httpStatus: Int, description: String) {
        val tabLabel = _tabs.value.firstOrNull { it.tabId == tabId }?.label ?: "T1"
        val isBroken = httpStatus >= 400 || httpStatus == 0
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(
                        errorCount = tab.errorCount + 1,
                        lastHttpStatus = httpStatus,
                        loading = false,
                        statusText = if (httpStatus > 0) "HTTP $httpStatus" else "Page Error"
                    )
                } else tab
            }
        }
        _sessionState.update { it.copy(errors = it.errors + 1) }
        val msg = if (httpStatus > 0) "HTTP $httpStatus: $description" else description
        logLocalTab(tabId, LogCategory.ERROR, msg)
        recordCloudLog(
            category = LogCategory.ERROR,
            tabLabel = tabLabel,
            url = url,
            message = msg,
            httpStatus = httpStatus.coerceIn(0, 599),
            brokenPage = isBroken
        )
    }

    fun onTabMetadataExtracted(tabId: String, url: String, metadata: PageMetadata) {
        val tabLabel = _tabs.value.firstOrNull { it.tabId == tabId }?.label ?: "T1"
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(metadata = metadata, title = metadata.title.ifBlank { tab.title })
                } else tab
            }
        }
        val summary = "Meta: title='${metadata.title.take(40)}', viewport=${metadata.hasViewport}, links=${metadata.linksCount}, brokenImgs=${metadata.brokenImages}"
        logLocalTab(tabId, LogCategory.METADATA, summary)
        recordCloudLog(
            category = LogCategory.METADATA,
            tabLabel = tabLabel,
            url = url,
            message = summary,
            pageTitle = metadata.title,
            brokenPage = metadata.brokenImages > 0
        )
    }

    private fun logLocalTab(tabId: String, category: LogCategory, message: String) {
        val entry = TabLogEntry(System.currentTimeMillis(), category, message)
        _tabs.update { list ->
            list.map { tab ->
                if (tab.tabId == tabId) {
                    tab.copy(logs = (listOf(entry) + tab.logs).take(60))
                } else tab
            }
        }
    }

    private fun recordCloudLog(
        category: LogCategory,
        tabLabel: String,
        url: String,
        message: String,
        pageTitle: String? = null,
        httpStatus: Int = 0,
        loadTimeMs: Int = 0,
        popupDetected: Boolean = false,
        brokenPage: Boolean = false
    ) {
        viewModelScope.launch {
            repository.addActivityLog(
                category = category,
                tabLabel = tabLabel,
                url = url,
                message = message,
                pageTitle = pageTitle,
                httpStatus = httpStatus,
                loadTimeMs = loadTimeMs,
                popupDetected = popupDetected,
                brokenPage = brokenPage
            )
        }
    }

    // --- QA Automation Session Engine ---
    fun startAgentSession(
        mode: TestingMode,
        durationSec: Int,
        scrollRefreshEnabled: Boolean,
        refreshIntervalSec: Int = 30,
        scrollIntervalSec: Int = 10,
        workflow: Workflow? = null
    ) {
        runnerJob?.cancel()
        val safeDuration = durationSec.coerceIn(15, 3600)
        val safeRefresh = refreshIntervalSec.coerceIn(5, 300)
        val safeScroll = scrollIntervalSec.coerceIn(3, 120)

        if (workflow != null && workflow.targetUrls.isNotEmpty()) {
            // Align tabs with workflow target URLs without exceeding 10 tabs
            val desiredUrl = SafeWebUtils.normalizeUrl(workflow.targetUrls.first())
            val activeTabId = _selectedTabId.value
            if (activeTabId.isNotBlank() && SafeWebUtils.isSafeHttpUrl(desiredUrl)) {
                updateTabUrl(activeTabId, desiredUrl, navigate = true)
            }
        }

        val initialRuns = (workflow?.runsCount ?: 0L) + 1L
        _sessionState.value = ActiveSessionState(
            running = true,
            paused = false,
            workflowId = workflow?.id,
            workflowName = workflow?.name ?: "Popup & Content QA Agent",
            mode = mode,
            totalDurationSec = safeDuration,
            elapsedSec = 0,
            statusMessage = "Running ${mode.label}"
        )

        if (workflow != null) {
            viewModelScope.launch {
                repository.updateWorkflowRuntime(
                    workflowId = workflow.id,
                    status = WorkflowStatus.RUNNING,
                    runsCount = initialRuns,
                    scrollsCount = workflow.scrollsCount,
                    refreshesCount = workflow.refreshesCount,
                    errorCount = workflow.errorCount
                )
            }
        }

        val selectedTab = _tabs.value.firstOrNull { it.tabId == _selectedTabId.value }
        recordCloudLog(
            category = LogCategory.WORKFLOW,
            tabLabel = selectedTab?.label ?: "T1",
            url = selectedTab?.url ?: "https://example.com",
            message = "Started ${workflow?.name ?: "QA Agent"} (${mode.label}, ${safeDuration}s)"
        )

        val memThreshold = (profileState.value as? UiState.Success)?.data?.lowMemoryThresholdMb?.toInt() ?: 256
        val autoLowMemPause = workflow?.lowMemoryPause ?: true

        runnerJob = viewModelScope.launch {
            var elapsed = 0
            var scrolls = 0
            var refreshes = 0
            var tabCursor = 0
            while (elapsed < safeDuration && _sessionState.value.running) {
                delay(1000L)
                if (_sessionState.value.paused) continue

                val snap = NetworkDiagnostics.readSnapshot(appContext, _networkSnapshot.value.lastPingMs)
                _networkSnapshot.value = snap

                if (autoLowMemPause && (snap.lowMemoryFlag || snap.availableMemoryMb < memThreshold)) {
                    _sessionState.update {
                        it.copy(
                            paused = true,
                            pausedReason = "Low memory (${snap.availableMemoryMb} MB free < ${memThreshold} MB)",
                            statusMessage = "Paused • Low Memory"
                        )
                    }
                    postBanner("Automation auto-paused due to low device memory.")
                    if (workflow != null) {
                        repository.updateWorkflowRuntime(
                            workflow.id, WorkflowStatus.PAUSED, initialRuns,
                            workflow.scrollsCount + scrolls, workflow.refreshesCount + refreshes, workflow.errorCount
                        )
                    }
                    continue
                }

                elapsed += 1
                val openTabs = _tabs.value
                val activeTab = openTabs.firstOrNull { it.tabId == _selectedTabId.value } ?: openTabs.firstOrNull()

                if (activeTab != null) {
                    if (mode == TestingMode.TAB_SWITCH && openTabs.size > 1 && elapsed % safeScroll == 0) {
                        tabCursor = (tabCursor + 1) % openTabs.size
                        _selectedTabId.value = openTabs[tabCursor].tabId
                    }
                    if (scrollRefreshEnabled && elapsed % safeScroll == 0) {
                        val px = if (mode == TestingMode.DEEP_READER) 480 else 260
                        emitScroll(activeTab.tabId, px)
                        scrolls += 1
                    }
                    if (scrollRefreshEnabled && mode != TestingMode.DEEP_READER && elapsed % safeRefresh == 0) {
                        emitReload(activeTab.tabId)
                        refreshes += 1
                    }
                    if (elapsed == 4) {
                        emitExtractMetadata(activeTab.tabId)
                    }
                }

                val remaining = (safeDuration - elapsed).coerceAtLeast(0)
                _sessionState.update {
                    it.copy(
                        elapsedSec = elapsed,
                        scrolls = scrolls,
                        refreshes = refreshes,
                        statusMessage = "Running • ${remaining}s left"
                    )
                }
            }

            if (_sessionState.value.running) {
                _sessionState.update {
                    it.copy(running = false, paused = false, statusMessage = "Completed")
                }
                if (workflow != null) {
                    repository.updateWorkflowRuntime(
                        workflow.id, WorkflowStatus.COMPLETED, initialRuns,
                        workflow.scrollsCount + scrolls, workflow.refreshesCount + refreshes, workflow.errorCount
                    )
                }
                recordCloudLog(
                    category = LogCategory.WORKFLOW,
                    tabLabel = "SYS",
                    url = _tabs.value.firstOrNull()?.url ?: "",
                    message = "Session finished: $scrolls QA scrolls, $refreshes reloads"
                )
            }
        }
    }

    fun togglePauseSession() {
        val current = _sessionState.value
        if (!current.running) return
        val nextPaused = !current.paused
        _sessionState.update {
            it.copy(
                paused = nextPaused,
                pausedReason = if (nextPaused) "Paused by operator" else null,
                statusMessage = if (nextPaused) "Paused" else "Running"
            )
        }
        current.workflowId?.let { id ->
            val wf = (workflowsState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
            if (wf != null) {
                viewModelScope.launch {
                    repository.updateWorkflowRuntime(
                        id,
                        if (nextPaused) WorkflowStatus.PAUSED else WorkflowStatus.RUNNING,
                        wf.runsCount, wf.scrollsCount + current.scrolls,
                        wf.refreshesCount + current.refreshes, wf.errorCount
                    )
                }
            }
        }
    }

    fun stopSession() {
        val current = _sessionState.value
        runnerJob?.cancel()
        runnerJob = null
        _sessionState.value = current.copy(running = false, paused = false, statusMessage = "Stopped", pausedReason = null)
        current.workflowId?.let { id ->
            val wf = (workflowsState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
            if (wf != null) {
                viewModelScope.launch {
                    repository.updateWorkflowRuntime(
                        id, WorkflowStatus.STOPPED,
                        wf.runsCount, wf.scrollsCount + current.scrolls,
                        wf.refreshesCount + current.refreshes, wf.errorCount
                    )
                }
            }
        }
    }

    // --- Workflow CRUD ---
    fun saveWorkflow(workflow: Workflow) {
        viewModelScope.launch {
            val res = repository.saveWorkflow(workflow)
            postBanner(if (res.isSuccess) "Workflow saved." else (res.exceptionOrNull()?.localizedMessage ?: "Failed to save workflow"))
        }
    }

    fun deleteWorkflow(id: String) {
        viewModelScope.launch {
            val res = repository.deleteWorkflow(id)
            postBanner(if (res.isSuccess) "Workflow deleted." else "Failed to delete workflow.")
        }
    }

    // --- AI Actions (Firebase AI Logic) ---
    fun generateAiWorkflow(goal: String, targetUrl: String, deviceName: String) {
        viewModelScope.launch {
            _aiWorkflowState.value = UiState.Loading
            val result = aiService.generateWorkflow(goal, targetUrl, deviceName)
            _aiWorkflowState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "AI generation failed.") }
            )
        }
    }

    fun clearAiWorkflowState() {
        _aiWorkflowState.value = null
    }

    fun analyzeLogsWithAi() {
        val logs = (activityLogsState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _aiDiagnosticsState.value = UiState.Loading
            val result = aiService.analyzeLogs(logs)
            _aiDiagnosticsState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "AI analysis failed.") }
            )
        }
    }

    fun clearAiDiagnostics() {
        _aiDiagnosticsState.value = null
    }

    // --- Monetization Campaign CRUD ---
    fun saveCampaign(campaign: MonetizationCampaign) {
        viewModelScope.launch {
            val res = repository.saveCampaign(campaign)
            postBanner(if (res.isSuccess) "Campaign saved." else (res.exceptionOrNull()?.localizedMessage ?: "Failed to save campaign."))
        }
    }

    fun deleteCampaign(id: String) {
        viewModelScope.launch {
            val res = repository.deleteCampaign(id)
            postBanner(if (res.isSuccess) "Campaign deleted." else "Failed to delete campaign.")
        }
    }

    // --- VPN Profile CRUD & Real Diagnostics ---
    fun refreshNetworkSnapshot() {
        _networkSnapshot.value = NetworkDiagnostics.readSnapshot(appContext, _networkSnapshot.value.lastPingMs)
    }

    fun refreshVpnPermissionStatus() {
        _vpnPermissionGranted.value = try {
            VpnService.prepare(appContext) == null
        } catch (_: Exception) {
            false
        }
    }

    fun runLatencyCheck() {
        viewModelScope.launch {
            _pingingNetwork.value = true
            val res = NetworkDiagnostics.measureHttpsLatency()
            res.onSuccess { ms ->
                _networkSnapshot.value = NetworkDiagnostics.readSnapshot(appContext, ms)
                recordCloudLog(LogCategory.NETWORK, "NET", "https://www.google.com/generate_204", "HTTPS latency probe: ${ms}ms", httpStatus = 204, loadTimeMs = ms)
                postBanner("Latency check: ${ms}ms")
            }.onFailure { err ->
                _networkSnapshot.value = NetworkDiagnostics.readSnapshot(appContext, null)
                postBanner("Network probe failed: ${err.localizedMessage ?: "Offline"}")
            }
            _pingingNetwork.value = false
        }
    }

    fun testVpnEndpoint(profile: VpnProfile) {
        viewModelScope.launch {
            _pingingNetwork.value = true
            val res = NetworkDiagnostics.measureEndpointTcpLatency(profile.endpoint, profile.port.toInt())
            res.onSuccess { ms ->
                repository.saveVpnProfile(profile.copy(lastLatencyMs = ms.toLong()))
                postBanner("${profile.label}: TCP reachable in ${ms}ms")
            }.onFailure {
                postBanner("${profile.label}: endpoint unreachable on port ${profile.port}")
            }
            _pingingNetwork.value = false
        }
    }

    fun saveVpnProfile(profile: VpnProfile) {
        viewModelScope.launch {
            val res = repository.saveVpnProfile(profile)
            postBanner(if (res.isSuccess) "VPN profile saved." else (res.exceptionOrNull()?.localizedMessage ?: "Failed to save VPN profile."))
        }
    }

    fun deleteVpnProfile(id: String) {
        viewModelScope.launch {
            val res = repository.deleteVpnProfile(id)
            postBanner(if (res.isSuccess) "VPN profile deleted." else "Failed to delete VPN profile.")
        }
    }

    // --- Profile & Storage ---
    fun updatePreferences(
        themeMode: ThemeMode,
        defaultTabs: Int,
        refreshIntervalSec: Int,
        scrollIntervalSec: Int,
        lowMemoryThresholdMb: Int,
        keepAlive: Boolean,
        autoResume: Boolean,
        selectedDeviceId: String
    ) {
        viewModelScope.launch {
            val res = repository.updateProfilePreferences(
                themeMode, defaultTabs, refreshIntervalSec, scrollIntervalSec,
                lowMemoryThresholdMb, keepAlive, autoResume, selectedDeviceId
            )
            if (res.isFailure) {
                postBanner("Failed to sync preferences.")
            }
        }
    }

    fun clearLogs() {
        val ids = (activityLogsState.value as? UiState.Success)?.data?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.clearActivityLogs(ids)
            postBanner("Cleared ${ids.size} cloud activity logs.")
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            val stats = withContext(Dispatchers.IO) {
                val dbFile: File? = appContext.getDatabasePath(SmartLinkDatabase.DB_NAME)
                val dbBytes = (dbFile?.length() ?: 0L) +
                    (File("${dbFile?.path}-wal").takeIf { it.exists() }?.length() ?: 0L) +
                    (File("${dbFile?.path}-shm").takeIf { it.exists() }?.length() ?: 0L)
                val cacheBytes = SafeWebUtils.directorySizeBytes(appContext.cacheDir)
                StorageStats(dbBytes = dbBytes, cacheBytes = cacheBytes)
            }
            _storageStats.value = stats
        }
    }

    fun clearWebCache() {
        viewModelScope.launch {
            withContext(Dispatchers.Main) {
                try {
                    WebStorage.getInstance().deleteAllData()
                } catch (_: Exception) {
                }
            }
            withContext(Dispatchers.IO) {
                appContext.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            }
            refreshStorageStats()
            postBanner("Web cache cleared.")
        }
    }

    fun exportBackupJson(): String {
        val wfs = (workflowsState.value as? UiState.Success)?.data.orEmpty()
        val camps = (campaignsState.value as? UiState.Success)?.data.orEmpty()
        val vpns = (vpnProfilesState.value as? UiState.Success)?.data.orEmpty()
        return buildString {
            appendLine("{")
            appendLine("  \"app\": \"SmartLink Pro AI AutoPilot V5\",")
            appendLine("  \"workflowsCount\": ${wfs.size},")
            appendLine("  \"campaignsCount\": ${camps.size},")
            appendLine("  \"vpnProfilesCount\": ${vpns.size},")
            appendLine("  \"openTabs\": ${_tabs.value.size}")
            append("}")
        }
    }

    override fun onCleared() {
        runnerJob?.cancel()
        super.onCleared()
    }
}
