package com.example.engine

import com.example.model.fmt
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * All 6 official Free Fire / Free Fire MAX sensitivity categories on the 0..200 scale.
 */
enum class Scope(val label: String, val deltaFactor: Double) {
    GENERAL("General", 1.00),
    RED_DOT("Red Dot", 0.95),
    SCOPE_2X("2x Scope", 0.90),
    SCOPE_4X("4x Scope", 0.82),
    SNIPER_SCOPE("Sniper Scope", 0.65),
    FREE_LOOK("Free Look", 0.92)
}

data class SensiSet(val values: Map<Scope, Int>) {
    operator fun get(scope: Scope): Int = values[scope] ?: 0
    fun with(scope: Scope, v: Int): SensiSet = SensiSet(values + (scope to v))
    fun encode(): String = Scope.values().joinToString(",") { get(it).toString() }

    companion object {
        fun decode(s: String): SensiSet? {
            val p = s.split(',').map { it.trim().toIntOrNull() ?: return null }
            if (p.size != Scope.values().size) return null
            return SensiSet(Scope.values().mapIndexed { i, sc -> sc to p[i] }.toMap())
        }
    }
}

/**
 * Automated smart sensitivity presets on the 0..200 Free Fire scale.
 * Note: Enum identifiers remain aligned with Firestore security rules;
 * CUSTOM_TUNED represents the automated adaptive recalibration output (never manual editing).
 */
enum class PlayStyle(
    val label: String,
    val description: String,
    private val g: Int,
    private val r: Int,
    private val s2: Int,
    private val s4: Int,
    private val sn: Int,
    private val fl: Int
) {
    AGGRESSIVE_DRAG(
        "Aggressive Drag",
        "High drag velocity for close-range one-taps and rapid flicks.",
        184, 174, 160, 146, 114, 166
    ),
    BALANCED(
        "Balanced",
        "All-round stability across close drag, mid-range sprays, and scopes.",
        162, 152, 140, 126, 98, 146
    ),
    PRECISION_CONTROL(
        "Precision Control",
        "Controlled tracking to prevent over-drag above head hitbox.",
        138, 130, 120, 108, 84, 124
    ),
    CUSTOM_TUNED(
        "Adaptive Engine",
        "Automatically recalibrated from your multi-select gameplay feedback and scan data.",
        162, 152, 140, 126, 98, 146
    );

    val anchors: SensiSet
        get() = SensiSet(
            mapOf(
                Scope.GENERAL to g,
                Scope.RED_DOT to r,
                Scope.SCOPE_2X to s2,
                Scope.SCOPE_4X to s4,
                Scope.SNIPER_SCOPE to sn,
                Scope.FREE_LOOK to fl
            )
        )

    companion object {
        val selectablePresets: List<PlayStyle> = listOf(
            AGGRESSIVE_DRAG,
            BALANCED,
            PRECISION_CONTROL
        )
    }
}

data class SensiLimits(val min: Int = 0, val max: Int = 200) {
    fun clamp(v: Int): Int = v.coerceIn(min, max)
}

data class GameProfile(val id: String, val label: String, val packageName: String, val limits: SensiLimits)

object GameProfiles {
    val FREE_FIRE = GameProfile("ff", "Free Fire", "com.dts.freefireth", SensiLimits(0, 200))
    val FREE_FIRE_MAX = GameProfile("ffmax", "Free Fire MAX", "com.dts.freefiremax", SensiLimits(0, 200))
    val all = listOf(FREE_FIRE, FREE_FIRE_MAX)
    fun byId(id: String?): GameProfile = all.firstOrNull { it.id == id } ?: FREE_FIRE
}

data class ModelConfig(
    val dpiWeight: Double = -22.0,
    val densityWeight: Double = 8.0,
    val resolutionWeight: Double = 6.0,
    val highRefreshPoints: Double = -4.0,
    val ramTightPenalty: Double = -4.0,
    val jankPenalty: Double = -5.0,
    val thermalPenalty: Double = -4.0,
    val maxTotalShift: Double = 18.0
)

