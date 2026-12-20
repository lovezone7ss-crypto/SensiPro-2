package com.example.ui.components

import android.view.MotionEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.proshakib.sensipro.R
import com.example.engine.ScoreCard
import com.example.model.LiveInfo
import com.example.model.NetworkTelemetry
import com.example.model.Reading
import com.example.model.Severity
import com.example.model.Status
import com.example.model.fmt
import com.example.scanner.CalibrationStage
import com.example.scanner.ScanCategoryStatus
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AvailableBlue
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.CyberMintDark
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NumericStyle
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestrictedOrange
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.SurfaceHighlight
import com.example.ui.theme.UnknownSlate
import com.example.ui.theme.WarnAmber

fun severityColor(s: Severity): Color = when (s) {
    Severity.GOOD -> GoodGreen
    Severity.WARNING -> WarnAmber
    Severity.CRITICAL -> CritRed
    Severity.UNKNOWN -> UnknownSlate
}

fun statusColor(s: Status): Color = when (s) {
    Status.AVAILABLE -> AvailableBlue
    Status.MEASURED -> CyberMint
    Status.ESTIMATED -> WarnAmber
    Status.NOT_AVAILABLE -> UnknownSlate
    Status.RESTRICTED -> RestrictedOrange
    Status.NOT_SUPPORTED -> UnknownSlate
}

fun scanCategoryColor(s: ScanCategoryStatus): Color = when (s) {
    ScanCategoryStatus.WAITING -> UnknownSlate
    ScanCategoryStatus.SCANNING -> ElectricCyan
    ScanCategoryStatus.DETECTED -> CyberMint
    ScanCategoryStatus.ESTIMATED -> WarnAmber
    ScanCategoryStatus.UNSUPPORTED -> UnknownSlate
    ScanCategoryStatus.RESTRICTED -> RestrictedOrange
    ScanCategoryStatus.FAILED -> CritRed
}

fun stageAccentColor(stage: CalibrationStage): Color = when (stage) {
    CalibrationStage.SCAN_REQUIRED -> WarnAmber
    CalibrationStage.SCANNING,
    CalibrationStage.VALIDATING_SCAN,
    CalibrationStage.ANALYZING_DEVICE -> ElectricCyan
    CalibrationStage.SCAN_FAILED -> CritRed
    CalibrationStage.SENSITIVITY_READY -> CyberMint
}

