package com.example.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "device_profiles")
data class DeviceProfileEntity(
    @PrimaryKey val deviceProfileId: String,
    val userId: String,
    val manufacturer: String,
    val model: String,
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val smallestWidthDp: Int,
    val refreshHz: Float,
    val selectedStyle: String,
    val selectedProfileName: String?,
    val feedbackOffsets: String,
    val clientVersion: Long,
    val clientUpdatedAtMs: Long,
    val pendingSync: Boolean = true
)

@Entity(tableName = "device_scan_snapshots")
data class DeviceScanSnapshotEntity(
    @PrimaryKey val scanKey: String,
    val userId: String,
    val deviceProfileId: String,
    val manufacturer: String,
    val model: String,
    val sdkInt: Int,
    val densityDpi: Int,
    val density: Float,
    val smallestWidthDp: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshHz: Float,
    val totalRamMb: Long,
    val availRamMb: Long,
    val totalStorageGb: Double?,
    val freeStorageGb: Double?,
    val thermalStatus: Int,
    val chipsetSummary: String,
    val gpuSummary: String,
    val networkTransport: String,
    val detectedCount: Int,
    val estimatedCount: Int,
    val unavailableCount: Int,
    val failedCount: Int,
    val validationPassed: Boolean,
    val jankPercent: Double?,
    val scannedAtMs: Long
) {
    companion object {
        fun keyOf(userId: String, deviceProfileId: String): String = "${userId}__$deviceProfileId"
    }
}

@Entity(tableName = "saved_profiles")
data class SavedProfileEntity(
    @PrimaryKey val profileId: String,
    val userId: String,
    val deviceProfileId: String,
    val name: String,
    val styleName: String,
    val general: Int,
    val redDot: Int,
    val scope2x: Int,
    val scope4x: Int,
    val sniperScope: Int,
    val freeLook: Int,
    val clientVersion: Long,
    val clientUpdatedAtMs: Long,
    val deleted: Boolean = false,
    val pendingSync: Boolean = true
)

@Entity(tableName = "sensitivity_history")
data class SensitivityHistoryEntity(
    @PrimaryKey val historyId: String,
    val userId: String,
    val deviceProfileId: String,
    val reason: String,
    val dpi: Int,
    val smallestWidthDp: Int,
    val refreshHz: Float,
    val styleName: String,
    val general: Int,
    val redDot: Int,
    val scope2x: Int,
    val scope4x: Int,
    val sniperScope: Int,
    val freeLook: Int,
    val clientVersion: Long,
    val clientUpdatedAtMs: Long,
    val deleted: Boolean = false,
    val pendingSync: Boolean = true
)

/**
 * Versioned automated sensitivity records (v1, v2, v3...) preserving full history
 * across adaptive recalibrations and device restarts (PART 12 & PART 13).
 */
@Entity(tableName = "sensitivity_versions")
data class SensitivityVersionEntity(
    @PrimaryKey val versionId: String,
    val userId: String,
    val deviceProfileId: String,
    val versionNumber: Int,
    val presetName: String,
    val selectedWeaponIdsCsv: String,
    val feedbackIdsCsv: String,
    val summaryNote: String,
    val conflictNote: String?,
    val statusLabel: String,
    val general: Int,
    val redDot: Int,
    val scope2x: Int,
    val scope4x: Int,
    val sniperScope: Int,
    val freeLook: Int,
    val dpi: Int,
    val refreshHz: Float,
    val isActive: Boolean,
    val createdAtMs: Long
)
