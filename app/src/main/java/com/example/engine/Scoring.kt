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
            "সিঙ্গেল + মাল্টি-থ্রেড বেঞ্চমার্ক। থ্রেশহোল্ড প্রোভিশনাল — আসল ডিভাইস টেস্টে এখনও ক্যালিব্রেট হয়নি।"
        )
        i.chipsetTierScore != null -> card(
            "CPU Performance",
            i.chipsetTierScore,
            Status.ESTIMATED,
            "চিপসেটের নাম/কোড দেখে আনুমানিক। বেঞ্চমার্ক চালালে মাপা স্কোর আসবে।"
        )
        else -> none("CPU Performance", "চিপসেট চেনা যায়নি এবং বেঞ্চমার্ক চালানো হয়নি।")
    }

    fun gpu(i: ScoreInputs): ScoreCard =
        if (i.gpuEstimateScore != null) card(
            "GPU Performance",
            i.gpuEstimateScore,
            Status.ESTIMATED,
            "GPU মডেলের নাম দেখে আনুমানিক ক্লাস। গেম চলার সময়ের GPU পারফরম্যান্স মাপা হয়নি (Android অ্যাপকে GPU লোড দেয় না)।"
        ) else none("GPU Performance", "GPU মডেল পড়া যায়নি বা চেনা যায়নি — স্কোর দেওয়া হয়নি।")

    fun ram(i: ScoreInputs): ScoreCard {
        if (i.totalRamMb <= 0) return none("RAM Condition", "RAM তথ্য পাওয়া যায়নি।")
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
        return card("RAM Condition", s, Status.MEASURED, "মোট RAM (৬০%) + এই মুহূর্তে ফাঁকা RAM (৪০%)।")
    }

    fun display(i: ScoreInputs): ScoreCard {
        if (i.refreshHz <= 0f) return none("Display Capability", "রিফ্রেশ রেট পড়া যায়নি।")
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
            "রিফ্রেশ রেট ও রেজোলিউশন। গেম নিজে এই রেট ব্যবহার করবে কি না তা আলাদা বিষয়।"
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
                card("Thermal Condition", s, Status.MEASURED, "Android থার্মাল স্ট্যাটাস ও ব্যাটারি তাপমাত্রার খারাপটা ধরা হয়েছে।")
            }
            fromTemp != null -> card("Thermal Condition", fromTemp, Status.ESTIMATED, "থার্মাল API নেই; শুধু ব্যাটারি তাপমাত্রা থেকে আনুমানিক।")
            else -> none("Thermal Condition", "থার্মাল ও তাপমাত্রা কোনোটাই পড়া যায়নি।")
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
            none("Overall Gaming Readiness", "অন্তত ৩টি ক্ষেত্রের ডেটা না থাকলে সামগ্রিক স্কোর দেওয়া হয় না।")
        } else {
            var raw = have.sumOf { (it.first.score ?: 0) * it.second } / have.sumOf { it.second }
            if (i.powerSave == true) raw -= 8
            val j = i.jankPercent
            if (j != null) raw -= if (j >= 20) 6 else if (j >= 10) 3 else 0
            val cap = if (missing > 0) CAP_PARTIAL else CAP_FULL
            val estimated = have.count { it.first.status == Status.ESTIMATED }
            val basis = "${have.size}/5 ক্ষেত্রের ডেটা ব্যবহার হয়েছে, এর মধ্যে ${estimated}টি আনুমানিক। " +
                "এটা গেমের আসল FPS নয়। সর্বোচ্চ সীমা $cap।"
            val status = if (estimated > 0) Status.ESTIMATED else Status.MEASURED
            val s = raw.roundToInt().coerceIn(0, cap)
            ScoreCard("Overall Gaming Readiness", s, status, severityOf(s), basis)
        }
        return ReadinessReport(cpu, gpu, ram, display, thermal, overall, advice(i))
    }

    fun advice(i: ScoreInputs): List<Advice> {
        val out = mutableListOf<Advice>()
        if (i.lowMemory) out += Advice(Severity.CRITICAL, "RAM এখন কম — ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করে খেল।")
        if (i.thermalStatus >= 3) out += Advice(Severity.CRITICAL, "ফোন থ্রটলিং করার মতো গরম — ঠান্ডা হলে আবার স্ক্যান কর।")
        else if (i.thermalStatus == 2) out += Advice(Severity.WARNING, "ফোন মোটামুটি গরম, কিছুক্ষণ পর পারফরম্যান্স কমতে পারে।")
        val t = i.batteryTempC
        if (t != null && t >= 42f) out += Advice(Severity.WARNING, "ব্যাটারি ${fmt("%.1f", t)}°C — চার্জে দিয়ে খেলা এড়াও।")
        if (i.powerSave == true) out += Advice(Severity.WARNING, "ব্যাটারি সেভার চালু — CPU/রিফ্রেশ রেট সীমিত হতে পারে, বন্ধ করে দেখ।")
        val j = i.jankPercent
        if (j != null && j >= 10) out += Advice(
            Severity.WARNING,
            "ফ্রেম টেস্টে অস্থিরতা ধরা পড়েছে (${fmt("%.0f", j)}% ফ্রেম ধীর) — এই অবস্থায় সেন্সি কম-বেশি অনুভূত হতে পারে।"
        )
        if (out.isEmpty()) out += Advice(Severity.GOOD, "এই মুহূর্তে কোনো বড় সমস্যা ধরা পড়েনি।")
        return out
    }
}
