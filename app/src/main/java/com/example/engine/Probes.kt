package com.example.engine

import com.example.model.DensityState
import com.example.model.PressureLevel
import kotlin.math.roundToInt

object DensityCheck {
    fun parseFactory(raw: String?): Int? {
        val v = raw?.trim()?.toIntOrNull() ?: return null
        return if (v in 100..900) v else null
    }

    fun evaluate(current: Int, factory: Int?): DensityState = when {
        factory == null -> DensityState.UNKNOWN
        current == factory -> DensityState.MATCHES_DEFAULT
        else -> DensityState.DIFFERS_FROM_DEFAULT
    }
}

object MemoryPressure {
    /** Derived from MemoryInfo.availMem vs. the system's low-memory threshold. Not a kernel PSI reading. */
    fun level(availMb: Long, thresholdMb: Long, lowMemory: Boolean): PressureLevel? {
        if (lowMemory) return PressureLevel.CRITICAL
        if (thresholdMb <= 0) return null
        return when {
            availMb < thresholdMb * 2 -> PressureLevel.HIGH
            availMb * 10 < thresholdMb * 35 -> PressureLevel.ELEVATED
            else -> PressureLevel.NORMAL
        }
    }
}

data class FrameStats(
    val frames: Int,
    val avgFps: Double,
    val p99FrameMs: Double,
    val jankPercent: Double,
    val targetHz: Float
)

object FrameAnalyzer {
    /** Jank = frame interval more than 1.5x the median interval (stability, independent of OS rate limiting). */
    fun analyze(stampsNs: List<Long>, targetHz: Float): FrameStats? {
        val s = if (stampsNs.size > 6) stampsNs.drop(3) else stampsNs
        if (s.size < 31) return null
        val ms = s.zipWithNext { a, b -> (b - a) / 1_000_000.0 }.filter { it > 0.0 }
        if (ms.size < 20) return null
        val sorted = ms.sorted()
        val median = sorted[sorted.size / 2]
        val p99 = sorted[((sorted.size - 1) * 0.99).roundToInt()]
        val jank = ms.count { it > median * 1.5 } * 100.0 / ms.size
        return FrameStats(s.size, 1000.0 / ms.average(), p99, jank, targetHz)
    }
}

object TouchRate {
    /** Approximate: derived from MotionEvent timestamps (1 ms resolution) during finger movement. */
    fun estimateHz(timesMs: List<Long>): Int? {
        val d = timesMs.zipWithNext { a, b -> b - a }.filter { it in 1L..50L }
        if (d.size < 20) return null
        val med = d.sorted()[d.size / 2]
        return (1000.0 / med).roundToInt()
    }
}

object BenchScoring {
    private val singleSteps = listOf(1200.0 to 90, 900.0 to 80, 650.0 to 68, 450.0 to 55, 300.0 to 42, 150.0 to 30)
    private val multiSteps = listOf(6000.0 to 90, 4000.0 to 78, 2500.0 to 65, 1500.0 to 50, 800.0 to 38)

    private fun lookup(steps: List<Pair<Double, Int>>, v: Double, floor: Int): Int =
        steps.firstOrNull { v >= it.first }?.second ?: floor

    fun score(singleMops: Double, multiMops: Double): Int =
        ((lookup(singleSteps, singleMops, 18) + lookup(multiSteps, multiMops, 25)) / 2.0).roundToInt()
}
