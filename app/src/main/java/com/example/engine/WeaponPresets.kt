package com.example.engine

import androidx.annotation.DrawableRes
import com.proshakib.sensipro.R

enum class WeaponCategory(val label: String, val subtitle: String) {
    PLAYSTYLE_ONE_TAP(
        "One-Tap / Custom / Freestyle (Playstyles)",
        "Playstyle presets optimized for single-shot flicks and fast drag combos — not weapon-specific sliders inside Free Fire."
    ),
    SMG_AR(
        "SMG / AR",
        "Continuous spray, close-to-mid tracking, and recoil recovery balance."
    )
}

data class WeaponHandlingProfile(
    val dragSpeed: Int,
    val recoilRecovery: Int,
    val overDragControl: Int,
    val sprayStability: Int,
    val tracking: Int,
    val scopeControl: Int,
    val precisionHandling: Int
)

data class WeaponPreset(
    val id: String,
    val name: String,
    val category: WeaponCategory,
    @DrawableRes val iconRes: Int,
    val roleTag: String,
    val handling: WeaponHandlingProfile,
    val offsetsFromBase: Map<Scope, Int>,
    val tacticalNote: String
) {
    fun tunedValues(baseRecommendation: SensiSet, limits: SensiLimits = SensiLimits(0, 200)): SensiSet {
        return SensiSet(
            Scope.values().associateWith { scope ->
                limits.clamp(baseRecommendation[scope] + (offsetsFromBase[scope] ?: 0))
            }
        )
    }
}

/**
 * Exact 9 approved Free Fire weapon presets.
 * Playstyle note: One-Tap / Custom / Freestyle are playstyles, not weapon classes.
 * Free Fire uses global sensitivity values; these presets act as device-aware starting profiles.
 */
object WeaponPresets {
    const val GLOBAL_SENSI_NOTE =
        "Free Fire applies global sensitivity sliders rather than per-weapon in-game settings. " +
            "Use these 0–200 presets as tailored starting baselines for your preferred weapon & playstyle."

