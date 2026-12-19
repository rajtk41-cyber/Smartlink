package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.NetworkSnapshot
import com.example.data.ActiveSessionState
import com.example.data.ActivityLog
import com.example.data.LogCategory
import com.example.data.MonetizationCampaign
import com.example.data.Workflow
import com.example.data.WorkflowStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun DashboardScreen(
    displayName: String,
    tabCount: Int,
    sessionState: ActiveSessionState,
    networkSnapshot: NetworkSnapshot,
    workflows: List<Workflow>,
    campaigns: List<MonetizationCampaign>,
    logs: List<ActivityLog>,
    onNewAutomation: () -> Unit,
    onOpenAgent: () -> Unit,
    onOpenVpn: () -> Unit,
    onOpenMonetization: () -> Unit,
    onOpenProfile: () -> Unit,
    onStartWorkflow: (Workflow) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeWorkflowCount = remember(workflows, sessionState.running) {
        workflows.count { it.status == WorkflowStatus.RUNNING.name } + if (sessionState.running && sessionState.workflowId == null) 1 else 0
    }
    val scheduledCount = remember(workflows) {
        workflows.count { it.status == WorkflowStatus.SCHEDULED.name || it.scheduleLabel.lowercase() != "manual" }
    }
    val totalVisitors = remember(campaigns) { campaigns.sumOf { it.verifiedVisitors } }
    val totalValidClicks = remember(campaigns) { campaigns.sumOf { it.validClicks } }
    val totalEarnings = remember(campaigns) { campaigns.sumOf { it.verifiedEarningsUsd } }
    val errorLogs = remember(logs) {
        logs.filter { it.category == LogCategory.ERROR.name || it.brokenPage || it.popupDetected }
    }
    val trafficQualityPct = remember(totalVisitors, totalValidClicks, errorLogs.size, logs.size) {
        if (logs.isEmpty() && totalVisitors == 0L) null
        else if (totalVisitors > 0L) {
            ((totalValidClicks.toDouble() / totalVisitors.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        } else {
            val clean = (logs.size - errorLogs.size).coerceAtLeast(0)
            (clean.toDouble() / logs.size.toDouble()) * 100.0
        }
    }
    val countryBreakdown = remember(campaigns) {
        campaigns.groupBy { it.countryCode.uppercase().ifBlank { "US" } }
            .mapValues { (_, list) -> list.sumOf { it.verifiedVisitors } to list.sumOf { it.verifiedEarningsUsd } }
            .entries.sortedByDescending { it.value.first }
            .take(5)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "AutoPilot",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, if (networkSnapshot.vpnActive) EmeraldActive.copy(0.5f) else MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clickable(onClick = onOpenVpn)
                        .testTag("header_vpn_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (networkSnapshot.vpnActive) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (networkSnapshot.vpnActive) "VPN On" else "VPN Off",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (networkSnapshot.vpnActive) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .size(40.dp)
                        .clickable(onClick = onOpenProfile)
                        .testTag("header_avatar_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "S",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Hero Greeting Card (matching AutoPilot screenshot)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF17253D), Color(0xFF121A28))
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Hi, ${displayName.substringBefore(" ").ifBlank { "Operator" }}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = sessionState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = when {
                                sessionState.running && sessionState.paused -> "Paused"
                                sessionState.running -> "Running"
                                else -> "Idle"
                            },
                            tone = when {
                                sessionState.running && sessionState.paused -> BadgeTone.WARNING
                                sessionState.running -> BadgeTone.ACTIVE
                                else -> BadgeTone.NEUTRAL
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Active",
                            value = activeWorkflowCount.toString(),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Tabs",
                            value = tabCount.toString(),
                            valueColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Schedules",
                            value = scheduledCount.toString(),
                            valueColor = AmberWarn,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Network: ${networkSnapshot.transportLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (networkSnapshot.connected) EmeraldActive else CoralError
                        )
                        Text(
                            text = "${networkSnapshot.availableMemoryMb} MB RAM free",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Button(
                        onClick = onNewAutomation,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IceSky,
                            contentColor = Color(0xFF0A1D3A)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("dashboard_new_automation_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "New Automation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Monetization & Verified Metrics Entry Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMonetization)
                    .testTag("dashboard_monetization_card"),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF10243C),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Universal Monetization Manager",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${campaigns.size} campaigns • Adsterra, Monetag & Smartlinks",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "Open Monetization Manager",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Verified Traffic & Earnings Grid (ZERO fake statistics!)
        item {
            SectionHeader(
                icon = Icons.Rounded.Analytics,
                title = "Verified Analytics",
                trailing = {
                    StatusPill(text = "Real Data Only", tone = BadgeTone.ACTIVE, showDot = false)
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Actual Visitors",
                    value = totalVisitors.toString(),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Valid Clicks",
                    value = totalValidClicks.toString(),
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricTile(
                    label = "Verified Earnings",
                    value = "$${"%.2f".format(totalEarnings)}",
                    valueColor = EmeraldActive,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "QA Health / Quality",
                    value = if (trafficQualityPct == null) "—" else "${"%.0f".format(trafficQualityPct)}%",
                    valueColor = if ((trafficQualityPct ?: 100.0) >= 80.0) EmeraldActive else AmberWarn,
                    subtitle = if (trafficQualityPct == null) "No logs yet" else "${logs.size} events checked",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Country Analytics
        item {
            SectionHeader(icon = Icons.Rounded.Public, title = "Country Analytics")
            Spacer(Modifier.height(8.dp))
            if (countryBreakdown.isEmpty()) {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.Public,
                    title = "No verified country metrics yet",
                    message = "Add campaigns with real provider stats in Monetization Manager to view country breakdowns."
                )
            } else {
                SmartCard(contentPadding = 14) {
                    val maxVis = countryBreakdown.maxOf { it.value.first }.coerceAtLeast(1L)
                    countryBreakdown.forEachIndexed { index, (code, stats) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = code,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${stats.first} visits • $${"%.2f".format(stats.second)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldActive
                                )
                            }
                            LinearProgressIndicator(
                                progress = { stats.first.toFloat() / maxVis.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        }
                        if (index < countryBreakdown.lastIndex) Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }

        // Active Tasks
        item {
            SectionHeader(
                icon = Icons.Rounded.PlayArrow,
                title = "Active Tasks",
                trailing = {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable(onClick = onOpenAgent)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Tab, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text("Open Agent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            )
            Spacer(Modifier.height(8.dp))
            if (sessionState.running) {
                SmartCard(borderColor = EmeraldActive.copy(alpha = 0.5f), contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(sessionState.workflowName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        StatusPill(
                            text = if (sessionState.paused) "Paused" else "Running",
                            tone = if (sessionState.paused) BadgeTone.WARNING else BadgeTone.ACTIVE
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${sessionState.mode.label} • ${sessionState.elapsedSec}s / ${sessionState.totalDurationSec}s • ${sessionState.scrolls} scrolls • ${sessionState.refreshes} reloads",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (sessionState.totalDurationSec > 0) (sessionState.elapsedSec.toFloat() / sessionState.totalDurationSec).coerceIn(0f, 1f)
                            else 0f
                        },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = EmeraldActive,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            } else {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.PlayArrow,
                    title = "No active tasks",
                    message = "Start a QA browser workflow or open the Popup & Content Testing Agent."
                )
            }
        }

        // Scheduled / Saved Workflows
        item {
            SectionHeader(
                icon = Icons.Rounded.Schedule,
                title = "Workflows & Schedules (${workflows.size})"
            )
        }
        if (workflows.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.Schedule,
                    title = "No workflows yet",
                    message = "Tap '+ New Automation' to create a custom QA workflow or generate one with Gemini AI."
                )
            }
        } else {
            items(workflows.take(4), key = { it.id }) { wf ->
                SmartCard(
                    modifier = Modifier.clickable { onStartWorkflow(wf) },
                    contentPadding = 14
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wf.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${wf.scheduleLabel} • ${wf.steps.size} steps • ${wf.tabCount} tabs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = WorkflowStatus.fromRaw(wf.status).label,
                            tone = when (WorkflowStatus.fromRaw(wf.status)) {
                                WorkflowStatus.RUNNING -> BadgeTone.ACTIVE
                                WorkflowStatus.PAUSED, WorkflowStatus.SCHEDULED -> BadgeTone.WARNING
                                WorkflowStatus.ERROR -> BadgeTone.ERROR
                                else -> BadgeTone.NEUTRAL
                            }
                        )
                    }
                }
            }
        }

        // Error & Popup Logs
        item {
            SectionHeader(
                icon = Icons.Rounded.BugReport,
                title = "Error & Popup Logs (${errorLogs.size})"
            )
        }
        if (errorLogs.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.Security,
                    title = "No page errors or popups recorded",
                    message = "Real HTTP, console, and blocked popup events from your WebView QA sessions appear here."
                )
            }
        } else {
            items(errorLogs.take(5), key = { it.id }) { log ->
                SmartCard(
                    borderColor = if (log.brokenPage) CoralError.copy(alpha = 0.45f) else AmberWarn.copy(alpha = 0.45f),
                    contentPadding = 12
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = if (log.popupDetected) "Popup" else "HTTP ${log.httpStatus}",
                            tone = if (log.brokenPage) BadgeTone.ERROR else BadgeTone.WARNING,
                            showDot = false
                        )
                        Text(
                            text = log.tabLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = log.message,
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
