package com.example.engine

import kotlin.math.abs
import kotlin.math.roundToInt

/** Display state + the recommendation that was current at that moment. */
data class DpiSnapshot(
    val dpi: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshHz: Float,
    val values: SensiSet?,
    val savedAtMs: Long
) {
    fun encode(): String =
        listOf(dpi, widthPx, heightPx, refreshHz, values?.encode() ?: "", savedAtMs).joinToString("|")

    companion object {
        fun decode(s: String?): DpiSnapshot? {
            val p = s?.split('|') ?: return null
            if (p.size != 6) return null
            val dpi = p[0].toIntOrNull() ?: return null
            val w = p[1].toIntOrNull() ?: return null
            val h = p[2].toIntOrNull() ?: return null
            val hz = p[3].toFloatOrNull() ?: return null
            val t = p[5].toLongOrNull() ?: return null
            if (dpi !in 50..1200 || w <= 0 || h <= 0) return null
            val vals = if (p[4].isEmpty()) null else (SensiSet.decode(p[4]) ?: return null)
            return DpiSnapshot(dpi, w, h, hz, vals, t)
        }
    }
}

data class DpiComparison(
    val dpiChanged: Boolean,
    val dpiDelta: Int,
    val dpiPercent: Int,
    val resolutionChanged: Boolean,
    val refreshChanged: Boolean,
    /** Per-scope change (now - before). Null when either side has no saved recommendation. */
    val valueDeltas: Map<Scope, Int>?,
    val anythingChanged: Boolean
)

object DpiCompare {
    fun compare(before: DpiSnapshot, now: DpiSnapshot): DpiComparison {
        val delta = now.dpi - before.dpi
        val pct = if (before.dpi > 0) (delta * 100.0 / before.dpi).roundToInt() else 0
        val res = before.widthPx != now.widthPx || before.heightPx != now.heightPx
        val hz = abs(before.refreshHz - now.refreshHz) >= 1f
        val b = before.values
        val n = now.values
        val deltas = if (b != null && n != null) Scope.values().associateWith { n[it] - b[it] } else null
        val valuesChanged = deltas?.values?.any { it != 0 } ?: false
        return DpiComparison(delta != 0, delta, pct, res, hz, deltas, delta != 0 || res || hz || valuesChanged)
    }
}
