package com.example.ui.screens

import android.annotation.SuppressLint
import android.os.Message
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.DeviceProfiles
import com.example.core.SafeWebUtils
import com.example.data.ActiveSessionState
import com.example.data.BrowserTabState
import com.example.data.LogCategory
import com.example.data.PageMetadata
import com.example.data.TestingMode
import com.example.data.ViewportMode
import com.example.ui.BrowserCommand
import com.example.ui.components.BadgeTone
import com.example.ui.components.ComplianceNoticeBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BrowserAgentScreen(
    tabs: List<BrowserTabState>,
    selectedTabId: String,
    sessionState: ActiveSessionState,
    commands: SharedFlow<BrowserCommand>,
    onAddTab: () -> Unit,
    onRemoveTab: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onUpdateUrl: (String, String) -> Unit,
    onSelectDevice: (String, String) -> Unit,
    onSelectViewport: (String, ViewportMode) -> Unit,
    onReload: (String) -> Unit,
    onGoBack: (String) -> Unit,
    onGoForward: (String) -> Unit,
    onStopLoad: (String) -> Unit,
    onExtractMetadata: (String) -> Unit,
    onScrollOnce: (String) -> Unit,
    onStartAgent: (Int, Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onStopAgent: () -> Unit,
    onTabProgress: (String, Int, Boolean, Boolean, Boolean) -> Unit,
    onTabFinished: (String, String, String, Int) -> Unit,
    onTabPopup: (String, String) -> Unit,
    onTabError: (String, String, Int, String) -> Unit,
    onTabMetadata: (String, String, PageMetadata) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTab = tabs.firstOrNull { it.tabId == selectedTabId } ?: tabs.firstOrNull()
    var urlInput by remember(activeTab?.tabId, activeTab?.url) {
        mutableStateOf(activeTab?.url ?: "https://example.com")
    }
    var sessionSeconds by remember { mutableIntStateOf(60) }
    var scrollRefreshEnabled by remember { mutableStateOf(true) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Popup & Content Agent",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = when {
                        sessionState.running && sessionState.paused -> "Paused"
                        sessionState.running -> "Running"
                        else -> "Ready"
                    },
                    tone = when {
                        sessionState.running && sessionState.paused -> BadgeTone.WARNING
                        sessionState.running -> BadgeTone.ACTIVE
                        else -> BadgeTone.NEUTRAL
                    }
                )
            }
        }

        // Compliance Banner
        item {
            ComplianceNoticeBanner(
                icon = Icons.Rounded.Shield,
                title = "Safe QA Testing Sandbox",
                body = "Detects popups, HTTP/JS errors & metadata in real WebView. Never clicks ads, affiliate links, or monetization CTAs.",
                tone = BadgeTone.ACTIVE
            )
        }

        // Multi-Tab Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Browser Tabs (${tabs.size}/10)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Button(
                    onClick = onAddTab,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_browser_tab_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Tab", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs, key = { it.tabId }) { tab ->
                    val selected = tab.tabId == activeTab?.tabId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .clickable { onSelectTab(tab.tabId) }
                            .testTag("browser_tab_${tab.label}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) CobaltPrimary else MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.widthIn(max = 110.dp)) {
                                Text(
                                    text = SafeWebUtils.extractHost(tab.url),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tab.statusText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tab.errorCount > 0) CoralError else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onRemoveTab(tab.tabId) },
                                modifier = Modifier.testTag("close_tab_${tab.label}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close ${tab.label}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // URL Bar & Navigation Controls
        if (activeTab != null) {
            item {
                SmartCard(contentPadding = 12) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            singleLine = true,
                            label = { Text("${activeTab.label} Target URL") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { onUpdateUrl(activeTab.tabId, urlInput) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_url_input")
                        )
                        Button(
                            onClick = { onUpdateUrl(activeTab.tabId, urlInput) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("browser_go_button")
                        ) {
                            Text("Go")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row {
                            IconButton(onClick = { onGoBack(activeTab.tabId) }, enabled = activeTab.canGoBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                            IconButton(onClick = { onGoForward(activeTab.tabId) }, enabled = activeTab.canGoForward) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                            }
                            IconButton(onClick = {
                                if (activeTab.loading) onStopLoad(activeTab.tabId) else onReload(activeTab.tabId)
                            }) {
                                Icon(
                                    imageVector = if (activeTab.loading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                    contentDescription = if (activeTab.loading) "Stop loading" else "Reload"
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clickable { onExtractMetadata(activeTab.tabId) }
                                    .testTag("extract_metadata_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.DataObject, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text("Inspect", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.clickable { onScrollOnce(activeTab.tabId) }
                            ) {
                                Text(
                                    text = "Scroll",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                    if (activeTab.loading) {
                        LinearProgressIndicator(
                            progress = { (activeTab.progress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(3.dp)
                        )
                    }
                }
            }

            // 10 Device Compatibility Profiles + Viewport Mode
            item {
                val currentProfile = DeviceProfiles.byId(activeTab.deviceProfileId)
                SmartCard(contentPadding = 12) {
                    SectionHeader(
                        icon = Icons.Rounded.Devices,
                        title = "Device Preview (${currentProfile.name})",
                        trailing = {
                            Text(
                                "${currentProfile.widthDp}×${currentProfile.heightDp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    // Mixed / Mobile / Desktop segmented control
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ViewportMode.entries.forEach { mode ->
                            val isSelected = activeTab.viewportMode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) IceSky else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectViewport(activeTab.tabId, mode) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (mode) {
                                            ViewportMode.MIXED -> Icons.Rounded.SwapHoriz
                                            ViewportMode.MOBILE -> Icons.Rounded.Smartphone
                                            ViewportMode.DESKTOP -> Icons.Rounded.DesktopWindows
                                        },
                                        contentDescription = null,
                                        tint = if (isSelected) Color(0xFF0A1D3A) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color(0xFF0A1D3A) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // 10 Device Profiles Horizontal Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeviceProfiles.ALL.forEach { profile ->
                            FilterChip(
                                selected = activeTab.deviceProfileId == profile.id,
                                onClick = { onSelectDevice(activeTab.tabId, profile.id) },
                                label = { Text("${profile.shortName} (${profile.widthDp}w)", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CobaltPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Live Android WebView Preview Frame
            item {
                val device = DeviceProfiles.byId(activeTab.deviceProfileId)
                val previewMaxWidth = when {
                    activeTab.viewportMode == ViewportMode.DESKTOP || device.isDesktop -> 900.dp
                    device.widthDp <= 340 -> 280.dp
                    device.widthDp <= 395 -> 340.dp
                    else -> 400.dp
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineStrongOrDefault()),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${activeTab.label} • ${activeTab.title.take(26)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${activeTab.scrolls}↕ ${activeTab.refreshes}↻ ${activeTab.popupsBlocked}⛨ ${activeTab.errorCount}!",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeTab.errorCount > 0) CoralError else MaterialTheme.colorScheme.primary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .widthIn(max = previewMaxWidth)
                                .fillMaxWidth()
                                .height(310.dp)
                                .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                                .background(Color.White)
                        ) {
                            QaWebViewContainer(
                                tab = activeTab,
                                commands = commands,
                                onProgress = { p, loading, back, fwd -> onTabProgress(activeTab.tabId, p, loading, back, fwd) },
                                onFinished = { url, title, loadMs -> onTabFinished(activeTab.tabId, url, title, loadMs) },
                                onPopup = { url -> onTabPopup(activeTab.tabId, url) },
                                onError = { url, status, desc -> onTabError(activeTab.tabId, url, status, desc) },
                                onMetadata = { url, meta -> onTabMetadata(activeTab.tabId, url, meta) }
                            )
                        }
                    }
                }
            }

            // Session Timer & Start/Pause/Stop QA Agent Controls
            item {
                SmartCard(contentPadding = 14) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Session Timer", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        StatusPill(text = "${sessionSeconds}s", tone = BadgeTone.INFO, showDot = false)
                    }
                    Slider(
                        value = sessionSeconds.toFloat(),
                        onValueChange = { sessionSeconds = it.toInt() },
                        valueRange = 30f..300f,
                        steps = 8
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30 to "30s", 60 to "1m", 120 to "2m", 180 to "3m", 300 to "5m").forEach { (sec, lbl) ->
                            val active = sessionSeconds == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) CobaltPrimary else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { sessionSeconds = sec }
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Scroll & Refresh Testing", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Visual QA layout testing only", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = scrollRefreshEnabled,
                            onCheckedChange = { scrollRefreshEnabled = it }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!sessionState.running) {
                        Button(
                            onClick = { onStartAgent(sessionSeconds, scrollRefreshEnabled) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("start_agent_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Start QA Agent", style = MaterialTheme.typography.titleMedium)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onTogglePause,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = Color(0xFF1F1605)),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("pause_agent_button")
                            ) {
                                Icon(if (sessionState.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (sessionState.paused) "Resume" else "Pause")
                            }
                            Button(
                                onClick = onStopAgent,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CoralError, contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("stop_agent_button")
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Stop")
                            }
                        }
                    }
                }
            }

            // Metadata Card (when extracted)
            activeTab.metadata?.let { meta ->
                item {
                    SmartCard(contentPadding = 12) {
                        SectionHeader(icon = Icons.Rounded.DataObject, title = "Extracted Page Metadata")
                        Spacer(Modifier.height(6.dp))
                        Text("Title: ${meta.title.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        if (meta.description.isNotBlank()) {
                            Text("Description: ${meta.description}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Viewport meta: ${if (meta.hasViewport) "Present" else "Missing"} • Links: ${meta.linksCount} • Images: ${meta.imagesCount} • Broken: ${meta.brokenImages}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (meta.brokenImages > 0 || !meta.hasViewport) AmberWarn else EmeraldActive
                        )
                    }
                }
            }

            // Individual Tab Live Activity Logs
            item {
                SectionHeader(
                    icon = Icons.Rounded.Shield,
                    title = "${activeTab.label} Live Activity (${activeTab.logs.size})"
                )
            }
            if (activeTab.logs.isEmpty()) {
                item {
                    SmartCard(contentPadding = 14) {
                        Text(
                            "Navigate to a URL or tap Inspect / Start QA Agent to stream live events for ${activeTab.label}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(activeTab.logs.take(15)) { entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = timeFormatter.format(Date(entry.timestamp)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusPill(
                                text = entry.category.label,
                                tone = when (entry.category) {
                                    LogCategory.ERROR -> BadgeTone.ERROR
                                    LogCategory.POPUP -> BadgeTone.WARNING
                                    LogCategory.REFRESH, LogCategory.WORKFLOW -> BadgeTone.ACTIVE
                                    LogCategory.SCROLL, LogCategory.METADATA -> BadgeTone.INFO
                                    else -> BadgeTone.NEUTRAL
                                },
                                showDot = false
                            )
                            Text(
                                text = entry.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("ComposableNaming")
@Composable
private fun androidx.compose.material3.ColorScheme.outlineStrongOrDefault(): Color = outlineVariant

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun QaWebViewContainer(
    tab: BrowserTabState,
    commands: SharedFlow<BrowserCommand>,
    onProgress: (Int, Boolean, Boolean, Boolean) -> Unit,
    onFinished: (String, String, Int) -> Unit,
    onPopup: (String) -> Unit,
    onError: (String, Int, String) -> Unit,
    onMetadata: (String, PageMetadata) -> Unit
) {
    val context = LocalContext.current
    val loadStartRef = remember(tab.tabId) { mutableLongStateOf(System.currentTimeMillis()) }
    val webViewRef = remember(tab.tabId) { mutableStateOf<WebView?>(null) }

    val device = DeviceProfiles.byId(tab.deviceProfileId)
    val effectiveUa = when (tab.viewportMode) {
        ViewportMode.DESKTOP -> DeviceProfiles.ALL.last().userAgent
        else -> device.userAgent
    }

    LaunchedEffect(tab.tabId, effectiveUa) {
        webViewRef.value?.settings?.userAgentString = effectiveUa
    }

    LaunchedEffect(tab.tabId, commands) {
        commands.collect { cmd ->
            val wv = webViewRef.value ?: return@collect
            when (cmd) {
                is BrowserCommand.LoadUrl -> if (cmd.tabId == tab.tabId && SafeWebUtils.isSafeHttpUrl(cmd.url)) {
                    loadStartRef.longValue = System.currentTimeMillis()
                    wv.loadUrl(cmd.url)
                }
                is BrowserCommand.Reload -> if (cmd.tabId == tab.tabId) {
                    loadStartRef.longValue = System.currentTimeMillis()
                    wv.reload()
                }
                is BrowserCommand.Scroll -> if (cmd.tabId == tab.tabId) {
                    wv.evaluateJavascript(String.format(Locale.US, SafeWebUtils.SAFE_QA_SCROLL_JS, cmd.deltaPx), null)
                }
                is BrowserCommand.GoBack -> if (cmd.tabId == tab.tabId && wv.canGoBack()) wv.goBack()
                is BrowserCommand.GoForward -> if (cmd.tabId == tab.tabId && wv.canGoForward()) wv.goForward()
                is BrowserCommand.Stop -> if (cmd.tabId == tab.tabId) wv.stopLoading()
                is BrowserCommand.ExtractMetadata -> if (cmd.tabId == tab.tabId) {
                    wv.evaluateJavascript(SafeWebUtils.PASSIVE_METADATA_JS) { raw ->
                        try {
                            val unescaped = JSONObject("{\"v\":$raw}").optString("v", "")
                            if (unescaped.isNotBlank()) {
                                val obj = JSONObject(unescaped)
                                onMetadata(
                                    wv.url ?: tab.url,
                                    PageMetadata(
                                        title = obj.optString("title", ""),
                                        description = obj.optString("description", ""),
                                        canonical = obj.optString("canonical", ""),
                                        hasViewport = obj.optBoolean("hasViewport", false),
                                        linksCount = obj.optInt("linksCount", 0),
                                        imagesCount = obj.optInt("imagesCount", 0),
                                        brokenImages = obj.optInt("brokenImages", 0),
                                        scrollHeight = obj.optInt("scrollHeight", 0)
                                    )
                                )
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }
    }

    AndroidView(
        factory = {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(true)
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.userAgentString = effectiveUa

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                        onProgress(newProgress, newProgress < 100, view.canGoBack(), view.canGoForward())
                    }

                    override fun onCreateWindow(
                        view: WebView,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        onPopup(view.url ?: tab.url)
                        return false // Block popup safely without auto-clicking or navigating
                    }

                    override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                        if (consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                            onError(
                                consoleMessage.sourceId().ifBlank { tab.url },
                                0,
                                "JS Error: ${consoleMessage.message().take(180)}"
                            )
                        }
                        return true
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        val elapsed = (System.currentTimeMillis() - loadStartRef.longValue).toInt().coerceAtLeast(1)
                        onFinished(url.orEmpty(), view.title.orEmpty(), elapsed)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            onError(request.url.toString(), 0, error.description?.toString() ?: "Load error")
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: WebResourceResponse
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                            onError(
                                request.url.toString(),
                                errorResponse.statusCode,
                                errorResponse.reasonPhrase.ifBlank { "HTTP Error" }
                            )
                        }
                    }
                }

                loadStartRef.longValue = System.currentTimeMillis()
                if (SafeWebUtils.isSafeHttpUrl(tab.url)) {
                    loadUrl(tab.url)
                }
                webViewRef.value = this
            }
        },
        update = { wv ->
            webViewRef.value = wv
        },
        modifier = Modifier.fillMaxSize()
    )

    DisposableEffect(tab.tabId) {
        onDispose {
            webViewRef.value?.stopLoading()
            webViewRef.value?.destroy()
            webViewRef.value = null
        }
    }
}
