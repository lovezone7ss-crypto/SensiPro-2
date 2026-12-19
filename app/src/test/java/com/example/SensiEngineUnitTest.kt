package com.example

import com.example.cloud.SyncConflictResolver
import com.example.engine.AdaptiveFeedbackEngine
import com.example.engine.ChipsetClassifier
import com.example.engine.ChipsetFamily
import com.example.engine.DpiCompare
import com.example.engine.DpiDetector
import com.example.engine.DpiSnapshot
import com.example.engine.FrameAnalyzer
import com.example.engine.GameProfiles
import com.example.engine.GameplayProblem
import com.example.engine.GpuClassifier
import com.example.engine.PlayStyle
import com.example.engine.ProblemCategory
import com.example.engine.RecalibrationInput
import com.example.engine.Scope
import com.example.engine.ScoreInputs
import com.example.engine.Scoring
import com.example.engine.SensiEngine
import com.example.engine.SensiInputs
import com.example.engine.TouchRate
import com.example.engine.ValueOrigin
import com.example.engine.WeaponCategory
import com.example.engine.WeaponPresets
import com.example.model.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SensiEngineUnitTest {

    private fun sampleInputs(dpi: Int = 480, hz: Float = 120f) = SensiInputs(
        dpi = dpi,
        widthPx = 1080,
        heightPx = 2400,
        displayDensity = dpi / 160f,
        availRamMb = 4096,
        totalRamMb = 8192,
        lowMemory = false,
        refreshHz = hz,
        jankPercent = 2.0,
        thermalStatus = 0
    )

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
    fun `sensitivity engine enforces 0 to 200 automated scale across all 6 categories`() {
        assertEquals(200, GameProfiles.FREE_FIRE.limits.max)
        assertEquals(200, GameProfiles.FREE_FIRE_MAX.limits.max)

        val rec = SensiEngine.recommend(
            inputs = sampleInputs(),
            style = PlayStyle.AGGRESSIVE_DRAG,
            limits = GameProfiles.FREE_FIRE.limits
        )
        assertEquals(ValueOrigin.SYSTEM_RECOMMENDATION, rec.origin)
        Scope.values().forEach { sc ->
            assertTrue("${sc.label} must be in 0..200", rec.values[sc] in 0..200)
            assertTrue("${sc.label} must never be 0 on valid hardware", rec.values[sc] > 50)
        }
        assertTrue(rec.values[Scope.GENERAL] > 100)
    }

    @Test
    fun `selectable presets differentiate baselines and multi-weapon selection blends cleanly`() {
        assertEquals(3, PlayStyle.selectablePresets.size)
        val lowDpi = sampleInputs(dpi = 320, hz = 60f)
        val highDpi = sampleInputs(dpi = 560, hz = 120f)

        val aggressive = SensiEngine.recommend(lowDpi, PlayStyle.AGGRESSIVE_DRAG)
        val balanced = SensiEngine.recommend(lowDpi, PlayStyle.BALANCED)
        val precision = SensiEngine.recommend(lowDpi, PlayStyle.PRECISION_CONTROL)

        assertTrue(aggressive.values[Scope.GENERAL] > balanced.values[Scope.GENERAL])
        assertTrue(balanced.values[Scope.GENERAL] > precision.values[Scope.GENERAL])

        val highDpiBalanced = SensiEngine.recommend(highDpi, PlayStyle.BALANCED)
        assertNotEquals(balanced.values[Scope.GENERAL], highDpiBalanced.values[Scope.GENERAL])

        // 1 weapon vs multiple weapons vs ALL 9 weapons
        val singleShotgun = SensiEngine.recommend(
            inputs = sampleInputs(),
            style = PlayStyle.BALANCED,
            selectedWeapons = listOf(WeaponPresets.byId("m1887"))
        )
        val multiArSmg = SensiEngine.recommend(
            inputs = sampleInputs(),
            style = PlayStyle.BALANCED,
            selectedWeapons = listOf(WeaponPresets.byId("ak47"), WeaponPresets.byId("scar"))
        )
        val allNine = SensiEngine.recommend(
            inputs = sampleInputs(),
            style = PlayStyle.BALANCED,
            selectedWeapons = WeaponPresets.all
        )
        assertNotEquals(singleShotgun.values[Scope.GENERAL], multiArSmg.values[Scope.GENERAL])
        Scope.values().forEach { sc ->
            assertTrue(allNine.values[sc] in 0..200)
        }
    }

    @Test
    fun `adaptive feedback engine covers exact 12 problems, modifies affected scopes selectively, and balances conflicts`() {
        assertEquals(12, GameplayProblem.values().size)
        assertEquals(3, ProblemCategory.values().size)

        val baseRec = SensiEngine.recommend(sampleInputs(), PlayStyle.BALANCED)
        val prev = baseRec.values

        // Drag-too-fast modifies drag/close-range scopes without forcing unrelated Sniper Scope changes
        val fastOutcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(GameplayProblem.DRAG_TOO_FAST),
                previousValues = prev,
                systemBaseline = baseRec.systemBaseline,
                activeStyle = PlayStyle.BALANCED,
                selectedWeapons = listOf(WeaponPresets.byId("desert_eagle")),
                dpi = 480,
                refreshHz = 120f,
                previousVersionNumber = 1
            )
        )
        assertEquals(2, fastOutcome.nextVersionNumber)
        assertTrue(fastOutcome.nextValues[Scope.GENERAL] < prev[Scope.GENERAL])
        assertEquals(prev[Scope.SNIPER_SCOPE], fastOutcome.nextValues[Scope.SNIPER_SCOPE])
        assertNull(fastOutcome.conflictResolvedNote)

        // Conflicting problems ("Drag Too Fast" + "Under-Drag" + "Sensitivity Too High" + "Sensitivity Too Low")
        val conflictOutcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(
                    GameplayProblem.DRAG_TOO_FAST,
                    GameplayProblem.UNDER_DRAG,
                    GameplayProblem.SENSITIVITY_TOO_HIGH,
                    GameplayProblem.SENSITIVITY_TOO_LOW,
                    GameplayProblem.AIM_SHAKING
                ),
                previousValues = prev,
                systemBaseline = baseRec.systemBaseline,
                activeStyle = PlayStyle.BALANCED,
                selectedWeapons = WeaponPresets.all,
                dpi = 480,
                refreshHz = 120f,
                previousVersionNumber = 2
            )
        )
        assertEquals(3, conflictOutcome.nextVersionNumber)
        assertNotNull(conflictOutcome.conflictResolvedNote)
        Scope.values().forEach { sc ->
            assertTrue(conflictOutcome.nextValues[sc] in 0..200)
        }

        // Repeated identical feedback triggers adaptive damping rather than unbounded swing
        val repeatedOutcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(GameplayProblem.DRAG_TOO_SLOW),
                previousValues = prev,
                systemBaseline = baseRec.systemBaseline,
                activeStyle = PlayStyle.CUSTOM_TUNED,
                selectedWeapons = listOf(WeaponPresets.byId("mp40")),
                dpi = 480,
                refreshHz = 120f,
                previousVersionNumber = 3,
                priorHistoryFeedbackSets = listOf(
                    setOf(GameplayProblem.DRAG_TOO_SLOW),
                    setOf(GameplayProblem.DRAG_TOO_SLOW)
                )
            )
        )
        val firstSlowOutcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(GameplayProblem.DRAG_TOO_SLOW),
                previousValues = prev,
                systemBaseline = baseRec.systemBaseline,
                activeStyle = PlayStyle.BALANCED,
                selectedWeapons = listOf(WeaponPresets.byId("mp40")),
                dpi = 480,
                refreshHz = 120f,
                previousVersionNumber = 1
            )
        )
        assertTrue(
            repeatedOutcome.deltas[Scope.GENERAL]!! <= firstSlowOutcome.deltas[Scope.GENERAL]!!
        )
    }

    @Test
    fun `dpi detector tracks dpi and smallestWidthDp changes independently`() {
        val before = DpiSnapshot(420, 1080, 2400, 120f, PlayStyle.BALANCED.anchors, 1000L, smallestWidthDp = 411, density = 2.625f)
        val after = DpiSnapshot(500, 1080, 2400, 120f, PlayStyle.BALANCED.anchors, 2000L, smallestWidthDp = 345, density = 3.125f)
        val change = DpiDetector.detectChange(before, after)
        assertNotNull(change)
        assertEquals(80, change?.deltaDpi)
        assertEquals(-66, change?.deltaSmallestWidthDp)

        val cmp = DpiCompare.compare(before, after)
        assertTrue(cmp.dpiChanged)
        assertTrue(cmp.smallestWidthChanged)
    }

    @Test
    fun `exact 9 approved weapons exist and excluded weapons never appear`() {
        val names = WeaponPresets.all.map { it.name }
        assertEquals(9, names.size)
        val expected = setOf("Desert Eagle", "Woodpecker", "M590", "M1887", "M1014", "MP40", "UMP", "AK47", "SCAR")
        assertEquals(expected, names.toSet())

        val forbidden = setOf("M500", "M4A1", "M14", "AC80", "SKS")
        forbidden.forEach { bad ->
            assertFalse("Forbidden weapon $bad must not be present", names.any { it.equals(bad, ignoreCase = true) })
        }

        val oneTap = WeaponPresets.byCategory(WeaponCategory.PLAYSTYLE_ONE_TAP)
        val smgAr = WeaponPresets.byCategory(WeaponCategory.SMG_AR)
        assertEquals(5, oneTap.size)
        assertEquals(4, smgAr.size)

        val base = PlayStyle.BALANCED.anchors
        WeaponPresets.all.forEach { wp ->
            assertTrue(wp.iconRes != 0)
            val tuned = wp.tunedValues(base)
            Scope.values().forEach { sc ->
                assertTrue("${wp.name} ${sc.label} must stay within 0..200", tuned[sc] in 0..200)
            }
        }
    }

    @Test
    fun `sync conflict resolver chooses higher version then latest timestamp`() {
        assertEquals(
            SyncConflictResolver.Winner.REMOTE,
            SyncConflictResolver.resolve(1L, 5000L, 2L, 1000L)
        )
        assertEquals(
            SyncConflictResolver.Winner.LOCAL,
            SyncConflictResolver.resolve(3L, 1000L, 2L, 9999L)
        )
        assertEquals(
            SyncConflictResolver.Winner.REMOTE,
            SyncConflictResolver.resolve(2L, 1000L, 2L, 2000L)
        )
        assertEquals(
            SyncConflictResolver.Winner.EQUAL,
            SyncConflictResolver.resolve(2L, 2000L, 2L, 2000L)
        )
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

    @Test
    fun `scan validation classifies states cleanly and blocks missing essential hardware`() {
        val catsFail = com.example.scanner.ScanProgressState.initialCategories().map { cat ->
            if (cat.id == "dpi_density") cat.copy(status = com.example.scanner.ScanCategoryStatus.FAILED) else cat
        }
        val failedSummary = com.example.scanner.ScanProgressState.validateCategories(null, null, catsFail)
        assertFalse(failedSummary.passed)
        assertTrue(failedSummary.missingEssentialReasons.isNotEmpty())
        assertEquals(1, failedSummary.failedCount)
    }
}
