package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DeviceProfiles
import com.example.core.SafeWebUtils
import com.example.data.ActiveSessionState
import com.example.data.ActivityLog
import com.example.data.GeneratedWorkflowDraft
import com.example.data.TestingMode
import com.example.data.UiState
import com.example.data.Workflow
import com.example.data.WorkflowStatus
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky

@Composable
fun AutomationScreen(
    workflows: List<Workflow>,
    logs: List<ActivityLog>,
    sessionState: ActiveSessionState,
    aiWorkflowState: UiState<GeneratedWorkflowDraft>?,
    aiDiagnosticsState: UiState<String>?,
    onSaveWorkflow: (Workflow) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onStartWorkflow: (Workflow) -> Unit,
    onTogglePause: () -> Unit,
    onStopSession: () -> Unit,
    onGenerateAiWorkflow: (String, String, String) -> Unit,
    onClearAiWorkflow: () -> Unit,
    onAnalyzeLogs: () -> Unit,
    onClearDiagnostics: () -> Unit,
    modifier: Modifier = Modifier
) {
    var name by remember { mutableStateOf("") }
    var urlsText by remember { mutableStateOf("https://example.com") }
    var selectedMode by remember { mutableStateOf(TestingMode.SCROLL_REFRESH) }
    var tabCount by remember { mutableIntStateOf(2) }
    var refreshSec by remember { mutableIntStateOf(30) }
    var scrollSec by remember { mutableIntStateOf(10) }
    var durationSec by remember { mutableIntStateOf(60) }
    var scheduleLabel by remember { mutableStateOf("Manual") }
    var selectedDeviceId by remember { mutableStateOf(DeviceProfiles.DEFAULT.id) }
    var humanTiming by remember { mutableStateOf(true) }
    var lowMemoryPause by remember { mutableStateOf(true) }
    var steps by remember { mutableStateOf(listOf("Load target URL", "Verify viewport meta tag", "Scroll & monitor errors", "Capture page metadata")) }
    var newStepText by remember { mutableStateOf("") }
    var aiGoal by remember { mutableStateOf("") }

    // Apply generated AI draft automatically when ready
    LaunchedEffect(aiWorkflowState) {
        if (aiWorkflowState is UiState.Success) {
            val draft = aiWorkflowState.data
            name = draft.name
            selectedMode = draft.mode
            steps = draft.steps
            refreshSec = draft.refreshIntervalSec
            scrollSec = draft.scrollIntervalSec
            durationSec = draft.sessionDurationSec
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "AI Automation",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                StatusPill(
                    text = if (sessionState.running) sessionState.statusMessage else "${workflows.size} Saved",
                    tone = if (sessionState.running) BadgeTone.ACTIVE else BadgeTone.INFO
                )
            }
        }

        // Live Session Monitor Card (if active)
        if (sessionState.running) {
            item {
                SmartCard(borderColor = EmeraldActive.copy(alpha = 0.55f), contentPadding = 14) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sessionState.workflowName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${sessionState.mode.label} • ${sessionState.elapsedSec}s / ${sessionState.totalDurationSec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = if (sessionState.paused) "Paused" else "Running",
                            tone = if (sessionState.paused) BadgeTone.WARNING else BadgeTone.ACTIVE
                        )
                    }
                    sessionState.pausedReason?.let { reason ->
                        Spacer(Modifier.height(6.dp))
                        Text(reason, style = MaterialTheme.typography.bodySmall, color = AmberWarn)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = {
                            if (sessionState.totalDurationSec > 0) (sessionState.elapsedSec.toFloat() / sessionState.totalDurationSec).coerceIn(0f, 1f)
                            else 0f
                        },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        color = if (sessionState.paused) AmberWarn else EmeraldActive
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onTogglePause,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberWarn, contentColor = Color(0xFF1F1605)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(if (sessionState.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (sessionState.paused) "Resume" else "Pause")
                        }
                        Button(
                            onClick = onStopSession,
                            colors = ButtonDefaults.buttonColors(containerColor = CoralError, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        // Gemini AI Workflow Architect
        item {
            SmartCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f), contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.AutoAwesome, title = "Gemini AI Workflow Architect")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = aiGoal,
                    onValueChange = { aiGoal = it },
                    label = { Text("Describe QA test goal (e.g., Check mobile checkout layout & popups)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ai_goal_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onGenerateAiWorkflow(
                                aiGoal,
                                urlsText.split(",").firstOrNull().orEmpty(),
                                DeviceProfiles.byId(selectedDeviceId).name
                            )
                        },
                        enabled = aiWorkflowState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("generate_ai_workflow_button")
                    ) {
                        if (aiWorkflowState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Build Workflow")
                        }
                    }
                    OutlinedButton(
                        onClick = onAnalyzeLogs,
                        enabled = aiDiagnosticsState !is UiState.Loading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp).testTag("ai_analyze_logs_button")
                    ) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Analyze Logs")
                    }
                }
                when (aiWorkflowState) {
                    is UiState.Success -> {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Applied AI draft: ${aiWorkflowState.data.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldActive,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onClearAiWorkflow) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    is UiState.Error -> {
                        Spacer(Modifier.height(8.dp))
                        Text(aiWorkflowState.message, style = MaterialTheme.typography.bodySmall, color = CoralError)
                    }
                    else -> Unit
                }
                when (aiDiagnosticsState) {
                    is UiState.Loading -> {
                        Spacer(Modifier.height(8.dp))
                        Text("Analyzing ${logs.size} QA events with Gemini...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    is UiState.Success -> {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("AI QA Diagnostics", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = onClearDiagnostics) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss diagnostics", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(aiDiagnosticsState.data, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                    is UiState.Error -> {
                        Spacer(Modifier.height(8.dp))
                        Text(aiDiagnosticsState.message, style = MaterialTheme.typography.bodySmall, color = CoralError)
                    }
                    else -> Unit
                }
            }
        }

        // Custom Workflow Builder (matching New Automation screenshot)
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.Tune, title = "Target & Testing Mode")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Workflow Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workflow_name_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlsText,
                    onValueChange = { urlsText = it },
                    label = { Text("Target URLs (comma-separated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("workflow_urls_input")
                )
                Spacer(Modifier.height(10.dp))
                Text("Quick Presets", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("Light" to Triple(1, 45, 15), "Balanced" to Triple(3, 30, 10), "Deep QA" to Triple(5, 20, 6)).forEach { (label, preset) ->
                        OutlinedButton(
                            onClick = {
                                tabCount = preset.first
                                refreshSec = preset.second
                                scrollSec = preset.third
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Testing Mode (QA Sandbox Only)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TestingMode.entries.chunked(2).forEach { rowModes ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowModes.forEach { mode ->
                                val selected = selectedMode == mode
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) CobaltPrimary else MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedMode = mode }
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Tabs", style = MaterialTheme.typography.titleSmall)
                    StatusPill(text = "$tabCount", tone = BadgeTone.INFO, showDot = false)
                }
                Slider(value = tabCount.toFloat(), onValueChange = { tabCount = it.toInt() }, valueRange = 1f..10f, steps = 8)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = refreshSec.toString(),
                        onValueChange = { refreshSec = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(5, 300) ?: refreshSec },
                        label = { Text("Refresh (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = scrollSec.toString(),
                        onValueChange = { scrollSec = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(3, 120) ?: scrollSec },
                        label = { Text("Scroll (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationSec.toString(),
                        onValueChange = { durationSec = it.filter(Char::isDigit).toIntOrNull()?.coerceIn(15, 3600) ?: durationSec },
                        label = { Text("Run (s)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Manual", "Hourly QA", "Daily 09:00", "Weekly Audit").forEach { sched ->
                        FilterChip(
                            selected = scheduleLabel == sched,
                            onClick = { scheduleLabel = sched },
                            label = { Text(sched) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CobaltPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeviceProfiles.ALL.forEach { d ->
                        FilterChip(
                            selected = selectedDeviceId == d.id,
                            onClick = { selectedDeviceId = d.id },
                            label = { Text(d.shortName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Human-Paced Timing", style = MaterialTheme.typography.titleSmall)
                        Text("Smooth interval pacing for readability tests", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = humanTiming, onCheckedChange = { humanTiming = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Low-Memory Auto-Pause", style = MaterialTheme.typography.titleSmall)
                        Text("Pause automatically when free RAM drops low", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = lowMemoryPause, onCheckedChange = { lowMemoryPause = it })
                }

                Spacer(Modifier.height(10.dp))
                Text("Workflow Steps (${steps.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                steps.forEachIndexed { idx, step ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(start = 10.dp, end = 2.dp)
                    ) {
                        Text("${idx + 1}.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(step, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        IconButton(onClick = { steps = steps.filterIndexed { i, _ -> i != idx } }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove step", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        label = { Text("Add step") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newStepText.isNotBlank() && steps.size < 20) {
                                steps = steps + newStepText.trim()
                                newStepText = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add workflow step")
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            val parsedUrls = urlsText.split(",")
                                .map { SafeWebUtils.normalizeUrl(it) }
                                .filter { SafeWebUtils.isSafeHttpUrl(it) }
                                .ifEmpty { listOf("https://example.com") }
                            val wf = Workflow(
                                name = name.trim().ifBlank { "${selectedMode.label} QA" },
                                mode = selectedMode.name,
                                targetUrls = parsedUrls,
                                steps = steps,
                                tabCount = tabCount.toLong(),
                                refreshIntervalSec = refreshSec.toLong(),
                                scrollIntervalSec = scrollSec.toLong(),
                                sessionDurationSec = durationSec.toLong(),
                                scheduleLabel = scheduleLabel,
                                status = if (scheduleLabel == "Manual") WorkflowStatus.IDLE.name else WorkflowStatus.SCHEDULED.name,
                                humanTiming = humanTiming,
                                lowMemoryPause = lowMemoryPause,
                                deviceProfileId = selectedDeviceId
                            )
                            onSaveWorkflow(wf)
                            name = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IceSky, contentColor = Color(0xFF0A1D3A)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_workflow_button")
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Workflow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Saved Workflows List
        item {
            SectionHeader(icon = Icons.Rounded.PlayArrow, title = "Saved Workflows (${workflows.size})")
        }
        if (workflows.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.Schedule,
                    title = "No saved workflows yet",
                    message = "Save a workflow above or generate one with Gemini AI to execute repeatable QA checks."
                )
            }
        } else {
            items(workflows, key = { it.id }) { wf ->
                SmartCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(wf.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${TestingMode.fromRaw(wf.mode).label} • ${wf.scheduleLabel} • ${wf.steps.size} steps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Runs: ${wf.runsCount} • Scrolls: ${wf.scrollsCount} • Reloads: ${wf.refreshesCount} • Errors: ${wf.errorCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        StatusPill(
                            text = WorkflowStatus.fromRaw(wf.status).label,
                            tone = when (WorkflowStatus.fromRaw(wf.status)) {
                                WorkflowStatus.RUNNING -> BadgeTone.ACTIVE
                                WorkflowStatus.PAUSED, WorkflowStatus.SCHEDULED -> BadgeTone.WARNING
                                WorkflowStatus.ERROR -> BadgeTone.ERROR
                                else -> BadgeTone.NEUTRAL
                            },
                            showDot = false
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStartWorkflow(wf) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start")
                        }
                        OutlinedButton(
                            onClick = { onDeleteWorkflow(wf.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete workflow", tint = CoralError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
