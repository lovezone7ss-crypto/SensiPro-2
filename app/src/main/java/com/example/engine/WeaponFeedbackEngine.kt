package com.example.engine

import kotlin.math.roundToInt

/**
 * Isolated weapon-scoped feedback engine.
 * Takes the main (base) sensitivity values as immutable input and produces
 * a weapon-adjusted SensiSet WITHOUT ever modifying the base recommendation,
 * adaptive version, or main feedback state.
 */
data class WeaponFeedbackInput(
    val selectedProblems: Set<GameplayProblem>,
    val baseValues: SensiSet,
    val selectedWeapons: List<WeaponPreset>,
    val limits: SensiLimits
)

data class WeaponFeedbackOutcome(
    val weaponAdjustedValues: SensiSet,
    val totalDelta: Int,
    val affectedScopes: Set<Scope>,
    val summaryNote: String?
)

object WeaponFeedbackEngine {
    fun apply(input: WeaponFeedbackInput): WeaponFeedbackOutcome {
        if (input.selectedProblems.isEmpty() || input.selectedWeapons.isEmpty()) {
            return WeaponFeedbackOutcome(
                weaponAdjustedValues = input.baseValues,
                totalDelta = 0,
                affectedScopes = emptySet(),
                summaryNote = null
            )
        }
        // Reuse AdaptiveFeedbackEngine logic but run it on the BASE values as both
        // previousValues and systemBaseline so the outcome is a pure weapon-scoped delta.
        val outcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = input.selectedProblems,
                previousValues = input.baseValues,
                systemBaseline = input.baseValues,
                activeStyle = PlayStyle.BALANCED, // weapon layer does not care about user preset
                selectedWeapons = input.selectedWeapons,
                dpi = null,
                refreshHz = null,
                previousVersionNumber = 1, // fresh every time, no drift guard
                priorHistoryFeedbackSets = emptyList(),
                limits = input.limits
            )
        )
        val affected = outcome.affectedScopes
        val total = outcome.deltas.values.sumOf { kotlin.math.abs(it) }
        val note = if (input.selectedProblems.isEmpty()) null else {
            "Applied ${input.selectedProblems.size} weapon-scoped feedback item(s) across ${input.selectedWeapons.size} weapon(s)"
        }
        return WeaponFeedbackOutcome(
            weaponAdjustedValues = outcome.nextValues,
            totalDelta = total,
            affectedScopes = affected,
            summaryNote = note
        )
    }

    /**
     * Layer the weapon-scoped adjusted values ON TOP of the main recommendation.
     * Main layer is treated as read-only; weapon layer only adds a per-scope delta.
     */
    fun layerOnMain(
        mainValues: SensiSet,
        weaponAdjusted: SensiSet,
        baseForDelta: SensiSet,
        limits: SensiLimits
    ): SensiSet {
        return SensiSet(
            Scope.values().associateWith { sc ->
                val weaponDelta = weaponAdjusted[sc] - baseForDelta[sc]
                limits.clamp(mainValues[sc] + weaponDelta)
            }
        )
    }
}
