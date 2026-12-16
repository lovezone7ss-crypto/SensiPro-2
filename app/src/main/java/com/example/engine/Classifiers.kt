package com.example.engine

import com.example.model.CpuCluster

enum class ChipsetFamily(val label: String) {
    SNAPDRAGON("Qualcomm Snapdragon"),
    DIMENSITY("MediaTek Dimensity"),
    HELIO("MediaTek Helio"),
    MEDIATEK("MediaTek"),
    EXYNOS("Samsung Exynos"),
    TENSOR("Google Tensor"),
    UNISOC("Unisoc"),
    KIRIN("HiSilicon Kirin"),
    UNKNOWN("অজানা")
}

/**
 * tierScore is a rough 0..100 ESTIMATE from a name/code lookup. It is not a measurement.
 * nameFromTable = marketing name was looked up from a code table (may be approximate).
 */
data class ChipsetInfo(
    val family: ChipsetFamily,
    val marketingName: String?,
    val rawCode: String?,
    val tierScore: Int?,
    val nameFromTable: Boolean
)

object ChipsetClassifier {
    private data class Known(val family: ChipsetFamily, val name: String, val score: Int)

    private val table: Map<String, Known> = mapOf(
        "SM8750" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 8 Elite", 96),
        "SM8650" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 8 Gen 3", 92),
        "SM8550" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 8 Gen 2", 88),
        "SM8475" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 8+ Gen 1", 84),
        "SM8450" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 8 Gen 1", 80),
        "SM8350" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 888", 76),
        "SM8250" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 865", 70),
        "SM8150" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 855", 62),
        "SM7475" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 7+ Gen 2", 70),
        "SM7450" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 7 Gen 1", 62),
        "SM7325" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 778G family", 56),
        "SM7250" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 765G", 54),
        "SM6375" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 695", 42),
        "SM6225" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 680", 36),
        "SM6115" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 662", 32),
        "SM4350" to Known(ChipsetFamily.SNAPDRAGON, "Snapdragon 480", 34),
        "MT6989" to Known(ChipsetFamily.DIMENSITY, "Dimensity 9300", 92),
        "MT6985" to Known(ChipsetFamily.DIMENSITY, "Dimensity 9200", 88),
        "MT6983" to Known(ChipsetFamily.DIMENSITY, "Dimensity 9000", 84),
        "MT6895" to Known(ChipsetFamily.DIMENSITY, "Dimensity 8100", 72),
        "MT6893" to Known(ChipsetFamily.DIMENSITY, "Dimensity 1200", 66),
        "MT6891" to Known(ChipsetFamily.DIMENSITY, "Dimensity 1100", 62),
        "MT6781" to Known(ChipsetFamily.HELIO, "Helio G96", 46),
        "MT6785" to Known(ChipsetFamily.HELIO, "Helio G90/G95 family", 48),
        "MT6769" to Known(ChipsetFamily.HELIO, "Helio G70/G80/G85 family", 40),
        "MT6765" to Known(ChipsetFamily.HELIO, "Helio P35/G35 family", 28),
        "GS101" to Known(ChipsetFamily.TENSOR, "Google Tensor G1", 70),
        "GS201" to Known(ChipsetFamily.TENSOR, "Google Tensor G2", 72),
        "ZUMAPRO" to Known(ChipsetFamily.TENSOR, "Google Tensor G4", 78),
        "ZUMA" to Known(ChipsetFamily.TENSOR, "Google Tensor G3", 76)
    )

    private fun clean(s: String?): String? {
        val t = s?.trim()
        return if (t.isNullOrEmpty() || t.equals("unknown", true)) null else t
    }

    fun familyFromManufacturer(m: String?): ChipsetFamily? {
        val u = clean(m)?.uppercase() ?: return null
        return when {
            u.contains("QTI") || u.contains("QUALCOMM") -> ChipsetFamily.SNAPDRAGON
            u.contains("MEDIATEK") -> ChipsetFamily.MEDIATEK
            u.contains("SAMSUNG") -> ChipsetFamily.EXYNOS
            u.contains("GOOGLE") -> ChipsetFamily.TENSOR
            u.contains("UNISOC") || u.contains("SPREADTRUM") -> ChipsetFamily.UNISOC
            u.contains("HISILICON") || u.contains("HUAWEI") -> ChipsetFamily.KIRIN
            else -> null
        }
    }

