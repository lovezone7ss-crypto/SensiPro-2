package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.proshakib.sensipro.R
import com.example.local.DeviceProfileEntity
import com.example.local.SavedProfileEntity
import com.example.local.SensiProDao
import com.example.local.SensitivityHistoryEntity
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
        if (cont.isActive) cont.resumeWithException(exc)
    }
}

class CloudSyncRepository(
    context: Context,
    private val dao: SensiProDao
) {
    private val appContext = context.applicationContext
    private val auth: FirebaseAuth = Firebase.auth
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )

    fun isNetworkOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun syncAccountMetadata(
        userId: String,
        email: String,
        displayName: String,
        preferredGameId: String,
        lastBackupDeviceId: String?
    ): Result<Unit> = runCatching {
        val path = "users/$userId"
        val docRef = db.collection("users").document(userId)
        val safeGame = if (preferredGameId == "ffmax") "ffmax" else "ff"
        val safeEmail = email.take(200)
        val safeDisplay = displayName.ifBlank { "SensiPro Player" }.take(120)
        val safeDeviceId = lastBackupDeviceId?.takeIf { it.isNotBlank() }?.take(128)
        try {
            val existing = docRef.get().awaitTask()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "preferredGameId" to safeGame,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeDeviceId != null) {
                    updates["lastBackupDeviceId"] = safeDeviceId
                }
                docRef.update(updates).awaitTask()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to userId,
                    "email" to safeEmail,
                    "displayName" to safeDisplay,
                    "preferredGameId" to safeGame,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeDeviceId != null) {
                    payload["lastBackupDeviceId"] = safeDeviceId
                }
                docRef.set(payload).awaitTask()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
        }
    }

    suspend fun pushPendingForDevice(userId: String, deviceId: String): Result<Int> = runCatching {
        var uploaded = 0
        val devicePath = "users/$userId/devices/$deviceId"
        val pendingDevices = dao.getPendingDevices(userId).filter { it.deviceProfileId == deviceId }
        for (dev in pendingDevices) {
            uploadDeviceProfile(dev, devicePath)
            dao.markDeviceSynced(dev.deviceProfileId)
            uploaded++
        }

        val pendingProfiles = dao.getPendingSavedProfiles(userId, deviceId)
        for (prof in pendingProfiles) {
            val pPath = "$devicePath/profiles/${prof.profileId}"
            uploadSavedProfile(prof, pPath)
            dao.markSavedProfileSynced(prof.profileId)
            uploaded++
        }

        val pendingHistory = dao.getPendingHistory(userId, deviceId)
        for (hist in pendingHistory) {
            val hPath = "$devicePath/history/${hist.historyId}"
            uploadHistoryEntry(hist, hPath)
            dao.markHistorySynced(hist.historyId)
            uploaded++
        }
        uploaded
    }

    suspend fun pullDeviceDataIntoRoom(userId: String, deviceId: String): Result<Int> = runCatching {
        var updatedCount = 0
        val devicePath = "users/$userId/devices/$deviceId"
        val deviceDocRef = db.collection("users").document(userId)
            .collection("devices").document(deviceId)

        // 1. Device profile
        try {
            val snap = deviceDocRef.get().awaitTask()
            if (snap.exists()) {
                val remote = parseDeviceSnapshot(snap)
                if (remote != null && remote.deviceProfileId == deviceId) {
                    val local = dao.getDeviceProfile(userId, deviceId)
                    val winner = if (local == null) SyncConflictResolver.Winner.REMOTE else {
                        SyncConflictResolver.resolve(
                            local.clientVersion,
                            local.clientUpdatedAtMs,
                            remote.clientVersion,
                            remote.clientUpdatedAtMs
                        )
                    }
                    if (winner == SyncConflictResolver.Winner.REMOTE) {
                        dao.upsertDeviceProfile(
                            DeviceProfileEntity(
                                deviceProfileId = remote.deviceProfileId,
                                userId = userId,
                                manufacturer = remote.manufacturer,
                                model = remote.model,
                                widthPx = remote.widthPx,
                                heightPx = remote.heightPx,
                                densityDpi = remote.densityDpi,
                                smallestWidthDp = remote.smallestWidthDp,
                                refreshHz = remote.refreshHz.toFloat(),
                                selectedStyle = remote.selectedStyle,
                                selectedProfileName = remote.selectedProfileName,
                                feedbackOffsets = remote.feedbackOffsets,
                                clientVersion = remote.clientVersion,
                                clientUpdatedAtMs = remote.clientUpdatedAtMs,
                                pendingSync = false
                            )
                        )
                        updatedCount++
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.GET, devicePath, auth)
        }

        // 2. Saved profiles strictly for this deviceId
        val profilesPath = "$devicePath/profiles"
        try {
            val qSnap = deviceDocRef.collection("profiles").get().awaitTask()
            for (doc in qSnap.documents) {
                val remote = parseSavedProfileSnapshot(doc) ?: continue
                if (remote.deviceProfileId != deviceId) continue
                val local = dao.getSavedProfileById(doc.id)
                val winner = if (local == null) SyncConflictResolver.Winner.REMOTE else {
                    SyncConflictResolver.resolve(
                        local.clientVersion,
                        local.clientUpdatedAtMs,
                        remote.clientVersion,
                        remote.clientUpdatedAtMs
                    )
                }
                if (winner == SyncConflictResolver.Winner.REMOTE) {
                    dao.upsertSavedProfile(
                        SavedProfileEntity(
                            profileId = doc.id,
                            userId = userId,
                            deviceProfileId = deviceId,
                            name = remote.name,
                            styleName = remote.styleName,
                            general = remote.general,
                            redDot = remote.redDot,
                            scope2x = remote.scope2x,
                            scope4x = remote.scope4x,
                            sniperScope = remote.sniperScope,
                            freeLook = remote.freeLook,
                            clientVersion = remote.clientVersion,
                            clientUpdatedAtMs = remote.clientUpdatedAtMs,
                            deleted = remote.deleted,
                            pendingSync = false
                        )
                    )
                    updatedCount++
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, profilesPath, auth)
        }

        // 3. History entries strictly for this deviceId
        val historyPath = "$devicePath/history"
        try {
            val qSnap = deviceDocRef.collection("history").get().awaitTask()
            for (doc in qSnap.documents) {
                val remote = parseHistorySnapshot(doc) ?: continue
                if (remote.deviceProfileId != deviceId) continue
                val local = dao.getHistoryById(doc.id)
                val winner = if (local == null) SyncConflictResolver.Winner.REMOTE else {
                    SyncConflictResolver.resolve(
                        local.clientVersion,
                        local.clientUpdatedAtMs,
                        remote.clientVersion,
                        remote.clientUpdatedAtMs
                    )
                }
                if (winner == SyncConflictResolver.Winner.REMOTE) {
                    dao.upsertHistory(
                        SensitivityHistoryEntity(
                            historyId = doc.id,
                            userId = userId,
                            deviceProfileId = deviceId,
                            reason = remote.reason,
                            dpi = remote.dpi,
                            smallestWidthDp = remote.smallestWidthDp,
                            refreshHz = remote.refreshHz.toFloat(),
                            styleName = remote.styleName,
                            general = remote.general,
                            redDot = remote.redDot,
                            scope2x = remote.scope2x,
                            scope4x = remote.scope4x,
                            sniperScope = remote.sniperScope,
                            freeLook = remote.freeLook,
                            clientVersion = remote.clientVersion,
                            clientUpdatedAtMs = remote.clientUpdatedAtMs,
                            deleted = remote.deleted,
                            pendingSync = false
                        )
                    )
                    updatedCount++
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, historyPath, auth)
        }

        updatedCount
    }

    suspend fun fetchUserDevices(userId: String): Result<List<CloudDeviceProfile>> = runCatching {
        val path = "users/$userId/devices"
        try {
            val snap = db.collection("users").document(userId)
                .collection("devices").get().awaitTask()
            snap.documents.mapNotNull { parseDeviceSnapshot(it) }
                .sortedByDescending { it.clientUpdatedAtMs }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, path, auth)
        }
    }

    fun observeAccountDevices(userId: String): Flow<List<CloudDeviceProfile>> = callbackFlow {
        val path = "users/$userId/devices"
        val registration = db.collection("users").document(userId)
            .collection("devices")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(FirestoreErrorHandler.handleFirestoreError(error, OperationType.LIST, path, auth))
                    return@addSnapshotListener
                }
                val items = snapshot?.documents?.mapNotNull { parseDeviceSnapshot(it) }
                    ?.sortedByDescending { it.clientUpdatedAtMs }
                    ?: emptyList()
                trySend(items)
            }
        awaitClose { registration.remove() }
    }

    private suspend fun uploadDeviceProfile(dev: DeviceProfileEntity, path: String) {
        val ref = db.collection("users").document(dev.userId)
            .collection("devices").document(dev.deviceProfileId)
        try {
            val existing = ref.get().awaitTask()
            val validStyle = if (dev.selectedStyle in VALID_STYLES) dev.selectedStyle else "BALANCED"
            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "manufacturer" to dev.manufacturer.take(80).ifEmpty { "Unknown" },
                    "model" to dev.model.take(100).ifEmpty { "Android" },
                    "widthPx" to dev.widthPx.coerceIn(100, 10000),
                    "heightPx" to dev.heightPx.coerceIn(100, 10000),
                    "densityDpi" to dev.densityDpi.coerceIn(50, 1200),
                    "smallestWidthDp" to dev.smallestWidthDp.coerceIn(100, 2000),
                    "refreshHz" to dev.refreshHz.toDouble().coerceIn(1.0, 500.0),
                    "selectedStyle" to validStyle,
                    "feedbackOffsets" to dev.feedbackOffsets.take(200),
                    "clientVersion" to dev.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to dev.clientUpdatedAtMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                dev.selectedProfileName?.takeIf { it.isNotBlank() }?.let {
                    updates["selectedProfileName"] = it.take(40)
                }
                ref.update(updates).awaitTask()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to dev.userId,
                    "deviceProfileId" to dev.deviceProfileId,
                    "manufacturer" to dev.manufacturer.take(80).ifEmpty { "Unknown" },
                    "model" to dev.model.take(100).ifEmpty { "Android" },
                    "widthPx" to dev.widthPx.coerceIn(100, 10000),
                    "heightPx" to dev.heightPx.coerceIn(100, 10000),
                    "densityDpi" to dev.densityDpi.coerceIn(50, 1200),
                    "smallestWidthDp" to dev.smallestWidthDp.coerceIn(100, 2000),
                    "refreshHz" to dev.refreshHz.toDouble().coerceIn(1.0, 500.0),
                    "selectedStyle" to validStyle,
                    "feedbackOffsets" to dev.feedbackOffsets.take(200),
                    "clientVersion" to dev.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to dev.clientUpdatedAtMs.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                dev.selectedProfileName?.takeIf { it.isNotBlank() }?.let {
                    payload["selectedProfileName"] = it.take(40)
                }
                ref.set(payload).awaitTask()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
        }
    }

    private suspend fun uploadSavedProfile(prof: SavedProfileEntity, path: String) {
        val ref = db.collection("users").document(prof.userId)
            .collection("devices").document(prof.deviceProfileId)
            .collection("profiles").document(prof.profileId)
        try {
            val existing = ref.get().awaitTask()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "name" to prof.name.take(40).ifEmpty { "Profile" },
                    "styleName" to prof.styleName.take(40).ifEmpty { "CUSTOM_TUNED" },
                    "general" to prof.general.coerceIn(0, 200),
                    "redDot" to prof.redDot.coerceIn(0, 200),
                    "scope2x" to prof.scope2x.coerceIn(0, 200),
                    "scope4x" to prof.scope4x.coerceIn(0, 200),
                    "sniperScope" to prof.sniperScope.coerceIn(0, 200),
                    "freeLook" to prof.freeLook.coerceIn(0, 200),
                    "clientVersion" to prof.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to prof.clientUpdatedAtMs.coerceAtLeast(0L),
                    "deleted" to prof.deleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).awaitTask()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to prof.userId,
                    "deviceProfileId" to prof.deviceProfileId,
                    "name" to prof.name.take(40).ifEmpty { "Profile" },
                    "styleName" to prof.styleName.take(40).ifEmpty { "CUSTOM_TUNED" },
                    "general" to prof.general.coerceIn(0, 200),
                    "redDot" to prof.redDot.coerceIn(0, 200),
                    "scope2x" to prof.scope2x.coerceIn(0, 200),
                    "scope4x" to prof.scope4x.coerceIn(0, 200),
                    "sniperScope" to prof.sniperScope.coerceIn(0, 200),
                    "freeLook" to prof.freeLook.coerceIn(0, 200),
                    "clientVersion" to prof.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to prof.clientUpdatedAtMs.coerceAtLeast(0L),
                    "deleted" to prof.deleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).awaitTask()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
        }
    }

    private suspend fun uploadHistoryEntry(hist: SensitivityHistoryEntity, path: String) {
        val ref = db.collection("users").document(hist.userId)
            .collection("devices").document(hist.deviceProfileId)
            .collection("history").document(hist.historyId)
        try {
            val existing = ref.get().awaitTask()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any>(
                    "deleted" to hist.deleted,
                    "clientVersion" to hist.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to hist.clientUpdatedAtMs.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).awaitTask()
            } else {
                val payload = hashMapOf<String, Any>(
                    "userId" to hist.userId,
                    "deviceProfileId" to hist.deviceProfileId,
                    "reason" to hist.reason.take(40).ifEmpty { "Scan" },
                    "dpi" to hist.dpi.coerceIn(50, 1200),
                    "smallestWidthDp" to hist.smallestWidthDp.coerceIn(100, 2000),
                    "refreshHz" to hist.refreshHz.toDouble().coerceIn(1.0, 500.0),
                    "styleName" to hist.styleName.take(40).ifEmpty { "BALANCED" },
                    "general" to hist.general.coerceIn(0, 200),
                    "redDot" to hist.redDot.coerceIn(0, 200),
                    "scope2x" to hist.scope2x.coerceIn(0, 200),
                    "scope4x" to hist.scope4x.coerceIn(0, 200),
                    "sniperScope" to hist.sniperScope.coerceIn(0, 200),
                    "freeLook" to hist.freeLook.coerceIn(0, 200),
                    "clientVersion" to hist.clientVersion.coerceAtLeast(1L),
                    "clientUpdatedAtMs" to hist.clientUpdatedAtMs.coerceAtLeast(0L),
                    "deleted" to hist.deleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).awaitTask()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            throw FirestoreErrorHandler.handleFirestoreError(e, OperationType.UPDATE, path, auth)
        }
    }

    private fun parseDeviceSnapshot(doc: DocumentSnapshot): CloudDeviceProfile? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val userId = data["userId"] as? String ?: return null
        val deviceProfileId = data["deviceProfileId"] as? String ?: doc.id
        return CloudDeviceProfile(
            docId = doc.id,
            userId = userId,
            deviceProfileId = deviceProfileId,
            manufacturer = data["manufacturer"] as? String ?: "Unknown",
            model = data["model"] as? String ?: "Android",
            widthPx = (data["widthPx"] as? Number)?.toInt() ?: 1080,
            heightPx = (data["heightPx"] as? Number)?.toInt() ?: 2400,
            densityDpi = (data["densityDpi"] as? Number)?.toInt() ?: 420,
            smallestWidthDp = (data["smallestWidthDp"] as? Number)?.toInt() ?: 360,
            refreshHz = (data["refreshHz"] as? Number)?.toDouble() ?: 60.0,
            selectedStyle = data["selectedStyle"] as? String ?: "BALANCED",
            selectedProfileName = data["selectedProfileName"] as? String,
            feedbackOffsets = data["feedbackOffsets"] as? String ?: "",
            clientVersion = (data["clientVersion"] as? Number)?.toLong() ?: 1L,
            clientUpdatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseSavedProfileSnapshot(doc: DocumentSnapshot): CloudSavedProfile? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return CloudSavedProfile(
            docId = doc.id,
            userId = data["userId"] as? String ?: return null,
            deviceProfileId = data["deviceProfileId"] as? String ?: return null,
            name = data["name"] as? String ?: return null,
            styleName = data["styleName"] as? String ?: "CUSTOM_TUNED",
            general = (data["general"] as? Number)?.toInt() ?: 100,
            redDot = (data["redDot"] as? Number)?.toInt() ?: 100,
            scope2x = (data["scope2x"] as? Number)?.toInt() ?: 100,
            scope4x = (data["scope4x"] as? Number)?.toInt() ?: 100,
            sniperScope = (data["sniperScope"] as? Number)?.toInt() ?: 100,
            freeLook = (data["freeLook"] as? Number)?.toInt() ?: 100,
            clientVersion = (data["clientVersion"] as? Number)?.toLong() ?: 1L,
            clientUpdatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L,
            deleted = data["deleted"] as? Boolean ?: false,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun parseHistorySnapshot(doc: DocumentSnapshot): CloudHistoryEntry? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return CloudHistoryEntry(
            docId = doc.id,
            userId = data["userId"] as? String ?: return null,
            deviceProfileId = data["deviceProfileId"] as? String ?: return null,
            reason = data["reason"] as? String ?: "Scan",
            dpi = (data["dpi"] as? Number)?.toInt() ?: 420,
            smallestWidthDp = (data["smallestWidthDp"] as? Number)?.toInt() ?: 360,
            refreshHz = (data["refreshHz"] as? Number)?.toDouble() ?: 60.0,
            styleName = data["styleName"] as? String ?: "BALANCED",
            general = (data["general"] as? Number)?.toInt() ?: 100,
            redDot = (data["redDot"] as? Number)?.toInt() ?: 100,
            scope2x = (data["scope2x"] as? Number)?.toInt() ?: 100,
            scope4x = (data["scope4x"] as? Number)?.toInt() ?: 100,
            sniperScope = (data["sniperScope"] as? Number)?.toInt() ?: 100,
            freeLook = (data["freeLook"] as? Number)?.toInt() ?: 100,
            clientVersion = (data["clientVersion"] as? Number)?.toLong() ?: 1L,
            clientUpdatedAtMs = (data["clientUpdatedAtMs"] as? Number)?.toLong() ?: 0L,
            deleted = data["deleted"] as? Boolean ?: false,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    companion object {
        private val VALID_STYLES = setOf("AGGRESSIVE_DRAG", "BALANCED", "PRECISION_CONTROL", "CUSTOM_TUNED")
    }
}
