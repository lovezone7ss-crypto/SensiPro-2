package com.example.auth

import com.google.firebase.auth.FirebaseUser

/**
 * Result of Google Sign-In attempt.
 *  - Success: FirebaseUser signed in
 *  - Error: message + flag indicating whether the user just cancelled
 */
sealed class AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult()
    data class Error(
        val message: String,
        val isUserCancelled: Boolean = false
    ) : AuthResult()
}
