package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.ServerTimestamp
import com.proshakib.sensipro.R
import com.example.auth.findActivity
import com.example.engine.GameplayProblem
import com.example.engine.Scope
import com.example.local.SensitivityVersionEntity
import com.example.model.fmt
import com.example.permissions.NotificationHelper
import com.example.permissions.PermissionKey
import com.example.permissions.PermissionManager
import com.example.permissions.PermissionStatus
import com.example.ui.components.DeveloperAboutCard
import com.example.ui.components.PermissionsStatusCard
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.CritRed
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.UnknownSlate
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean Before/After Testing & Version Comparison Screen + Permissions, Optimization & Developer Info (PART 13, 14, 16).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComparisonScreen(
    state: SensiProUiState,
    onRefreshPermissions: () -> Unit,
    onOpenFeedbackTab: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val permState = state.permissionState
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        PermissionManager.markNotificationRequested(context)
        onRefreshPermissions()
        if (granted) {
            NotificationHelper.ensureChannel(context)
            Toast.makeText(context, "Notifications enabled for SensiPro.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Notifications denied — enable anytime in Settings.", Toast.LENGTH_LONG).show()
        }
    }

    fun launchSafe(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, context.getString(R.string.error_settings_open), Toast.LENGTH_LONG).show()
        }
    }

    fun requestPermissions() {
        val st = PermissionManager.inspectAll(context, activity)
        val notifItem = st.items.firstOrNull { it.key == PermissionKey.POST_NOTIFICATIONS }
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && notifItem?.canRequestRuntimePopup == true -> {
                PermissionManager.markNotificationRequested(context)
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            notifItem?.status == PermissionStatus.PERMANENTLY_DENIED ||
                notifItem?.status == PermissionStatus.REQUIRES_SETTINGS -> {
                launchSafe(PermissionManager.notificationSettingsIntent(context))
            }
            else -> Toast.makeText(context, "Notifications already permitted.", Toast.LENGTH_SHORT).show()
        }
    }

    val activeVer = state.activeVersion
    val prevVer = state.previousVersion

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("comparison_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        state.lastRecalibrationOutcome?.let { outcome ->
            item {
                Surface(
                    color = SurfaceElevated,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, CyberMint.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Latest Adaptive Recalibration • v${outcome.nextVersionNumber}",
                            style = MaterialTheme.typography.titleSmall,
                            color = CyberMint
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = outcome.interpretationSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        outcome.conflictResolvedNote?.let { note ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall,
                                color = WarnAmber
                            )
                        }
                    }
                }
            }
        }

        // 1. Before / After Version Comparison Card (PART 13)
        item {
            TelemetryCard(
                title = "Before / After Sensitivity Comparison",
                icon = Icons.AutoMirrored.Rounded.CompareArrows,
                accentColor = CyberMint,
                modifier = Modifier.testTag("before_after_comparison_card")
            ) {
                if (activeVer == null) {
                    Text(
                        text = "Complete your device scan to generate Version v1, then submit gameplay feedback to compare recalibrated versions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ElectricBlue.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Active: Version v${activeVer.versionNumber}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = CyberMint,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = activeVer.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = GoodGreen
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = activeVer.summaryNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    activeVer.conflictNote?.let { note ->
                        Spacer(Modifier.height(4.dp))
                        Text(text = note, style = MaterialTheme.typography.labelSmall, color = WarnAmber)
                    }

                    val submittedProblems = activeVer.feedbackIdsCsv.split(',')
                        .mapNotNull { id -> GameplayProblem.values().firstOrNull { it.name == id.trim() } }
                    if (submittedProblems.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Submitted Feedback:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            submittedProblems.forEach { prob ->
                                Surface(
                                    color = SurfaceElevated,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, OutlineSubtle)
                                ) {
                                    Text(
                                        text = prob.titleEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (prevVer == null) {
                        Text(
                            text = "Only Version v${activeVer.versionNumber} exists so far. Test in Training Ground and submit feedback to compare v1 vs v2.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarnAmber
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenFeedbackTab,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Go to Gameplay Feedback", color = CyberMint)
                        }
                    } else {
                        CompareTableHeader(
                            prevLabel = "Prev (v${prevVer.versionNumber})",
                            currLabel = "Now (v${activeVer.versionNumber})"
                        )
                        HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(vertical = 6.dp))
                        Scope.values().forEach { sc ->
                            val pv = versionValue(prevVer, sc)
                            val cv = versionValue(activeVer, sc)
                            val delta = cv - pv
                            CompareTableRow(sc.label, pv, cv, delta)
                        }
                    }
                }
            }
        }

        // 2. Non-Destructive Version History Timeline
        item {
            TelemetryCard(
                title = "Calibration Version History (${state.versions.size})",
                icon = Icons.Rounded.History,
                accentColor = ElectricCyan,
                modifier = Modifier.testTag("version_history_card")
            ) {
                if (state.versions.isEmpty()) {
                    Text(
                        text = "No calibration versions recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.versions.take(12).forEach { ver ->
                            Surface(
                                color = if (ver.isActive) ElectricBlue.copy(alpha = 0.14f) else SurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (ver.isActive) CyberMint else OutlineSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Version v${ver.versionNumber} • ${ver.presetName}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (ver.isActive) CyberMint else Color.White
                                        )
                                        Text(
                                            text = dateFmt.format(Date(ver.createdAtMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "G:${ver.general}  RD:${ver.redDot}  2x:${ver.scope2x}  4x:${ver.scope4x}  SN:${ver.sniperScope}  FL:${ver.freeLook}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = CyberMint
                                    )
                                    Text(
                                        text = ver.summaryNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Permission Center & Android System Tuning Shortcuts (PART 16)
        item {
            TelemetryCard(
                title = "Permissions & System Settings (${permState?.summaryBadge ?: "Checking"})",
                icon = Icons.Rounded.Shield,
                accentColor = CyberMint
            ) {
                permState?.items?.forEachIndexed { idx, item ->
                    val statusColor = when (item.status) {
                        PermissionStatus.ALLOWED -> GoodGreen
                        PermissionStatus.NOT_REQUESTED, PermissionStatus.REQUIRES_SETTINGS -> WarnAmber
                        PermissionStatus.NOT_ALLOWED, PermissionStatus.PERMANENTLY_DENIED -> CritRed
                        PermissionStatus.NOT_SUPPORTED, PermissionStatus.NOT_APPLICABLE -> UnknownSlate
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.title, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text(item.purpose, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (idx < permState.items.lastIndex) {
                        HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.5f))
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { requestPermissions() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("allow_permissions_onboarding_btn"),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text("Allow Permissions")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!NotificationHelper.showTestNotification(context)) {
                                Toast.makeText(context, "Enable notifications first to test alerts.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.height(48.dp).testTag("test_notification_btn"),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = CyberMint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Alert", color = CyberMint)
                    }
                }

                Spacer(Modifier.height(10.dp))
                SettingShortcutButton("Display Settings", Icons.Rounded.DisplaySettings, "guide_display_settings_button") {
                    launchSafe(PermissionManager.displaySettingsIntent())
                }
                Spacer(Modifier.height(8.dp))
                SettingShortcutButton("Battery Saver Settings", Icons.Rounded.BatteryChargingFull, "guide_battery_saver_button") {
                    launchSafe(PermissionManager.batterySaverSettingsIntent())
                }
                Spacer(Modifier.height(8.dp))
                SettingShortcutButton("Developer Options", Icons.Rounded.DeveloperMode, "guide_dev_options_button") {
                    launchSafe(PermissionManager.developerOptionsIntent())
                }
            }
        }

        // 4. Developer Branding & Telegram Support (PART 14)
        item {
            DeveloperAboutCard()
        }

        // 5. Share Setup CTA
        item {
            Button(
                onClick = onShare,
                enabled = state.isSensitivityUnlocked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guide_share_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricBlue,
                    contentColor = Color.White
                ),
                shape = MaterialTheme.shapes.small
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (state.isSensitivityUnlocked) stringResource(R.string.action_share)
                    else "Complete Device Scan to Share Setup"
                )
            }
        }

        item {
            PermissionsStatusCard(
                permissionState = state.permissionState,
                onRefresh = onRefreshPermissions
            )
        }
    }
}

private fun versionValue(entity: SensitivityVersionEntity, scope: Scope): Int = when (scope) {
    Scope.GENERAL -> entity.general
    Scope.RED_DOT -> entity.redDot
    Scope.SCOPE_2X -> entity.scope2x
    Scope.SCOPE_4X -> entity.scope4x
    Scope.SNIPER_SCOPE -> entity.sniperScope
    Scope.FREE_LOOK -> entity.freeLook
}

@Composable
private fun CompareTableHeader(prevLabel: String, currLabel: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Category", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.4f))
        Text(prevLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text(currLabel, style = MaterialTheme.typography.labelSmall, color = CyberMint, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text("Change", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
    }
}

@Composable
private fun CompareTableRow(label: String, prevVal: Int, currVal: Int, delta: Int) {
    val deltaColor = when {
        delta > 0 -> GoodGreen
        delta < 0 -> ElectricCyan
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaStr = when {
        delta > 0 -> "+$delta"
        delta < 0 -> "$delta"
        else -> "0"
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.weight(1.4f))
        Text("$prevVal", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text("$currVal", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = CyberMint, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text(deltaStr, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold, color = deltaColor, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
    }
}

@Composable
private fun SettingShortcutButton(label: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag(tag),
        border = BorderStroke(1.dp, OutlineSubtle),
        shape = RoundedCornerShape(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
    }
}
