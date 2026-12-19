package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveFeedbackEngineTest {
    private val baseline = PlayStyle.BALANCED.anchors
    private val limits = SensiLimits(0, 200)

    @Test
    fun singleProblem_reducesGeneralSensitivity() {
        val outcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(GameplayProblem.DRAG_TOO_FAST),
                previousValues = baseline,
                systemBaseline = baseline,
                activeStyle = PlayStyle.BALANCED,
                selectedWeapons = emptyList(),
                dpi = 420,
                refreshHz = 60f,
                previousVersionNumber = 1,
                limits = limits
            )
        )
        assertTrue(outcome.nextValues[Scope.GENERAL] < baseline[Scope.GENERAL])
        assertEquals(2, outcome.nextVersionNumber)
    }

    @Test
    fun conflictingFeedback_isDampedNotWild() {
        val outcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = setOf(
                    GameplayProblem.DRAG_TOO_FAST,
                    GameplayProblem.DRAG_TOO_SLOW
                ),
                previousValues = baseline,
                systemBaseline = baseline,
                activeStyle = PlayStyle.BALANCED,
                selectedWeapons = emptyList(),
                dpi = 420,
                refreshHz = 60f,
                previousVersionNumber = 1,
                limits = limits
            )
        )
        val generalDelta = kotlin.math.abs(outcome.nextValues[Scope.GENERAL] - baseline[Scope.GENERAL])
        assertTrue("Conflicting feedback should be damped, got delta=$generalDelta", generalDelta <= 3)
    }

    @Test
    fun repeatedRecalibration_staysWithinLimits() {
        var current = baseline
        var version = 1
        repeat(6) {
            val outcome = AdaptiveFeedbackEngine.recalibrate(
                RecalibrationInput(
                    selectedProblems = setOf(GameplayProblem.SENSITIVITY_TOO_HIGH),
                    previousValues = current,
                    systemBaseline = baseline,
                    activeStyle = PlayStyle.BALANCED,
                    selectedWeapons = emptyList(),
                    dpi = 420,
                    refreshHz = 60f,
                    previousVersionNumber = version,
                    limits = limits
                )
            )
            current = outcome.nextValues
            version = outcome.nextVersionNumber
        }
        Scope.values().forEach { sc ->
            assertTrue("${sc.name} out of range: ${current[sc]}", current[sc] in 0..200)
        }
    }
}
