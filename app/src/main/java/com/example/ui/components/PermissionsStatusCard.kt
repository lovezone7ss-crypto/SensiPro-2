package com.example.ui.components

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.permissions.PermissionCenterState
import com.example.permissions.PermissionManager
import com.example.ui.theme.CyberMint
import com.example.ui.theme.GoodGreen
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber

@Composable
fun PermissionsStatusCard(
    permissionState: PermissionCenterState?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ps = permissionState
    val hasNotif: Boolean = ps?.notificationGranted ?: checkNotificationRuntime(context)
    val hasBattery: Boolean = ps?.batteryOptimizationIgnored ?: checkBatteryOptRuntime(context)
    val hasNetwork = true // manifest INTERNET + ACCESS_NETWORK_STATE always available at install
    val hasPkgVisibility: Boolean = ps?.packageVisibilityReady ?: true
    val activeCount = listOf(hasNotif, hasBattery, hasNetwork, hasPkgVisibility).count { it }

    TelemetryCard(
        title = "Permissions & System Settings ($activeCount/4 Active)",
        icon = Icons.Rounded.VerifiedUser,
        accentColor = CyberMint,
        modifier = modifier.testTag("permissions_status_card")
    ) {
        Text(
            text = "SensiPro needs only optional permissions to send scan alerts and keep background tasks stable. Core scanning works with zero permissions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        PermissionRow(
            icon = Icons.Rounded.Notifications,
            label = "Notifications",
            status = if (hasNotif) "Allowed" else "Not granted",
            granted = hasNotif,
            description = "Scan alerts, DPI change reminders, cloud backup status.",
            actionLabel = if (hasNotif) null else "Allow",
            onAction = {
                runCatching { context.startActivity(PermissionManager.notificationSettingsIntent(context)) }
                onRefresh()
            }
        )
        PermissionRow(
            icon = Icons.Rounded.BatteryChargingFull,
            label = "Battery Optimization",
            status = if (hasBattery) "Excluded" else "Requires Settings",
            granted = hasBattery,
            description = "Optional. Keeps frame-stability test accurate and syncs steady.",
            actionLabel = if (hasBattery) null else "Disable",
            onAction = {
                val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
                    runCatching { context.startActivity(PermissionManager.batteryOptimizationSettingsIntent()) }
                }
                onRefresh()
            }
        )
        PermissionRow(
            icon = Icons.Rounded.Wifi,
            label = "Internet & Network State",
            status = "Allowed",
            granted = hasNetwork,
            description = "Used for Google Sign-In and optional cloud profile sync.",
            actionLabel = null,
            onAction = null
        )
        PermissionRow(
            icon = Icons.Rounded.VerifiedUser,
            label = "Free Fire Package Visibility",
            status = "Allowed",
            granted = hasPkgVisibility,
            description = "Declared via manifest <queries> — no runtime permission required.",
            actionLabel = null,
            onAction = null
        )
        Spacer(Modifier.height(8.dp))
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable {
                    runCatching { context.startActivity(PermissionManager.appInfoSettingsIntent(context)) }
                }
                .testTag("permissions_open_app_settings_row")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Open app settings",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberMint
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, OutlineSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onRefresh() }
                .testTag("permissions_recheck_row")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Re-check permissions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "↻",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyberMint
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    label: String,
    status: String,
    granted: Boolean,
    description: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    val statusColor = if (granted) GoodGreen else WarnAmber
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CyberMint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor
                    )
                }
                if (actionLabel != null && onAction != null) {
                    Surface(
                        color = CyberMint.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CyberMint),
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .clickable { onAction() }
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .height(32.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = actionLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberMint,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun checkNotificationRuntime(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    return nm.areNotificationsEnabled()
}

private fun checkBatteryOptRuntime(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