data class SensiInputs(
    val dpi: Int?,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val displayDensity: Float? = null,
    val availRamMb: Long? = null,
    val totalRamMb: Long? = null,
    val lowMemory: Boolean = false,
    val refreshHz: Float? = null,
    val jankPercent: Double? = null,
    val thermalStatus: Int = -1
)

data class Adjustment(val label: String, val points: Double)

enum class ValueOrigin(val label: String) {
    SYSTEM_RECOMMENDATION("Device-Calibrated Baseline"),
    WEAPON_WEIGHTED("Weapon-Weighted Calibration"),
    ADAPTIVE_RECALIBRATED("Adaptive Feedback Calibration")
}

data class Recommendation(
    val values: SensiSet,
    val systemBaseline: SensiSet,
    val base: SensiSet,
    val adjustments: List<Adjustment>,
    val skipped: List<String>,
    val confidencePercent: Int,
    val origin: ValueOrigin
)

object SensiEngine {
    fun recommend(
        inputs: SensiInputs,
        style: PlayStyle,
        limits: SensiLimits = SensiLimits(0, 200),
        selectedWeapons: List<WeaponPreset> = emptyList(),
        adaptiveOverride: SensiSet? = null,
        cfg: ModelConfig = ModelConfig(),
        gripOffsetPoints: Int = 0
    ): Recommendation {
        val adj = mutableListOf<Adjustment>()
        val skipped = mutableListOf<String>()
        var present = 0

        val dpi = inputs.dpi
        if (dpi != null && dpi in 120..960) {
            val pts = (cfg.dpiWeight * ln(dpi / 420.0)).coerceIn(-12.0, 12.0)
            adj += Adjustment("DPI $dpi", pts)
            present++
        } else {
            skipped += "Logical DPI"
        }

        val w = inputs.widthPx
        val h = inputs.heightPx
        if (w != null && h != null && min(w, h) >= 320) {
            val minSide = min(w, h).toDouble()
            val pts = (cfg.resolutionWeight * ln(minSide / 1080.0)).coerceIn(-6.0, 6.0)
            adj += Adjustment("Resolution ${w}x$h", pts)
            present++
        } else {
            skipped += "Screen Resolution"
        }

        val dens = inputs.displayDensity
        if (dens != null && dens in 0.75f..6.0f) {
            val pts = (cfg.densityWeight * ln(dens / 2.625)).coerceIn(-6.0, 6.0)
            adj += Adjustment("Density ${fmt("%.2f", dens)}x", pts)
            present++
        } else {
            skipped += "Display Density"
        }

        val avail = inputs.availRamMb
        val totalRam = inputs.totalRamMb
        if (avail != null && totalRam != null && totalRam > 0L) {
            val freeFrac = avail.toDouble() / totalRam.toDouble()
            val pts = when {
                inputs.lowMemory || freeFrac < 0.16 -> cfg.ramTightPenalty
                freeFrac < 0.25 -> cfg.ramTightPenalty * 0.5
                else -> 0.0
            }
            adj += Adjustment("RAM Free ${avail}MB", pts)
            present++
        } else {
            skipped += "RAM Availability"
        }

        val hz = inputs.refreshHz
        if (hz != null && hz > 0f) {
            val pts = when {
                hz >= 119f -> cfg.highRefreshPoints
                hz >= 89f -> cfg.highRefreshPoints * 0.6
                else -> 0.0
            }
            adj += Adjustment("Refresh ${fmt("%.0f", hz)}Hz", pts)
            present++
        } else {
            skipped += "Refresh Rate"
        }

        val jank = inputs.jankPercent
        if (jank != null) {
            val pts = when {
                jank >= 20.0 -> cfg.jankPenalty * 1.4
                jank >= 10.0 -> cfg.jankPenalty
                else -> 0.0
            }
            adj += Adjustment("Frame Stability (${fmt("%.0f", jank)}% slow)", pts)
            present++
        } else {
            skipped += "Frame Stability (run full scan)"
        }

        if (inputs.thermalStatus >= 0) {
            val pts = if (inputs.thermalStatus >= 2) cfg.thermalPenalty else 0.0
            adj += Adjustment("Thermal Status", pts)
            present++
        } else {
            skipped += "Thermal Status"
        }

        val totalShift = (adj.sumOf { it.points } + gripOffsetPoints.toDouble())
            .coerceIn(-cfg.maxTotalShift, cfg.maxTotalShift)
        val systemProfile = if (style == PlayStyle.CUSTOM_TUNED) PlayStyle.BALANCED else style
        val systemValues = SensiSet(
            Scope.values().associateWith { sc ->
                limits.clamp((systemProfile.anchors[sc] + totalShift * sc.deltaFactor).roundToInt())
            }
        )

        val weaponBlended = if (selectedWeapons.isNotEmpty()) {
            // WeaponCategory only defines SMG_AR and PLAYSTYLE_ONE_TAP (no separate AR/SMG/SNIPER/MARKSMAN/SHOTGUN/PISTOL enums).
            // Semantic mapping: SMG_AR -> 1.0, PLAYSTYLE_ONE_TAP (pistols/marksman/shotguns) -> 0.85.
            val categoryWeights = selectedWeapons.associate { w ->
                w.id to when (w.category) {
                    WeaponCategory.SMG_AR -> 1.0
                    WeaponCategory.PLAYSTYLE_ONE_TAP -> 0.85
                }
            }
            val totalWeight = categoryWeights.values.sum().takeIf { it > 0.0 } ?: 1.0
            SensiSet(
                Scope.values().associateWith { sc ->
                    val weightedAvg = selectedWeapons.sumOf { w ->
                        (w.offsetsFromBase[sc] ?: 0) * categoryWeights.getValue(w.id)
                    } / totalWeight
                    limits.clamp(systemValues[sc] + (weightedAvg * 0.55).roundToInt())
                }
            )
        } else {
            systemValues
        }

        val finalValues = when {
            adaptiveOverride != null -> SensiSet(
                Scope.values().associateWith { sc -> limits.clamp(adaptiveOverride[sc]) }
            )
            else -> weaponBlended
        }

        val origin = when {
            adaptiveOverride != null -> ValueOrigin.ADAPTIVE_RECALIBRATED
            selectedWeapons.isNotEmpty() -> ValueOrigin.WEAPON_WEIGHTED
            else -> ValueOrigin.SYSTEM_RECOMMENDATION
        }
        val confidence = (42 + present * 8).coerceIn(40, 98)
        return Recommendation(
            values = finalValues,
            systemBaseline = systemValues,
            base = systemValues,
            adjustments = adj,
            skipped = skipped,
            confidencePercent = confidence,
            origin = origin
        )
    }
}

