package com.example.data.repository

import android.content.Context
import android.content.Intent
import com.example.data.local.app_db.AppConfigDao
import com.example.data.local.app_db.DailyStatsDao
import com.example.data.local.datastore.UserPreferences
import com.example.data.local.entities.AppConfigEntity
import com.example.data.local.entities.DailyStatsEntity
import com.example.utils.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.*

class FocusRepository(
    private val context: Context,
    private val appConfigDao: AppConfigDao,
    private val dailyStatsDao: DailyStatsDao,
    private val userPreferences: UserPreferences
) {
    // Preferences Flows
    val isOnboardedFlow: Flow<Boolean> = userPreferences.isOnboardedFlow
    val isDndSyncEnabledFlow: Flow<Boolean> = userPreferences.isDndSyncEnabledFlow
    val isNotificationsEnabledFlow: Flow<Boolean> = userPreferences.isNotificationsEnabledFlow
    val isNudgesEnabledFlow: Flow<Boolean> = userPreferences.isNudgesEnabledFlow
    val isWeeklyDigestEnabledFlow: Flow<Boolean> = userPreferences.isWeeklyDigestEnabledFlow
    val isMotivationalNotifsEnabledFlow: Flow<Boolean> = userPreferences.isMotivationalNotifsEnabledFlow
    val selectedThemeFlow: Flow<String> = userPreferences.selectedThemeFlow
    val pillBgStyleFlow: Flow<String> = userPreferences.pillBgStyleFlow

    suspend fun setOnboarded(completed: Boolean) = userPreferences.setOnboarded(completed)
    suspend fun setDndSyncEnabled(enabled: Boolean) = userPreferences.setDndSyncEnabled(enabled)
    suspend fun setNotificationsEnabled(enabled: Boolean) = userPreferences.setNotificationsEnabled(enabled)
    suspend fun setNudgesEnabled(enabled: Boolean) = userPreferences.setNudgesEnabled(enabled)
    suspend fun setWeeklyDigestEnabled(enabled: Boolean) = userPreferences.setWeeklyDigestEnabled(enabled)
    suspend fun setMotivationalNotifsEnabled(enabled: Boolean) = userPreferences.setMotivationalNotifsEnabled(enabled)
    suspend fun setSelectedTheme(theme: String) = userPreferences.setSelectedTheme(theme)
    suspend fun setPillBgStyle(style: String) = userPreferences.setPillBgStyle(style)

    // Config Flows
    val allConfigs: Flow<List<AppConfigEntity>> = appConfigDao.getAllConfigs()
    val monitoredConfigs: Flow<List<AppConfigEntity>> = appConfigDao.getMonitoredConfigs()

    fun getConfigForApp(packageName: String): Flow<AppConfigEntity?> = appConfigDao.getConfigForApp(packageName)
    suspend fun getConfigForAppSync(packageName: String): AppConfigEntity? {
        val existing = appConfigDao.getConfigForAppSync(packageName)
        if (existing != null) return existing

        val pkgLower = packageName.lowercase()
        val isTargetSocial = pkgLower.contains("tiktok") || pkgLower.contains("musically") || pkgLower.contains("trill") ||
                             pkgLower.contains("instagram") || pkgLower.contains("youtube")

        if (isTargetSocial) {
            val appName = when {
                pkgLower.contains("tiktok") || pkgLower.contains("musically") || pkgLower.contains("trill") -> "TikTok"
                pkgLower.contains("instagram") -> "Instagram"
                pkgLower.contains("youtube") -> "YouTube"
                else -> "Social Media App"
            }
            val defaultConfig = AppConfigEntity(
                packageName = packageName,
                appName = appName,
                scrollLimit = 500,
                timeLimitInMinutes = 30,
                isMonitored = true,
                isHardStopEnabled = true
            )
            appConfigDao.insertOrUpdateConfig(defaultConfig)
            return defaultConfig
        }
        return null
    }

    suspend fun insertOrUpdateConfig(config: AppConfigEntity) = appConfigDao.insertOrUpdateConfig(config)
    suspend fun updateMonitoring(packageName: String, isMonitored: Boolean) = appConfigDao.updateMonitoring(packageName, isMonitored)

    // Stats Flows
    fun getStatsForDate(dateString: String): Flow<List<DailyStatsEntity>> = dailyStatsDao.getStatsForDate(dateString)
    fun getStatsForApp(dateString: String, packageName: String): Flow<DailyStatsEntity?> = dailyStatsDao.getStatsForApp(dateString, packageName)
    suspend fun getStatsForAppSync(dateString: String, packageName: String): DailyStatsEntity? = dailyStatsDao.getStatsForAppSync(dateString, packageName)

    suspend fun incrementScrollCount(dateString: String, packageName: String, increment: Int) {
        provisionStatsForAppIfNeeded(dateString, packageName)
        dailyStatsDao.incrementScrollCount(dateString, packageName, increment)
    }

    suspend fun incrementTimeSpent(dateString: String, packageName: String, seconds: Long) {
        provisionStatsForAppIfNeeded(dateString, packageName)
        dailyStatsDao.incrementTimeSpent(dateString, packageName, seconds)
    }

    suspend fun clearHistory() {
        dailyStatsDao.clearAllStats()
    }

    // Provision stats if missing for a targeted app
    suspend fun provisionStatsForAppIfNeeded(dateString: String, packageName: String) {
        val existing = dailyStatsDao.getStatsForAppSync(dateString, packageName)
        if (existing == null) {
            val config = appConfigDao.getConfigForAppSync(packageName)
            val shouldReset = config?.isDailyResetEnabled ?: true

            var initialScrolls = 0
            var initialTimeSecs = 0L

            if (!shouldReset) {
                val yesterday = getYesterdayDateString(dateString)
                val yesterdayStats = dailyStatsDao.getStatsForAppSync(yesterday, packageName)
                if (yesterdayStats != null) {
                    initialScrolls = yesterdayStats.scrollCount
                    initialTimeSecs = yesterdayStats.timeSpentInSeconds
                }
            }

            val stats = DailyStatsEntity(
                dateString = dateString,
                packageName = packageName,
                scrollCount = initialScrolls,
                timeSpentInSeconds = initialTimeSecs
            )
            dailyStatsDao.insertOrUpdateStats(stats)
        }
    }

    private fun getYesterdayDateString(dateString: String): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = sdf.parse(dateString)
            val cal = Calendar.getInstance()
            if (date != null) {
                cal.time = date
                cal.add(Calendar.DAY_OF_YEAR, -1)
                sdf.format(cal.time)
            } else {
                dateString
            }
        } catch (e: Exception) {
            dateString
        }
    }

    // Evaluates scrolling activity and sends logical, realistic motivational notifications
    suspend fun checkAndSendMotivationalNotification(forced: Boolean = false): Boolean {
        val notifsEnabled = userPreferences.isNotificationsEnabledFlow.firstOrNull() ?: true
        val motivationalEnabled = userPreferences.isMotivationalNotifsEnabledFlow.firstOrNull() ?: true

        if (!notifsEnabled || !motivationalEnabled) return false

        val cal = Calendar.getInstance()
        val currentHour = cal.get(Calendar.HOUR_OF_DAY)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayStr = sdf.format(cal.time)
        val lastNotifDate = userPreferences.lastMotivationalNotifDateFlow.firstOrNull()

        if (!forced && lastNotifDate == todayStr) {
            return false
        }

        val yesterdayStr = getYesterdayDateString(todayStr)
        val dayBeforeYesterdayStr = getYesterdayDateString(yesterdayStr)

        val todayStats = dailyStatsDao.getStatsForDateSync(todayStr)
        val yesterdayStats = dailyStatsDao.getStatsForDateSync(yesterdayStr)
        val dayBeforeStats = dailyStatsDao.getStatsForDateSync(dayBeforeYesterdayStr)

        val todayScrolls = todayStats.sumOf { it.scrollCount }
        val yesterdayScrolls = yesterdayStats.sumOf { it.scrollCount }
        val dayBeforeScrolls = dayBeforeStats.sumOf { it.scrollCount }

        val todayTimeMin = todayStats.sumOf { it.timeSpentInSeconds } / 60
        val yesterdayTimeMin = yesterdayStats.sumOf { it.timeSpentInSeconds } / 60

        var notifTitle: String? = null
        var notifMessage: String? = null

        // Evening Check (after 6:00 PM / 18:00) when today's data represents most of the day
        if (currentHour >= 18) {
            if (yesterdayScrolls > 0 && todayScrolls < yesterdayScrolls) {
                val reduction = yesterdayScrolls - todayScrolls
                val percent = (((reduction).toFloat() / yesterdayScrolls) * 100).toInt().coerceIn(1, 99)
                notifTitle = "Mindful Progress 🌟"
                notifMessage = "Great job today! Your scrolling activity decreased by $percent% ($todayScrolls scrolls vs $yesterdayScrolls yesterday). Keep up the mindful focus!"
            } else if (yesterdayTimeMin > 0 && todayTimeMin < yesterdayTimeMin) {
                notifTitle = "Mindful Screen Time ⏱️"
                notifMessage = "Well done! You spent $todayTimeMin minutes on monitored apps today, down from $yesterdayTimeMin minutes yesterday."
            } else if (todayScrolls == 0) {
                notifTitle = "Restful Day Achieved 🍃"
                notifMessage = "You haven't scrolled on any monitored apps today! Excellent digital wellness."
            } else {
                notifTitle = "Evening Pause 🌿"
                notifMessage = "Taking time to disconnect before bed promotes restful sleep. Disconnect and unwind tonight."
            }
        } else {
            // Daytime / Morning Check (before 6:00 PM / 18:00): compare completed full days
            if (dayBeforeScrolls > 0 && yesterdayScrolls < dayBeforeScrolls) {
                val reduction = dayBeforeScrolls - yesterdayScrolls
                val percent = (((reduction).toFloat() / dayBeforeScrolls) * 100).toInt().coerceIn(1, 99)
                notifTitle = "Positive Focus Trend 📈"
                notifMessage = "Yesterday you recorded $yesterdayScrolls scrolls (a $percent% reduction from the day prior). Keep this momentum going today!"
            } else {
                notifTitle = "Daily Focus Intent 🌿"
                notifMessage = "A fresh day to scroll with intention! Pause, take a breath, and set gentle boundaries with screen time."
            }
        }

        // Forced Test Mode (e.g., user tapped "Test Motivational Notification" in Settings)
        if (forced) {
            if (notifTitle == null || (!notifTitle.contains("Progress") && !notifTitle.contains("Trend") && !notifTitle.contains("Time"))) {
                val sampleToday = if (todayScrolls > 0) todayScrolls else 35
                val sampleYesterday = if (yesterdayScrolls > sampleToday) yesterdayScrolls else sampleToday + 45
                val reduction = sampleYesterday - sampleToday
                val percent = (((reduction).toFloat() / sampleYesterday) * 100).toInt().coerceIn(1, 99)

                notifTitle = "Mindful Progress 🌟"
                notifMessage = "Great job! Your scrolling activity decreased today ($sampleToday scrolls, down $percent% from $sampleYesterday yesterday). Keep up the mindful focus!"
            }
        }

        if (notifTitle != null && notifMessage != null) {
            NotificationHelper.sendNotification(
                context = context,
                title = notifTitle,
                message = notifMessage
            )
            userPreferences.setLastMotivationalNotifDate(todayStr)
            return true
        }

        return false
    }

    // Daily reset provision: for all registered monitored apps, ensure a baseline 0-valued record exists for the date String
    suspend fun provisionNewDayStatsIfNeeded(dateString: String) {
        val monitored = appConfigDao.getMonitoredConfigsSync()
        for (config in monitored) {
            provisionStatsForAppIfNeeded(dateString, config.packageName)
        }
    }

    // Gets the stats of the last 7 dates for weekly charts
    fun getStatsForLast7Days(): Flow<List<DailyStatsEntity>> = dailyStatsDao.getAllStats()

    // Query installed apps dynamically from PackageManager, merge them with DB saved states
    fun getAppsWithMergedConfigs(): Flow<List<AppConfigEntity>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        val ownPackageName = context.packageName

        // Extract package list
        val installedApps = resolveInfos.mapNotNull { resolveInfo ->
            val pkg = resolveInfo.activityInfo.packageName
            val name = resolveInfo.loadLabel(pm).toString()
            if (pkg == ownPackageName || pkg == "com.example") {
                null
            } else {
                val pkgLower = pkg.lowercase()
                val nameLower = name.lowercase()
                val isTargetSocial = pkgLower.contains("tiktok") || pkgLower.contains("musically") || pkgLower.contains("trill") ||
                                     pkgLower.contains("instagram") || pkgLower.contains("youtube") ||
                                     nameLower.contains("tiktok") || nameLower.contains("instagram") || nameLower.contains("youtube")
                AppConfigEntity(
                    packageName = pkg,
                    appName = name,
                    scrollLimit = 500,
                    timeLimitInMinutes = 30,
                    isMonitored = isTargetSocial,
                    isHardStopEnabled = true
                )
            }
        }.distinctBy { it.packageName }
        val installedPackageNames = installedApps.map { it.packageName }.toSet()

        return appConfigDao.getAllConfigs().map { savedConfigs ->
            val savedMap = savedConfigs.associateBy { it.packageName }
            val extraSaved = savedConfigs.filter { it.packageName !in installedPackageNames }
            installedApps.map { app ->
                savedMap[app.packageName] ?: app
            } + extraSaved
        }.flowOn(Dispatchers.IO)
    }
}
