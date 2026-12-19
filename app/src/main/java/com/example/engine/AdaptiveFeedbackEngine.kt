package com.example.engine

import kotlin.math.roundToInt

enum class ProblemCategory(val title: String) {
    DRAG_AND_MOVEMENT("Drag and Movement Problems"),
    AIM_CONTROL("Aim Control Problems"),
    SENSITIVITY_ACCURACY("Sensitivity and Accuracy Problems")
}

/**
 * Exact 12 multi-select gameplay problem options across 3 categories (PART 11).
 */
enum class GameplayProblem(
    val number: Int,
    val category: ProblemCategory,
    val titleEn: String,
    val subtitleBn: String,
    val affectedScopesHint: String
) {
    // 1. Drag and Movement Problems
    DRAG_TOO_FAST(1, ProblemCategory.DRAG_AND_MOVEMENT, "Drag Too Fast", "ড্রাগ অতিরিক্ত দ্রুত হচ্ছে।", "General, Red Dot, Free Look (↓)"),
    DRAG_TOO_SLOW(2, ProblemCategory.DRAG_AND_MOVEMENT, "Drag Too Slow", "ড্রাগ প্রয়োজনের তুলনায় ধীর।", "General, Red Dot, Free Look (↑)"),
    OVER_DRAG(3, ProblemCategory.DRAG_AND_MOVEMENT, "Over-Drag", "টার্গেট অতিক্রম করে চলে যাচ্ছে।", "General, Red Dot, 2x Scope (↓)"),
    UNDER_DRAG(4, ProblemCategory.DRAG_AND_MOVEMENT, "Under-Drag", "টার্গেট পর্যন্ত ঠিকমতো পৌঁছাচ্ছে না।", "General, Red Dot, 2x Scope (↑)"),

    // 2. Aim Control Problems
    AIM_TOO_HIGH(5, ProblemCategory.AIM_CONTROL, "Aim Too High", "Aim অতিরিক্ত উপরে চলে যাচ্ছে।", "General, Red Dot, 2x Scope (↓)"),
    AIM_TOO_LOW(6, ProblemCategory.AIM_CONTROL, "Aim Too Low", "Aim নিচে থেকে যাচ্ছে।", "General, Red Dot, 2x Scope (↑)"),
    AIM_SHAKING(7, ProblemCategory.AIM_CONTROL, "Aim Shaking", "Aim স্থির থাকছে না।", "General, Red Dot, 2x & 4x (↓)"),
    AIM_STABILITY_PROBLEM(8, ProblemCategory.AIM_CONTROL, "Aim Stability Problem", "Aim নিয়ন্ত্রণে সমস্যা হচ্ছে।", "Red Dot, 2x, 4x & Sniper (↓)"),

    // 3. Sensitivity and Accuracy Problems
    SENSITIVITY_TOO_HIGH(9, ProblemCategory.SENSITIVITY_ACCURACY, "Sensitivity Too High", "Sensitivity বেশি মনে হচ্ছে।", "All 6 Scopes (↓)"),
    SENSITIVITY_TOO_LOW(10, ProblemCategory.SENSITIVITY_ACCURACY, "Sensitivity Too Low", "Sensitivity কম মনে হচ্ছে।", "All 6 Scopes (↑)"),
    INCONSISTENT_ACCURACY(11, ProblemCategory.SENSITIVITY_ACCURACY, "Inconsistent Accuracy", "Accuracy স্থির থাকছে না।", "Red Dot, 2x & 4x (↓ weapon-weighted)"),
    DIFFICULTY_TRACKING_TARGET(12, ProblemCategory.SENSITIVITY_ACCURACY, "Difficulty Tracking Target", "চলমান টার্গেট অনুসরণ করতে সমস্যা হচ্ছে।", "General, Red Dot, 2x & 4x (adaptive)");

    val displayLabel: String
        get() = "$number. $titleEn — $subtitleBn"
}

