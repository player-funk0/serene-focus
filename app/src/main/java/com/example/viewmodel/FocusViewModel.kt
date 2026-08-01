package com.example.viewmodel

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entities.AppConfigEntity
import com.example.data.local.entities.DailyStatsEntity
import com.example.data.local.entities.LimitType
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Immutable
data class WeeklyScrollTrend(
    val dateString: String,
    val dayLabel: String, // "Mon", "Tue"
    val totalScrolls: Int
)

@Immutable
data class DayHabitData(
    val dateString: String,
    val dayLabel: String, // e.g. "S", "M", "T"...
    val fullDateLabel: String = "", // e.g. "Jul 24"
    val scrollCount: Int,
    val timeSpentSeconds: Long,
    val fillRatio: Float,
    val timeFillRatio: Float = 0f,
    val isToday: Boolean
)

@Immutable
data class FocusInsightsState(
    val improvementPercent: Int = 0,
    val dailyAverageFormatted: String = "0 scrolls / day",
    val sessionPeakFormatted: String = "0m",
    val mindfulnessScore: Int = 100,
    val weekHabits: List<DayHabitData> = emptyList()
)

class FocusViewModel(private val repository: FocusRepository) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.checkAndSendMotivationalNotification(forced = false)
        }
    }

    // Onboarding and User Config State
    val isOnboarded: StateFlow<Boolean?> = repository.isOnboardedFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isDndSyncEnabled: StateFlow<Boolean> = repository.isDndSyncEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isNotificationsEnabled: StateFlow<Boolean> = repository.isNotificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isNudgesEnabled: StateFlow<Boolean> = repository.isNudgesEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isWeeklyDigestEnabled: StateFlow<Boolean> = repository.isWeeklyDigestEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isMotivationalNotifsEnabled: StateFlow<Boolean> = repository.isMotivationalNotifsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val selectedTheme: StateFlow<String> = repository.selectedThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    val pillBgStyle: StateFlow<String> = repository.pillBgStyleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "dark")

    fun updatePillBgStyle(style: String) {
        viewModelScope.launch {
            repository.setPillBgStyle(style)
        }
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // Load configs either from Package Manager or saved Room configs
    val installedAppsConfigs: StateFlow<List<AppConfigEntity>> = repository.getAppsWithMergedConfigs()
        .combine(searchQuery) { list, query ->
            if (query.isBlank()) {
                list
            } else {
                list.filter { it.appName.contains(query, ignoreCase = true) }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monitoredConfigs: StateFlow<List<AppConfigEntity>> = repository.monitoredConfigs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Date calculations
    private fun getCurrentDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    val currentDate = getCurrentDateString()

    // Current Date stats
    val currentDateStats: StateFlow<List<DailyStatsEntity>> = repository.getStatsForDate(getCurrentDateString())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Combine configurations and stats to show tracking progress easily
    val topOffenders: StateFlow<List<Triple<AppConfigEntity, DailyStatsEntity, Double>>> = monitoredConfigs
        .combine(currentDateStats) { configs, stats ->
            val statsMap = stats.associateBy { it.packageName }
            configs.mapNotNull { config ->
                val stat = statsMap[config.packageName] ?: DailyStatsEntity(dateString = currentDate, packageName = config.packageName)
                val scrollRatio = if (config.scrollLimit > 0) stat.scrollCount.toDouble() / config.scrollLimit else 0.0
                val timeRatio = if (config.timeLimitInMinutes > 0) (stat.timeSpentInSeconds / 60.0) / config.timeLimitInMinutes else 0.0
                val ratio = when (config.limitType) {
                    LimitType.SCROLL -> scrollRatio
                    LimitType.TIME -> timeRatio
                    else -> maxOf(scrollRatio, timeRatio)
                }
                Triple(config, stat, ratio)
            }
            .sortedByDescending { it.second.scrollCount }
            .take(3)
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Historical trend of last 7 calendar days
    val weeklyTrends: StateFlow<List<WeeklyScrollTrend>> = repository.getStatsForLast7Days()
        .map { allStats ->
            val days = (0..6).map { daysAgo ->
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                cal.time
            }.reversed()

            val statsByDate = allStats.groupBy { it.dateString }

            days.map { date ->
                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date)
                val dayLbl = SimpleDateFormat("EEE", Locale.getDefault()).format(date).take(1) // "M", "T"
                val dayStats = statsByDate[dateStr] ?: emptyList()
                val sumScrolls = dayStats.sumOf { it.scrollCount }
                WeeklyScrollTrend(dateStr, dayLbl, sumScrolls)
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDailyStats: StateFlow<List<DailyStatsEntity>> = repository.getStatsForLast7Days()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val focusInsightsState: StateFlow<FocusInsightsState> = repository.getStatsForLast7Days()
        .combine(monitoredConfigs) { allStats, configs ->
            val days = (0..6).map { daysAgo ->
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
                cal.time
            }.reversed()

            val todayStr = getCurrentDateString()
            val statsByDate = allStats.groupBy { it.dateString }

            var totalTimeSpent7Days = 0L
            var maxSingleDayTimeSpent = 0L
            var totalScrolls7Days = 0

            val habitList = days.map { date ->
                val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(date)
                val dayLbl = SimpleDateFormat("EEE", Locale.getDefault()).format(date).take(1).uppercase()
                val fullDateLbl = SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
                val dayStats = statsByDate[dateStr] ?: emptyList()

                val dayScrolls = dayStats.sumOf { it.scrollCount }
                val daySeconds = dayStats.sumOf { it.timeSpentInSeconds }

                totalTimeSpent7Days += daySeconds
                totalScrolls7Days += dayScrolls
                if (daySeconds > maxSingleDayTimeSpent) {
                    maxSingleDayTimeSpent = daySeconds
                }

                val isToday = (dateStr == todayStr)
                DayHabitData(
                    dateString = dateStr,
                    dayLabel = dayLbl,
                    fullDateLabel = fullDateLbl,
                    scrollCount = dayScrolls,
                    timeSpentSeconds = daySeconds,
                    fillRatio = 0f,
                    timeFillRatio = 0f,
                    isToday = isToday
                )
            }

            val maxScrolls = habitList.maxOfOrNull { it.scrollCount } ?: 0
            val maxTime = habitList.maxOfOrNull { it.timeSpentSeconds } ?: 0L

            val habitListWithRatios = habitList.map { item ->
                val scrollRatio = if (maxScrolls > 0 && item.scrollCount > 0) {
                    (item.scrollCount.toFloat() / maxScrolls.toFloat()).coerceIn(0.12f, 1.0f)
                } else 0f

                val timeRatio = if (maxTime > 0 && item.timeSpentSeconds > 0) {
                    (item.timeSpentSeconds.toFloat() / maxTime.toFloat()).coerceIn(0.12f, 1.0f)
                } else 0f

                item.copy(
                    fillRatio = scrollRatio,
                    timeFillRatio = timeRatio
                )
            }

            val avgScrolls = totalScrolls7Days / 7
            val avgSeconds = totalTimeSpent7Days / 7
            val avgMins = avgSeconds / 60

            val timeFormatted = if (avgMins >= 60) {
                "${avgMins / 60}h ${avgMins % 60}m"
            } else if (avgMins > 0) {
                "${avgMins}m"
            } else if (avgSeconds > 0) {
                "${avgSeconds}s"
            } else {
                "0m"
            }

            val avgFormatted = if (avgScrolls > 0) {
                "$avgScrolls scrolls / day" + if (avgSeconds > 0) " ($timeFormatted)" else ""
            } else if (avgSeconds > 0) {
                "$timeFormatted / day"
            } else {
                "0 scrolls / day"
            }

            val peakMins = maxSingleDayTimeSpent / 60
            val peakFormatted = if (peakMins >= 60) {
                "${peakMins / 60}h ${peakMins % 60}m"
            } else if (peakMins > 0) {
                "${peakMins}m"
            } else if (maxSingleDayTimeSpent > 0) {
                "${maxSingleDayTimeSpent}s"
            } else {
                "0m"
            }

            val totalLimit = configs.sumOf { it.scrollLimit }
            val totalScrollsToday = statsByDate[todayStr]?.sumOf { it.scrollCount } ?: 0
            val score = if (totalLimit > 0) {
                val adherence = (1f - (totalScrollsToday.toFloat() / totalLimit)).coerceIn(0f, 1f)
                (adherence * 100).toInt()
            } else {
                if (totalScrollsToday == 0) 100 else maxOf(0, 100 - (totalScrollsToday / 5))
            }

            val improvement = if (totalScrolls7Days > 0) {
                val avgScrolls = totalScrolls7Days / 7.0f
                if (avgScrolls > 0) {
                    ((avgScrolls - totalScrollsToday) / avgScrolls * 100).toInt().coerceIn(-99, 99)
                } else 0
            } else {
                0
            }

            FocusInsightsState(
                improvementPercent = improvement,
                dailyAverageFormatted = avgFormatted,
                sessionPeakFormatted = peakFormatted,
                mindfulnessScore = score,
                weekHabits = habitListWithRatios
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            FocusInsightsState()
        )

    private fun isTikTokInstagramOrYouTube(packageName: String, appName: String): Boolean {
        val pkg = packageName.lowercase()
        val name = appName.lowercase()
        return pkg.contains("tiktok") || pkg.contains("musically") || pkg.contains("trill") ||
               pkg.contains("instagram") || pkg.contains("youtube") ||
               name.contains("tiktok") || name.contains("instagram") || name.contains("youtube")
    }

    private suspend fun isAppLimitReachedToday(packageName: String, config: AppConfigEntity?): Boolean {
        if (config == null) return false
        val stats = repository.getStatsForAppSync(getCurrentDateString(), packageName) ?: return false
        val scrollLimitReached = config.scrollLimit > 0 && stats.scrollCount >= config.scrollLimit
        val timeLimitSeconds = config.timeLimitInMinutes * 60L
        val timeLimitReached = config.timeLimitInMinutes > 0 && stats.timeSpentInSeconds >= timeLimitSeconds
        return scrollLimitReached || timeLimitReached
    }

    fun toggleMonitoring(packageName: String, isMonitored: Boolean) {
        viewModelScope.launch {
            // Check if config exists in repository config list; if not insert first
            val existing = repository.getConfigForAppSync(packageName)
            val list = installedAppsConfigs.value
            val item = list.firstOrNull { it.packageName == packageName }
            val appName = existing?.appName ?: item?.appName ?: ""

            // Prevent unmonitoring if TikTok, Instagram, or YouTube limit is already reached today
            if (!isMonitored && isTikTokInstagramOrYouTube(packageName, appName)) {
                val config = existing ?: item
                if (config != null && isAppLimitReachedToday(packageName, config)) {
                    return@launch
                }
            }

            if (existing == null) {
                if (item != null) {
                    repository.insertOrUpdateConfig(item.copy(isMonitored = isMonitored))
                }
            } else {
                repository.updateMonitoring(packageName, isMonitored)
            }

            // Provision statistics baseline for current date
            if (isMonitored) {
                repository.provisionStatsForAppIfNeeded(getCurrentDateString(), packageName)
            }
        }
    }

    fun updateLimits(
        packageName: String,
        scrollLimit: Int,
        timeLimitInMinutes: Int,
        limitType: String = LimitType.BOTH,
        isHardStopEnabled: Boolean = true,
        isDailyResetEnabled: Boolean = true
    ) {
        viewModelScope.launch {
            val existing = repository.getConfigForAppSync(packageName)
            val list = installedAppsConfigs.value
            val baseApp = list.firstOrNull { it.packageName == packageName }
            val appName = existing?.appName ?: baseApp?.appName ?: ""

            var finalScrollLimit = scrollLimit
            var finalTimeLimit = timeLimitInMinutes
            var finalIsMonitored = true

            // Prevent extending limits above current limits if TikTok, Instagram, or YouTube limit is reached today
            if (existing != null && isTikTokInstagramOrYouTube(packageName, appName)) {
                if (isAppLimitReachedToday(packageName, existing)) {
                    finalScrollLimit = minOf(scrollLimit, existing.scrollLimit)
                    finalTimeLimit = minOf(timeLimitInMinutes, existing.timeLimitInMinutes)
                    finalIsMonitored = true
                }
            }

            val config = existing?.copy(
                scrollLimit = finalScrollLimit,
                timeLimitInMinutes = finalTimeLimit,
                limitType = limitType,
                isHardStopEnabled = isHardStopEnabled,
                isDailyResetEnabled = isDailyResetEnabled,
                isMonitored = finalIsMonitored
            ) ?: AppConfigEntity(
                packageName = packageName,
                appName = baseApp?.appName ?: "Unknown App",
                scrollLimit = finalScrollLimit,
                timeLimitInMinutes = finalTimeLimit,
                limitType = limitType,
                isMonitored = finalIsMonitored,
                isHardStopEnabled = isHardStopEnabled,
                isDailyResetEnabled = isDailyResetEnabled
            )

            repository.insertOrUpdateConfig(config)
            repository.provisionStatsForAppIfNeeded(getCurrentDateString(), packageName)
        }
    }

    fun addUnlistedApp(
        packageName: String,
        appName: String,
        scrollLimit: Int,
        timeLimitInMinutes: Int,
        limitType: String = LimitType.BOTH,
        isHardStopEnabled: Boolean = true,
        isDailyResetEnabled: Boolean = true
    ) {
        viewModelScope.launch {
            val config = AppConfigEntity(
                packageName = packageName,
                appName = appName,
                scrollLimit = scrollLimit,
                timeLimitInMinutes = timeLimitInMinutes,
                limitType = limitType,
                isMonitored = true,
                isHardStopEnabled = isHardStopEnabled,
                isDailyResetEnabled = isDailyResetEnabled
            )
            repository.insertOrUpdateConfig(config)
            repository.provisionStatsForAppIfNeeded(getCurrentDateString(), packageName)
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboarded(true)
        }
    }

    fun toggleDndSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDndSyncEnabled(enabled)
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNotificationsEnabled(enabled)
        }
    }

    fun toggleNudges(enabled: Boolean) {
        viewModelScope.launch {
            repository.setNudgesEnabled(enabled)
        }
    }

    fun toggleWeeklyDigest(enabled: Boolean) {
        viewModelScope.launch {
            repository.setWeeklyDigestEnabled(enabled)
        }
    }

    fun toggleMotivationalNotifs(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMotivationalNotifsEnabled(enabled)
        }
    }

    fun triggerMotivationalNotification(forced: Boolean = true) {
        viewModelScope.launch {
            repository.checkAndSendMotivationalNotification(forced = forced)
        }
    }

    fun updateSelectedTheme(theme: String) {
        viewModelScope.launch {
            repository.setSelectedTheme(theme)
        }
    }

    fun masterReset() {
        viewModelScope.launch {
            // Delete daily usage statistics history
            repository.clearHistory()
            // Reset configurations of all monitored apps
            val list = monitoredConfigs.value
            for (config in list) {
                repository.insertOrUpdateConfig(config.copy(isMonitored = false))
            }
        }
    }

    // Permission detection utilities
    fun checkAccessibilityPermission(context: Context): Boolean {
        val expectedService = "${context.packageName}/${com.example.services.ScrollTrackerService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        return enabledServices.contains(context.packageName) || enabledServices.contains(expectedService)
    }

    fun checkOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun checkBatteryOptimizationPermission(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        return powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }

    fun requestBatteryOptimization(context: Context) {
        try {
            val intent = android.content.Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:${context.packageName}")
            ).apply {
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val intent = android.content.Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            } catch (e2: Exception) {
                try {
                    val intent = android.content.Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:${context.packageName}")
                    ).apply {
                        flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                } catch (e3: Exception) {
                    e3.printStackTrace()
                }
            }
        }
    }

    fun openAutoStartSettings(context: Context) {
        val intents = listOf(
            android.content.Intent().setComponent(android.content.ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")),
            android.content.Intent().setComponent(android.content.ComponentName("com.samsung.android.looper", "com.samsung.android.sm.ui.battery.BatteryActivity")),
            android.content.Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${context.packageName}"))
        )

        for (intent in intents) {
            try {
                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                break
            } catch (e: Exception) {
                // Continue to next system intent
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
class FocusViewModelFactory(private val repository: FocusRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return FocusViewModel(repository) as T
    }
}
