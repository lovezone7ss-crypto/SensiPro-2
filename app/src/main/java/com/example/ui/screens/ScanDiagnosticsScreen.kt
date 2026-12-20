package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.ChipsetFamily
import com.example.model.Severity
import com.example.model.Status
import com.example.model.fmt
import com.example.scanner.CalibrationStage
import com.example.ui.components.AnimatedRadarScanner
import com.example.ui.components.BatteryRamStoragePanel
import com.example.ui.components.FrameProbeBanner
import com.example.ui.components.NetworkMonitorCard
import com.example.ui.components.RecommendedDpiCard
import com.example.ui.components.ScoreBarRow
import com.example.ui.components.TelemetryCard
import com.example.ui.components.TelemetryRow
import com.example.ui.components.TouchProbePad
import com.example.ui.components.WorkflowStageStepper
import com.example.ui.components.scanCategoryColor
import com.example.ui.components.severityColor
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

/**
 * Clean Device Intelligence Scan Screen (PART 8 & PART 9).
 * User-friendly stage labels, clean summary cards, honest telemetry reporting,
 * and zero developer variable/debug jargon on screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanDiagnosticsScreen(
    state: SensiProUiState,
    onFullScan: () -> Unit,
    onRefreshLive: () -> Unit,
    onOpenSensitivity: () -> Unit,
    onFrameProbeFinished: (List<Long>) -> Unit,
    onTouchSamples: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val hw = state.hardware
    val lv = state.live
    var showFullChecks by rememberSaveable { mutableStateOf(false) }

    val userFriendlyStatus = when (state.stage) {
        CalibrationStage.SCAN_REQUIRED -> "Initializing"
        CalibrationStage.SCANNING -> "Collecting Device Information"
        CalibrationStage.VALIDATING_SCAN -> "Validating Scan Results"
        CalibrationStage.ANALYZING_DEVICE -> "Analyzing Device Configuration"
        CalibrationStage.SENSITIVITY_READY -> "Scan Completed"
        CalibrationStage.SCAN_FAILED -> "Validation Incomplete"
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("scan_diagnostics_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Header
        item {
            Surface(
                color = SurfaceGraphite,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Device Intelligence Scan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Analyzing display responsiveness, memory headroom, and device behavior for calibrated 0–200 sensitivity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Scan Pipeline Stepper
        item {
            WorkflowStageStepper(
                stage = state.stage,
                usedCachedScan = state.scanProgress.usedCachedScan
            )
        }

        // 3. Scan Failed Safe Retry Banner
        if (state.stage == CalibrationStage.SCAN_FAILED) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("scan_failed_card"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = CritRed.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, CritRed.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = CritRed)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Device Verification Incomplete",
                                style = MaterialTheme.typography.titleSmall,
                                color = CritRed
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = state.scanFailureReason ?: "Unable to verify essential device information. Please retry the scan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onFullScan,
                            colors = ButtonDefaults.buttonColors(containerColor = CritRed, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("scan_retry_button")
                        ) {
                            Text("Retry Device Scan")
                        }
                    }
                }
            }
        }

        // 4. Scan Completed Summary + Continue Action
        if (state.isSensitivityUnlocked) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("scan_unlocked_banner"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = GoodGreen.copy(alpha = 0.12f)),
                    border = BorderStroke(1.dp, GoodGreen.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = GoodGreen)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Scan Completed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoodGreen
                                )
                                Text(
                                    text = state.scanProgress.validation?.analysisSummary
                                        ?: "Device validated and ready for sensitivity output.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                        }
                        Button(
                            onClick = onOpenSensitivity,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricBlue,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.height(48.dp).testTag("scan_view_sensitivity_btn")
                        ) {
                            Text("Continue")
                        }
                    }
                }
            }
        }

        // 5. Clean Radar Progress Card
        item {
            TelemetryCard(
                title = "Scanner Progress",
                icon = Icons.Rounded.Radar,
                accentColor = CyberMint
            ) {
                AnimatedRadarScanner(
                    isScanning = state.isBusy,
                    progress = state.scanProgress.progress,
                    statusLabel = userFriendlyStatus.uppercase(),
                    currentCategory = userFriendlyStatus
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onFullScan,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(48.dp)
                            .testTag("scan_full_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricBlue,
                            contentColor = Color.White
                        ),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Full Scan")
                    }
                    OutlinedButton(
                        onClick = onRefreshLive,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_refresh_button"),
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, OutlineSubtle)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Check", color = ElectricCyan)
                    }
                }
            }
        }

        if (state.isFrameProbeActive) {
            item {
                FrameProbeBanner(
                    isActive = true,
                    onFinished = onFrameProbeFinished
                )
            }
        }

        // 6. Clean Device Summary & Validation Status
        if (hw != null && lv != null) {
            item {
                TelemetryCard(
                    title = "Device Summary",
                    icon = Icons.Rounded.PhoneAndroid,
                    accentColor = ElectricCyan
                ) {
                    TelemetryRow("Device Model", "${hw.manufacturer} ${hw.model}", Status.AVAILABLE)
                    TelemetryRow("Android Version", "Android ${hw.androidVersion}", Status.AVAILABLE)
                    TelemetryRow("Display Resolution", "${lv.display.widthPx} × ${lv.display.heightPx}", Status.AVAILABLE, isNumeric = true)
                    TelemetryRow("Display DPI", "${lv.display.densityDpi} DPI", Status.AVAILABLE, isNumeric = true)
                    TelemetryRow("Refresh Rate", "${fmt("%.0f", lv.display.refreshHz)} Hz", Status.MEASURED, isNumeric = true)
                    val chipset = state.hardware?.cpu?.chipset
                    val chipsetDisplay = when {
                        chipset == null -> "Not available"
                        !chipset.marketingName.isNullOrBlank() ->
                            "${chipset.marketingName} (${chipset.rawCode ?: chipset.family.label})"
                        !chipset.rawCode.isNullOrBlank() ->
                            "${chipset.rawCode} (${chipset.family.label})"
                        else -> chipset.family.label
                    }
                    val chipsetNote = if (chipset != null && chipset.tierScore != null && chipset.nameFromTable) {
                        "Tier ${chipset.tierScore}/100 (estimated from name lookup)"
                    } else null
                    TelemetryRow(
                        label = "Processor / Chipset",
                        value = chipsetDisplay,
                        status = if (chipset != null && chipsetDisplay != "Not available") Status.AVAILABLE else Status.NOT_AVAILABLE,
                        note = chipsetNote
                    )
                    TelemetryRow("Available Memory", "${lv.ram.availMb} MB / ${lv.ram.totalMb} MB", Status.MEASURED, isNumeric = true)
                    val thermal = state.live?.thermal
                    val thermalStatusLabel = when (thermal?.status) {
                        0 -> "Normal"
                        1 -> "Light"
                        2 -> "Moderate"
                        3 -> "Severe (throttling)"
                        4 -> "Critical"
                        5 -> "Emergency"
                        6 -> "Shutdown"
                        else -> "Not available"
                    }
                    val thermalHeadroom = thermal?.headroom?.value
                    val thermalNote = if (thermalHeadroom != null) {
                        "Headroom ${fmt("%.2f", thermalHeadroom)} (1.0 = severe limit)"
                    } else thermal?.headroom?.note
                    TelemetryRow(
                        label = "Thermal Status",
                        value = thermalStatusLabel,
                        status = if (thermal != null && thermal.status >= 0) Status.MEASURED else Status.NOT_AVAILABLE,
                        note = thermalNote
                    )
                    val batteryTemp = state.live?.battery?.tempC?.value
                    if (batteryTemp != null) {
                        TelemetryRow(
                            label = "Battery Temperature",
                            value = fmt("%.1f°C", batteryTemp),
                            status = Status.AVAILABLE,
                            note = if (batteryTemp >= 42f) "Warm — avoid charging while playing" else null,
                            isNumeric = true
                        )
                    }
                }
            }

            state.live?.display?.let { d ->
                item {
                    RecommendedDpiCard(
                        currentDpi = d.densityDpi,
                        widthPx = d.widthPx,
                        heightPx = d.heightPx,
                        refreshHz = d.refreshHz
                    )
                }
            }

            item {
                BatteryRamStoragePanel(live = lv)
            }

            item {
                NetworkMonitorCard(network = lv.network)
            }

            state.report?.let { rep ->
                item {
                    TelemetryCard(
                        title = "Performance Readiness",
                        icon = Icons.Rounded.Assessment,
                        accentColor = CyberMint
                    ) {
                        listOf(rep.cpu, rep.gpu, rep.ram, rep.display, rep.thermal, rep.overall).forEach { card ->
                            ScoreBarRow(card)
                        }
                    }
                }
            }

            // Interactive Touch Probe
            item {
                TelemetryCard(
                    title = "Touch Response Test",
                    icon = Icons.Rounded.TouchApp,
                    accentColor = ElectricCyan
                ) {
                    TouchProbePad(
                        statusText = state.touchStatusText,
                        onSamplesCollected = onTouchSamples
                    )
                }
            }
        }

        // 7. Collapsible Validation Breakdown (keeps primary scan screen super clean)
        item {
            TelemetryCard(
                title = "Validation Checks (${state.scanProgress.categories.size})",
                icon = Icons.Rounded.Assessment,
                accentColor = ElectricCyan
            ) {
                state.scanProgress.validation?.let { valSum ->
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        ScanBadge("Verified: ${valSum.detectedCount}", CyberMint)
                        ScanBadge("Estimated: ${valSum.estimatedCount}", WarnAmber)
                        ScanBadge("Restricted: ${valSum.unsupportedCount + valSum.restrictedCount}", UnknownSlateColor)
                        if (valSum.failedCount > 0) {
                            ScanBadge("Failed: ${valSum.failedCount}", CritRed)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showFullChecks = !showFullChecks },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("toggle_scan_details_btn"),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Text(if (showFullChecks) "Hide Check Details" else "View All 16 Validation Checks", color = CyberMint)
                }
                if (showFullChecks) {
                    Spacer(Modifier.height(10.dp))
                    state.scanProgress.categories.forEachIndexed { idx, cat ->
                        val catColor = scanCategoryColor(cat.status)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(cat.title, style = MaterialTheme.typography.bodySmall, color = Color.White)
                                Text(cat.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                color = catColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = cat.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = catColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        if (idx < state.scanProgress.categories.lastIndex) {
                            HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }
}

private val UnknownSlateColor = Color(0xFF64748B)

@Composable
private fun ScanBadge(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
