package com.example

import com.example.engine.Calibration
import com.example.engine.ChipsetClassifier
import com.example.engine.ChipsetFamily
import com.example.engine.DpiCompare
import com.example.engine.DpiSnapshot
import com.example.engine.Feel
import com.example.engine.FrameAnalyzer
import com.example.engine.GameProfiles
import com.example.engine.GpuClassifier
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.engine.ScoreInputs
import com.example.engine.Scoring
import com.example.engine.SensiEngine
import com.example.engine.SensiInputs
import com.example.engine.TouchRate
import com.example.model.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SensiEngineUnitTest {

    @Test
    fun `chipset and gpu classifiers identify known models`() {
        val cs = ChipsetClassifier.classify("QTI", "SM8650", null)
        assertEquals(ChipsetFamily.SNAPDRAGON, cs.family)
        assertEquals("Snapdragon 8 Gen 3", cs.marketingName)
        assertEquals(92, cs.tierScore)

        val gpu = GpuClassifier.estimate("Adreno (TM) 750")
        assertNotNull(gpu)
        assertEquals("Adreno", gpu?.family)
        assertEquals(90, gpu?.score)

        val sw = GpuClassifier.estimate("SwiftShader Device")
        assertNull(sw?.score)
    }

    @Test
    fun `sensitivity engine adjusts for device inputs and clamps to limits`() {
        val rec = SensiEngine.recommend(
            inputs = SensiInputs(dpi = 480, inches = 6.7, refreshHz = 120f, jankPercent = 2.0, thermalStatus = 0),
            style = PlayStyle.BALANCED,
            limits = GameProfiles.FREE_FIRE.limits,
            customBase = null,
            feedback = mapOf(Scope.GENERAL to 4)
        )
        assertEquals(90, rec.confidencePercent)
        assertTrue(rec.values[Scope.GENERAL] in 0..100)
        assertTrue(rec.adjustments.isNotEmpty())
        assertTrue(rec.skipped.isEmpty())
    }

    @Test
    fun `calibration steps and clamps within bounds`() {
        assertEquals(-2, Calibration.update(0, Feel.TOO_HIGH, 2, 12))
        assertEquals(-12, Calibration.update(-12, Feel.TOO_HIGH, 2, 12))
        assertEquals(12, Calibration.update(10, Feel.TOO_LOW, 2, 12))
        assertEquals(4, Calibration.update(4, Feel.GOOD, 2, 12))
    }

    @Test
    fun `dpi comparison computes deltas accurately`() {
        val recBefore = PlayStyle.BALANCED.anchors
        val recAfter = recBefore.with(Scope.GENERAL, recBefore[Scope.GENERAL] - 4)
        val before = DpiSnapshot(400, 1080, 2400, 60f, recBefore, 1000L)
        val now = DpiSnapshot(480, 1080, 2400, 120f, recAfter, 2000L)
        val cmp = DpiCompare.compare(before, now)
        assertTrue(cmp.dpiChanged)
        assertEquals(80, cmp.dpiDelta)
        assertEquals(20, cmp.dpiPercent)
        assertTrue(cmp.refreshChanged)
        assertEquals(-4, cmp.valueDeltas?.get(Scope.GENERAL))
    }

    @Test
    fun `frame analyzer and touch rate estimate metrics`() {
        val stamps = (0 until 60).map { it * 16_666_667L }
        val stats = FrameAnalyzer.analyze(stamps, 60f)
        assertNotNull(stats)
        assertTrue((stats?.avgFps ?: 0.0) in 58.0..62.0)
        assertEquals(0.0, stats?.jankPercent ?: -1.0, 0.01)

        val touchTimes = (0 until 30).map { it * 8L }
        assertEquals(125, TouchRate.estimateHz(touchTimes))
    }

    @Test
    fun `scoring requires at least 3 fields and caps partial`() {
        val partial = Scoring.evaluate(
            ScoreInputs(
                benchmarkCpuScore = null,
                chipsetTierScore = 80,
                gpuEstimateScore = null,
                totalRamMb = 8192,
                availRamMb = 4096,
                lowMemory = false,
                refreshHz = 120f,
                widthPx = 1080,
                heightPx = 2400,
                thermalStatus = -1,
                batteryTempC = null,
                powerSave = false,
                jankPercent = null
            )
        )
        assertNotNull(partial.overall.score)
        assertTrue((partial.overall.score ?: 0) <= Scoring.CAP_PARTIAL)
        assertEquals(Status.ESTIMATED, partial.overall.status)
    }
}