    fun classify(socManufacturer: String?, socModel: String?, hardware: String?): ChipsetInfo {
        val mfr = familyFromManufacturer(socManufacturer)
        val candidates = listOfNotNull(clean(socModel), clean(hardware))
        if (candidates.isEmpty()) return ChipsetInfo(mfr ?: ChipsetFamily.UNKNOWN, null, null, null, false)

        val keys = table.keys.sortedByDescending { it.length }
        for (c in candidates) {
            val u = c.uppercase()
            val key = keys.firstOrNull { u.contains(it) }
            if (key != null) {
                val k = table.getValue(key)
                return ChipsetInfo(k.family, k.name, c, k.score, true)
            }
        }

        for (c in candidates) byPattern(c, mfr)?.let { return it }

        val raw = candidates.first()
        return ChipsetInfo(mfr ?: ChipsetFamily.UNKNOWN, null, raw, null, false)
    }

    private fun byPattern(code: String, mfr: ChipsetFamily?): ChipsetInfo? {
        val u = code.uppercase()
        Regex("""DIMENSITY\s*(\d{3,4})""").find(u)?.let { m ->
            val n = m.groupValues[1].toInt()
            val s = when {
                n >= 9000 -> 88
                n >= 8000 -> 74
                n >= 7000 -> 58
                n >= 6000 -> 48
                n >= 1000 -> 66
                else -> null
            }
            return ChipsetInfo(ChipsetFamily.DIMENSITY, code, code, s, false)
        }
        Regex("""HELIO\s*([GPX])\s*(\d{2,3})""").find(u)?.let { m ->
            val n = m.groupValues[2].toInt()
            val s = when {
                m.groupValues[1] == "X" -> 50
                n >= 90 -> 50
                n >= 80 -> 42
                n >= 70 -> 36
                else -> 28
            }
            return ChipsetInfo(ChipsetFamily.HELIO, code, code, s, false)
        }
        Regex("""\b(SM|SDM|MSM|APQ)(\d)(\d{2,3})\b""").find(u)?.let { m ->
            val d = m.groupValues[2].toInt()
            val s: Int? = if (m.groupValues[1] == "SM") {
                when (d) { 8 -> 80; 7 -> 60; 6 -> 44; 4 -> 30; else -> null }
            } else {
                when (d) { 8 -> 62; 7 -> 48; 6 -> 36; else -> null }
            }
            return ChipsetInfo(ChipsetFamily.SNAPDRAGON, null, code, s, false)
        }
        if (u.contains("SNAPDRAGON")) return ChipsetInfo(ChipsetFamily.SNAPDRAGON, code, code, null, false)
        if (u == "QCOM") return ChipsetInfo(ChipsetFamily.SNAPDRAGON, null, code, null, false)
        if (u.contains("TENSOR")) return ChipsetInfo(ChipsetFamily.TENSOR, code, code, null, false)
        Regex("""EXYNOS\s*(\d{3,4})""").find(u)?.let { m ->
            val n = m.groupValues[1].toInt()
            return ChipsetInfo(ChipsetFamily.EXYNOS, code, code, if (n >= 2000) 80 else null, false)
        }
        Regex("""\bS5E(\d{4})""").find(u)?.let { m ->
            val s = if (m.groupValues[1].startsWith("99")) 78 else null
            return ChipsetInfo(ChipsetFamily.EXYNOS, null, code, s, false)
        }
        if (u.contains("UNISOC") || u.contains("SPREADTRUM") || Regex("""\b(UMS|SC)\d{3,4}""").containsMatchIn(u)) {
            return ChipsetInfo(ChipsetFamily.UNISOC, null, code, 28, false)
        }
        Regex("""^T(\d)(\d{2})$""").find(u)?.let { m ->
            val s = if (m.groupValues[1] == "7") 38 else 30
            return ChipsetInfo(ChipsetFamily.UNISOC, "Unisoc $code", code, s, false)
        }
        if (u.contains("KIRIN") || u.startsWith("HI3") || u.startsWith("HI6")) {
            return ChipsetInfo(ChipsetFamily.KIRIN, null, code, null, false)
        }
        if (Regex("""\bMT\d{4}""").containsMatchIn(u) || u.contains("MEDIATEK")) {
            return ChipsetInfo(ChipsetFamily.MEDIATEK, null, code, null, false)
        }
        return null
    }
}

data class GpuEstimate(val family: String, val score: Int?, val note: String)

/** Name-based GPU class lookup. This is an ESTIMATE from the model name, never a measurement. */
object GpuClassifier {
    private val adreno = listOf(
        800 to 95, 750 to 90, 740 to 86, 730 to 82, 720 to 76, 700 to 70, 660 to 66, 650 to 62,
        640 to 58, 630 to 52, 620 to 46, 618 to 44, 612 to 38, 610 to 36, 600 to 32,
        540 to 44, 530 to 40, 510 to 32, 500 to 30
    )
    private val mali = listOf(
        900 to 92, 725 to 82, 720 to 78, 715 to 74, 710 to 70, 615 to 68, 610 to 60,
        78 to 66, 77 to 60, 76 to 48, 72 to 42, 71 to 36, 68 to 50, 57 to 38, 52 to 32, 51 to 28, 31 to 20
    )

