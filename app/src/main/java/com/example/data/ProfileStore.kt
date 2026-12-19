package com.example.data

import android.content.Context
import com.example.engine.DpiSnapshot
import com.example.engine.GameProfile
import com.example.engine.GameProfiles
import com.example.engine.GripSurveyAnswers
import com.example.engine.PlayStyle
import com.example.engine.WeaponPresets

/**
 * Local preference store scoped cleanly for active preset, game edition,
 * multi-weapon selection (1..9 weapons), and DPI baseline.
 * Zero manual sensitivity draft/offset editing preferences remain.
 */
class ProfileStore(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("sensipro_prefs", Context.MODE_PRIVATE)

    private fun scopedKey(userId: String?, base: String): String =
        if (userId.isNullOrBlank()) base else "${userId}_$base"

    fun style(userId: String? = null): PlayStyle {
        val raw = p.getString(scopedKey(userId, "style"), null)
            ?: p.getString("style", null)
        return PlayStyle.values().firstOrNull { it.name == raw } ?: PlayStyle.BALANCED
    }

    fun setStyle(s: PlayStyle, userId: String? = null) {
        p.edit().putString(scopedKey(userId, "style"), s.name).apply()
    }

    fun game(userId: String? = null): GameProfile {
        val raw = p.getString(scopedKey(userId, "game"), null) ?: p.getString("game", null)
        return GameProfiles.byId(raw)
    }

    fun setGame(g: GameProfile, userId: String? = null) {
        p.edit().putString(scopedKey(userId, "game"), g.id).apply()
    }

    fun selectedWeaponIds(userId: String? = null): Set<String> {
        val raw = p.getString(scopedKey(userId, "selected_weapon_ids"), null)
        val validIds = WeaponPresets.all.map { it.id }.toSet()
        if (!raw.isNullOrBlank()) {
            val parsed = raw.split(',')
                .map { it.trim() }
                .filter { it in validIds }
                .toSet()
            if (parsed.isNotEmpty()) return parsed
        }
        val legacySingle = p.getString("selected_weapon_id", null)?.takeIf { it in validIds }
        return setOf(legacySingle ?: WeaponPresets.all.first().id)
    }

    fun setSelectedWeaponIds(ids: Set<String>, userId: String? = null) {
        val validIds = WeaponPresets.all.map { it.id }.toSet()
        val cleaned = ids.filter { it in validIds }.ifEmpty { listOf(WeaponPresets.all.first().id) }
        p.edit().putString(scopedKey(userId, "selected_weapon_ids"), cleaned.joinToString(",")).apply()
    }

    fun dpiBaseline(userId: String? = null): DpiSnapshot? {
        val raw = p.getString(scopedKey(userId, "dpi_baseline"), null)
            ?: p.getString("dpi_baseline", null)
        return DpiSnapshot.decode(raw)
    }

    fun setDpiBaseline(s: DpiSnapshot?, userId: String? = null) {
        val k = scopedKey(userId, "dpi_baseline")
        p.edit().apply { if (s == null) remove(k) else putString(k, s.encode()) }.apply()
    }

    fun gripSurvey(userId: String? = null): GripSurveyAnswers? {
        val raw = p.getString(scopedKey(userId, "grip_survey"), null)
        return GripSurveyAnswers.decode(raw)
    }

    fun setGripSurvey(answers: GripSurveyAnswers, userId: String? = null) {
        p.edit().putString(scopedKey(userId, "grip_survey"), answers.encode()).apply()
    }

    fun weaponFeedback(userId: String? = null): Set<String> {
        val raw = p.getString(scopedKey(userId, "weapon_feedback_ids"), null) ?: return emptySet()
        return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun setWeaponFeedback(ids: Set<String>, userId: String? = null) {
        p.edit().putString(scopedKey(userId, "weapon_feedback_ids"), ids.joinToString(",")).apply()
    }
}
