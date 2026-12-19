package com.example.permissions

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class PermissionStatus(val label: String) {
    ALLOWED("Allowed"),
    NOT_ALLOWED("Not Allowed"),
    NOT_REQUESTED("Not Requested"),
    PERMANENTLY_DENIED("Permanently Denied"),
    REQUIRES_SETTINGS("Requires Settings"),
    NOT_SUPPORTED("Not Supported"),
    NOT_APPLICABLE("Not Applicable")
}

enum class PermissionKey {
    POST_NOTIFICATIONS,
    CLOUD_NETWORK,
    GAME_PACKAGE_VISIBILITY,
    BATTERY_UNRESTRICTED
}

data class PermissionItemState(
    val key: PermissionKey,
    val title: String,
    val purpose: String,
    val status: PermissionStatus,
    val isRequiredForCoreScan: Boolean,
    val canRequestRuntimePopup: Boolean,
    val androidPermission: String? = null,
    val actionHint: String
)

data class PermissionCenterState(
    val items: List<PermissionItemState>,
    val missingOptionalNames: List<String>,
    val notificationsReady: Boolean,
    val needsRuntimePromptForNotifications: Boolean,
    val summaryBadge: String,
    val notificationGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val packageVisibilityReady: Boolean = true
)

object PermissionManager {
    private const val PREFS_NAME = "sensipro_permissions"
    private const val KEY_NOTIF_REQUESTED = "notif_requested_once"

    fun markNotificationRequested(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIF_REQUESTED, true)
            .apply()
    }

    fun wasNotificationRequested(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIF_REQUESTED, false)

    fun evaluateNotificationStatus(
        context: Context,
        activity: Activity? = null,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): PermissionStatus {
        val osEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (sdkInt < Build.VERSION_CODES.TIRAMISU) {
            return if (osEnabled) PermissionStatus.ALLOWED else PermissionStatus.REQUIRES_SETTINGS
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            return if (osEnabled) PermissionStatus.ALLOWED else PermissionStatus.REQUIRES_SETTINGS
        }
        val requestedBefore = wasNotificationRequested(context)
        if (!requestedBefore) {
            return PermissionStatus.NOT_REQUESTED
        }
        val showRationale = activity?.let {
            ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.POST_NOTIFICATIONS)
        } ?: false
        return if (showRationale) {
            PermissionStatus.NOT_ALLOWED
        } else {
            PermissionStatus.PERMANENTLY_DENIED
        }
    }

    fun inspectAll(context: Context, activity: Activity? = null): PermissionCenterState {
        val notifStatus = evaluateNotificationStatus(context, activity)
        val canPromptNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (notifStatus == PermissionStatus.NOT_REQUESTED || notifStatus == PermissionStatus.NOT_ALLOWED)

        val internetGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.INTERNET
        ) == PackageManager.PERMISSION_GRANTED

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBatteryOpt = if (pm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                pm.isIgnoringBatteryOptimizations(context.packageName)
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }

        val items = listOf(
            PermissionItemState(
                key = PermissionKey.POST_NOTIFICATIONS,
                title = "Notifications (POST_NOTIFICATIONS)",
                purpose = "Delivers optional alerts when full scans, DPI changes, or cloud backups complete.",
                status = notifStatus,
                isRequiredForCoreScan = false,
                canRequestRuntimePopup = canPromptNotif,
                androidPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.POST_NOTIFICATIONS
                } else {
                    null
                },
                actionHint = when (notifStatus) {
                    PermissionStatus.ALLOWED -> "Notification channel active"
                    PermissionStatus.NOT_REQUESTED, PermissionStatus.NOT_ALLOWED -> "Tap Allow to show Android prompt"
                    PermissionStatus.PERMANENTLY_DENIED, PermissionStatus.REQUIRES_SETTINGS ->
                        "Open App Notification Settings to enable"
                    else -> "Notifications optional"
                }
            ),
            PermissionItemState(
                key = PermissionKey.CLOUD_NETWORK,
                title = "Internet & Network State",
                purpose = "Used for Google Sign-In and syncing device-isolated sensitivity profiles to Firestore.",
                status = if (internetGranted) PermissionStatus.ALLOWED else PermissionStatus.NOT_ALLOWED,
                isRequiredForCoreScan = false,
                canRequestRuntimePopup = false,
                actionHint = "Install-time permission declared in AndroidManifest"
            ),
            PermissionItemState(
                key = PermissionKey.GAME_PACKAGE_VISIBILITY,
                title = "Free Fire Package Visibility",
                purpose = "Checks if Free Fire or Free Fire MAX is installed without reading game files.",
                status = PermissionStatus.ALLOWED,
                isRequiredForCoreScan = false,
                canRequestRuntimePopup = false,
                actionHint = "Declared safely via <queries> in AndroidManifest"
            ),
            PermissionItemState(
                key = PermissionKey.BATTERY_UNRESTRICTED,
                title = "Background / Battery Optimization",
                purpose = "Optional system setting to keep frame rate & background sync steady without OS throttling.",
                status = if (ignoringBatteryOpt) PermissionStatus.ALLOWED else PermissionStatus.REQUIRES_SETTINGS,
                isRequiredForCoreScan = false,
                canRequestRuntimePopup = false,
                actionHint = if (ignoringBatteryOpt) "Unrestricted battery profile" else "Optional: adjust in Battery Settings"
            )
        )

        val missingOptional = mutableListOf<String>()
        if (notifStatus != PermissionStatus.ALLOWED) {
            missingOptional += "Notifications (${notifStatus.label})"
        }
        if (!ignoringBatteryOpt) {
            missingOptional += "Unrestricted Battery Optimization (Optional OS setting)"
        }

        val allowedCount = items.count { it.status == PermissionStatus.ALLOWED }
        val badge = "$allowedCount/${items.size} Active"
        return PermissionCenterState(
            items = items,
            missingOptionalNames = missingOptional,
            notificationsReady = notifStatus == PermissionStatus.ALLOWED,
            needsRuntimePromptForNotifications = canPromptNotif,
            summaryBadge = badge,
            notificationGranted = notifStatus == PermissionStatus.ALLOWED,
            batteryOptimizationIgnored = ignoringBatteryOpt,
            packageVisibilityReady = true
        )
    }

    fun notificationSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            appInfoSettingsIntent(context)
        }
    }

    fun appInfoSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun displaySettingsIntent(): Intent = Intent(Settings.ACTION_DISPLAY_SETTINGS)

    fun batterySaverSettingsIntent(): Intent = Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)

    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun developerOptionsIntent(): Intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
}
