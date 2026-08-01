package com.example.data.local.app_db

import androidx.room.*
import com.example.data.local.entities.DailyStatsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyStatsDao {
    @Query("SELECT * FROM daily_stats WHERE dateString = :dateString")
    fun getStatsForDate(dateString: String): Flow<List<DailyStatsEntity>>

    @Query("SELECT * FROM daily_stats WHERE dateString = :dateString")
    suspend fun getStatsForDateSync(dateString: String): List<DailyStatsEntity>

    @Query("SELECT * FROM daily_stats WHERE dateString = :dateString AND packageName = :packageName LIMIT 1")
    fun getStatsForApp(dateString: String, packageName: String): Flow<DailyStatsEntity?>

    @Query("SELECT * FROM daily_stats WHERE dateString = :dateString AND packageName = :packageName LIMIT 1")
    suspend fun getStatsForAppSync(dateString: String, packageName: String): DailyStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStats(stats: DailyStatsEntity)

    @Query("UPDATE daily_stats SET scrollCount = scrollCount + :increment WHERE dateString = :dateString AND packageName = :packageName")
    suspend fun incrementScrollCount(dateString: String, packageName: String, increment: Int)

    @Query("UPDATE daily_stats SET timeSpentInSeconds = timeSpentInSeconds + :seconds WHERE dateString = :dateString AND packageName = :packageName")
    suspend fun incrementTimeSpent(dateString: String, packageName: String, seconds: Long)

    @Query("SELECT * FROM daily_stats ORDER BY dateString DESC")
    fun getAllStats(): Flow<List<DailyStatsEntity>>

    @Query("DELETE FROM daily_stats")
    suspend fun clearAllStats()
}