    val all: List<WeaponPreset> = listOf(
        // -------- One-Tap / Custom / Freestyle (Playstyles) --------
        WeaponPreset(
            id = "desert_eagle",
            name = "Desert Eagle",
            category = WeaponCategory.PLAYSTYLE_ONE_TAP,
            iconRes = R.drawable.ic_weapon_desert_eagle,
            roleTag = "One-Tap Pistol",
            handling = WeaponHandlingProfile(
                dragSpeed = 92,
                recoilRecovery = 88,
                overDragControl = 84,
                sprayStability = 45,
                tracking = 78,
                scopeControl = 72,
                precisionHandling = 94
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +16,
                Scope.RED_DOT to +14,
                Scope.SCOPE_2X to +4,
                Scope.SCOPE_4X to 0,
                Scope.SNIPER_SCOPE to -4,
                Scope.FREE_LOOK to +10
            ),
            tacticalNote = "Short vertical J-drag from chest height; Red Dot tuning keeps crosshair from flying past the head."
        ),
        WeaponPreset(
            id = "woodpecker",
            name = "Woodpecker",
            category = WeaponCategory.PLAYSTYLE_ONE_TAP,
            iconRes = R.drawable.ic_weapon_woodpecker,
            roleTag = "Marksman One-Tap",
            handling = WeaponHandlingProfile(
                dragSpeed = 84,
                recoilRecovery = 90,
                overDragControl = 92,
                sprayStability = 64,
                tracking = 86,
                scopeControl = 90,
                precisionHandling = 96
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +10,
                Scope.RED_DOT to +12,
                Scope.SCOPE_2X to +10,
                Scope.SCOPE_4X to +12,
                Scope.SNIPER_SCOPE to +6,
                Scope.FREE_LOOK to +4
            ),
            tacticalNote = "High 2x/4x control prevents over-drag on mid-range head taps while preserving crisp flick response."
        ),
        WeaponPreset(
            id = "m590",
            name = "M590",
            category = WeaponCategory.PLAYSTYLE_ONE_TAP,
            iconRes = R.drawable.ic_weapon_m590,
            roleTag = "Close-Range Burst",
            handling = WeaponHandlingProfile(
                dragSpeed = 95,
                recoilRecovery = 80,
                overDragControl = 78,
                sprayStability = 40,
                tracking = 88,
                scopeControl = 60,
                precisionHandling = 82
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +20,
                Scope.RED_DOT to +14,
                Scope.SCOPE_2X to +2,
                Scope.SCOPE_4X to -4,
                Scope.SNIPER_SCOPE to -6,
                Scope.FREE_LOOK to +12
            ),
            tacticalNote = "Fast General drag pairs with tight CQC movement and gloo-wall crouch transitions."
        ),
        WeaponPreset(
            id = "m1887",
            name = "M1887",
            category = WeaponCategory.PLAYSTYLE_ONE_TAP,
            iconRes = R.drawable.ic_weapon_m1887,
            roleTag = "Two-Shot Freestyle",
            handling = WeaponHandlingProfile(
                dragSpeed = 96,
                recoilRecovery = 84,
                overDragControl = 80,
                sprayStability = 42,
                tracking = 90,
                scopeControl = 58,
                precisionHandling = 86
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +22,
                Scope.RED_DOT to +16,
                Scope.SCOPE_2X to +4,
                Scope.SCOPE_4X to -4,
                Scope.SNIPER_SCOPE to -8,
                Scope.FREE_LOOK to +14
            ),
            tacticalNote = "Maximum close-range drag speed for double-barrel one-tap flicks and quick 180 camera turns."
        ),
        WeaponPreset(
            id = "m1014",
            name = "M1014",
            category = WeaponCategory.PLAYSTYLE_ONE_TAP,
            iconRes = R.drawable.ic_weapon_m1014,
            roleTag = "Semi-Auto Shotgun",
            handling = WeaponHandlingProfile(
                dragSpeed = 90,
                recoilRecovery = 82,
                overDragControl = 86,
                sprayStability = 58,
                tracking = 89,
                scopeControl = 62,
                precisionHandling = 84
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +18,
                Scope.RED_DOT to +12,
                Scope.SCOPE_2X to +2,
                Scope.SCOPE_4X to -2,
                Scope.SNIPER_SCOPE to -6,
                Scope.FREE_LOOK to +10
            ),
            tacticalNote = "Slightly tighter over-drag control than M1887 to keep consecutive shotgun shots locked on torso-to-head."
        ),

        // -------- SMG / AR --------
        WeaponPreset(
            id = "mp40",
            name = "MP40",
            category = WeaponCategory.SMG_AR,
            iconRes = R.drawable.ic_weapon_mp40,
            roleTag = "Rapid Close SMG",
            handling = WeaponHandlingProfile(
                dragSpeed = 90,
                recoilRecovery = 84,
                overDragControl = 82,
                sprayStability = 88,
                tracking = 94,
                scopeControl = 68,
                precisionHandling = 80
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +14,
                Scope.RED_DOT to +10,
                Scope.SCOPE_2X to +4,
                Scope.SCOPE_4X to -2,
                Scope.SNIPER_SCOPE to -4,
                Scope.FREE_LOOK to +8
            ),
            tacticalNote = "High General + Red Dot tracking matches MP40 fire rate while keeping vertical spray drag smooth."
        ),
        WeaponPreset(
            id = "ump",
            name = "UMP",
            category = WeaponCategory.SMG_AR,
            iconRes = R.drawable.ic_weapon_ump,
            roleTag = "Balanced Armor-Pierce SMG",
            handling = WeaponHandlingProfile(
                dragSpeed = 86,
                recoilRecovery = 90,
                overDragControl = 90,
                sprayStability = 92,
                tracking = 90,
                scopeControl = 80,
                precisionHandling = 88
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +8,
                Scope.RED_DOT to +8,
                Scope.SCOPE_2X to +6,
                Scope.SCOPE_4X to +4,
                Scope.SNIPER_SCOPE to 0,
                Scope.FREE_LOOK to +6
            ),
            tacticalNote = "Balanced uplift across General, Red Dot, and 2x for consistent head-level SMG bursts."
        ),
        WeaponPreset(
            id = "ak47",
            name = "AK47",
            category = WeaponCategory.SMG_AR,
            iconRes = R.drawable.ic_weapon_ak47,
            roleTag = "High-Damage AR",
            handling = WeaponHandlingProfile(
                dragSpeed = 76,
                recoilRecovery = 86,
                overDragControl = 94,
                sprayStability = 82,
                tracking = 84,
                scopeControl = 88,
                precisionHandling = 90
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to -2,
                Scope.RED_DOT to +4,
                Scope.SCOPE_2X to +8,
                Scope.SCOPE_4X to +10,
                Scope.SNIPER_SCOPE to 0,
                Scope.FREE_LOOK to +2
            ),
            tacticalNote = "Controls AK47 recoil bloom during bursts while boosting 2x/4x drag responsiveness."
        ),
        WeaponPreset(
            id = "scar",
            name = "SCAR",
            category = WeaponCategory.SMG_AR,
            iconRes = R.drawable.ic_weapon_scar,
            roleTag = "Precision Full-Auto AR",
            handling = WeaponHandlingProfile(
                dragSpeed = 82,
                recoilRecovery = 92,
                overDragControl = 90,
                sprayStability = 94,
                tracking = 88,
                scopeControl = 90,
                precisionHandling = 89
            ),
            offsetsFromBase = mapOf(
                Scope.GENERAL to +4,
                Scope.RED_DOT to +6,
                Scope.SCOPE_2X to +10,
                Scope.SCOPE_4X to +8,
                Scope.SNIPER_SCOPE to 0,
                Scope.FREE_LOOK to +4
            ),
            tacticalNote = "Steady spray stability with smooth 2x/4x tracking for moving targets at mid range."
        )
    )

    fun byCategory(category: WeaponCategory): List<WeaponPreset> = all.filter { it.category == category }
    fun byId(id: String?): WeaponPreset = all.firstOrNull { it.id == id } ?: all.first()
}
