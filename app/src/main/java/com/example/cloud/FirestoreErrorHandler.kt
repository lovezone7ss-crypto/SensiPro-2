package com.example.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    GET,
    LIST
}

data class FirestoreErrorInfo(
    val error: String,
    val operationType: OperationType,
    val path: String?,
    val userId: String?,
    val email: String?
)

object FirestoreErrorHandler {
    private const val TAG = "FirestoreSync"

    fun handleFirestoreError(
        error: Exception,
        operationType: OperationType,
        path: String?,
        auth: FirebaseAuth
    ): Exception {
        val user = auth.currentUser
        val info = FirestoreErrorInfo(
            error = error.message ?: error.javaClass.simpleName,
            operationType = operationType,
            path = path,
            userId = user?.uid,
            email = user?.email
        )
        Log.e(
            TAG,
            "Firestore ${info.operationType} failed at path=${info.path} uid=${info.userId}: ${info.error}",
            error
        )
        val friendlyMessage = when ((error as? FirebaseFirestoreException)?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Cloud sync permission denied. Please sign in with Google again."
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud backup paused — device is offline. Changes are saved locally."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Cloud sync timed out. Local changes remain safe."
            else ->
                "Cloud sync could not complete right now. Local data is safe."
        }
        return Exception(friendlyMessage, error)
    }
}
