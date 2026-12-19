package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.SafeWebUtils
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.StorageStats
import com.example.ui.components.BadgeTone
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky

@Composable
fun ProfileScreen(
    displayName: String,
    email: String?,
    profile: UserProfile?,
    storageStats: StorageStats,
    vpnPermissionGranted: Boolean,
    totalRuns: Long,
    totalRefreshes: Long,
    totalScrolls: Long,
    onUpdatePreferences: (ThemeMode, Int, Int, Int, Int, Boolean, Boolean, String) -> Unit,
    onVpnPermissionResult: (Boolean) -> Unit,
    onOpenMonetization: () -> Unit,
    onClearCache: () -> Unit,
    onClearLogs: () -> Unit,
    onExportBackupJson: () -> String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var themeMode by remember(profile?.themeMode) { mutableStateOf(ThemeMode.fromRaw(profile?.themeMode ?: ThemeMode.DARK.name)) }
    var defaultTabs by remember(profile?.defaultTabs) { mutableIntStateOf((profile?.defaultTabs ?: 3L).toInt()) }
    var refreshInterval by remember(profile?.refreshIntervalSec) { mutableIntStateOf((profile?.refreshIntervalSec ?: 30L).toInt()) }
    var scrollInterval by remember(profile?.scrollIntervalSec) { mutableIntStateOf((profile?.scrollIntervalSec ?: 10L).toInt()) }
    var memThreshold by remember(profile?.lowMemoryThresholdMb) { mutableIntStateOf((profile?.lowMemoryThresholdMb ?: 256L).toInt()) }
    var keepAlive by remember(profile?.keepAlive) { mutableStateOf(profile?.keepAlive ?: false) }
    var autoResume by remember(profile?.autoResume) { mutableStateOf(profile?.autoResume ?: false) }

    var notificationsAllowed by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> notificationsAllowed = granted }

    val vpnLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res -> onVpnPermissionResult(res.resultCode == Activity.RESULT_OK) }

    fun pushPrefs() {
        onUpdatePreferences(
            themeMode, defaultTabs, refreshInterval, scrollInterval,
            memThreshold, keepAlive, autoResume, profile?.selectedDeviceId ?: "google_pixel"
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Profile & System",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Account Card (matching Profile screenshot)
        item {
            SmartCard(contentPadding = 16) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "S",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(email ?: "Google Account", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        StatusPill(text = "Cloud Synced", tone = BadgeTone.INFO, showDot = false)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Sessions", totalRuns.toString(), modifier = Modifier.weight(1f))
                    MetricTile("Refreshes", totalRefreshes.toString(), modifier = Modifier.weight(1f))
                    MetricTile("Scrolls", totalScrolls.toString(), modifier = Modifier.weight(1f))
                }
            }
        }

        // Quick link to Universal Monetization Manager
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenMonetization),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = EmeraldActive)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Universal Monetization Manager", style = MaterialTheme.typography.titleSmall)
                        Text("Providers, Smartlinks & verified earnings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Preferences (synced to Firestore)
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.Tune, title = "Preferences")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple(ThemeMode.AUTO, "Auto", Icons.Rounded.AutoMode),
                        Triple(ThemeMode.LIGHT, "Light", Icons.Rounded.LightMode),
                        Triple(ThemeMode.DARK, "Dark", Icons.Rounded.DarkMode)
                    ).forEach { (mode, lbl, icon) ->
                        val active = themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) IceSky else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    themeMode = mode
                                    pushPrefs()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(icon, contentDescription = null, tint = if (active) Color(0xFF0A1D3A) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(lbl, style = MaterialTheme.typography.labelLarge, color = if (active) Color(0xFF0A1D3A) else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Default Tabs", style = MaterialTheme.typography.bodyMedium)
                    Text("$defaultTabs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = defaultTabs.toFloat(),
                    onValueChange = { defaultTabs = it.toInt() },
                    onValueChangeFinished = { pushPrefs() },
                    valueRange = 1f..10f,
                    steps = 8
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Refresh Interval", style = MaterialTheme.typography.bodyMedium)
                    Text("${refreshInterval}s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = refreshInterval.toFloat(),
                    onValueChange = { refreshInterval = it.toInt() },
                    onValueChangeFinished = { pushPrefs() },
                    valueRange = 10f..180f
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Scroll Interval", style = MaterialTheme.typography.bodyMedium)
                    Text("${scrollInterval}s", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = scrollInterval.toFloat(),
                    onValueChange = { scrollInterval = it.toInt() },
                    onValueChangeFinished = { pushPrefs() },
                    valueRange = 5f..60f
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Low-Memory Pause Threshold", style = MaterialTheme.typography.bodyMedium)
                    Text("${memThreshold} MB", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = memThreshold.toFloat(),
                    onValueChange = { memThreshold = it.toInt() },
                    onValueChangeFinished = { pushPrefs() },
                    valueRange = 128f..1024f
                )
            }
        }

        // System & Permissions
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.Shield, title = "System & Permissions")
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Keep Session Active", style = MaterialTheme.typography.titleSmall)
                        Text("Preference for active QA testing sessions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = keepAlive, onCheckedChange = { keepAlive = it; pushPrefs() })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Resume", style = MaterialTheme.typography.titleSmall)
                        Text("Prompt to restore saved QA workflows on open", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = autoResume, onCheckedChange = { autoResume = it; pushPrefs() })
                }
                Spacer(Modifier.height(8.dp))
                PermissionActionRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Notifications",
                    subtitle = if (notificationsAllowed) "Allowed" else "Runtime permission required on Android 13+",
                    granted = notificationsAllowed,
                    actionLabel = if (notificationsAllowed) "Allowed" else "Allow",
                    onClick = {
                        if (!notificationsAllowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                PermissionActionRow(
                    icon = Icons.Rounded.VpnKey,
                    title = "VPN Permission",
                    subtitle = if (vpnPermissionGranted) "OS tunnel permission granted" else "Tap to authorize VpnService",
                    granted = vpnPermissionGranted,
                    actionLabel = if (vpnPermissionGranted) "Allowed" else "Allow",
                    onClick = {
                        val intent = VpnService.prepare(context)
                        if (intent != null) vpnLauncher.launch(intent) else onVpnPermissionResult(true)
                    }
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = android.net.Uri.parse("package:${context.packageName}")
                            })
                        } catch (_: Exception) {
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Open Android App Info & Battery Settings")
                }
            }
        }

        // Real Storage & Backup Card
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.Storage, title = "Storage & Backup")
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile("Database", SafeWebUtils.formatBytes(storageStats.dbBytes), modifier = Modifier.weight(1f))
                    MetricTile("Web Cache", SafeWebUtils.formatBytes(storageStats.cacheBytes), modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            val json = onExportBackupJson()
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "SmartLink Pro Summary Backup")
                                putExtra(Intent.EXTRA_TEXT, json)
                            }
                            context.startActivity(Intent.createChooser(share, "Export Backup"))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export")
                    }
                    OutlinedButton(
                        onClick = onClearCache,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = CoralError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear Cache", maxLines = 1)
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onClearLogs,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Clear Cloud Activity Logs")
                }
            }
        }

        // Base44 / Web vs Native Android Capability Matrix (Req 10)
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(icon = Icons.Rounded.Info, title = "Platform Capability Guide")
                Spacer(Modifier.height(8.dp))
                CapabilityLine("Works in Web / Base44", "Dashboard analytics, workflow CRUD, Smartlink tracking builder, verified earnings reporting, AI workflow drafting & cloud log viewer.")
                Spacer(Modifier.height(6.dp))
                CapabilityLine("Native Android (Included Here)", "Real multi-tab Android WebView, 10 device preview frames, popup blocking, HTTP/JS error capture, passive metadata extraction, ConnectivityManager status, OkHttp ping, Room cache & RAM low-memory pause.")
                Spacer(Modifier.height(6.dp))
                CapabilityLine("Requires Extra Native SDK / API / OS Permission", "System-wide automation across external apps (Accessibility Service), full L3 OpenVPN/WireGuard packet tunneling (native tunnel SDK + VpnService permission), and automated revenue sync (provider reporting API keys).")
            }
        }

        // Sign Out Button
        item {
            Button(
                onClick = onSignOut,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CoralError, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PermissionActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (granted) EmeraldActive.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (granted) EmeraldActive else Color.White
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.height(48.dp)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun CapabilityLine(heading: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(heading, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
