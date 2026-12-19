package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.GameProfile
import com.example.engine.GameProfiles
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.engine.WeaponPresets
import com.example.model.fmt
import com.example.ui.components.DeveloperAboutCard
import com.example.ui.components.ExplanationCard
import com.example.ui.components.ScanLockedGateCard
import com.example.ui.components.TelemetryCard
import com.example.ui.components.WorkflowStageStepper
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

/**
 * Redesigned Main Dashboard & Read-Only Calibrated Sensitivity Screen (PART 1, PART 2, PART 10).
 * Strictly automated 0-200 sensitivity output — zero sliders, steppers, or manual editing fields.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SensitivityScreen(
    state: SensiProUiState,
    onSelectGame: (GameProfile) -> Unit,
    onSelectStyle: (PlayStyle) -> Unit,
    onFullScan: () -> Unit,
    onOpenScanTab: () -> Unit,
    onOpenWeaponsTab: () -> Unit,
    onOpenFeedbackTab: () -> Unit,
    onOpenCompareTab: () -> Unit,
    onDismissDpiNotice: () -> Unit,
    onResolveReinstallMatch: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hw = state.hardware
    val lv = state.live
    val rec = state.recommendation

    val deviceTitle = if (hw != null && lv != null) {
        "${hw.manufacturer} ${hw.model} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz"
    } else {
        "Awaiting device scan…"
    }

    state.reinstallMatchCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Previous Cloud Profile Found") },
            text = {
                Text(
                    "Found an existing cloud calibration for ${candidate.cloudDevice.manufacturer} ${candidate.cloudDevice.model} " +
                        "(${candidate.cloudDevice.densityDpi} DPI). Restore it or start fresh?"
                )
            },
            confirmButton = {
                Button(
                    onClick = { onResolveReinstallMatch(true) },
                    modifier = Modifier.testTag("restore_cloud_device_btn")
                ) { Text("Restore Existing") }
            },
            dismissButton = {
                TextButton(
                    onClick = { onResolveReinstallMatch(false) },
                    modifier = Modifier.testTag("create_new_device_btn")
                ) { Text("Start Fresh") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. User Session & Device Header Card
        item {
            SessionStatusHeaderCard(
                state = state,
                deviceTitle = deviceTitle,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut
            )
        }

        // Strict Scan-First Guard until hardware scan passes
        if (!state.isSensitivityUnlocked || rec == null) {
            item {
                ScanLockedGateCard(
                    stage = state.stage,
                    deviceTitle = deviceTitle,
                    dpiChangeNotice = state.dpiChangeNotice,
                    failureReason = state.scanFailureReason,
                    onGoToScan = onOpenScanTab,
                    onStartScanNow = onFullScan
                )
            }
            item { DeveloperAboutCard() }
            return@LazyColumn
        }

        state.dpiChangeNotice?.let { notice ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarnAmber.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, WarnAmber.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, tint = WarnAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissDpiNotice) { Text("OK", color = WarnAmber) }
                    }
                }
            }
        }

        // 2. Calibration Workflow Status
        item {
            WorkflowStageStepper(
                stage = state.stage,
                usedCachedScan = state.scanProgress.usedCachedScan
            )
        }

        // 3. Telemetry Summary Cards (PART 3 & PART 10)
        item {
            TelemetryCard(
                title = "Device Telemetry Summary",
                icon = Icons.Rounded.Devices,
                accentColor = ElectricCyan
            ) {
                val dpiText = lv?.display?.let { "${it.densityDpi} DPI" } ?: "Unavailable"
                val refreshText = lv?.display?.let { "${fmt("%.0f", it.refreshHz)} Hz" } ?: "Unavailable"
                val resText = lv?.display?.let { "${it.widthPx} × ${it.heightPx}" } ?: "Unavailable"
                val fpsText = state.frameStats?.let { "UI ${fmt("%.0f", it.avgFps)} fps (Game FPS OS-restricted)" }
                    ?: "Game FPS Unavailable (OS Restricted)"
                val netText = lv?.network?.let { net ->
                    if (!net.isConnected) "Offline"
                    else {
                        val down = net.downBandwidthMbps.value?.let { " ~${it} Mbps" } ?: ""
                        "${net.transportLabel}$down"
                    }
                } ?: "Unavailable"
                val acctText = if (state.isGuest) "Guest Mode" else "Google Signed In"

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardMetricTile("DPI", dpiText, CyberMint, Modifier.weight(1f))
                        DashboardMetricTile("Refresh Rate", refreshText, ElectricCyan, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardMetricTile("Resolution", resText, Color.White, Modifier.weight(1f))
                        DashboardMetricTile("Network", netText, if (lv?.network?.isConnected == true) GoodGreen else WarnAmber, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DashboardMetricTile("FPS Status", fpsText, WarnAmber, Modifier.weight(1f))
                        DashboardMetricTile("Account Status", acctText, if (state.isGuest) ElectricCyan else GoodGreen, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onFullScan,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sensi_full_scan_button"),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, tint = CyberMint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Run Fresh Device Scan", color = CyberMint)
                }
            }
        }

        // 4. Selected Weapons Summary & Quick Access (PART 3 & PART 10)
        item {
            TelemetryCard(
                title = "Selected Weapons (${state.selectedWeapons.size}/${WeaponPresets.all.size})",
                icon = Icons.Rounded.AdsClick,
                accentColor = CyberMint
            ) {
                val weaponSummary = if (state.selectedWeapons.size == WeaponPresets.all.size) {
                    "All 9 Weapons Selected"
                } else {
                    state.selectedWeapons.joinToString(" • ") { it.name }
                }
                Text(
                    text = weaponSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Weapon selection weights sensitivity generation and multi-weapon comparison.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenWeaponsTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dashboard_manage_weapons_btn"),
                    border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text("Select Single, Multiple, or All 9 Weapons", color = CyberMint)
                }
            }
        }

        // 5. Game Edition & Automated Preset Selector
        item {
            TelemetryCard(
                title = "Game Edition & Automated Preset",
                icon = Icons.Rounded.SportsEsports,
                accentColor = ElectricCyan
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GameProfiles.all.forEach { gp ->
                        val selected = state.game.id == gp.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectGame(gp) },
                            label = { Text(gp.label) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.24f),
                                selectedLabelColor = CyberMint,
                                selectedLeadingIconColor = CyberMint
                            ),
                            modifier = Modifier.testTag("game_chip_${gp.id}")
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Calibration Preset",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PlayStyle.selectablePresets.forEach { ps ->
                        val selected = state.style == ps
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectStyle(ps) },
                            label = { Text(ps.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricBlue.copy(alpha = 0.24f),
                                selectedLabelColor = CyberMint
                            ),
                            modifier = Modifier.testTag("style_chip_${ps.name.lowercase()}")
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.style.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 6. Read-Only Calibrated Sensitivity Matrix (PART 1 & PART 10 — ZERO MANUAL CONTROLS)
        item {
            val activeVersionNum = state.activeVersion?.versionNumber ?: 1
            TelemetryCard(
                title = "Recommended Sensitivity (0–${state.game.limits.max})",
                icon = Icons.Rounded.CenterFocusStrong,
                accentColor = CyberMint,
                modifier = Modifier.testTag("sensitivity_results_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ElectricBlue.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Version v$activeVersionNum • ${rec.origin.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberMint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "${rec.confidencePercent}% Match",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = GoodGreen
                    )
                }

                Spacer(Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Scope.values().forEach { sc ->
                        ReadOnlyScopeRow(
                            label = sc.label.uppercase(),
                            value = rec.values[sc],
                            max = state.game.limits.max
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onOpenFeedbackTab,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_feedback_button"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Rounded.Feedback, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gameplay Feedback")
                    }
                    OutlinedButton(
                        onClick = onOpenCompareTab,
                        modifier = Modifier
                            .weight(0.95f)
                            .height(48.dp)
                            .testTag("dashboard_compare_button"),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Before / After", color = ElectricCyan)
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sensi_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share setup", tint = CyberMint)
                    }
                }
            }
        }

        item {
            ExplanationCard(
                explanations = state.explanations
            )
        }

        // 7. Developer Information & Support (PART 14)
        item {
            DeveloperAboutCard()
        }
    }
}

@Composable
private fun SessionStatusHeaderCard(
    state: SensiProUiState,
    deviceTitle: String,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceElevated,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (state.isGuest) Icons.Rounded.PersonOutline else Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = CyberMint,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (state.isGuest) "Guest Session" else state.userDisplayName.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (state.isGuest) "Local device persistence active" else state.userEmail.ifBlank { "Cloud backup active" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (state.report?.overall?.score != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ElectricBlue.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${state.report.overall.score}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = CyberMint
                            )
                            Text("SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f))

            Text(
                text = deviceTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.isGuest) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !state.syncStatus.isSyncing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("cloud_sync_now_button"),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            if (state.syncStatus.isSyncing) Icons.Rounded.CloudSync else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.syncStatus.isSyncing) "Syncing…" else "Cloud Sync", color = ElectricCyan)
                    }
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sign_out_button"),
                    border = BorderStroke(1.dp, CritRed.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Switch account or sign out", tint = CritRed, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isGuest) "Switch / Sign In" else "Sign Out", color = CritRed)
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun ReadOnlyScopeRow(
    label: String,
    value: Int,
    max: Int
) {
    val prog by animateFloatAsState(
        targetValue = (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "scopeRowBar"
    )
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("readonly_scope_row_${label.lowercase().replace(" ", "_")}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = CyberMint
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { prog },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = ElectricBlue,
                trackColor = SurfaceGraphite
            )
        }
    }
}