@Composable
fun SensiProTopBar(
    stage: CalibrationStage,
    deviceSpecLine: String,
    isSyncing: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = stageAccentColor(stage)
    val transition = rememberInfiniteTransition(label = "topBarPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotPulse"
    )
    val isInProgress = stage == CalibrationStage.SCANNING ||
        stage == CalibrationStage.VALIDATING_SCAN ||
        stage == CalibrationStage.ANALYZING_DEVICE

    val barShape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
    val pillAccent = if (stage == CalibrationStage.SENSITIVITY_READY) ElectricCyan else accent

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = barShape,
                ambientColor = ElectricCyan.copy(alpha = 0.35f),
                spotColor = ElectricBlue.copy(alpha = 0.35f)
            )
            .clip(barShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A121B), Color(0xFF070C14))
                ),
                barShape
            )
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        ElectricBlue.copy(alpha = 0.30f),
                        ElectricCyan.copy(alpha = 0.50f),
                        CyberMint.copy(alpha = 0.30f)
                    )
                ),
                shape = barShape
            )
            .testTag("sensipro_top_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(12.dp),
                            ambientColor = ElectricBlue.copy(alpha = 0.55f),
                            spotColor = ElectricCyan.copy(alpha = 0.65f)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.sensipro_logo_v2_1797424577375),
                        contentDescription = "SensiPro emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(11.dp))
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            ElectricBlue.copy(alpha = 0.35f),
                                            ElectricCyan.copy(alpha = 0.35f)
                                        )
                                    ),
                                    RoundedCornerShape(999.dp)
                                )
                                .border(
                                    width = 1.dp,
                                    color = ElectricCyan.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "FREE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CyberMint
                            )
                        }
                    }
                    Text(
                        text = deviceSpecLine,
                        style = MaterialTheme.typography.labelSmall.merge(NumericStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            if (stage == CalibrationStage.SENSITIVITY_READY) {
                                listOf(
                                    ElectricBlue.copy(alpha = 0.30f),
                                    ElectricCyan.copy(alpha = 0.30f)
                                )
                            } else {
                                listOf(
                                    accent.copy(alpha = 0.22f),
                                    accent.copy(alpha = 0.14f)
                                )
                            }
                        ),
                        RoundedCornerShape(999.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = pillAccent.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(999.dp)
                    )
                    .testTag("stage_status_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                accent.copy(alpha = if (isInProgress || isSyncing) pulseAlpha else 1f)
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (stage) {
                            CalibrationStage.SCAN_REQUIRED -> "SCAN NEEDED"
                            CalibrationStage.SCANNING -> "SCANNING"
                            CalibrationStage.VALIDATING_SCAN -> "VALIDATING"
                            CalibrationStage.SCAN_FAILED -> "RETRY SCAN"
                            CalibrationStage.ANALYZING_DEVICE -> "ANALYZING"
                            CalibrationStage.SENSITIVITY_READY -> "CALIBRATED"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (stage == CalibrationStage.SENSITIVITY_READY) CyberMint else accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun WorkflowStageStepper(
    stage: CalibrationStage,
    usedCachedScan: Boolean,
    modifier: Modifier = Modifier
) {
    val activeStep = when (stage) {
        CalibrationStage.SCAN_REQUIRED -> 0
        CalibrationStage.SCANNING -> 0
        CalibrationStage.VALIDATING_SCAN, CalibrationStage.SCAN_FAILED -> 1
        CalibrationStage.ANALYZING_DEVICE -> 2
        CalibrationStage.SENSITIVITY_READY -> 3
    }
    val steps = listOf("Scan", "Validate", "Analyze", "Ready")

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("workflow_stage_stepper"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stage.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = stageAccentColor(stage)
                )
                if (usedCachedScan && stage == CalibrationStage.SENSITIVITY_READY) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElectricCyan.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "VERIFIED CACHE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stage.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                steps.forEachIndexed { idx, label ->
                    val completed = stage == CalibrationStage.SENSITIVITY_READY || idx < activeStep
                    val current = idx == activeStep && stage != CalibrationStage.SENSITIVITY_READY
                    val failed = stage == CalibrationStage.SCAN_FAILED && idx == 1
                    val nodeColor = when {
                        failed -> CritRed
                        completed -> CyberMint
                        current -> ElectricCyan
                        else -> SurfaceHighlight
                    }
                    val textColor = when {
                        failed -> CritRed
                        completed -> CyberMint
                        current -> ElectricCyan
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = nodeColor.copy(alpha = if (completed || current || failed) 0.22f else 0.7f),
                            border = BorderStroke(1.5.dp, nodeColor),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (completed) "✓" else "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (completed || current || failed) textColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )
                    }
                    if (idx < steps.lastIndex) {
                        Box(
                            modifier = Modifier
                                .weight(0.45f)
                                .height(2.dp)
                                .padding(bottom = 12.dp)
                                .background(
                                    if (idx < activeStep || stage == CalibrationStage.SENSITIVITY_READY) {
                                        CyberMint.copy(alpha = 0.75f)
                                    } else {
                                        OutlineSubtle
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScanLockedGateCard(
    stage: CalibrationStage,
    deviceTitle: String,
    dpiChangeNotice: String?,
    failureReason: String?,
    onGoToScan: () -> Unit,
    onStartScanNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = stageAccentColor(stage)
    val isInProgress = stage == CalibrationStage.SCANNING ||
        stage == CalibrationStage.VALIDATING_SCAN ||
        stage == CalibrationStage.ANALYZING_DEVICE

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_locked_gate_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (stage) {
                                CalibrationStage.SCAN_FAILED -> Icons.Rounded.ErrorOutline
                                else -> Icons.Rounded.Lock
                            },
                            contentDescription = "Sensitivity locked until device scan",
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (stage == CalibrationStage.SCAN_FAILED) {
                            "Scan Validation Required"
                        } else {
                            "Sensitivity Locked — Scan First"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = accent
                    )
                    Text(
                        text = deviceTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = when {
                    !failureReason.isNullOrBlank() -> failureReason
                    !dpiChangeNotice.isNullOrBlank() -> dpiChangeNotice
                    isInProgress -> stage.subtitle
                    else -> "SensiPro enforces verified hardware calibration before generating 0–200 sensitivity values. Run a device scan so DPI, refresh rate, RAM pressure, and display metrics are validated first."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(14.dp))
            WorkflowStageStepper(stage = stage, usedCachedScan = false)

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartScanNow,
                    enabled = !isInProgress,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberMint,
                        contentColor = CyberMintDark
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("gate_start_scan_button")
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (stage == CalibrationStage.SCAN_FAILED) "Retry Scan" else "Start Full Scan")
                }
                OutlinedButton(
                    onClick = onGoToScan,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("gate_open_scan_tab_button")
                ) {
                    Text("Scan Console")
                }
            }
        }
    }
}

@Composable
fun NetworkMonitorCard(
    network: NetworkTelemetry?,
    onSyncNow: (() -> Unit)? = null,
    isSyncing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val connected = network?.isConnected == true
    val accent = if (connected) ElectricCyan else WarnAmber

    TelemetryCard(
        title = "Network Link & Telemetry",
        icon = if (connected) Icons.Rounded.Wifi else Icons.Rounded.SignalWifiOff,
        accentColor = accent,
        modifier = modifier.testTag("network_monitor_card")
    ) {
        if (network == null) {
            Text(
                text = "Run a device scan to inspect active network transport and link capability.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@TelemetryCard
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("TRANSPORT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = network.transportLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent
                    )
                    Text(
                        text = if (network.isValidated) "Internet validated" else if (connected) "Unvalidated link" else "Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (network.isValidated) CyberMint else WarnAmber
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SurfaceElevated,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("DOWN / UP EST.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    val down = network.downBandwidthMbps.value?.let { "${it}M" } ?: "N/A"
                    val up = network.upBandwidthMbps.value?.let { "${it}M" } ?: "N/A"
                    Text(
                        text = "$down / $up",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (network.isMetered) "Metered network" else "Unmetered link",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = network.note,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onSyncNow != null) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSyncNow,
                enabled = !isSyncing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isSyncing) "Syncing Cloud Backup…" else "Sync Cloud Backup Now")
            }
        }
    }
}

@Composable
fun BatteryRamStoragePanel(
    live: LiveInfo,
    modifier: Modifier = Modifier
) {
    TelemetryCard(
        title = "Battery, RAM & Storage Health",
        icon = Icons.Rounded.Memory,
        accentColor = CyberMint,
        modifier = modifier.testTag("battery_ram_storage_panel")
    ) {
        val ramPct = (live.ram.usedPercent / 100f).coerceIn(0f, 1f)
        val ramColor = when {
            live.ram.lowMemory || live.ram.usedPercent >= 85 -> CritRed
            live.ram.usedPercent >= 70 -> WarnAmber
            else -> CyberMint
        }
        MetricGaugeRow(
            icon = Icons.Rounded.Memory,
            label = "RAM Memory",
            headline = "${live.ram.availMb} MB free / ${live.ram.totalMb} MB",
            trailing = "${live.ram.usedPercent}% used",
            fraction = ramPct,
            accent = ramColor
        )

        Spacer(Modifier.height(12.dp))
        val totalStorage = live.totalStorageGb.value
        val freeStorage = live.freeStorageGb.value
        val storageUsedFrac = if (totalStorage != null && totalStorage > 0.0 && freeStorage != null) {
            ((totalStorage - freeStorage) / totalStorage).toFloat().coerceIn(0f, 1f)
        } else 0f
        MetricGaugeRow(
            icon = Icons.Rounded.SdStorage,
            label = "Internal Storage",
            headline = if (totalStorage != null && freeStorage != null) {
                "${fmt("%.1f", freeStorage)} GB free / ${fmt("%.1f", totalStorage)} GB"
            } else "Storage info unavailable",
            trailing = if (totalStorage != null && freeStorage != null) "${(storageUsedFrac * 100).toInt()}% used" else "N/A",
            fraction = storageUsedFrac,
            accent = if (storageUsedFrac > 0.88f) WarnAmber else ElectricCyan
        )

        Spacer(Modifier.height(12.dp))
        val batPct = live.battery.percent.value ?: 0
        val batFrac = (batPct / 100f).coerceIn(0f, 1f)
        val batColor = when {
            batPct <= 20 -> CritRed
            (live.battery.tempC.value ?: 30f) >= 42f -> WarnAmber
            else -> GoodGreen
        }
        val batTemp = live.battery.tempC.value?.let { "${fmt("%.1f", it)}°C" } ?: "N/A"
        MetricGaugeRow(
            icon = Icons.Rounded.BatteryChargingFull,
            label = "Battery & Thermal",
            headline = "$batPct% • $batTemp • ${live.battery.health}",
            trailing = live.thermal.label,
            fraction = batFrac,
            accent = batColor
        )
    }
}

@Composable
private fun MetricGaugeRow(
    icon: ImageVector,
    label: String,
    headline: String,
    trailing: String,
    fraction: Float,
    accent: Color
) {
    val animatedFrac by animateFloatAsState(targetValue = fraction, animationSpec = spring(), label = "gaugeFrac")
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = accent
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { animatedFrac },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = accent,
            trackColor = SurfaceElevated
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = headline,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun HeroHudBanner(
    deviceTitle: String,
    readinessScore: Int?,
    readinessStatus: Status?,
    isBusy: Boolean,
    accountLabel: String?,
    stageLabel: String = "0–200 ENGINE",
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = SurfaceGraphite),
        border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.28f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_hud_1797402270836),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xF0070B10),
                                Color(0xCC090E15),
                                Color(0x55090E15)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isBusy) WarnAmber else CyberMint)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBusy) "ACTIVE TELEMETRY PIPELINE" else stageLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBusy) WarnAmber else CyberMint
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (readinessScore != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceElevated.copy(alpha = 0.94f),
                            border = BorderStroke(
                                1.2.dp,
                                severityColor(
                                    when {
                                        readinessScore >= 70 -> Severity.GOOD
                                        readinessScore >= 45 -> Severity.WARNING
                                        else -> Severity.CRITICAL
                                    }
                                ).copy(alpha = 0.65f)
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "$readinessScore",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = CyberMint
                                )
                                Text(
                                    text = "READINESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Column {
                    Text(
                        text = deviceTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (readinessStatus != null) {
                            Text(
                                text = "● ${readinessStatus.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor(readinessStatus)
                            )
                        }
                        if (!accountLabel.isNullOrBlank()) {
                            Text(
                                text = accountLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedRadarScanner(
    isScanning: Boolean,
    progress: Float,
    statusLabel: String,
    currentCategory: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1500 else 5000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarSweep"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "radarPulse"
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "scanProg"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(188.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.minDimension / 2f - 8.dp.toPx()

                listOf(0.38f, 0.65f, 0.92f).forEach { frac ->
                    drawCircle(
                        color = ElectricCyan.copy(alpha = if (isScanning) 0.30f else 0.14f),
                        radius = maxR * frac,
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                drawCircle(
                    color = CyberMint.copy(alpha = if (isScanning) 0.38f * pulse else 0.14f),
                    radius = maxR * (0.94f + 0.04f * pulse),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                drawArc(
                    color = CyberMint,
                    startAngle = -90f,
                    sweepAngle = 360f * smoothProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - maxR, center.y - maxR),
                    size = Size(maxR * 2f, maxR * 2f),
                    style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
                )

                rotate(degrees = sweepAngle, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                ElectricCyan.copy(alpha = if (isScanning) 0.42f else 0.12f),
                                CyberMint.copy(alpha = if (isScanning) 0.72f else 0.22f)
                            ),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 72f,
                        useCenter = true,
                        topLeft = Offset(center.x - maxR * 0.9f, center.y - maxR * 0.9f),
                        size = Size(maxR * 1.8f, maxR * 1.8f)
                    )
                }

                drawLine(
                    color = CyberMint.copy(alpha = 0.25f),
                    start = Offset(center.x - maxR * 0.92f, center.y),
                    end = Offset(center.x + maxR * 0.92f, center.y),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = CyberMint.copy(alpha = 0.25f),
                    start = Offset(center.x, center.y - maxR * 0.92f),
                    end = Offset(center.x, center.y + maxR * 0.92f),
                    strokeWidth = 1.dp.toPx()
                )
            }

            Surface(
                shape = CircleShape,
                color = SurfaceGraphite,
                border = BorderStroke(1.5.dp, if (isScanning) CyberMint else ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = "Device diagnostic radar",
                        tint = CyberMint,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "${(smoothProgress * 100).toInt()}% • $statusLabel",
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = CyberMint
        )
        Text(
            text = currentCategory,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun TelemetryCard(
    title: String,
    icon: ImageVector? = null,
    accentColor: Color = CyberMint,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.55f),
                spotColor = accentColor.copy(alpha = 0.32f)
            )
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0D141F), SurfaceGraphite)
                ),
                cardShape
            )
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.55f),
                        OutlineSubtle,
                        OutlineSubtle
                    )
                ),
                shape = cardShape
            )
    ) {
        // Subtle top-edge highlight sheen
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            accentColor.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                if (icon != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = accentColor
                )
            }
            content()
        }
    }
}

