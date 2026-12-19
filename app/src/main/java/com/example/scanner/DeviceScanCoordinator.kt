package com.example.scanner

import com.example.engine.BenchResult
import com.example.model.HardwareInfo
import com.example.model.LiveInfo
import com.example.model.Status
import com.example.model.fmt

/**
 * Strict Scan-First state machine:
 * Google Sign-In -> SCAN_REQUIRED -> SCANNING -> VALIDATING_SCAN -> ANALYZING_DEVICE -> SENSITIVITY_READY.
 * Sensitivity values remain locked/null until SENSITIVITY_READY is reached.
 */
enum class CalibrationStage(val title: String, val subtitle: String) {
    SCAN_REQUIRED(
        "Device Scan Required",
        "Complete hardware & display calibration before generating 0–200 sensitivity."
    ),
    SCANNING(
        "Scanning Hardware & Telemetry",
        "Inspecting SoC, GPU, display DPI, refresh rate, RAM, storage, battery, and network."
    ),
    VALIDATING_SCAN(
        "Validating Scan Telemetry",
        "Verifying essential display & memory readings and classifying unavailable metrics."
    ),
    SCAN_FAILED(
        "Scan Incomplete",
        "Essential display or hardware information could not be verified. Retry scan safely."
    ),
    ANALYZING_DEVICE(
        "Analyzing Device Profile",
        "Computing device-specific drag and scope weights from verified telemetry."
    ),
    SENSITIVITY_READY(
        "Calibration Unlocked",
        "Device-grounded 0–200 sensitivity is calibrated and ready."
    )
}

enum class ScanCategoryStatus(val label: String) {
    WAITING("Pending"),
    SCANNING("Scanning"),
    DETECTED("Detected"),
    ESTIMATED("Estimated"),
    UNSUPPORTED("Unsupported"),
    RESTRICTED("Restricted"),
    FAILED("Failed")
}

data class ScanCategoryItem(
    val id: String,
    val title: String,
    val status: ScanCategoryStatus = ScanCategoryStatus.WAITING,
    val detail: String = "Queued",
    val isEssential: Boolean = false
)

data class ScanValidationSummary(
    val passed: Boolean,
    val detectedCount: Int,
    val estimatedCount: Int,
    val unsupportedCount: Int,
    val restrictedCount: Int,
    val failedCount: Int,
    val missingEssentialReasons: List<String>,
    val analysisSummary: String
)

