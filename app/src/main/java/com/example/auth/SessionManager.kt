package com.example.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.firebase.auth.FirebaseUser
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class AuthMode {
    UNSET,
    GOOGLE,
    GUEST
}

sealed class SensiSession {
    data object Checking : SensiSession()
    data object Unauthenticated : SensiSession()
    data class Google(
        val uid: String,
        val email: String,
        val displayName: String,
        val firebaseUser: FirebaseUser? = null
    ) : SensiSession() {
        val label: String
            get() = email.ifBlank { displayName.ifBlank { "Google Account" } }
    }

    data class Guest(
        val guestId: String = SessionManager.GUEST_USER_ID,
        val displayName: String = "Guest Session"
    ) : SensiSession()
}

data class SessionResolutionResult(
    val session: SensiSession,
    val noticeMessage: String? = null
)

/**
 * Persistent authentication/session manager with strict separation between
 * verified Google accounts and local Guest sessions.
 * Uses Android Keystore AES-GCM encryption when available and falls back safely
 * to private storage on JVM/test environments.
 */
class SessionManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "sensipro_session_store",
        Context.MODE_PRIVATE
    )

    fun savedAuthMode(): AuthMode {
        val raw = decryptOrRead(KEY_AUTH_MODE) ?: return AuthMode.UNSET
        return AuthMode.values().firstOrNull { it.name == raw } ?: AuthMode.UNSET
    }

    fun savedGoogleUid(): String? = decryptOrRead(KEY_GOOGLE_UID)

    fun savedGuestId(): String = decryptOrRead(KEY_GUEST_ID)?.ifBlank { null } ?: GUEST_USER_ID

    fun persistGuestSession(): SensiSession.Guest {
        val gid = savedGuestId()
        encryptAndWrite(KEY_AUTH_MODE, AuthMode.GUEST.name)
        encryptAndWrite(KEY_GUEST_ID, gid)
        prefs.edit().remove(KEY_GOOGLE_UID).apply()
        return SensiSession.Guest(guestId = gid)
    }

    fun persistGoogleSession(user: FirebaseUser): SensiSession.Google {
        encryptAndWrite(KEY_AUTH_MODE, AuthMode.GOOGLE.name)
        encryptAndWrite(KEY_GOOGLE_UID, user.uid)
        return SensiSession.Google(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty(),
            firebaseUser = user
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_AUTH_MODE)
            .remove(KEY_GOOGLE_UID)
            .apply()
    }

    suspend fun resolveInitialSession(
        authManager: GoogleAuthManager,
        activityContext: Context
    ): SessionResolutionResult {
        return when (savedAuthMode()) {
            AuthMode.GUEST -> {
                val gid = savedGuestId()
                SessionResolutionResult(SensiSession.Guest(guestId = gid))
            }
            AuthMode.GOOGLE -> {
                val current = authManager.currentUser()
                val restored = current ?: authManager.attemptAutoSignIn(activityContext)
                if (restored != null) {
                    SessionResolutionResult(persistGoogleSession(restored))
                } else {
                    // Never silently convert an expired/invalid Google session into a Guest session
                    clearSession()
                    SessionResolutionResult(
                        session = SensiSession.Unauthenticated,
                        noticeMessage = "Your previous Google session could not be restored. Please sign in again or choose Continue as Guest."
                    )
                }
            }
            AuthMode.UNSET -> {
                val activeFirebaseUser = authManager.currentUser()
                if (activeFirebaseUser != null) {
                    SessionResolutionResult(persistGoogleSession(activeFirebaseUser))
                } else {
                    SessionResolutionResult(SensiSession.Unauthenticated)
                }
            }
        }
    }

    private fun encryptAndWrite(key: String, plainValue: String) {
        val secretKey = getOrCreateKeyStoreKey()
        val encoded = if (secretKey != null) {
            try {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val iv = cipher.iv
                val cipherText = cipher.doFinal(plainValue.toByteArray(StandardCharsets.UTF_8))
                val payload = ByteArray(1 + iv.size + cipherText.size)
                payload[0] = iv.size.toByte()
                System.arraycopy(iv, 0, payload, 1, iv.size)
                System.arraycopy(cipherText, 0, payload, 1 + iv.size, cipherText.size)
                PREFIX_ENC + Base64.encodeToString(payload, Base64.NO_WRAP)
            } catch (_: Exception) {
                PREFIX_PLAIN + plainValue
            }
        } else {
            PREFIX_PLAIN + plainValue
        }
        prefs.edit().putString(key, encoded).apply()
    }

    private fun decryptOrRead(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        if (raw.startsWith(PREFIX_PLAIN)) {
            return raw.removePrefix(PREFIX_PLAIN)
        }
        if (raw.startsWith(PREFIX_ENC)) {
            val secretKey = getOrCreateKeyStoreKey() ?: return null
            return try {
                val decoded = Base64.decode(raw.removePrefix(PREFIX_ENC), Base64.NO_WRAP)
                val ivLen = decoded[0].toInt() and 0xFF
                val iv = decoded.copyOfRange(1, 1 + ivLen)
                val cipherBytes = decoded.copyOfRange(1 + ivLen, decoded.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }
        return raw
    }

    private fun getOrCreateKeyStoreKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val GUEST_USER_ID = "guest_device_local"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "sensipro_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFIX_ENC = "enc:"
        private const val PREFIX_PLAIN = "raw:"
        private const val KEY_AUTH_MODE = "auth_mode"
        private const val KEY_GOOGLE_UID = "google_uid"
        private const val KEY_GUEST_ID = "guest_id"
    }
}