@Composable
fun TelemetryRow(
    label: String,
    value: String,
    status: Status? = null,
    severity: Severity? = null,
    note: String? = null,
    bigValue: Boolean = false,
    isNumeric: Boolean = false
) {
    val valColor = severity?.let { severityColor(it) } ?: MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = if (bigValue) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Column(
            modifier = Modifier.weight(1.35f),
            horizontalAlignment = Alignment.End
        ) {
            val baseValueStyle = if (bigValue) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.bodyMedium
            Text(
                text = value,
                style = if (bigValue || isNumeric) baseValueStyle.merge(NumericStyle) else baseValueStyle,
                fontWeight = FontWeight.SemiBold,
                color = valColor,
                textAlign = TextAlign.End
            )
            if (status != null) {
                Text(
                    text = "● ${status.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor(status),
                    textAlign = TextAlign.End
                )
            }
            if (!note.isNullOrBlank()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
fun <T> ReadingRow(
    label: String,
    reading: Reading<T>,
    severity: Severity? = null,
    format: (T) -> String = { it.toString() }
) {
    val v = reading.value
    if (v != null) {
        TelemetryRow(label, format(v), reading.status, severity, reading.note)
    } else {
        TelemetryRow(label, "Not available", reading.status, Severity.UNKNOWN, reading.note)
    }
}

@Composable
fun ScoreBarRow(card: ScoreCard) {
    val barColor by animateColorAsState(
        targetValue = severityColor(card.severity),
        label = "scoreColor"
    )
    val progress by animateFloatAsState(
        targetValue = ((card.score ?: 0) / 100f).coerceIn(0f, 1f),
        animationSpec = spring(),
        label = "scoreProgress"
    )
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (card.score != null) "${card.score}/100" else "N/A",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = SurfaceElevated
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "● ${card.status.label} — ${card.basis}",
            style = MaterialTheme.typography.labelSmall,
            color = statusColor(card.status)
        )
    }
}

@Composable
fun FrameProbeBanner(
    isActive: Boolean,
    onFinished: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isActive) return
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isActive) {
        val stamps = mutableListOf<Long>()
        val durationNs = 3_000_000_000L
        var startNs = 0L
        while (true) {
            val done = withFrameNanos { frameTime ->
                if (startNs == 0L) startNs = frameTime
                stamps.add(frameTime)
                val elapsed = frameTime - startNs
                progress = (elapsed.toFloat() / durationNs.toFloat()).coerceIn(0f, 1f)
                elapsed >= durationNs
            }
            if (done) break
        }
        onFinished(stamps)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("frame_probe_banner"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = SurfaceElevated),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Measuring SensiPro UI frame stability (3 seconds)…",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianDeep)
            ) {
                val sweep = (progress * 4f) % 2f
                val norm = if (sweep <= 1f) sweep else 2f - sweep
                val barW = size.width * 0.22f
                val x = (size.width - barW) * norm
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(CyberMint, ElectricCyan)),
                    topLeft = Offset(x, 4f),
                    size = Size(barW, size.height - 8f)
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TouchProbePad(
    statusText: String,
    onSamplesCollected: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val timestamps = remember { mutableStateListOf<Long>() }
    val trailPoints = remember { mutableStateListOf<Offset>() }
    var isTouching by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF132030), Color(0xFF0A111A))
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (isTouching) CyberMint else OutlineSubtle,
                    shape = RoundedCornerShape(14.dp)
                )
                .testTag("touch_probe_pad")
                .pointerInteropFilter { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            isTouching = true
                            timestamps.clear()
                            trailPoints.clear()
                            timestamps.add(event.eventTime)
                            trailPoints.add(Offset(event.x, event.y))
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            for (i in 0 until event.historySize) {
                                timestamps.add(event.getHistoricalEventTime(i))
                                trailPoints.add(Offset(event.getHistoricalX(i), event.getHistoricalY(i)))
                            }
                            timestamps.add(event.eventTime)
                            trailPoints.add(Offset(event.x, event.y))
                            if (trailPoints.size > 120) {
                                trailPoints.removeRange(0, trailPoints.size - 120)
                            }
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            isTouching = false
                            if (timestamps.isNotEmpty()) {
                                onSamplesCollected(timestamps.toList())
                            }
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 28.dp.toPx()
                var x = step
                while (x < size.width) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.04f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f
                    )
                    x += step
                }
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.04f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                    y += step
                }

                if (trailPoints.size > 1) {
                    val path = Path().apply {
                        moveTo(trailPoints.first().x, trailPoints.first().y)
                        for (i in 1 until trailPoints.size) {
                            lineTo(trailPoints[i].x, trailPoints[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = CyberMint,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val last = trailPoints.last()
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.35f),
                        radius = 16.dp.toPx(),
                        center = last
                    )
                    drawCircle(
                        color = CyberMint,
                        radius = 6.dp.toPx(),
                        center = last
                    )
                }
            }
            if (!isTouching && trailPoints.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = CyberMint.copy(alpha = 0.85f),
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Swipe rapidly across this pad to estimate touch rate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = CyberMint,
            modifier = Modifier.testTag("touch_probe_result")
        )
    }
}