data class RecalibrationInput(
    val selectedProblems: Set<GameplayProblem>,
    val previousValues: SensiSet,
    val systemBaseline: SensiSet,
    val activeStyle: PlayStyle,
    val selectedWeapons: List<WeaponPreset>,
    val dpi: Int?,
    val refreshHz: Float?,
    val previousVersionNumber: Int,
    val priorHistoryFeedbackSets: List<Set<GameplayProblem>> = emptyList(),
    val limits: SensiLimits = SensiLimits(0, 200)
)

data class RecalibrationOutcome(
    val nextValues: SensiSet,
    val nextVersionNumber: Int,
    val affectedScopes: Set<Scope>,
    val deltas: Map<Scope, Int>,
    val interpretationSummary: String,
    val conflictResolvedNote: String?,
    val statusLabel: String
)

/**
 * Automatic Adaptive Sensitivity Recalibration Engine (PART 12).
 * Interprets single, combined, and conflicting gameplay feedback signals safely,
 * updates only reasonably affected scopes, damps repeated shifts to avoid runaway extremes,
 * and produces a new non-destructive version.
 */
object AdaptiveFeedbackEngine {

    private const val MAX_STEP_PER_SCOPE = 14

    fun recalibrate(input: RecalibrationInput): RecalibrationOutcome {
        require(input.selectedProblems.isNotEmpty()) {
            "At least one gameplay problem must be selected for recalibration."
        }

        val p = input.selectedProblems
        val rawDeltas = Scope.values().associateWith { 0.0 }.toMutableMap()

        fun addDelta(scope: Scope, amount: Double) {
            rawDeltas[scope] = (rawDeltas[scope] ?: 0.0) + amount
        }

        // Detect opposing signal pairs so conflicting combos balance smoothly instead of oscillating wildly
        val hasFastSide = p.any {
            it == GameplayProblem.DRAG_TOO_FAST ||
                it == GameplayProblem.OVER_DRAG ||
                it == GameplayProblem.AIM_TOO_HIGH ||
                it == GameplayProblem.SENSITIVITY_TOO_HIGH
        }
        val hasSlowSide = p.any {
            it == GameplayProblem.DRAG_TOO_SLOW ||
                it == GameplayProblem.UNDER_DRAG ||
                it == GameplayProblem.AIM_TOO_LOW ||
                it == GameplayProblem.SENSITIVITY_TOO_LOW
        }
        val hasDirectDragConflict =
            (GameplayProblem.DRAG_TOO_FAST in p || GameplayProblem.OVER_DRAG in p) &&
                (GameplayProblem.DRAG_TOO_SLOW in p || GameplayProblem.UNDER_DRAG in p)
        val hasDirectSensitivityConflict =
            GameplayProblem.SENSITIVITY_TOO_HIGH in p && GameplayProblem.SENSITIVITY_TOO_LOW in p
        val hasAimVerticalConflict =
            GameplayProblem.AIM_TOO_HIGH in p && GameplayProblem.AIM_TOO_LOW in p

        val anyConflict = hasDirectDragConflict || hasDirectSensitivityConflict || hasAimVerticalConflict ||
            (hasFastSide && hasSlowSide)

        // Apply category-specific directional forces ONLY to affected scopes
        if (GameplayProblem.DRAG_TOO_FAST in p) {
            addDelta(Scope.GENERAL, -7.0)
            addDelta(Scope.RED_DOT, -5.0)
            addDelta(Scope.FREE_LOOK, -3.0)
        }
        if (GameplayProblem.DRAG_TOO_SLOW in p) {
            addDelta(Scope.GENERAL, +7.0)
            addDelta(Scope.RED_DOT, +5.0)
            addDelta(Scope.FREE_LOOK, +3.0)
        }
        if (GameplayProblem.OVER_DRAG in p) {
            addDelta(Scope.GENERAL, -6.0)
            addDelta(Scope.RED_DOT, -6.0)
            addDelta(Scope.SCOPE_2X, -3.0)
        }
        if (GameplayProblem.UNDER_DRAG in p) {
            addDelta(Scope.GENERAL, +6.0)
            addDelta(Scope.RED_DOT, +6.0)
            addDelta(Scope.SCOPE_2X, +3.0)
        }
        if (GameplayProblem.AIM_TOO_HIGH in p) {
            addDelta(Scope.GENERAL, -5.0)
            addDelta(Scope.RED_DOT, -6.0)
            addDelta(Scope.SCOPE_2X, -3.0)
        }
        if (GameplayProblem.AIM_TOO_LOW in p) {
            addDelta(Scope.GENERAL, +5.0)
            addDelta(Scope.RED_DOT, +6.0)
            addDelta(Scope.SCOPE_2X, +3.0)
        }
        if (GameplayProblem.AIM_SHAKING in p) {
            addDelta(Scope.RED_DOT, -5.0)
            addDelta(Scope.SCOPE_2X, -5.0)
            addDelta(Scope.SCOPE_4X, -4.0)
            addDelta(Scope.GENERAL, -3.0)
        }
        if (GameplayProblem.AIM_STABILITY_PROBLEM in p) {
            addDelta(Scope.RED_DOT, -4.0)
            addDelta(Scope.SCOPE_2X, -4.0)
            addDelta(Scope.SCOPE_4X, -4.0)
            addDelta(Scope.SNIPER_SCOPE, -2.0)
        }
        if (GameplayProblem.SENSITIVITY_TOO_HIGH in p) {
            addDelta(Scope.GENERAL, -6.0)
            addDelta(Scope.RED_DOT, -6.0)
            addDelta(Scope.SCOPE_2X, -5.0)
            addDelta(Scope.SCOPE_4X, -5.0)
            addDelta(Scope.SNIPER_SCOPE, -3.0)
            addDelta(Scope.FREE_LOOK, -3.0)
        }
        if (GameplayProblem.SENSITIVITY_TOO_LOW in p) {
            addDelta(Scope.GENERAL, +6.0)
            addDelta(Scope.RED_DOT, +6.0)
            addDelta(Scope.SCOPE_2X, +5.0)
            addDelta(Scope.SCOPE_4X, +5.0)
            addDelta(Scope.SNIPER_SCOPE, +3.0)
            addDelta(Scope.FREE_LOOK, +3.0)
        }

        // Weapon-context nuance for accuracy & tracking issues
        val oneTapBias = input.selectedWeapons.count { it.category == WeaponCategory.PLAYSTYLE_ONE_TAP }
        val smgArBias = input.selectedWeapons.count { it.category == WeaponCategory.SMG_AR }

        if (GameplayProblem.INCONSISTENT_ACCURACY in p) {
            // Inconsistent accuracy usually benefits from slight reticle control softening
            val baseBias = if (oneTapBias >= smgArBias) -3.0 else -2.0
            addDelta(Scope.RED_DOT, baseBias)
            addDelta(Scope.SCOPE_2X, baseBias)
            addDelta(Scope.SCOPE_4X, -2.0)
        }
        if (GameplayProblem.DIFFICULTY_TRACKING_TARGET in p) {
            // Moving target tracking: if overshooting, calm down; otherwise give mild tracking boost on mid scopes
            val trackingShift = when {
                hasFastSide && !hasSlowSide -> -2.0
                hasSlowSide && !hasFastSide -> +4.0
                smgArBias > oneTapBias -> +3.0
                else -> +2.0
            }
            addDelta(Scope.GENERAL, trackingShift * 0.6)
            addDelta(Scope.RED_DOT, trackingShift)
            addDelta(Scope.SCOPE_2X, trackingShift)
            addDelta(Scope.SCOPE_4X, trackingShift * 0.8)
        }

        // Device DPI & refresh damping factor
        val highDpiOrHzScale = when {
            (input.dpi ?: 420) >= 500 || (input.refreshHz ?: 60f) >= 119f -> 0.85
            (input.dpi ?: 420) <= 340 -> 1.10
            else -> 1.0
        }

        // Diminishing step damping across repeated calibrations (prevents drift to extremes)
        val iterationCount = (input.previousVersionNumber - 1).coerceAtLeast(0)
        val repeatedPenalty = 1.0 / (1.0 + 0.18 * iterationCount.coerceAtMost(6))

        // History oscillation guard: if previous run had the opposite bias, further damp net change
        val lastProblems = input.priorHistoryFeedbackSets.firstOrNull().orEmpty()
        val flippedFromLast =
            (lastProblems.any { it == GameplayProblem.DRAG_TOO_FAST || it == GameplayProblem.SENSITIVITY_TOO_HIGH } &&
                hasSlowSide && !hasFastSide) ||
                (lastProblems.any { it == GameplayProblem.DRAG_TOO_SLOW || it == GameplayProblem.SENSITIVITY_TOO_LOW } &&
                    hasFastSide && !hasSlowSide)
        val oscillationScale = if (flippedFromLast) 0.6 else 1.0

        val conflictScale = if (anyConflict) 0.5 else 1.0

        // Drift guard: gently pull back toward systemBaseline after repeated recalibrations
        val baselineAnchorStrength = if (input.previousVersionNumber >= 3) 0.15 else 0.0
        if (baselineAnchorStrength > 0.0) {
            Scope.values().forEach { sc ->
                val current = input.previousValues[sc]
                val baseline = input.systemBaseline[sc]
                val pull = (baseline - current) * baselineAnchorStrength
                rawDeltas[sc] = (rawDeltas[sc] ?: 0.0) + pull
            }
        }

        val finalDeltas = mutableMapOf<Scope, Int>()
        val nextValuesMap = mutableMapOf<Scope, Int>()
        val affected = mutableSetOf<Scope>()

        Scope.values().forEach { sc ->
            val raw = rawDeltas.getValue(sc)
            var step = (raw * highDpiOrHzScale * repeatedPenalty * oscillationScale * conflictScale).roundToInt()

            // When conflicting high/low problems cancel out to 0 on primary drag/red-dot, apply a subtle stability bias
            if (anyConflict && step == 0 && (sc == Scope.RED_DOT || sc == Scope.SCOPE_2X) && raw != 0.0) {
                step = if ((input.dpi ?: 420) >= 440) -1 else 1
            }

            // Guarantee non-zero safe step when clear non-conflicting feedback targeted this scope
            if (!anyConflict && raw != 0.0 && step == 0) {
                step = if (raw > 0) 1 else -1
            }

            step = step.coerceIn(-MAX_STEP_PER_SCOPE, MAX_STEP_PER_SCOPE)
            val prev = input.previousValues[sc]
            val clampedNext = input.limits.clamp(prev + step)
            val actualDelta = clampedNext - prev

            finalDeltas[sc] = actualDelta
            nextValuesMap[sc] = clampedNext
            if (actualDelta != 0) affected += sc
        }

        val conflictNote = if (anyConflict) {
            buildString {
                append("Conflicting symptoms detected (")
                val pairs = mutableListOf<String>()
                if (hasDirectDragConflict) pairs += "Fast/Over-Drag vs Slow/Under-Drag"
                if (hasDirectSensitivityConflict) pairs += "Sensitivity High vs Low"
                if (hasAimVerticalConflict) pairs += "Aim Too High vs Aim Too Low"
                if (pairs.isEmpty()) pairs += "opposing speed & control directions"
                append(pairs.joinToString(", "))
                append("). Applied conservative balanced stabilization weighted for your device DPI and selected weapons.")
            }
        } else {
            null
        }

        val summary = buildString {
            append("Recalibrated ${affected.size.coerceAtLeast(1)} scope(s) from ${p.size} reported issue(s)")
            if (input.selectedWeapons.isNotEmpty()) {
                val weaponLabel = if (input.selectedWeapons.size == WeaponPresets.all.size) {
                    "All ${input.selectedWeapons.size} Weapons"
                } else {
                    input.selectedWeapons.joinToString(", ") { it.name }
                }
                append(" ($weaponLabel)")
            }
            append(".")
        }

        return RecalibrationOutcome(
            nextValues = SensiSet(nextValuesMap),
            nextVersionNumber = input.previousVersionNumber + 1,
            affectedScopes = affected,
            deltas = finalDeltas,
            interpretationSummary = summary,
            conflictResolvedNote = conflictNote,
            statusLabel = if (conflictNote != null) "Conflict Balanced" else "Adaptive Recalibrated"
        )
    }
}