object WeaponDpiBinder {
    fun boundDpi(
        deviceDpi: Int,
        selectedWeapons: List<WeaponPreset>,
        limits: SensiLimits = SensiLimits(0, 200)
    ): Int {
        if (deviceDpi <= 0) return deviceDpi
        if (selectedWeapons.isEmpty()) return deviceDpi
        // WeaponCategory only defines SMG_AR and PLAYSTYLE_ONE_TAP (no separate AR/SMG/SNIPER/MARKSMAN/SHOTGUN/PISTOL enums).
        // Semantic mapping: SMG_AR -> 1.0, PLAYSTYLE_ONE_TAP (pistols/marksman/shotguns) -> 0.85.
        val categoryWeights = selectedWeapons.associate { w ->
            w.id to when (w.category) {
                WeaponCategory.SMG_AR -> 1.0
                WeaponCategory.PLAYSTYLE_ONE_TAP -> 0.85
            }
        }
        val total = categoryWeights.values.sum().takeIf { it > 0.0 } ?: 1.0
        val generalOffset = selectedWeapons.sumOf { w ->
            (w.offsetsFromBase[Scope.GENERAL] ?: 0) * categoryWeights.getValue(w.id)
        } / total
        val dpiDelta = (generalOffset * 0.6).toInt()
        return (deviceDpi + dpiDelta).coerceIn(200, 900)
    }
}