const val DEVELOPER_NAME = "Pro Shakib"
const val DEVELOPER_FF_UID = "3418964450"
const val DEVELOPER_TELEGRAM_URL = "https://t.me/darkshakib7s"

@Composable
fun DeveloperAboutCard(
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    fun copyUid() {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Free Fire UID", DEVELOPER_FF_UID))
        android.widget.Toast.makeText(context, "Copied Free Fire UID: $DEVELOPER_FF_UID", android.widget.Toast.LENGTH_SHORT).show()
    }

    fun openTelegram() {
        val uri = android.net.Uri.parse(DEVELOPER_TELEGRAM_URL)
        val viewIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(viewIntent)
        } catch (_: Exception) {
            try {
                context.startActivity(android.content.Intent.createChooser(viewIntent, "Open Telegram Link"))
            } catch (_: Exception) {
                android.widget.Toast.makeText(context, "Unable to open Telegram link: $DEVELOPER_TELEGRAM_URL", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    TelemetryCard(
        title = "Developer & Support",
        icon = Icons.Rounded.VerifiedUser,
        accentColor = CyberMint,
        modifier = modifier.testTag("developer_branding_card")
    ) {
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "From Shakib",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = CyberMint,
                    modifier = Modifier.testTag("developer_phrase")
                )
                Text(
                    text = "Developer Name: $DEVELOPER_NAME",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("developer_name")
                )
                Text(
                    text = "Telegram: $DEVELOPER_TELEGRAM_URL",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElectricCyan,
                    modifier = Modifier.testTag("developer_telegram_text")
                )

                Surface(
                    color = SurfaceGraphite,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FREE FIRE UID",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Free Fire UID: $DEVELOPER_FF_UID",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = CyberMint,
                                modifier = Modifier.testTag("developer_ff_uid")
                            )
                        }
                        OutlinedButton(
                            onClick = { copyUid() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_ff_uid_button"),
                            border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.5f))
                        ) {
                            Text("Copy UID", color = CyberMint)
                        }
                    }
                }

                Button(
                    onClick = { openTelegram() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("contact_telegram_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Contact Developer on Telegram", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