data class ScanProgressState(
    val isScanning: Boolean = false,
    val progress: Float = 0f,
    val currentCategoryTitle: String = "Awaiting Device Scan",
    val categories: List<ScanCategoryItem> = initialCategories(),
    val validation: ScanValidationSummary? = null,
    val lastCompletedAtMs: Long? = null,
    val usedCachedScan: Boolean = false
) {
    companion object {
        fun initialCategories(): List<ScanCategoryItem> = listOf(
            ScanCategoryItem("device_os", "1. Device Identity & Android Version", isEssential = true),
            ScanCategoryItem("cpu_arch", "2. Processor Architecture & Cores", isEssential = true),
            ScanCategoryItem("soc_tier", "3. Chipset Classification"),
            ScanCategoryItem("gpu_gl", "4. Graphics Processor & Rendering"),
            ScanCategoryItem("display_res", "5. Display Resolution & Panel Aspect", isEssential = true),
            ScanCategoryItem("dpi_density", "6. Display DPI & Screen Scaling", isEssential = true),
            ScanCategoryItem("refresh_rate", "7. Display Refresh Rate & Modes", isEssential = true),
            ScanCategoryItem("touch_caps", "8. Touchscreen & Multitouch Support"),
            ScanCategoryItem("ram_pressure", "9. Memory Capacity & Usage", isEssential = true),
            ScanCategoryItem("storage", "10. Internal Storage Capacity"),
            ScanCategoryItem("battery", "11. Battery Level, Health & Temp"),
            ScanCategoryItem("thermal", "12. Thermal Status & Headroom"),
            ScanCategoryItem("power_mode", "13. Power Saving Mode"),
            ScanCategoryItem("network", "14. Network Connection & Speed"),
            ScanCategoryItem("games", "15. Free Fire & Free Fire MAX Detection"),
            ScanCategoryItem("cpu_bench", "16. Processor Speed & Frame Stability")
        )

        fun evaluateSnapshot(
            hw: HardwareInfo,
            lv: LiveInfo,
            bench: BenchResult?,
            benchNote: String?,
            frameActive: Boolean,
            frameDone: Boolean,
            jankPercent: Double?
        ): List<ScanCategoryItem> {
            return listOf(
                ScanCategoryItem(
                    "device_os",
                    "1. Device Identity & Android Build",
                    if (hw.model.isNotBlank()) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${hw.manufacturer} ${hw.model} • Android ${hw.androidVersion} (API ${hw.sdkInt})",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "cpu_arch",
                    "2. CPU Architecture & Active Cores",
                    if (hw.cpu.availableCores > 0) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${hw.cpu.primaryAbi} • ${hw.cpu.availableCores} cores",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "soc_tier",
                    "3. SoC & Chipset Classification",
                    when {
                        hw.cpu.chipset.nameFromTable -> ScanCategoryStatus.ESTIMATED
                        hw.cpu.chipset.rawCode != null -> ScanCategoryStatus.DETECTED
                        hw.cpu.socModel.status == Status.NOT_SUPPORTED -> ScanCategoryStatus.UNSUPPORTED
                        else -> ScanCategoryStatus.RESTRICTED
                    },
                    hw.cpu.chipset.marketingName ?: hw.cpu.chipset.rawCode ?: hw.cpu.socModel.note ?: "SoC code unavailable"
                ),
                ScanCategoryItem(
                    "gpu_gl",
                    "4. GPU Renderer, OpenGL ES & Vulkan",
                    when {
                        hw.gpu.renderer.value != null -> ScanCategoryStatus.DETECTED
                        hw.gpu.glEsDeclared.value != null -> ScanCategoryStatus.ESTIMATED
                        else -> ScanCategoryStatus.RESTRICTED
                    },
                    hw.gpu.renderer.value ?: hw.gpu.glEsDeclared.value?.let { "OpenGL ES $it" } ?: "GPU info restricted"
                ),
                ScanCategoryItem(
                    "display_res",
                    "5. Display Resolution & Panel Aspect",
                    if (lv.display.widthPx >= 100 && lv.display.heightPx >= 100) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${lv.display.widthPx}x${lv.display.heightPx}px",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "dpi_density",
                    "6. Logical DPI, Density & swDp",
                    if (lv.display.densityDpi in 50..1200 && lv.display.density > 0f) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${lv.display.densityDpi} DPI • ${fmt("%.2f", lv.display.density)}x • sw${lv.display.smallestWidthDp}dp",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "refresh_rate",
                    "7. Display Refresh Rate & Modes",
                    if (lv.display.refreshHz > 0f) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${fmt("%.0f", lv.display.refreshHz)} Hz (${lv.display.supportedModes.size.coerceAtLeast(1)} mode)",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "touch_caps",
                    "8. Touchscreen & Multitouch Capabilities",
                    if (hw.touch.hasTouchscreen) ScanCategoryStatus.DETECTED else ScanCategoryStatus.UNSUPPORTED,
                    hw.touch.multitouch.value ?: "No touchscreen feature declared"
                ),
                ScanCategoryItem(
                    "ram_pressure",
                    "9. RAM Capacity & Memory Pressure",
                    if (lv.ram.totalMb > 0L) ScanCategoryStatus.DETECTED else ScanCategoryStatus.FAILED,
                    "${lv.ram.availMb} MB free / ${lv.ram.totalMb} MB (${lv.ram.usedPercent}% used)",
                    isEssential = true
                ),
                ScanCategoryItem(
                    "storage",
                    "10. Internal Storage (Total & Free)",
                    if (lv.totalStorageGb.value != null && lv.freeStorageGb.value != null) {
                        ScanCategoryStatus.DETECTED
                    } else {
                        ScanCategoryStatus.RESTRICTED
                    },
                    if (lv.freeStorageGb.value != null && lv.totalStorageGb.value != null) {
                        "${fmt("%.1f", lv.freeStorageGb.value)} GB free / ${fmt("%.1f", lv.totalStorageGb.value)} GB total"
                    } else {
                        "Storage telemetry unavailable"
                    }
                ),
                ScanCategoryItem(
                    "battery",
                    "11. Battery Charge, Health & Temp",
                    if (lv.battery.percent.value != null) ScanCategoryStatus.DETECTED else ScanCategoryStatus.UNSUPPORTED,
                    buildString {
                        lv.battery.percent.value?.let { append("$it% • ") }
                        lv.battery.tempC.value?.let { append("${fmt("%.1f", it)}°C • ") }
                        append(lv.battery.health)
                    }
                ),
                ScanCategoryItem(
                    "thermal",
                    "12. Thermal Status & Headroom",
                    when {
                        lv.thermal.status >= 0 -> ScanCategoryStatus.DETECTED
                        lv.battery.tempC.value != null -> ScanCategoryStatus.ESTIMATED
                        else -> ScanCategoryStatus.UNSUPPORTED
                    },
                    if (lv.thermal.status >= 0) lv.thermal.label else "Thermal API requires Android 10+"
                ),
                ScanCategoryItem(
                    "power_mode",
                    "13. Power Saver & Sustained Mode",
                    if (lv.power.powerSave.value != null) ScanCategoryStatus.DETECTED else ScanCategoryStatus.UNSUPPORTED,
                    if (lv.power.powerSave.value == true) "Battery Saver active" else "Standard power profile"
                ),
                ScanCategoryItem(
                    "network",
                    "14. Network Transport & Link Capability",
                    if (lv.network.isConnected) ScanCategoryStatus.DETECTED else ScanCategoryStatus.RESTRICTED,
                    if (lv.network.isConnected) {
                        val bw = lv.network.downBandwidthMbps.value?.let { " • ~${it} Mbps est." } ?: ""
                        "${lv.network.transportLabel}${if (lv.network.isMetered) " (Metered)" else " (Unmetered)"}$bw"
                    } else {
                        "Offline — local storage & sensitivity available"
                    }
                ),
                ScanCategoryItem(
                    "games",
                    "15. Free Fire / MAX Package Visibility",
                    if (lv.games.any { it.installed }) ScanCategoryStatus.DETECTED else ScanCategoryStatus.UNSUPPORTED,
                    lv.games.filter { it.installed }.joinToString(", ") { it.profile.label }.ifEmpty { "Not installed on device" }
                ),
                ScanCategoryItem(
                    "cpu_bench",
                    "16. CPU Benchmark & Render Stability",
                    when {
                        frameActive -> ScanCategoryStatus.SCANNING
                        bench != null && frameDone && jankPercent != null -> ScanCategoryStatus.DETECTED
                        bench != null || jankPercent != null -> ScanCategoryStatus.ESTIMATED
                        benchNote != null -> ScanCategoryStatus.RESTRICTED
                        else -> ScanCategoryStatus.WAITING
                    },
                    when {
                        frameActive -> "Measuring 3-second UI frame stability…"
                        bench != null && jankPercent != null ->
                            "CPU ${bench.score}/100 • ${fmt("%.1f", jankPercent)}% slow frames"
                        bench != null -> "CPU ${bench.score}/100 (${fmt("%.0f", bench.multiMops)} Miter/s)"
                        else -> benchNote ?: "Full Scan runs CPU benchmark & 3s frame probe"
                    }
                )
            )
        }

        fun validateCategories(
            hw: HardwareInfo?,
            lv: LiveInfo?,
            categories: List<ScanCategoryItem>
        ): ScanValidationSummary {
            val missing = mutableListOf<String>()
            if (hw == null) missing += "Hardware profile missing"
            if (lv == null) missing += "Live display/RAM telemetry missing"
            if (lv != null) {
                if (lv.display.densityDpi !in 50..1200) missing += "Valid display DPI unavailable"
                if (lv.display.widthPx < 100 || lv.display.heightPx < 100) missing += "Display resolution unavailable"
                if (lv.display.refreshHz <= 0f) missing += "Refresh rate unavailable"
                if (lv.ram.totalMb <= 0L) missing += "Total RAM capacity unavailable"
            }
            categories.filter { it.isEssential && it.status == ScanCategoryStatus.FAILED }.forEach { cat ->
                missing += "${cat.title} failed"
            }
            val passed = missing.isEmpty()
            val detected = categories.count { it.status == ScanCategoryStatus.DETECTED }
            val estimated = categories.count { it.status == ScanCategoryStatus.ESTIMATED }
            val unsupported = categories.count { it.status == ScanCategoryStatus.UNSUPPORTED }
            val restricted = categories.count { it.status == ScanCategoryStatus.RESTRICTED }
            val failed = categories.count { it.status == ScanCategoryStatus.FAILED }

            val summary = if (passed && hw != null && lv != null) {
                "${hw.manufacturer} ${hw.model} verified at ${lv.display.densityDpi} DPI • ${lv.display.widthPx}x${lv.display.heightPx} • ${fmt("%.0f", lv.display.refreshHz)}Hz • ${lv.ram.availMb}MB free RAM."
            } else {
                "Scan validation stopped: ${missing.distinct().joinToString("; ")}"
            }

            return ScanValidationSummary(
                passed = passed,
                detectedCount = detected,
                estimatedCount = estimated,
                unsupportedCount = unsupported,
                restrictedCount = restricted,
                failedCount = failed,
                missingEssentialReasons = missing.distinct(),
                analysisSummary = summary
            )
        }
    }
}
