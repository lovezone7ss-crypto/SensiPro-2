package com.example.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExplanationEngineTest {
    @Test
    fun explanation_has_reason_for_each_scope() {
        val inputs = SensiInputs(
            dpi = 432,
            widthPx = 1080,
            heightPx = 2340,
            refreshHz = 60f
        )
        val rec = SensiEngine.recommend(
            inputs = inputs,
            style = PlayStyle.BALANCED,
            limits = SensiLimits(0, 200),
            selectedWeapons = emptyList()
        )
        val explanations = ExplanationEngine.explain(
            recommendation = rec,
            inputs = inputs,
            style = PlayStyle.BALANCED,
            selectedWeapons = emptyList(),
            activeVersion = null
        )
        assertTrue(explanations.size == Scope.values().size)
        explanations.forEach { exp ->
            assertFalse(exp.reasons.isEmpty())
        }
    }

    @Test
    fun adaptive_version_reason_appears() {
        val inputs = SensiInputs(
            dpi = 432,
            widthPx = 1080,
            heightPx = 2340,
            refreshHz = 60f
        )
        val rec = SensiEngine.recommend(
            inputs = inputs,
            style = PlayStyle.CUSTOM_TUNED,
            limits = SensiLimits(0, 200),
            selectedWeapons = emptyList()
        )
        val verSummary = SensitivityVersionEntitySummary(
            versionNumber = 3,
            statusLabel = "Adaptive Recalibrated",
            summaryNote = "Reduced General by 5",
            conflictNote = null
        )
        val explanations = ExplanationEngine.explain(
            recommendation = rec,
            inputs = inputs,
            style = PlayStyle.CUSTOM_TUNED,
            selectedWeapons = emptyList(),
            activeVersion = verSummary
        )
        val general = explanations.first { it.scope == Scope.GENERAL }
        assertTrue(general.reasons.any { it.contains("Adaptive version v3") })
    }
}
