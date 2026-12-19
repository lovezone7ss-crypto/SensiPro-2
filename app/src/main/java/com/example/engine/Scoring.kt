package com.example.engine

import com.example.model.Severity
import com.example.model.Status
import com.example.model.fmt
import kotlin.math.roundToInt

data class ScoreCard(
    val title: String,
    val score: Int?,
    val status: Status,
    val severity: Severity,
    val basis: String
)

data class Advice(val severity: Severity, val text: String)

data class ScoreInputs(
    val benchmarkCpuScore: Int?,
    val chipsetTierScore: Int?,
    val gpuEstimateScore: Int?,
    val totalRamMb: Long,
    val availRamMb: Long,
    val lowMemory: Boolean,
    val refreshHz: Float,
    val widthPx: Int,
    val heightPx: Int,
    val thermalStatus: Int,
    val batteryTempC: Float?,
    val powerSave: Boolean?,
    val jankPercent: Double?
)

data class ReadinessReport(
    val cpu: ScoreCard,
    val gpu: ScoreCard,
    val ram: ScoreCard,
    val display: ScoreCard,
    val thermal: ScoreCard,
    val overall: ScoreCard,
    val advice: List<Advice>
)

object Scoring {
    const val CAP_FULL = 95
    const val CAP_PARTIAL = 80

    fun severityOf(score: Int?): Severity = when {
        score == null -> Severity.UNKNOWN
        score >= 70 -> Severity.GOOD
        score >= 45 -> Severity.WARNING
        else -> Severity.CRITICAL
    }

    private fun card(title: String, raw: Int, status: Status, basis: String): ScoreCard {
        val s = raw.coerceIn(0, CAP_FULL)
        return ScoreCard(title, s, status, severityOf(s), basis)
    }

    private fun none(title: String, basis: String) =
        ScoreCard(title, null, Status.NOT_AVAILABLE, Severity.UNKNOWN, basis)

    fun cpu(i: ScoreInputs): ScoreCard = when {
        i.benchmarkCpuScore != null -> card(
            "CPU Performance",
            i.benchmarkCpuScore,
            Status.MEASURED,
            "Single + multi-thread integer benchmark measured on this device."
        )
        i.chipsetTierScore != null -> card(
            "CPU Performance",
            i.chipsetTierScore,
            Status.ESTIMATED,
            "Estimated from SoC chipset lookup. Run Full Scan for measured CPU benchmark."
        )
        else -> none("CPU Performance", "Chipset unrecognized and CPU benchmark has not run yet.")
    }

    fun gpu(i: ScoreInputs): ScoreCard =
        if (i.gpuEstimateScore != null) card(
            "GPU Performance",
            i.gpuEstimateScore,
            Status.ESTIMATED,
            "Estimated from OpenGL ES renderer class. Real-time GPU utilization is restricted by Android."
        ) else none("GPU Performance", "GPU renderer unrecognized or unavailable — no score fabricated.")

    fun ram(i: ScoreInputs): ScoreCard {
        if (i.totalRamMb <= 0) return none("RAM Condition", "RAM telemetry unavailable.")
        val gb = i.totalRamMb / 1024.0
        val capacity = when {
            gb < 2.5 -> 25
            gb < 3.5 -> 40
            gb < 4.5 -> 55
            gb < 6.5 -> 68
            gb < 8.5 -> 80
            gb < 12.5 -> 88
            else -> 92
        }
        val frac = i.availRamMb.toDouble() / i.totalRamMb
        val avail = when {
            frac >= 0.45 -> 100
            frac >= 0.30 -> 80
            frac >= 0.18 -> 55
            frac >= 0.10 -> 30
            else -> 10
        }
        var s = (0.6 * capacity + 0.4 * avail).roundToInt()
        if (i.lowMemory) s = s.coerceAtMost(35)
        return card("RAM Condition", s, Status.MEASURED, "Total RAM capacity (60%) + current free memory (40%).")
    }

