package com.example.auth

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Firebase/Credentials dependencies disabled — Google Sign-In unavailable.
 * Guest mode works fully. When Firebase deps + google-services.json are re-enabled,
 * restore the original credential-manager based implementation.
 */
class GoogleAuthManager(private val context: Context) {

    fun authStateFlow(): Flow<Any?> = flowOf(null)

    suspend fun signInWithGoogle(context: Context): AuthResult {
        return AuthResult.Error(
            message = "Google Sign-In is disabled in this build. Use Guest mode.",
            isUserCancelled = false
        )
    }

    fun signOut() {
        // no-op
    }
}
