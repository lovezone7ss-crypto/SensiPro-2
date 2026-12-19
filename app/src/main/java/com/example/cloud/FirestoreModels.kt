package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserAccount(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val preferredGameId: String = "ff",
    val lastBackupDeviceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDeviceProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val deviceProfileId: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val widthPx: Int = 1080,
    val heightPx: Int = 2400,
    val densityDpi: Int = 420,
    val smallestWidthDp: Int = 360,
    val refreshHz: Double = 60.0,
    val selectedStyle: String = "BALANCED",
    val selectedProfileName: String? = null,
    val feedbackOffsets: String = "",
    val clientVersion: Long = 1L,
    val clientUpdatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSavedProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val deviceProfileId: String = "",
    val name: String = "",
    val styleName: String = "",
    val general: Int = 100,
    val redDot: Int = 100,
    val scope2x: Int = 100,
    val scope4x: Int = 100,
    val sniperScope: Int = 100,
    val freeLook: Int = 100,
    val clientVersion: Long = 1L,
    val clientUpdatedAtMs: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudHistoryEntry(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val deviceProfileId: String = "",
    val reason: String = "",
    val dpi: Int = 420,
    val smallestWidthDp: Int = 360,
    val refreshHz: Double = 60.0,
    val styleName: String = "",
    val general: Int = 100,
    val redDot: Int = 100,
    val scope2x: Int = 100,
    val scope4x: Int = 100,
    val sniperScope: Int = 100,
    val freeLook: Int = 100,
    val clientVersion: Long = 1L,
    val clientUpdatedAtMs: Long = 0L,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudSyncStatus(
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long? = null,
    val pendingUploadsCount: Int = 0,
    val message: String? = null,
    val isError: Boolean = false
)

data class ReinstallDeviceMatchCandidate(
    val cloudDevice: CloudDeviceProfile,
    val currentDeviceId: String
)
