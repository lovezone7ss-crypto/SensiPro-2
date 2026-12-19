package com.example.engine

data class ScopeExplanation(
    val scope: Scope,
    val value: Int,
    val reasons: List<String>
)

data class SensitivityVersionEntitySummary(
    val versionNumber: Int,
    val statusLabel: String,
    val summaryNote: String?,
    val conflictNote: String?
)

object ExplanationEngine {
    fun explain(
        recommendation: Recommendation,
        inputs: SensiInputs,
        style: PlayStyle,
        selectedWeapons: List<WeaponPreset>,
        activeVersion: SensitivityVersionEntitySummary?
    ): List<ScopeExplanation> {
        val out = mutableListOf<ScopeExplanation>()
        val styleAnchor = style.anchors
        val styleLabel = style.label

        Scope.values().forEach { sc ->
            val reasons = mutableListOf<String>()
            val anchorVal = styleAnchor[sc]
            val finalVal = recommendation.values[sc]
            val baseVal = recommendation.systemBaseline[sc]
            val deviceDelta = baseVal - anchorVal

            reasons += "Preset '$styleLabel' anchor = $anchorVal"
            if (deviceDelta != 0) {
                val sign = if (deviceDelta > 0) "+" else ""
                reasons += "Device profile shifts baseline by $sign$deviceDelta (DPI, resolution, refresh, thermals)"
            }

            val weaponDelta = finalVal - baseVal
            if (selectedWeapons.isNotEmpty() && activeVersion == null) {
                val wlabel = if (selectedWeapons.size == 1) selectedWeapons.first().name
                else "${selectedWeapons.size} weapons blended"
                val sign = if (weaponDelta > 0) "+" else ""
                reasons += "Weapon weighting ($wlabel) contributes $sign$weaponDelta"
            }

            if (activeVersion != null) {
                reasons += "Adaptive version v${activeVersion.versionNumber} (${activeVersion.statusLabel}) active"
                activeVersion.summaryNote?.takeIf { it.isNotBlank() }?.let {
                    reasons += "Reason: $it"
                }
                activeVersion.conflictNote?.takeIf { it.isNotBlank() }?.let {
                    reasons += "Conflict handled: $it"
                }
            }

            if (finalVal == 0) {
                reasons += "Value clamped to ${recommendation.values[sc]} — check device scan or recalibrate"
            } else if (finalVal == 200) {
                reasons += "Value capped at 200 (Free Fire max)"
            }

            out += ScopeExplanation(sc, finalVal, reasons)
        }
        return out
    }
}
