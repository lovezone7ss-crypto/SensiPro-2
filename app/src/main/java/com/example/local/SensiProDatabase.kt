package com.example.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DeviceProfileEntity::class,
        DeviceScanSnapshotEntity::class,
        SavedProfileEntity::class,
        SensitivityHistoryEntity::class,
        SensitivityVersionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SensiProDatabase : RoomDatabase() {
    abstract fun sensiProDao(): SensiProDao

    companion object {
        @Volatile
        private var INSTANCE: SensiProDatabase? = null

        fun getInstance(context: Context): SensiProDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SensiProDatabase::class.java,
                    "sensipro_local.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
