package com.example.engine

import com.example.model.fmt
import kotlin.math.ln
import kotlin.math.roundToInt

enum class Scope(val label: String, val deltaFactor: Double) {
    GENERAL("General", 1.0),
    RED_DOT("Red Dot", 1.0),
    SCOPE_2X("2x Scope", 0.9),
    SCOPE_4X("4x Scope", 0.8),
    AWM("Sniper / AWM", 0.6),
    FREE_LOOK("Free Look", 0.9)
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
 * Starting anchors per play style. These are hand-picked starting points, NOT derived from
 * measurements or a scientific model. They live in one place so they can be tuned from testing.
 */
enum class PlayStyle(
    val label: String,
    private val g: Int,
    private val r: Int,
    private val s2: Int,
    private val s4: Int,
    private val awm: Int,
    private val fl: Int
) {
    FLICK("Fast Flick / Headshot", 96, 92, 88, 84, 68, 85),
    BALANCED("Balanced", 86, 82, 78, 74, 60, 80),
    PRECISION("Precision / Control", 76, 72, 68, 64, 52, 72),
    DRAG("Drag Headshot", 90, 94, 88, 82, 62, 80),
    CUSTOM("Custom User Profile", 86, 82, 78, 74, 60, 80);

    val anchors: SensiSet
        get() = SensiSet(
            mapOf(
                Scope.GENERAL to g,
                Scope.RED_DOT to r,
                Scope.SCOPE_2X to s2,
                Scope.SCOPE_4X to s4,
                Scope.AWM to awm,
                Scope.FREE_LOOK to fl
            )
        )
}

data class SensiLimits(val min: Int, val max: Int) {
    fun clamp(v: Int): Int = v.coerceIn(min, max)
}

data class GameProfile(val id: String, val label: String, val packageName: String, val limits: SensiLimits)

object GameProfiles {
    val FREE_FIRE = GameProfile("ff", "Free Fire", "com.dts.freefireth", SensiLimits(0, 100))
    val FREE_FIRE_MAX = GameProfile("ffmax", "Free Fire MAX", "com.dts.freefiremax", SensiLimits(0, 100))
    val all = listOf(FREE_FIRE, FREE_FIRE_MAX)
    fun byId(id: String?): GameProfile = all.firstOrNull { it.id == id } ?: FREE_FIRE
}

data class ModelConfig(
    val dpiWeight: Double = 20.0,
    val sizeWeight: Double = 15.0,
    val highRefreshPoints: Double = -2.0,
    val jankPenalty: Double = -3.0,
    val thermalPenalty: Double = -2.0,
    val maxTotalShift: Double = 8.0,
    val feedbackStep: Int = 2,
    val feedbackMaxOffset: Int = 12
)

data class SensiInputs(
    val dpi: Int?,
    val inches: Double?,
    val refreshHz: Float?,
    val jankPercent: Double?,
    val thermalStatus: Int
)

data class Adjustment(val label: String, val points: Double)

data class Recommendation(
    val values: SensiSet,
    val base: SensiSet,
    val adjustments: List<Adjustment>,
    val skipped: List<String>,
    val confidencePercent: Int,
    val feedbackOffsets: Map<Scope, Int>
)

enum class Feel { TOO_HIGH, GOOD, TOO_LOW }

object Calibration {
    fun update(current: Int, feel: Feel, step: Int, maxAbs: Int): Int = when (feel) {
        Feel.TOO_HIGH -> (current - step).coerceAtLeast(-maxAbs)
        Feel.TOO_LOW -> (current + step).coerceAtMost(maxAbs)
        Feel.GOOD -> current
    }
}

object SensiEngine {
    fun recommend(
        inputs: SensiInputs,
        style: PlayStyle,
        limits: SensiLimits,
        customBase: SensiSet?,
        feedback: Map<Scope, Int>,
        cfg: ModelConfig = ModelConfig()
    ): Recommendation {
        val useDevice = style != PlayStyle.CUSTOM
        val base = if (style == PlayStyle.CUSTOM) (customBase ?: PlayStyle.BALANCED.anchors) else style.anchors
        val adj = mutableListOf<Adjustment>()
        val skipped = mutableListOf<String>()
        var present = 0
        if (useDevice) {
            val dpi = inputs.dpi
            if (dpi != null && dpi in 120..800) {
                adj += Adjustment("DPI $dpi", cfg.dpiWeight * ln(dpi / 420.0))
                present++
            } else skipped += "DPI"

            val inch = inputs.inches
            if (inch != null && inch in 3.0..13.0) {
                adj += Adjustment("স্ক্রিন ${fmt("%.1f", inch)}\"", cfg.sizeWeight * ln(inch / 6.5))
                present++
            } else skipped += "স্ক্রিন সাইজ"

            val hz = inputs.refreshHz
            if (hz != null && hz > 0f) {
                adj += Adjustment("রিফ্রেশ ${fmt("%.0f", hz)}Hz", if (hz >= 89f) cfg.highRefreshPoints else 0.0)
                present++
            } else skipped += "রিফ্রেশ রেট"

            val jank = inputs.jankPercent
            if (jank != null) {
                val p = if (jank >= 20) cfg.jankPenalty * 1.5 else if (jank >= 10) cfg.jankPenalty else 0.0
                adj += Adjustment("ফ্রেম স্থিরতা (মাপা)", p)
                present++
            } else skipped += "ফ্রেম স্থিরতা (টেস্ট চালানো হয়নি)"

            if (inputs.thermalStatus >= 0) {
                adj += Adjustment("থার্মাল অবস্থা", if (inputs.thermalStatus >= 2) cfg.thermalPenalty else 0.0)
                present++
            } else skipped += "থার্মাল"
        }
        val total = adj.sumOf { it.points }.coerceIn(-cfg.maxTotalShift, cfg.maxTotalShift)
        val offsets = Scope.values().associateWith { feedback[it] ?: 0 }
        val values = Scope.values().associateWith { sc ->
            limits.clamp((base[sc] + total * sc.deltaFactor + offsets.getValue(sc)).roundToInt())
        }
        val confidence = if (useDevice) 40 + 10 * present else 60
        return Recommendation(SensiSet(values), base, adj, skipped, confidence, offsets)
    }
}
