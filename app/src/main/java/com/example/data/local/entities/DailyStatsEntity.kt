package com.example.data.local.entities

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "daily_stats")
data class DailyStatsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateString: String, // formatted as YYYY-MM-DD
    val packageName: String,
    val scrollCount: Int = 0,
    val timeSpentInSeconds: Long = 0L
)