    fun display(i: ScoreInputs): ScoreCard {
        if (i.refreshHz <= 0f) return none("Display Capability", "Refresh rate could not be read.")
        val base = when {
            i.refreshHz >= 143f -> 92
            i.refreshHz >= 119f -> 88
            i.refreshHz >= 89f -> 75
            else -> 55
        }
        val side = minOf(i.widthPx, i.heightPx)
        val adj = when {
            side >= 1080 -> 4
            side >= 720 -> 0
            else -> -8
        }
        return card(
            "Display Capability",
            base + adj,
            Status.AVAILABLE,
            "Panel refresh rate & pixel density. In-game FPS cap still depends on Free Fire settings."
        )
    }

    fun thermal(i: ScoreInputs): ScoreCard {
        val fromStatus: Int? = when (i.thermalStatus) {
            0 -> 95
            1 -> 80
            2 -> 60
            3 -> 35
            4 -> 15
            5, 6 -> 5
            else -> null
        }
        val fromTemp: Int? = i.batteryTempC?.let {
            when {
                it < 35f -> 90
                it < 40f -> 75
                it < 43f -> 55
                it < 46f -> 30
                else -> 10
            }
        }
        return when {
            fromStatus != null -> {
                val s = if (fromTemp != null) minOf(fromStatus, fromTemp) else fromStatus
                card("Thermal Condition", s, Status.MEASURED, "Worst of Android PowerManager thermal status and battery temperature.")
            }
            fromTemp != null -> card("Thermal Condition", fromTemp, Status.ESTIMATED, "Estimated from battery sensor (Android 10+ thermal API unavailable).")
            else -> none("Thermal Condition", "Thermal status and battery temperature unavailable.")
        }
    }

    fun evaluate(i: ScoreInputs): ReadinessReport {
        val cpu = cpu(i)
        val gpu = gpu(i)
        val ram = ram(i)
        val display = display(i)
        val thermal = thermal(i)
        val weighted = listOf(cpu to 0.25, gpu to 0.25, ram to 0.15, display to 0.10, thermal to 0.25)
        val have = weighted.filter { it.first.score != null }
        val missing = weighted.size - have.size
        val overall: ScoreCard = if (have.size < 3) {
            none("Overall Gaming Readiness", "At least 3 measured/available hardware metrics are required before scoring.")
        } else {
            var raw = have.sumOf { (it.first.score ?: 0) * it.second } / have.sumOf { it.second }
            if (i.powerSave == true) raw -= 8
            val j = i.jankPercent
            if (j != null) raw -= if (j >= 20) 6 else if (j >= 10) 3 else 0
            val cap = if (missing > 0) CAP_PARTIAL else CAP_FULL
            val estimated = have.count { it.first.status == Status.ESTIMATED }
            val basis = "${have.size}/5 subsystems evaluated ($estimated estimated). Hardware readiness score — not true in-game FPS (cap $cap)."
            val status = if (estimated > 0) Status.ESTIMATED else Status.MEASURED
            val s = raw.roundToInt().coerceIn(0, cap)
            ScoreCard("Overall Gaming Readiness", s, status, severityOf(s), basis)
        }
        return ReadinessReport(cpu, gpu, ram, display, thermal, overall, advice(i))
    }

    fun advice(i: ScoreInputs): List<Advice> {
        val out = mutableListOf<Advice>()
        if (i.lowMemory) out += Advice(Severity.CRITICAL, "Low memory flagged — close background apps before launching Free Fire.")
        if (i.thermalStatus >= 3) out += Advice(Severity.CRITICAL, "Thermal throttling active — let your device cool before gaming.")
        else if (i.thermalStatus == 2) out += Advice(Severity.WARNING, "Moderate device warmth — sustained matches may throttle clocks.")
        val t = i.batteryTempC
        if (t != null && t >= 42f) out += Advice(Severity.WARNING, "Battery at ${fmt("%.1f", t)}°C — avoid playing while charging.")
        if (i.powerSave == true) out += Advice(Severity.WARNING, "Battery Saver is ON — CPU clocks and 90/120Hz refresh rate may be capped.")
        val j = i.jankPercent
        if (j != null && j >= 10) out += Advice(
            Severity.WARNING,
            "Frame probe detected ${fmt("%.0f", j)}% slow frames — drag consistency may fluctuate under load."
        )
        if (out.isEmpty()) out += Advice(Severity.GOOD, "System telemetry looks clean with no active thermal or RAM bottlenecks.")
        return out
    }
}