    fun estimate(renderer: String?): GpuEstimate? {
        val r = renderer?.trim()?.uppercase()
        if (r.isNullOrEmpty()) return null
        if (r.contains("SWIFTSHADER") || r.contains("LLVMPIPE") || r.contains("ANGLE (GOOGLE")) {
            return GpuEstimate("Software renderer", null, "সফটওয়্যার রেন্ডারার (এমুলেটর?) — স্কোর দেওয়া হয়নি")
        }
        Regex("""ADRENO[^0-9]*(\d{3})""").find(r)?.let { m ->
            val n = m.groupValues[1].toInt()
            return GpuEstimate("Adreno", adreno.firstOrNull { n >= it.first }?.second ?: 18, "নাম দেখে আনুমানিক ক্লাস")
        }
        Regex("""(?:MALI|IMMORTALIS)-?G(\d{2,3})""").find(r)?.let { m ->
            val g = m.groupValues[1].toInt()
            return GpuEstimate("Mali", mali.firstOrNull { g >= it.first }?.second ?: 18, "নাম দেখে আনুমানিক ক্লাস")
        }
        Regex("""XCLIPSE\s*(\d{3})""").find(r)?.let { m ->
            val n = m.groupValues[1].toInt()
            return GpuEstimate("Xclipse", if (n >= 940) 88 else 78, "নাম দেখে আনুমানিক ক্লাস")
        }
        if (r.contains("POWERVR")) return GpuEstimate("PowerVR", 22, "নাম দেখে আনুমানিক ক্লাস")
        return GpuEstimate("Unknown", null, "এই GPU মডেল চেনা যায়নি — স্কোর দেওয়া হয়নি")
    }
}

data class CpuInfoParse(val hardware: String?, val coreParts: List<Pair<String, String>>)

object CpuInfoParser {
    private val armParts = mapOf(
        "0xd03" to "Cortex-A53", "0xd05" to "Cortex-A55", "0xd07" to "Cortex-A57",
        "0xd08" to "Cortex-A72", "0xd09" to "Cortex-A73", "0xd0a" to "Cortex-A75",
        "0xd0b" to "Cortex-A76", "0xd0d" to "Cortex-A77", "0xd41" to "Cortex-A78",
        "0xd44" to "Cortex-X1", "0xd46" to "Cortex-A510", "0xd47" to "Cortex-A710",
        "0xd48" to "Cortex-X2", "0xd4d" to "Cortex-A715", "0xd4e" to "Cortex-X3",
        "0xd80" to "Cortex-A520", "0xd81" to "Cortex-A720", "0xd82" to "Cortex-X4"
    )

    fun parse(text: String): CpuInfoParse {
        var hardware: String? = null
        var impl: String? = null
        val parts = mutableListOf<Pair<String, String>>()
        for (line in text.lineSequence()) {
            val idx = line.indexOf(':')
            if (idx < 0) continue
            val key = line.substring(0, idx).trim().lowercase()
            val v = line.substring(idx + 1).trim()
            when (key) {
                "hardware" -> if (v.isNotEmpty()) hardware = v
                "cpu implementer" -> impl = v.lowercase()
                "cpu part" -> parts.add((impl ?: "") to v.lowercase())
            }
        }
        return CpuInfoParse(hardware, parts)
    }

    fun clusters(parts: List<Pair<String, String>>): List<CpuCluster> {
        val order = LinkedHashMap<String, Int>()
        for ((impl, part) in parts) {
            val name = if (impl == "0x41" && armParts.containsKey(part)) armParts.getValue(part)
            else "CPU part $part (implementer $impl)"
            order[name] = (order[name] ?: 0) + 1
        }
        return order.map { CpuCluster(it.key, it.value) }
    }

    /** "0-7" -> 8, "0-3,6-7" -> 6 */
    fun parseCpuRange(s: String?): Int? {
        val t = s?.trim()
        if (t.isNullOrEmpty()) return null
        var total = 0
        for (seg in t.split(',')) {
            val p = seg.trim().split('-')
            val a = p[0].toIntOrNull() ?: return null
            val b = if (p.size > 1) (p[1].toIntOrNull() ?: return null) else a
            if (b < a) return null
            total += b - a + 1
        }
        return total
    }

    fun parseStat(text: String): Pair<Long, Long>? {
        val line = text.lineSequence().firstOrNull { it.startsWith("cpu ") } ?: return null
        val nums = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
        if (nums.size < 5) return null
        return (nums[3] + nums[4]) to nums.take(8).sum()
    }

    fun loadPercent(a: Pair<Long, Long>, b: Pair<Long, Long>): Int? {
        val dt = b.second - a.second
        val di = b.first - a.first
        if (dt <= 0) return null
        return (((dt - di) * 100.0) / dt).toInt().coerceIn(0, 100)
    }
}
