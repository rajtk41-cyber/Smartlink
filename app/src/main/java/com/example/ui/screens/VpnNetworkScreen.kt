package com.example.ui.screens

import android.app.Activity
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.core.NetworkSnapshot
import com.example.data.VpnEngine
import com.example.data.VpnProfile
import com.example.ui.components.BadgeTone
import com.example.ui.components.ComplianceNoticeBanner
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky

@Composable
fun VpnNetworkScreen(
    networkSnapshot: NetworkSnapshot,
    vpnPermissionGranted: Boolean,
    pinging: Boolean,
    profiles: List<VpnProfile>,
    onRefreshNetwork: () -> Unit,
    onRunLatencyCheck: () -> Unit,
    onPermissionResult: (Boolean) -> Unit,
    onSaveProfile: (VpnProfile) -> Unit,
    onTestEndpoint: (VpnProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        onPermissionResult(res.resultCode == Activity.RESULT_OK)
    }

    var selectedCountryFilter by remember { mutableStateOf("ALL") }
    var selectedEngine by remember { mutableStateOf(VpnEngine.WIREGUARD) }
    var label by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("51820") }
    var countryCode by remember { mutableStateOf("US") }
    var countryName by remember { mutableStateOf("United States") }
    var autoConnect by remember { mutableStateOf(false) }
    var autoFailover by remember { mutableStateOf(true) }
    var maxLatencyMs by remember { mutableStateOf("3500") }

    val availableCountries = remember(profiles) {
        listOf("ALL") + profiles.map { it.countryCode.uppercase() }.distinct().sorted()
    }
    val filteredProfiles = remember(profiles, selectedCountryFilter) {
        if (selectedCountryFilter == "ALL") profiles
        else profiles.filter { it.countryCode.equals(selectedCountryFilter, ignoreCase = true) }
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
                    text = "Network & VPN",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                IconButton(onClick = onRefreshNetwork, modifier = Modifier.testTag("vpn_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh network telemetry")
                }
            }
        }

        // Real Connectivity Status Hero Card (matching VPN Protection screenshot)
        item {
            SmartCard(
                borderColor = if (networkSnapshot.vpnActive) EmeraldActive.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                contentPadding = 16
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (networkSnapshot.vpnActive) EmeraldActive.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (networkSnapshot.vpnActive) EmeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (networkSnapshot.vpnActive) "OS VPN Tunnel Active" else "Direct Connection",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${networkSnapshot.transportLabel} • ${if (networkSnapshot.metered) "Metered" else "Unmetered"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = if (networkSnapshot.connected) "Online" else "Offline",
                        tone = if (networkSnapshot.connected) BadgeTone.ACTIVE else BadgeTone.ERROR
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricTile(
                        label = "HTTPS Ping",
                        value = networkSnapshot.lastPingMs?.let { "${it}ms" } ?: "—",
                        valueColor = if ((networkSnapshot.lastPingMs ?: 0) in 1..400) EmeraldActive else AmberWarn,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "VPN Auth",
                        value = if (vpnPermissionGranted) "Ready" else "Needed",
                        valueColor = if (vpnPermissionGranted) EmeraldActive else AmberWarn,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Free RAM",
                        value = "${networkSnapshot.availableMemoryMb}M",
                        valueColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onRunLatencyCheck,
                        enabled = !pinging,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IceSky, contentColor = Color(0xFF0A1D3A)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("network_latency_check_btn")
                    ) {
                        if (pinging) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0A1D3A))
                        } else {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Test Latency", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val prepareIntent = VpnService.prepare(context)
                            if (prepareIntent != null) {
                                vpnPermissionLauncher.launch(prepareIntent)
                            } else {
                                onPermissionResult(true)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("authorize_vpn_permission_btn")
                    ) {
                        Icon(Icons.Rounded.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (vpnPermissionGranted) "Authorized" else "Allow VPN")
                    }
                }
            }
        }

        // Strict Compliance Notice (no deceptive IP rotation)
        item {
            ComplianceNoticeBanner(
                icon = Icons.Rounded.Security,
                title = "Secure QA Routing Policy",
                body = "IP rotation to disguise advertising traffic is disabled. OpenVPN/WireGuard L3 packet tunneling requires a native tunnel SDK and user-granted Android VpnService permission; saved profiles here verify TCP endpoint reachability and latency.",
                tone = BadgeTone.WARNING
            )
        }

        // Country Filter
        item {
            SectionHeader(icon = Icons.Rounded.NetworkCheck, title = "Saved Tunnel Profiles (${profiles.size})")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableCountries.forEach { code ->
                    FilterChip(
                        selected = selectedCountryFilter == code,
                        onClick = { selectedCountryFilter = code },
                        label = { Text(code) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CobaltPrimary, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        // Add New Secure Config Form
        item {
            SmartCard(contentPadding = 14) {
                Text("Add OpenVPN / WireGuard / WARP Profile", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VpnEngine.entries.forEach { eng ->
                        FilterChip(
                            selected = selectedEngine == eng,
                            onClick = {
                                selectedEngine = eng
                                portText = when (eng) {
                                    VpnEngine.OPENVPN -> "1194"
                                    VpnEngine.WIREGUARD -> "51820"
                                    VpnEngine.WARP -> "2408"
                                    VpnEngine.AUTO -> "443"
                                }
                            },
                            label = { Text(eng.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CobaltPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Profile Label (e.g., Frankfurt QA)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vpn_label_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        label = { Text("Host / IP") },
                        singleLine = true,
                        modifier = Modifier.weight(2f).testTag("vpn_endpoint_input")
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = { countryCode = it.uppercase().take(4) },
                        label = { Text("Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = countryName,
                        onValueChange = { countryName = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = maxLatencyMs,
                    onValueChange = { maxLatencyMs = it.filter(Char::isDigit).take(5) },
                    label = { Text("Max Latency Threshold (ms)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto-connect for tasks", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoConnect, onCheckedChange = { autoConnect = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto-failover on drop/lag", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoFailover, onCheckedChange = { autoFailover = it })
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val port = portText.toLongOrNull()?.coerceIn(1L, 65535L) ?: 51820L
                        val maxLat = maxLatencyMs.toLongOrNull()?.coerceIn(100L, 15000L) ?: 3500L
                        onSaveProfile(
                            VpnProfile(
                                label = label.trim().ifBlank { "${countryCode} ${selectedEngine.label}" },
                                engine = selectedEngine.name,
                                countryCode = countryCode.ifBlank { "US" },
                                countryName = countryName.ifBlank { "United States" },
                                endpoint = endpoint.trim(),
                                port = port,
                                autoConnect = autoConnect,
                                autoFailover = autoFailover,
                                maxLatencyMs = maxLat
                            )
                        )
                        label = ""
                        endpoint = ""
                    },
                    enabled = endpoint.trim().length >= 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CobaltPrimary, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_vpn_profile_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Save Secure Config")
                }
            }
        }

        // Profiles List
        if (filteredProfiles.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.Shield,
                    title = "No VPN profiles saved",
                    message = "Add your OpenVPN, WireGuard, or WARP server endpoint above to monitor reachability and latency."
                )
            }
        } else {
            items(filteredProfiles, key = { it.id }) { profile ->
                SmartCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusPill(text = profile.countryCode, tone = BadgeTone.INFO, showDot = false)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${profile.endpoint}:${profile.port} • ${VpnEngine.fromRaw(profile.engine).label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (profile.lastLatencyMs > 0) "${profile.lastLatencyMs}ms" else "Untested",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                profile.lastLatencyMs == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                                profile.lastLatencyMs <= profile.maxLatencyMs -> EmeraldActive
                                else -> CoralError
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onTestEndpoint(profile) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ping TCP")
                        }
                        OutlinedButton(
                            onClick = { onDeleteProfile(profile.id) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete VPN profile", tint = CoralError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
