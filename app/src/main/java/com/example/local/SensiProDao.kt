package com.example.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SensiProDao {

    // -------- Device Profiles --------
    @Query("SELECT * FROM device_profiles WHERE userId = :userId AND deviceProfileId = :deviceId LIMIT 1")
    fun observeDeviceProfile(userId: String, deviceId: String): Flow<DeviceProfileEntity?>

    @Query("SELECT * FROM device_profiles WHERE userId = :userId AND deviceProfileId = :deviceId LIMIT 1")
    suspend fun getDeviceProfile(userId: String, deviceId: String): DeviceProfileEntity?

    @Query("SELECT * FROM device_profiles WHERE userId = :userId")
    fun observeAllDevicesForUser(userId: String): Flow<List<DeviceProfileEntity>>

    @Query("SELECT * FROM device_profiles WHERE userId = :userId AND pendingSync = 1")
    suspend fun getPendingDevices(userId: String): List<DeviceProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceProfile(entity: DeviceProfileEntity)

    @Query("UPDATE device_profiles SET pendingSync = 0 WHERE deviceProfileId = :deviceId")
    suspend fun markDeviceSynced(deviceId: String)

    // -------- Scan-First Validated Snapshots (scoped to userId + deviceProfileId) --------
    @Query("SELECT * FROM device_scan_snapshots WHERE scanKey = :scanKey LIMIT 1")
    suspend fun getDeviceScanSnapshot(scanKey: String): DeviceScanSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeviceScanSnapshot(entity: DeviceScanSnapshotEntity)

    @Query("DELETE FROM device_scan_snapshots WHERE scanKey = :scanKey")
    suspend fun deleteDeviceScanSnapshot(scanKey: String)

    // -------- Saved Profiles --------
    @Query(
        "SELECT * FROM saved_profiles " +
            "WHERE userId = :userId AND deviceProfileId = :deviceId AND deleted = 0 " +
            "ORDER BY clientUpdatedAtMs DESC"
    )
    fun observeSavedProfiles(userId: String, deviceId: String): Flow<List<SavedProfileEntity>>

    @Query("SELECT * FROM saved_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun getSavedProfileById(profileId: String): SavedProfileEntity?

    @Query("SELECT * FROM saved_profiles WHERE userId = :userId AND deviceProfileId = :deviceId AND pendingSync = 1")
    suspend fun getPendingSavedProfiles(userId: String, deviceId: String): List<SavedProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedProfile(entity: SavedProfileEntity)

    @Query("UPDATE saved_profiles SET pendingSync = 0 WHERE profileId = :profileId")
    suspend fun markSavedProfileSynced(profileId: String)

    // -------- Sensitivity & DPI History --------
    @Query(
        "SELECT * FROM sensitivity_history " +
            "WHERE userId = :userId AND deviceProfileId = :deviceId AND deleted = 0 " +
            "ORDER BY clientUpdatedAtMs DESC LIMIT 100"
    )
    fun observeHistory(userId: String, deviceId: String): Flow<List<SensitivityHistoryEntity>>

    @Query("SELECT * FROM sensitivity_history WHERE historyId = :historyId LIMIT 1")
    suspend fun getHistoryById(historyId: String): SensitivityHistoryEntity?

    @Query("SELECT * FROM sensitivity_history WHERE userId = :userId AND deviceProfileId = :deviceId AND pendingSync = 1")
    suspend fun getPendingHistory(userId: String, deviceId: String): List<SensitivityHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entity: SensitivityHistoryEntity)

    @Query("UPDATE sensitivity_history SET pendingSync = 0 WHERE historyId = :historyId")
    suspend fun markHistorySynced(historyId: String)

    // -------- Versioned Automated Recalibrations (PART 12 & 13) --------
    @Query(
        "SELECT * FROM sensitivity_versions " +
            "WHERE userId = :userId AND deviceProfileId = :deviceId " +
            "ORDER BY versionNumber DESC, createdAtMs DESC"
    )
    fun observeVersions(userId: String, deviceId: String): Flow<List<SensitivityVersionEntity>>

    @Query(
        "SELECT * FROM sensitivity_versions " +
            "WHERE userId = :userId AND deviceProfileId = :deviceId " +
            "ORDER BY versionNumber DESC, createdAtMs DESC"
    )
    suspend fun getVersions(userId: String, deviceId: String): List<SensitivityVersionEntity>

    @Query("UPDATE sensitivity_versions SET isActive = 0 WHERE userId = :userId AND deviceProfileId = :deviceId")
    suspend fun deactivateAllVersions(userId: String, deviceId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersion(entity: SensitivityVersionEntity)

    @Transaction
    suspend fun activateNewVersion(entity: SensitivityVersionEntity) {
        deactivateAllVersions(entity.userId, entity.deviceProfileId)
        insertVersion(entity.copy(isActive = true))
    }
}
