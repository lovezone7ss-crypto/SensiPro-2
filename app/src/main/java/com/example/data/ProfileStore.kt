package com.example.data

import android.content.Context
import com.example.engine.DpiSnapshot
import com.example.engine.GameProfile
import com.example.engine.GameProfiles
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.engine.SensiSet

/** SharedPreferences wrapper: selected style/game, feedback offsets, custom profiles, DPI baseline. */
class ProfileStore(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("sensipro_prefs", Context.MODE_PRIVATE)

    fun style(): PlayStyle =
        PlayStyle.values().firstOrNull { it.name == p.getString("style", null) } ?: PlayStyle.BALANCED

    fun setStyle(s: PlayStyle) = p.edit().putString("style", s.name).apply()

    fun game(): GameProfile = GameProfiles.byId(p.getString("game", null))

    fun setGame(g: GameProfile) = p.edit().putString("game", g.id).apply()

    fun offsets(style: PlayStyle): Map<Scope, Int> =
        Scope.values().associateWith { p.getInt("fb_${style.name}_${it.name}", 0) }

    fun setOffset(style: PlayStyle, scope: Scope, v: Int) =
        p.edit().putInt("fb_${style.name}_${scope.name}", v).apply()

    fun resetOffsets(style: PlayStyle) {
        val e = p.edit()
        Scope.values().forEach { e.remove("fb_${style.name}_${it.name}") }
        e.apply()
    }

    private fun clean(name: String) = name.replace(Regex("[=\\n|]"), "_").trim().take(24)

    fun profiles(): Map<String, SensiSet> {
        val raw = p.getString("profiles", "") ?: ""
        val out = LinkedHashMap<String, SensiSet>()
        for (line in raw.split('\n')) {
            val i = line.indexOf('=')
            if (i <= 0) continue
            SensiSet.decode(line.substring(i + 1))?.let { out[line.substring(0, i)] = it }
        }
        return out
    }

    private fun writeProfiles(m: Map<String, SensiSet>) =
        p.edit().putString("profiles", m.entries.joinToString("\n") { "${it.key}=${it.value.encode()}" }).apply()

    fun saveProfile(name: String, set: SensiSet): String? {
        val n = clean(name)
        if (n.isEmpty()) return null
        val m = LinkedHashMap(profiles())
        m[n] = set
        writeProfiles(m)
        return n
    }

    fun deleteProfile(name: String) {
        val m = LinkedHashMap(profiles())
        m.remove(name)
        writeProfiles(m)
        if (selectedProfile() == name) setSelectedProfile(null)
    }

    fun selectedProfile(): String? = p.getString("selected_profile", null)

    fun setSelectedProfile(name: String?) = p.edit().putString("selected_profile", name).apply()

    fun dpiBaseline(): DpiSnapshot? = DpiSnapshot.decode(p.getString("dpi_baseline", null))

    fun setDpiBaseline(s: DpiSnapshot?) =
        p.edit().apply { if (s == null) remove("dpi_baseline") else putString("dpi_baseline", s.encode()) }.apply()
}
