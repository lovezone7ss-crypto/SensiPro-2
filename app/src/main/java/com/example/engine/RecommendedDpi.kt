package com.example.engine

import kotlin.math.abs
import kotlin.math.roundToInt

data class DpiRecommendation(
    val currentDpi: Int,
    val recommendedDpi: Int,
    val delta: Int,
    val reason: String
)

object RecommendedDpi {
    fun calculate(
        currentDpi: Int,
        widthPx: Int,
        heightPx: Int,
        refreshHz: Float
    ): DpiRecommendation {
        if (currentDpi !in 100..900) {
            return DpiRecommendation(currentDpi, currentDpi, 0, "Invalid current DPI")
        }
        val minSide = minOf(widthPx, heightPx)
        val base = when {
            minSide >= 1440 -> 520
            minSide >= 1080 -> 420
            minSide >= 720 -> 340
            else -> 280
        }
        val hzBonus = when {
            refreshHz >= 119f -> -10
            refreshHz >= 89f -> -5
            else -> 0
        }
        val recommended = (base + hzBonus).coerceIn(200, 640)
        val delta = recommended - currentDpi
        val reason = when {
            abs(delta) < 30 -> "Current DPI is close to recommended — no change needed."
            delta > 0 -> "Higher DPI improves aim precision on this display, but consumes more GPU. Consider increasing via Developer Options."
            else -> "Lower DPI reduces GPU load and stabilises FPS. Consider decreasing via Developer Options."
        }
        return DpiRecommendation(currentDpi, recommended, delta, reason)
    }

    fun smallestWidthDp(dpi: Int, widthPx: Int, heightPx: Int): Int {
        if (dpi <= 0) return 360
        val minPx = minOf(widthPx, heightPx)
        return ((minPx.toFloat() / dpi.toFloat()) * 160f).roundToInt().coerceIn(200, 800)
    }
}
