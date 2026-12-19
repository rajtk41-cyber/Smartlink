package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode {
    AUTO, LIGHT, DARK;
    companion object {
        fun fromRaw(raw: String): ThemeMode = entries.firstOrNull { it.name == raw } ?: DARK
    }
}

enum class TestingMode(val label: String, val subtitle: String) {
    SCROLL_REFRESH("Scroll + Refresh", "Scroll & reload QA"),
    DEEP_READER("Deep Reader", "Long-form scroll QA"),
    TAB_SWITCH("Tab Switch", "Multi-tab lifecycle QA"),
    SMART_BROWSE("Smart Browse", "Safe DOM navigation check"),
    WORKFLOW("Workflow", "Custom step runner"),
    COMPATIBILITY("Compatibility", "Mobile & desktop preview");

    companion object {
        fun fromRaw(raw: String): TestingMode = entries.firstOrNull { it.name == raw } ?: SCROLL_REFRESH
    }
}

enum class WorkflowStatus(val label: String) {
    IDLE("Idle"),
    RUNNING("Running"),
    PAUSED("Paused"),
    STOPPED("Stopped"),
    SCHEDULED("Scheduled"),
    COMPLETED("Completed"),
    ERROR("Error");

    companion object {
        fun fromRaw(raw: String): WorkflowStatus = entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class MonetizationProvider(val label: String) {
    ADSTERRA("Adsterra"),
    MONETAG("Monetag"),
    PROPELLERADS("PropellerAds"),
    HILLTOPADS("HilltopAds"),
    CUSTOM_SMARTLINK("Custom Smartlink"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): MonetizationProvider = entries.firstOrNull { it.name == raw } ?: CUSTOM_SMARTLINK
    }
}

enum class CampaignStatus(val label: String) {
    ACTIVE("Active"),
    PAUSED("Paused"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String): CampaignStatus = entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class VpnEngine(val label: String) {
    AUTO("Auto"),
    OPENVPN("OpenVPN"),
    WIREGUARD("WireGuard"),
    WARP("WARP");

    companion object {
        fun fromRaw(raw: String): VpnEngine = entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class LogCategory(val label: String) {
    INFO("Info"),
    POPUP("Popup"),
    ERROR("Error"),
    METADATA("Meta"),
    WORKFLOW("Flow"),
    NETWORK("Net"),
    SCROLL("Scroll"),
    REFRESH("Refresh");

    companion object {
        fun fromRaw(raw: String): LogCategory = entries.firstOrNull { it.name == raw } ?: INFO
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Operator",
    val email: String? = null,
    val themeMode: String = ThemeMode.DARK.name,
    val defaultTabs: Long = 3L,
    val refreshIntervalSec: Long = 30L,
    val scrollIntervalSec: Long = 10L,
    val lowMemoryThresholdMb: Long = 256L,
    val keepAlive: Boolean = false,
    val autoResume: Boolean = false,
    val selectedDeviceId: String = "google_pixel",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Workflow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val mode: String = TestingMode.SCROLL_REFRESH.name,
    val targetUrls: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val tabCount: Long = 2L,
    val refreshIntervalSec: Long = 30L,
    val scrollIntervalSec: Long = 10L,
    val sessionDurationSec: Long = 60L,
    val scheduleLabel: String = "Manual",
    val status: String = WorkflowStatus.IDLE.name,
    val humanTiming: Boolean = true,
    val lowMemoryPause: Boolean = true,
    val deviceProfileId: String = "google_pixel",
    val runsCount: Long = 0L,
    val scrollsCount: Long = 0L,
    val refreshesCount: Long = 0L,
    val errorCount: Long = 0L,
    val lastError: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonetizationCampaign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val provider: String = MonetizationProvider.CUSTOM_SMARTLINK.name,
    val campaignName: String = "",
    val baseUrl: String = "",
    val trackingUrl: String = "",
    val utmSource: String = "smartlink",
    val countryCode: String = "US",
    val status: String = CampaignStatus.ACTIVE.name,
    val verifiedVisitors: Long = 0L,
    val validClicks: Long = 0L,
    val verifiedEarningsUsd: Double = 0.0,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VpnProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val engine: String = VpnEngine.WIREGUARD.name,
    val countryCode: String = "US",
    val countryName: String = "United States",
    val endpoint: String = "",
    val port: Long = 51820L,
    val autoConnect: Boolean = false,
    val autoFailover: Boolean = true,
    val maxLatencyMs: Long = 3500L,
    val lastLatencyMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = LogCategory.INFO.name,
    val tabLabel: String = "T1",
    val url: String = "",
    val message: String = "",
    val pageTitle: String? = null,
    val httpStatus: Long = 0L,
    val loadTimeMs: Long = 0L,
    val popupDetected: Boolean = false,
    val brokenPage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class PageMetadata(
    val title: String = "",
    val description: String = "",
    val canonical: String = "",
    val hasViewport: Boolean = false,
    val linksCount: Int = 0,
    val imagesCount: Int = 0,
    val brokenImages: Int = 0,
    val scrollHeight: Int = 0
)

data class BrowserTabState(
    val tabId: String,
    val label: String,
    val url: String,
    val title: String = "Ready",
    val deviceProfileId: String = "google_pixel",
    val viewportMode: ViewportMode = ViewportMode.MOBILE,
    val loading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val scrolls: Int = 0,
    val refreshes: Int = 0,
    val popupsBlocked: Int = 0,
    val errorCount: Int = 0,
    val lastHttpStatus: Int = 0,
    val lastLoadTimeMs: Int = 0,
    val metadata: PageMetadata? = null,
    val logs: List<TabLogEntry> = emptyList(),
    val statusText: String = "Ready"
)

data class TabLogEntry(
    val timestamp: Long,
    val category: LogCategory,
    val message: String
)

enum class ViewportMode(val label: String) {
    MIXED("Mixed"),
    MOBILE("Mobile"),
    DESKTOP("Desktop")
}

data class ActiveSessionState(
    val running: Boolean = false,
    val paused: Boolean = false,
    val workflowId: String? = null,
    val workflowName: String = "QA Agent Session",
    val mode: TestingMode = TestingMode.SCROLL_REFRESH,
    val totalDurationSec: Int = 60,
    val elapsedSec: Int = 0,
    val scrolls: Int = 0,
    val refreshes: Int = 0,
    val errors: Int = 0,
    val statusMessage: String = "Ready",
    val pausedReason: String? = null
)
