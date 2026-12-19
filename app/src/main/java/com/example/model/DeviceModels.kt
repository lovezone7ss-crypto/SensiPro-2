package com.example.model

import com.example.engine.ChipsetInfo
import com.example.engine.GameProfile
import com.example.engine.GpuEstimate
import java.util.Locale

/** Locale-safe formatting (avoids localized digits next to units). */
fun fmt(format: String, vararg args: Any?): String = String.format(Locale.US, format, *args)

/** Honest provenance of a value. Never mix measured, estimated, or unavailable fields. */
enum class Status(val label: String) {
    AVAILABLE("Detected"),
    MEASURED("Live Measured"),
    ESTIMATED("Estimated"),
    NOT_AVAILABLE("Not Available"),
    RESTRICTED("Restricted"),
    NOT_SUPPORTED("Unsupported")
}

enum class Severity { GOOD, WARNING, CRITICAL, UNKNOWN }

data class Reading<out T>(val value: T?, val status: Status, val note: String? = null) {
    companion object {
        fun <T> available(v: T, note: String? = null) = Reading(v, Status.AVAILABLE, note)
        fun <T> measured(v: T, note: String? = null) = Reading(v, Status.MEASURED, note)
        fun <T> estimated(v: T, note: String? = null) = Reading(v, Status.ESTIMATED, note)
        fun <T> missing(note: String? = null): Reading<T> = Reading(null, Status.NOT_AVAILABLE, note)
        fun <T> restricted(note: String? = null): Reading<T> = Reading(null, Status.RESTRICTED, note)
        fun <T> unsupported(note: String? = null): Reading<T> = Reading(null, Status.NOT_SUPPORTED, note)
    }
}

enum class PressureLevel(val label: String) {
    NORMAL("Normal"),
    ELEVATED("Elevated"),
    HIGH("High"),
    CRITICAL("Critical")
}

enum class DensityState { UNKNOWN, MATCHES_DEFAULT, DIFFERS_FROM_DEFAULT }

data class CpuCluster(val name: String, val count: Int)

data class CpuHardware(
    val socManufacturer: Reading<String>,
    val socModel: Reading<String>,
    val chipset: ChipsetInfo,
    val hardwareName: Reading<String>,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val is64Bit: Boolean,
    val availableCores: Int,
    val totalCores: Reading<Int>,
    val clusters: Reading<List<CpuCluster>>,
    val minFreqMhz: Reading<Int>,
    val maxFreqMhz: Reading<Int>
)

data class GpuHardware(
    val vendor: Reading<String>,
    val renderer: Reading<String>,
    val glVersion: Reading<String>,
    val glEsDeclared: Reading<String>,
    val vulkan: Reading<String>,
    val maxTextureSize: Reading<Int>,
    val extensionCount: Reading<Int>,
    val capabilities: List<String>,
    val estimate: GpuEstimate?
)

data class TouchDevice(
    val name: String,
    val xMax: Float?,
    val yMax: Float?,
    val hasPressure: Boolean,
    val hasSize: Boolean
)

data class TouchHardware(
    val hasTouchscreen: Boolean,
    val multitouch: Reading<String>,
    val devices: List<TouchDevice>,
    val samplingRateHz: Reading<Int>
)

data class HardwareInfo(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val securityPatch: Reading<String>,
    val cpu: CpuHardware,
    val gpu: GpuHardware,
    val touch: TouchHardware
)

data class RamInfo(
    val totalMb: Long,
    val availMb: Long,
    val usedMb: Long,
    val usedPercent: Int,
    val lowMemory: Boolean,
    val thresholdMb: Long,
    val isLowRamDevice: Boolean,
    val pressure: Reading<PressureLevel>
)

data class DisplayInfo(
    val densityDpi: Int,
    val density: Float,
    val factoryDensity: Reading<Int>,
    val densityOverride: Reading<String>,
    val densityState: DensityState,
    val xdpi: Float,
    val ydpi: Float,
    val widthPx: Int,
    val heightPx: Int,
    val inches: Reading<Double>,
    val refreshHz: Float,
    val currentMode: String?,
    val supportedModes: List<String>,
    val resolutionScale: Reading<String>,
    val fontScale: Float,
    val smallestWidthDp: Int
)

data class BatteryInfo(
    val percent: Reading<Int>,
    val tempC: Reading<Float>,
    val health: String,
    val charging: Boolean?,
    val cycles: Reading<Int>
)

data class ThermalInfo(val status: Int, val label: String, val headroom: Reading<Float>)

data class PowerInfo(val powerSave: Reading<Boolean>, val sustainedPerf: Reading<Boolean>)

data class NetworkTelemetry(
    val isConnected: Boolean,
    val transportLabel: String,
    val isValidated: Boolean,
    val isMetered: Boolean,
    val downBandwidthMbps: Reading<Int>,
    val upBandwidthMbps: Reading<Int>,
    val note: String
)

data class GameInstall(val profile: GameProfile, val installed: Boolean, val version: String?)

data class LiveInfo(
    val ram: RamInfo,
    val display: DisplayInfo,
    val battery: BatteryInfo,
    val thermal: ThermalInfo,
    val power: PowerInfo,
    val network: NetworkTelemetry,
    val totalStorageGb: Reading<Double>,
    val freeStorageGb: Reading<Double>,
    val cpuCurFreqMhz: Reading<Int>,
    val cpuLoadPercent: Reading<Int>,
    val games: List<GameInstall>
)

data class DeviceAccuracyReport(
    val detectedDirectly: List<String>,
    val usedInCalculation: List<String>,
    val unavailable: List<String>,
    val estimated: List<String>,
    val missingOptionalPermissions: List<String>
)
