package com.example.engine

import com.example.model.DisplayInfo
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Separately reads densityDpi, float display density, and smallestScreenWidthDp,
 * and detects DPI / display configuration changes against the previous snapshot.
 */
object DpiDetector {
    data class DisplayMetricsSnapshot(
        val densityDpi: Int,
        val density: Float,
        val smallestWidthDp: Int,
        val widthPx: Int,
        val heightPx: Int,
        val refreshHz: Float
    )

    data class DpiChangeEvent(
        val previousDpi: Int,
        val currentDpi: Int,
        val deltaDpi: Int,
        val deltaSmallestWidthDp: Int,
        val summaryMessage: String
    )

    fun extract(display: DisplayInfo): DisplayMetricsSnapshot = DisplayMetricsSnapshot(
        densityDpi = display.densityDpi,
        density = display.density,
        smallestWidthDp = display.smallestWidthDp,
        widthPx = display.widthPx,
        heightPx = display.heightPx,
        refreshHz = display.refreshHz
    )

    fun detectChange(previous: DpiSnapshot?, current: DpiSnapshot): DpiChangeEvent? {
        if (previous == null) return null
        val dpiDiff = current.dpi - previous.dpi
        val swDiff = current.smallestWidthDp - previous.smallestWidthDp
        if (dpiDiff == 0 && swDiff == 0) return null
        val sign = if (dpiDiff > 0) "+" else ""
        return DpiChangeEvent(
            previousDpi = previous.dpi,
            currentDpi = current.dpi,
            deltaDpi = dpiDiff,
            deltaSmallestWidthDp = swDiff,
            summaryMessage = "Display DPI changed from ${previous.dpi} to ${current.dpi} ($sign$dpiDiff). Sensitivity updated for new DPI while your saved profiles remain safe."
        )
    }
}

/** Display state + the recommendation that was current at that moment. */
data class DpiSnapshot(
    val dpi: Int,
    val widthPx: Int,
    val heightPx: Int,
    val refreshHz: Float,
    val values: SensiSet?,
    val savedAtMs: Long,
    val smallestWidthDp: Int = 360,
    val density: Float = dpi / 160f
) {
    fun encode(): String =
        listOf(dpi, widthPx, heightPx, refreshHz, values?.encode() ?: "", savedAtMs, smallestWidthDp, density)
            .joinToString("|")

    companion object {
        fun decode(s: String?): DpiSnapshot? {
            val p = s?.split('|') ?: return null
            if (p.size != 6 && p.size != 8) return null
            val dpi = p[0].toIntOrNull() ?: return null
            val w = p[1].toIntOrNull() ?: return null
            val h = p[2].toIntOrNull() ?: return null
            val hz = p[3].toFloatOrNull() ?: return null
            val t = p[5].toLongOrNull() ?: return null
            if (dpi !in 50..1200 || w <= 0 || h <= 0) return null
            val vals = if (p[4].isEmpty()) null else (SensiSet.decode(p[4]) ?: return null)
            val sw = p.getOrNull(6)?.toIntOrNull() ?: 360
            val dens = p.getOrNull(7)?.toFloatOrNull() ?: (dpi / 160f)
            return DpiSnapshot(dpi, w, h, hz, vals, t, sw, dens)
        }
    }
}

data class DpiComparison(
    val dpiChanged: Boolean,
    val dpiDelta: Int,
    val dpiPercent: Int,
    val smallestWidthChanged: Boolean,
    val smallestWidthDelta: Int,
    val resolutionChanged: Boolean,
    val refreshChanged: Boolean,
    val valueDeltas: Map<Scope, Int>?,
    val anythingChanged: Boolean
)

object DpiCompare {
    fun compare(before: DpiSnapshot, now: DpiSnapshot): DpiComparison {
        val delta = now.dpi - before.dpi
        val pct = if (before.dpi > 0) (delta * 100.0 / before.dpi).roundToInt() else 0
        val swDelta = now.smallestWidthDp - before.smallestWidthDp
        val res = before.widthPx != now.widthPx || before.heightPx != now.heightPx
        val hz = abs(before.refreshHz - now.refreshHz) >= 1f
        val b = before.values
        val n = now.values
        val deltas = if (b != null && n != null) Scope.values().associateWith { n[it] - b[it] } else null
        val valuesChanged = deltas?.values?.any { it != 0 } ?: false
        return DpiComparison(
            dpiChanged = delta != 0,
            dpiDelta = delta,
            dpiPercent = pct,
            smallestWidthChanged = swDelta != 0,
            smallestWidthDelta = swDelta,
            resolutionChanged = res,
            refreshChanged = hz,
            valueDeltas = deltas,
            anythingChanged = delta != 0 || swDelta != 0 || res || hz || valuesChanged
        )
    }
}
