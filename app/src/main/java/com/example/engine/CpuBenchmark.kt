package com.example.engine

data class BenchResult(
    val singleMops: Double,
    val multiMops: Double,
    val threads: Int,
    val durationMs: Long,
    val score: Int
)

/**
 * Short, bounded CPU benchmark (well under 2 s total). Runs only when the user asks for it,
 * never in the background. Result is raw Miter/s plus a PROVISIONAL score.
 */
object CpuBenchmark {
    private const val WARMUP = 1_000_000
    private const val WORK = 20_000_000
    private const val MAX_SINGLE_NS = 1_500_000_000L

    @Volatile
    private var sink: Long = 0

    private fun kernel(n: Int): Long {
        var x = 0x9E3779B97F4A7C15uL.toLong()
        var acc = 0.0
        for (i in 0 until n) {
            x = x * 6364136223846793005L + 1442695040888963407L
            acc += ((x ushr 33).toInt() and 0xFFFF) * 1.0001
        }
        return x xor acc.toLong()
    }

    /** Returns null if the device is too slow to finish within the safety limit. */
    fun run(cores: Int): BenchResult? {
        val t0 = System.nanoTime()
        sink = kernel(WARMUP)
        var bestNs = Long.MAX_VALUE
        repeat(2) {
            val s = System.nanoTime()
            sink = kernel(WORK)
            val e = System.nanoTime() - s
            if (e < bestNs) bestNs = e
            if (e > MAX_SINGLE_NS) return null
        }
        val single = WORK / (bestNs / 1000.0)
        val threads = cores.coerceIn(1, 8)
        val results = LongArray(threads)
        val workers = (0 until threads).map { idx ->
            Thread { results[idx] = kernel(WORK) }
        }
        val ms = System.nanoTime()
        workers.forEach { it.start() }
        workers.forEach { it.join(MAX_SINGLE_NS / 1_000_000L * 3) }
        val multiNs = System.nanoTime() - ms
        sink = results.sum()
        val multi = (WORK.toDouble() * threads) / (multiNs / 1000.0)
        val total = (System.nanoTime() - t0) / 1_000_000L
        return BenchResult(single, multi, threads, total, BenchScoring.score(single, multi))
    }
}
