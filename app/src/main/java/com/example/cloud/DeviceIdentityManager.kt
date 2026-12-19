package com.example.cloud

import android.content.Context
import android.os.Build
import java.util.UUID

/**
 * Generates and persists a non-sensitive installation ID + hardware model signature for device isolation.
 * Never reads IMEI, serial numbers, or restricted hardware identifiers.
 */
class DeviceIdentityManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sensipro_device_identity", Context.MODE_PRIVATE)

    val manufacturer: String
        get() = (Build.MANUFACTURER ?: "Unknown").trim().ifEmpty { "Unknown" }
            .replaceFirstChar { it.uppercase() }
            .take(80)

    val model: String
        get() = (Build.MODEL ?: "Android").trim().ifEmpty { "Android" }.take(100)

    val hardwareSignature: String
        get() = "${manufacturer.lowercase()}_${model.lowercase()}"
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .take(64)

    fun currentDeviceProfileId(): String {
        val existing = prefs.getString(KEY_DEVICE_PROFILE_ID, null)
        if (!existing.isNullOrBlank() && VALID_ID_REGEX.matches(existing)) {
            return existing
        }
        val slug = hardwareSignature.take(28).trim('_').ifEmpty { "device" }
        val suffix = UUID.randomUUID().toString().replace("-", "").take(12)
        val generated = "${slug}_$suffix".take(128)
        prefs.edit()
            .putString(KEY_DEVICE_PROFILE_ID, generated)
            .putBoolean(KEY_MATCH_PROMPT_HANDLED, false)
            .apply()
        return generated
    }

    fun adoptDeviceProfileId(deviceId: String) {
        val sanitized = sanitizeId(deviceId)
        if (sanitized.isEmpty()) return
        prefs.edit()
            .putString(KEY_DEVICE_PROFILE_ID, sanitized)
            .putBoolean(KEY_MATCH_PROMPT_HANDLED, true)
            .apply()
    }

    fun isReinstallMatchPromptHandled(): Boolean = prefs.getBoolean(KEY_MATCH_PROMPT_HANDLED, false)

    fun markReinstallMatchPromptHandled() {
        prefs.edit().putBoolean(KEY_MATCH_PROMPT_HANDLED, true).apply()
    }

    companion object {
        private const val KEY_DEVICE_PROFILE_ID = "device_profile_id"
        private const val KEY_MATCH_PROMPT_HANDLED = "reinstall_match_handled"
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")

        fun sanitizeId(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").trim('_').take(128)
    }
}
