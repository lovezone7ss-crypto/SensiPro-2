package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.proshakib.sensipro.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult()
    data class Error(val message: String, val isUserCancelled: Boolean = false) : AuthResult()
}

fun Context?.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

class GoogleAuthManager(private val appContext: Context) {
    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun attemptAutoSignIn(activityContext: Context): FirebaseUser? {
        auth.currentUser?.let { return it }
        val activity = activityContext.findActivity() ?: return null
        val clientId = webClientIdOrNull() ?: return null
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idTokenCred = GoogleIdTokenCredential.createFrom(credential.data)
                signInToFirebaseWithIdToken(idTokenCred.idToken)
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: NoCredentialException) {
            null
        } catch (e: Exception) {
            Log.d(TAG, "Silent auto sign-in skipped: ${e.message}")
            null
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): AuthResult {
        val activity = activityContext.findActivity()
            ?: return AuthResult.Error("Unable to open Google Sign-In without an active screen.")
        val clientId = webClientIdOrNull()
            ?: return AuthResult.Error("Google Sign-In configuration missing in app resources.")

        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idTokenCred = GoogleIdTokenCredential.createFrom(credential.data)
                val user = signInToFirebaseWithIdToken(idTokenCred.idToken)
                AuthResult.Success(user)
            } else {
                AuthResult.Error("Unexpected credential returned by Google Sign-In.")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            AuthResult.Error("Google Sign-In cancelled.", isUserCancelled = true)
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available", e)
            AuthResult.Error("No Google account found on this device. Add a Google account in Settings and retry.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error", e)
            AuthResult.Error(e.errorMessage?.toString() ?: "Google Sign-In failed. Please try again.")
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google sign-in error", e)
            AuthResult.Error(e.localizedMessage ?: "Authentication failed.")
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state", e)
            }
            auth.signOut()
        }
    }

    private fun webClientIdOrNull(): String? {
        val resId = appContext.resources.getIdentifier("default_web_client_id", "string", appContext.packageName)
        if (resId == 0) return null
        return appContext.getString(resId).takeIf { it.isNotBlank() }
    }

    private suspend fun signInToFirebaseWithIdToken(idToken: String): FirebaseUser {
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        return suspendCancellableCoroutine { cont ->
            auth.signInWithCredential(firebaseCred)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null) cont.resume(user)
                    else cont.resumeWithException(IllegalStateException("Firebase sign-in returned null user"))
                }
                .addOnFailureListener { exc ->
                    cont.resumeWithException(exc)
                }
        }
    }

    companion object {
        private const val TAG = "GoogleAuthManager"
    }
}
