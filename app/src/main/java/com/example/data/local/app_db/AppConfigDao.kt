package com.example.data.local.app_db

import androidx.room.*
import com.example.data.local.entities.AppConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppConfigDao {
    @Query("SELECT * FROM app_config ORDER BY appName ASC")
    fun getAllConfigs(): Flow<List<AppConfigEntity>>

    @Query("SELECT * FROM app_config WHERE isMonitored = 1")
    fun getMonitoredConfigs(): Flow<List<AppConfigEntity>>

    @Query("SELECT * FROM app_config WHERE isMonitored = 1")
    suspend fun getMonitoredConfigsSync(): List<AppConfigEntity>

    @Query("SELECT * FROM app_config WHERE packageName = :packageName LIMIT 1")
    fun getConfigForApp(packageName: String): Flow<AppConfigEntity?>

    @Query("SELECT * FROM app_config WHERE packageName = :packageName LIMIT 1")
    suspend fun getConfigForAppSync(packageName: String): AppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConfig(config: AppConfigEntity)

    @Delete
    suspend fun deleteConfig(config: AppConfigEntity)

    @Query("UPDATE app_config SET isMonitored = :isMonitored WHERE packageName = :packageName")
    suspend fun updateMonitoring(packageName: String, isMonitored: Boolean)
}
