package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.SafeWebUtils
import com.example.data.CampaignStatus
import com.example.data.MonetizationCampaign
import com.example.data.MonetizationProvider
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyPlaceholderCard
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmartCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IceSky

@Composable
fun MonetizationScreen(
    campaigns: List<MonetizationCampaign>,
    onBack: () -> Unit,
    onSaveCampaign: (MonetizationCampaign) -> Unit,
    onDeleteCampaign: (String) -> Unit,
    onCopyNotice: (String) -> Unit,
    onInspectUrlInBrowser: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var editingId by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf(MonetizationProvider.ADSTERRA) }
    var campaignName by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }
    var utmSource by remember { mutableStateOf("smartlink") }
    var countryCode by remember { mutableStateOf("US") }
    var status by remember { mutableStateOf(CampaignStatus.ACTIVE) }
    var visitorsText by remember { mutableStateOf("0") }
    var clicksText by remember { mutableStateOf("0") }
    var earningsText by remember { mutableStateOf("0.00") }
    var notes by remember { mutableStateOf("") }

    val totalVisitors = remember(campaigns) { campaigns.sumOf { it.verifiedVisitors } }
    val totalClicks = remember(campaigns) { campaigns.sumOf { it.validClicks } }
    val totalEarnings = remember(campaigns) { campaigns.sumOf { it.verifiedEarningsUsd } }

    val previewTrackingUrl = remember(baseUrl, utmSource, campaignName, countryCode) {
        if (baseUrl.isBlank()) "" else SafeWebUtils.buildTrackingUrl(baseUrl, utmSource, campaignName, countryCode)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("monetization_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    text = "Monetization Manager",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(text = "Verified Only", tone = BadgeTone.ACTIVE, showDot = false)
            }
        }

        // Totals Summary
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Visitors", totalVisitors.toString(), modifier = Modifier.weight(1f))
                MetricTile("Valid Clicks", totalClicks.toString(), MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                MetricTile("Earnings", "$${"%.2f".format(totalEarnings)}", EmeraldActive, modifier = Modifier.weight(1f))
            }
        }

        // Create / Edit Campaign Form
        item {
            SmartCard(contentPadding = 14) {
                SectionHeader(
                    icon = Icons.Rounded.MonetizationOn,
                    title = if (editingId.isBlank()) "Add Provider / Smartlink" else "Edit Campaign Metrics"
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MonetizationProvider.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p },
                            label = { Text(p.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = CobaltPrimary, selectedLabelColor = Color.White)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = campaignName,
                    onValueChange = { campaignName = it },
                    label = { Text("Campaign Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("campaign_name_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Smartlink / Offer URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("campaign_url_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = utmSource,
                        onValueChange = { utmSource = it },
                        label = { Text("UTM Source") },
                        singleLine = true,
                        modifier = Modifier.weight(2f)
                    )
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = { countryCode = it.uppercase().take(4) },
                        label = { Text("Geo") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (previewTrackingUrl.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Tracking URL: $previewTrackingUrl",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("Verified Reporting Numbers (Manual / API-Verified)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = visitorsText,
                        onValueChange = { visitorsText = it.filter(Char::isDigit) },
                        label = { Text("Visitors") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = clicksText,
                        onValueChange = { clicksText = it.filter(Char::isDigit) },
                        label = { Text("Clicks") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = earningsText,
                        onValueChange = { earningsText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("USD") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CampaignStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val cleanBase = SafeWebUtils.normalizeUrl(baseUrl)
                            if (!SafeWebUtils.isSafeHttpUrl(cleanBase)) {
                                onCopyNotice("Enter a valid https:// or http:// Smartlink URL.")
                                return@Button
                            }
                            onSaveCampaign(
                                MonetizationCampaign(
                                    id = editingId,
                                    provider = provider.name,
                                    campaignName = campaignName.trim().ifBlank { "${provider.label} Campaign" },
                                    baseUrl = cleanBase,
                                    trackingUrl = SafeWebUtils.buildTrackingUrl(cleanBase, utmSource, campaignName, countryCode),
                                    utmSource = utmSource.trim().ifBlank { "smartlink" },
                                    countryCode = countryCode.ifBlank { "US" },
                                    status = status.name,
                                    verifiedVisitors = visitorsText.toLongOrNull() ?: 0L,
                                    validClicks = clicksText.toLongOrNull() ?: 0L,
                                    verifiedEarningsUsd = earningsText.toDoubleOrNull() ?: 0.0,
                                    notes = notes.trim().ifBlank { null }
                                )
                            )
                            editingId = ""
                            campaignName = ""
                            baseUrl = ""
                            visitorsText = "0"
                            clicksText = "0"
                            earningsText = "0.00"
                            notes = ""
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IceSky, contentColor = Color(0xFF0A1D3A)),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("save_campaign_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (editingId.isBlank()) "Save Campaign" else "Update", fontWeight = FontWeight.Bold)
                    }
                    if (editingId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                editingId = ""
                                campaignName = ""
                                baseUrl = ""
                                visitorsText = "0"
                                clicksText = "0"
                                earningsText = "0.00"
                                notes = ""
                            },
                            modifier = Modifier.height(50.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }

        // Campaigns List
        item {
            SectionHeader(icon = Icons.Rounded.Link, title = "Saved Smartlinks & Campaigns (${campaigns.size})")
        }
        if (campaigns.isEmpty()) {
            item {
                EmptyPlaceholderCard(
                    icon = Icons.Rounded.MonetizationOn,
                    title = "No monetization campaigns added",
                    message = "Add Adsterra, Monetag, or custom Smartlink URLs above to generate tracking links and record verified revenue."
                )
            }
        } else {
            items(campaigns, key = { it.id }) { camp ->
                SmartCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(camp.campaignName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(
                                "${MonetizationProvider.fromRaw(camp.provider).label} • ${camp.countryCode} • ${camp.trackingUrl}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            text = CampaignStatus.fromRaw(camp.status).label,
                            tone = if (camp.status == CampaignStatus.ACTIVE.name) BadgeTone.ACTIVE else BadgeTone.NEUTRAL,
                            showDot = false
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${camp.verifiedVisitors} visits • ${camp.validClicks} valid clicks • $${"%.2f".format(camp.verifiedEarningsUsd)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldActive
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("Smartlink", camp.trackingUrl))
                                onCopyNotice("Tracking URL copied to clipboard.")
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy tracking URL", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = { onInspectUrlInBrowser(camp.trackingUrl) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("QA Inspect", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                editingId = camp.id
                                provider = MonetizationProvider.fromRaw(camp.provider)
                                campaignName = camp.campaignName
                                baseUrl = camp.baseUrl
                                utmSource = camp.utmSource
                                countryCode = camp.countryCode
                                status = CampaignStatus.fromRaw(camp.status)
                                visitorsText = camp.verifiedVisitors.toString()
                                clicksText = camp.validClicks.toString()
                                earningsText = "%.2f".format(camp.verifiedEarningsUsd)
                                notes = camp.notes.orEmpty()
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Edit")
                        }
                        IconButton(onClick = { onDeleteCampaign(camp.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete campaign", tint = CoralError)
                        }
                    }
                }
            }
        }
    }
}
