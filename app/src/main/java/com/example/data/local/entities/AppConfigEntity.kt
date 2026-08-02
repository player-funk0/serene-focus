package com.example.data.local.entities

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

object LimitType {
    const val SCROLL = "SCROLL"
    const val TIME = "TIME"
    const val BOTH = "BOTH"
}

@Immutable
@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val scrollLimit: Int = 100, // Number of scroll events limit
    val timeLimitInMinutes: Int = 30, // Limit in minutes
    val limitType: String = LimitType.BOTH, // "SCROLL", "TIME", or "BOTH"
    val isMonitored: Boolean = false,
    val isHardStopEnabled: Boolean = true,
    val isDailyResetEnabled: Boolean = true
)
