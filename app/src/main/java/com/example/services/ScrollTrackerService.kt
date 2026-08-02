package com.example.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.data.local.app_db.AppDatabase
import com.example.data.local.datastore.UserPreferences
import com.example.data.local.entities.AppConfigEntity
import com.example.data.local.entities.LimitType
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

import com.example.utils.NotificationHelper
import kotlinx.coroutines.flow.first

class ScrollTrackerService : AccessibilityService() {

    private val notifiedBreaches = mutableSetOf<String>()

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var focusRepository: FocusRepository
    private lateinit var overlayManager: OverlayManager

    private var activePackage: String? = null
    private var activeAppName: String? = null
    private var timerJob: Job? = null
    private var lastScrollUpTimestamp = 0L
    private val scrollUpReactionDurationMs = 1500L
    private val lastFromIndexMap = mutableMapOf<String, Int>()

    // Gesture-based scroll counting (per package). A "scroll" should count once per swipe/fling,
    // no matter how long the fling lasts or how many raw TYPE_VIEW_SCROLLED events it emits.
    // A fixed time-window debounce doesn't work here: as a fling decelerates, the gaps between
    // its own events grow (often past 400ms near the end), so a single continuous swipe was
    // being miscounted as 2-3 separate scrolls. Instead: track how long it's been since the
    // last scroll event *of any kind* for that package. Only once that gap exceeds
    // gestureIdleGapMs do we consider it a genuinely new gesture.
    private val lastScrollEventTimestampMap = mutableMapOf<String, Long>()
    private val hasCountedGestureMap = mutableMapOf<String, Boolean>()
    private val gestureIdleGapMs = 600L

    // Minimum accumulated movement (px) within a single gesture before it counts as a real
    // scroll, filtering out tiny jitters (elastic bounce-back, a stray tap that barely moves
    // the list, layout-triggered scroll events).
    private val accumulatedDeltaMap = mutableMapOf<String, Int>()
    private val minScrollDeltaPx: Int by lazy { (16 * resources.displayMetrics.density).toInt() }

    // Grace period before tearing down timer/pill on an apparent package switch.
    // Absorbs brief false "app switch" events (ads, custom tabs, dialogs, share sheets)
    // that aren't caught by isTransientOrSystemPackage, which were previously causing
    // the pill to be destroyed and immediately recreated (visible flicker).
    private var dismissJob: Job? = null
    private val switchAwayGraceMs = 600L

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getDatabase(applicationContext)
        val userPrefs = UserPreferences(applicationContext)
        focusRepository = FocusRepository(
            context = applicationContext,
            appConfigDao = db.appConfigDao(),
            dailyStatsDao = db.dailyStatsDao(),
            userPreferences = userPrefs
        )
        overlayManager = OverlayManager(applicationContext)

        serviceScope.launch {
            focusRepository.monitoredConfigs.collect { configs ->
                val monitoredPackages = configs.filter { it.isMonitored }.map { it.packageName }.toSet()
                overlayManager.setMonitoredApplications(monitoredPackages)
            }
        }

        serviceScope.launch {
            focusRepository.pillBgStyleFlow.collect { style ->
                overlayManager.setPillBgStyle(style)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val pkgName = event.packageName?.toString() ?: return
        if (pkgName.isNotBlank() && !isOwnPackage(pkgName) && !isInputMethodOrPopup(pkgName)) {
            overlayManager.onPackageChanged(pkgName)
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                val className = event.className?.toString()
                handlePackageChanged(pkgName, className)
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                val pkgName = event.packageName?.toString() ?: return
                var isScrollUp = false
                var movementPx = 0
                val scrollDeltaY = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                    event.scrollDeltaY
                } else {
                    0
                }

                if (scrollDeltaY != 0) {
                    isScrollUp = scrollDeltaY < 0
                    movementPx = kotlin.math.abs(scrollDeltaY)
                } else {
                    val fromIdx = event.fromIndex
                    val lastFromIdx = lastFromIndexMap[pkgName]
                    if (fromIdx != -1 && lastFromIdx != null && lastFromIdx != -1) {
                        isScrollUp = fromIdx < lastFromIdx
                        if (fromIdx != lastFromIdx) {
                            // No pixel delta available on this API level; a real index change
                            // is itself a meaningful unit of movement.
                            movementPx = minScrollDeltaPx
                        }
                    }
                    if (fromIdx != -1) {
                        lastFromIndexMap[pkgName] = fromIdx
                    }
                }
                handleScrollEvent(pkgName, isScrollUp, movementPx)
            }
        }
    }

    private var packageChangeJob: Job? = null

    private fun isInputMethodOrPopup(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val lower = packageName.lowercase()
        return lower.contains("inputmethod") || 
               lower.contains("keyboard") || 
               lower.contains("latin") || 
               lower.contains("ime") ||
               lower.contains("volumepanel") ||
               lower.contains("toast")
    }

    private val launcherPackagesCache = mutableSetOf<String>()
    private var lastLauncherCacheUpdate = 0L

    private fun isOwnPackage(packageName: String): Boolean {
        return packageName == applicationContext.packageName
    }

    private fun isHomeOrLauncher(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val lower = packageName.lowercase()
        if (lower.contains("launcher") || 
            lower.contains("home") || 
            packageName == "com.google.android.googlequicksearchbox" ||
            packageName == "com.android.launcher3" ||
            packageName == "com.google.android.apps.nexuslauncher" ||
            packageName == "com.miui.home" ||
            packageName == "com.sec.android.app.launcher" ||
            packageName == "com.huawei.android.launcher" ||
            packageName == "com.oppo.launcher" ||
            packageName == "com.oneplus.launcher" ||
            packageName == "com.nothing.launcher") {
            return true
        }
        val now = System.currentTimeMillis()
        if (launcherPackagesCache.isEmpty() || now - lastLauncherCacheUpdate > 30_000L) {
            try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolveInfos = packageManager.queryIntentActivities(intent, 0)
                val packages = resolveInfos.mapNotNull { it.activityInfo?.packageName }
                launcherPackagesCache.clear()
                launcherPackagesCache.addAll(packages)
                lastLauncherCacheUpdate = now
            } catch (e: Exception) {
                // Fallback silently if query fails
            }
        }
        return launcherPackagesCache.contains(packageName)
    }

    private fun handlePackageChanged(packageName: String, className: String? = null) {
        // Events reporting our own package are noise generated by our own overlay/pill windows
        // (e.g. if one of them briefly grabs window focus) — not a real signal that the user
        // left the app. Ignore entirely; don't touch tracking state or schedule any dismissal.
        if (isOwnPackage(packageName)) {
            return
        }

        // Notify overlayManager immediately of package change so it can dismiss overlay/pill
        // if user switched away from the specific target application
        overlayManager.onPackageChanged(packageName)

        // Immediately dismiss overlay and pill if on home screen, launcher, systemui, or android system
        if (isHomeOrLauncher(packageName) || packageName == "com.android.systemui" || packageName == "android") {
            dismissImmediately()
            return
        }

        // Ignore input methods / volume panels so typing/volume adjustments don't interrupt active tracking
        if (isInputMethodOrPopup(packageName)) {
            return
        }

        if (packageName == activePackage) {
            dismissJob?.cancel()
            if (timerJob == null || !overlayManager.isPillShowing()) {
                packageChangeJob?.cancel()
                packageChangeJob = serviceScope.launch {
                    val config = focusRepository.getConfigForAppSync(packageName)
                    if (config != null && config.isMonitored && isActive) {
                        val currentDate = getCurrentDateString()
                        val isBlocked = checkLimitsAndBlockIfNeeded(config, currentDate)
                        if (!isBlocked) {
                            refreshTrackingPill(config, currentDate)
                            if (timerJob == null) {
                                startTimer(config)
                            }
                        }
                    } else {
                        dismissImmediately()
                    }
                }
            }
            return
        }

        packageChangeJob?.cancel()
        packageChangeJob = serviceScope.launch {
            val config = focusRepository.getConfigForAppSync(packageName)
            if (!isActive) return@launch

            if (config != null && config.isMonitored) {
                dismissJob?.cancel()
                activePackage = packageName
                activeAppName = config.appName
                val currentDate = getCurrentDateString()

                // Execute automated day reset / baseline provision
                focusRepository.provisionNewDayStatsIfNeeded(currentDate)
                focusRepository.provisionStatsForAppIfNeeded(currentDate, packageName)

                // Check limits prior to launching a timer
                val isBlocked = checkLimitsAndBlockIfNeeded(config, currentDate)

                if (!isBlocked) {
                    // Start second-by-second tracking ticker
                    refreshTrackingPill(config, currentDate)
                    startTimer(config)
                } else {
                    stopTimer()
                    overlayManager.dismissTrackingPill()
                }
            } else {
                dismissImmediately()
            }
        }
    }

    private fun dismissImmediately() {
        dismissJob?.cancel()
        packageChangeJob?.cancel()
        stopTimer()
        overlayManager.dismissOverlay()
        overlayManager.dismissTrackingPill()
        activePackage = null
        activeAppName = null
    }

    private fun handleScrollEvent(packageName: String, isScrollUp: Boolean, movementPx: Int) {
        if (overlayManager.isOverlayShowing() || isHomeOrLauncher(packageName) || isInputMethodOrPopup(packageName)) {
            return
        }

        val now = System.currentTimeMillis()

        // Self-heal/restore active package tracking on scroll if currently inactive, desynced, or pill not showing.
        // IMPORTANT: don't cancel an already-running self-heal job here. During continuous fast
        // scrolling, TYPE_VIEW_SCROLLED can fire many times per second; if every event cancels the
        // previous coroutine, the in-flight job never reaches the withContext(Main){ showTrackingPill }
        // call and the pill never actually gets added — it just keeps getting restarted from scratch.
        if (packageName != activePackage || timerJob == null || !overlayManager.isPillShowing()) {
            dismissJob?.cancel()
            if (packageChangeJob?.isActive != true) {
            packageChangeJob = serviceScope.launch {
                val config = focusRepository.getConfigForAppSync(packageName)
                if (config != null && config.isMonitored && isActive) {
                    activePackage = packageName
                    activeAppName = config.appName
                    val currentDate = getCurrentDateString()
                    val isBlocked = checkLimitsAndBlockIfNeeded(config, currentDate)
                    if (!isBlocked) {
                        if (timerJob == null) {
                            startTimer(config)
                        }
                        refreshTrackingPill(config, currentDate)
                    }
                }
            }
            }
        }

        if (isScrollUp) {
            lastScrollUpTimestamp = now
            // Schedule automated return to normal face after the reaction duration passes!
            serviceScope.launch {
                delay(scrollUpReactionDurationMs + 50L)
                val config = focusRepository.getConfigForAppSync(packageName)
                if (config != null && config.isMonitored) {
                    val currentDate = getCurrentDateString()
                    val isBlocked = checkLimitsAndBlockIfNeeded(config, currentDate)
                    if (!isBlocked) {
                        refreshTrackingPill(config, currentDate)
                    }
                }
            }
        } else {
            // scrolling down immediately cancels the scroll up reaction
            lastScrollUpTimestamp = 0L
        }

        // ---- Gesture-based scroll counting ----
        // A "gesture" is a contiguous burst of scroll events for this package. It only ends
        // (and a new one begins) once there's been a real pause (gestureIdleGapMs) with no
        // scroll events at all — not just a pause past some fixed debounce window, which broke
        // down for long decelerating flings.
        val lastEventTime = lastScrollEventTimestampMap[packageName] ?: 0L
        val isNewGesture = (now - lastEventTime) > gestureIdleGapMs
        lastScrollEventTimestampMap[packageName] = now

        if (isNewGesture) {
            accumulatedDeltaMap[packageName] = 0
            hasCountedGestureMap[packageName] = false
        }

        if (movementPx > 0 && hasCountedGestureMap[packageName] != true) {
            val accumulated = (accumulatedDeltaMap[packageName] ?: 0) + movementPx
            accumulatedDeltaMap[packageName] = accumulated

            if (accumulated >= minScrollDeltaPx) {
                hasCountedGestureMap[packageName] = true

                serviceScope.launch {
                    val config = focusRepository.getConfigForAppSync(packageName)
                    if (config != null && config.isMonitored) {
                        val currentDate = getCurrentDateString()

                        // If already blocked, ensure lock overlay is present, stop timer and dismiss pill
                        if (checkLimitsAndBlockIfNeeded(config, currentDate)) {
                            stopTimer()
                            overlayManager.dismissTrackingPill()
                            return@launch
                        }

                        if (config.limitType == LimitType.SCROLL || config.limitType == LimitType.BOTH) {
                            focusRepository.incrementScrollCount(currentDate, packageName, 1)
                        }

                        // Re-evaluate limit breaches post increment
                        if (checkLimitsAndBlockIfNeeded(config, currentDate)) {
                            stopTimer()
                            overlayManager.dismissTrackingPill()
                        } else {
                            refreshTrackingPill(config, currentDate)
                        }
                    }
                }
                return
            }
        }

        // Not (yet) a countable new gesture — still refresh the pill for live visual feedback
        // while the user keeps scrolling.
        serviceScope.launch {
            val config = focusRepository.getConfigForAppSync(packageName)
            if (config != null && config.isMonitored) {
                val currentDate = getCurrentDateString()
                val isBlocked = checkLimitsAndBlockIfNeeded(config, currentDate)
                if (!isBlocked) {
                    refreshTrackingPill(config, currentDate)
                }
            }
        }
    }

    private fun startTimer(config: AppConfigEntity) {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val currentPkg = activePackage
                if (currentPkg == null || currentPkg != config.packageName || isHomeOrLauncher(currentPkg) || currentPkg == "com.android.systemui" || !overlayManager.isPackageAllowedForTracker(currentPkg)) {
                    dismissImmediately()
                    break
                }
                val currentDate = getCurrentDateString()

                if (checkLimitsAndBlockIfNeeded(config, currentDate)) {
                    stopTimer()
                    overlayManager.dismissTrackingPill()
                    break
                }

                if (config.limitType == LimitType.TIME || config.limitType == LimitType.BOTH) {
                    focusRepository.incrementTimeSpent(currentDate, config.packageName, 1)
                }

                // Check limit dynamically
                if (checkLimitsAndBlockIfNeeded(config, currentDate)) {
                    stopTimer()
                    overlayManager.dismissTrackingPill()
                    break
                } else {
                    refreshTrackingPill(config, currentDate)
                }
            }
        }
    }

    private fun stopTimer() {
         timerJob?.cancel()
         timerJob = null
    }

    private fun isTikTokInstagramOrYouTube(packageName: String, appName: String): Boolean {
        val pkg = packageName.lowercase()
        val name = appName.lowercase()
        return pkg.contains("tiktok") || pkg.contains("musically") || pkg.contains("trill") ||
               pkg.contains("instagram") || pkg.contains("youtube") ||
               name.contains("tiktok") || name.contains("instagram") || name.contains("youtube")
    }

    private suspend fun checkLimitsAndBlockIfNeeded(config: AppConfigEntity, dateString: String): Boolean {
        val stats = focusRepository.getStatsForAppSync(dateString, config.packageName) ?: return false

        val isTargetSocial = isTikTokInstagramOrYouTube(config.packageName, config.appName)

        val isScrollLimitReached = (config.limitType == LimitType.SCROLL || config.limitType == LimitType.BOTH || isTargetSocial) &&
                config.scrollLimit > 0 && stats.scrollCount >= config.scrollLimit

        val timeLimitSeconds = config.timeLimitInMinutes * 60L
        val isTimeLimitReached = (config.limitType == LimitType.TIME || config.limitType == LimitType.BOTH || isTargetSocial) &&
                config.timeLimitInMinutes > 0 && stats.timeSpentInSeconds >= timeLimitSeconds

        val notifsEnabled = focusRepository.isNotificationsEnabledFlow.first()

        if (notifsEnabled) {
            val breachKey = "${config.packageName}-$dateString-breach"
            if ((isScrollLimitReached || isTimeLimitReached) && !notifiedBreaches.contains(breachKey)) {
                notifiedBreaches.add(breachKey)
                val reason = if (isScrollLimitReached) {
                    "Daily limit of ${config.scrollLimit} scrolls reached."
                } else {
                    "Daily limit of ${config.timeLimitInMinutes} minutes reached."
                }
                NotificationHelper.sendNotification(
                    applicationContext,
                    "Limit Reached: ${config.appName}",
                    reason
                )
            } else if (!isScrollLimitReached && !isTimeLimitReached) {
                // Check 80% nudge
                val nudgesEnabled = focusRepository.isNudgesEnabledFlow.first()
                if (nudgesEnabled) {
                    val isScrollNudge = (config.limitType == LimitType.SCROLL || config.limitType == LimitType.BOTH) &&
                            config.scrollLimit > 0 && stats.scrollCount >= (config.scrollLimit * 0.8)
                    val isTimeNudge = (config.limitType == LimitType.TIME || config.limitType == LimitType.BOTH) &&
                            config.timeLimitInMinutes > 0 && stats.timeSpentInSeconds >= (timeLimitSeconds * 0.8)

                    if (isScrollNudge || isTimeNudge) {
                        val nudgeKey = "${config.packageName}-$dateString-nudge"
                        if (!notifiedBreaches.contains(nudgeKey)) {
                            notifiedBreaches.add(nudgeKey)
                            NotificationHelper.sendNotification(
                                applicationContext,
                                "Approaching Limit: ${config.appName}",
                                "You have used 80% of your daily focus limit for ${config.appName}."
                            )
                        }
                    }
                }
            }

            // Weekly Mindfulness Digest check (Trigger on Sunday or when initialized)
            val digestEnabled = focusRepository.isWeeklyDigestEnabledFlow.first()
            if (digestEnabled) {
                val cal = Calendar.getInstance()
                val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
                if (isSunday) {
                    val digestKey = "weekly-digest-$dateString"
                    if (!notifiedBreaches.contains(digestKey)) {
                        notifiedBreaches.add(digestKey)
                        NotificationHelper.sendNotification(
                            applicationContext,
                            "Weekly Mindfulness Digest",
                            "Your weekly summary report is ready! View your restful progress in the app."
                        )
                    }
                }
            }

            // Check motivational notification when scrolling activity decreases
            focusRepository.checkAndSendMotivationalNotification(forced = false)
        }

        // Hard Stop is strictly enforced for all limit breaches

        // 1. Scroll Count breach evaluation
        if (isScrollLimitReached) {
            withContext(Dispatchers.Main) {
                overlayManager.showOverlay(
                    appName = config.appName,
                    limitReason = "Daily Limit: ${config.scrollLimit} scroll gestures reached.",
                    packageName = config.packageName,
                    onDismiss = {
                        stopTimer()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                )
            }
            return true
        }

        // 2. Active Screen Time breach evaluation
        if (isTimeLimitReached) {
            withContext(Dispatchers.Main) {
                overlayManager.showOverlay(
                    appName = config.appName,
                    limitReason = "Daily Limit: ${config.timeLimitInMinutes} minutes reached.",
                    packageName = config.packageName,
                    onDismiss = {
                        stopTimer()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                )
            }
            return true
        }

        return false
    }

    private suspend fun refreshTrackingPill(config: AppConfigEntity, dateString: String) {
        if (overlayManager.isOverlayShowing()) return
        val currentPkg = activePackage
        if (currentPkg == null || currentPkg != config.packageName || isHomeOrLauncher(currentPkg) || currentPkg == "com.android.systemui") {
            withContext(Dispatchers.Main) {
                overlayManager.dismissTrackingPill()
            }
            return
        }
        var stats = focusRepository.getStatsForAppSync(dateString, config.packageName)
        if (stats == null) {
            focusRepository.provisionStatsForAppIfNeeded(dateString, config.packageName)
            stats = focusRepository.getStatsForAppSync(dateString, config.packageName) ?: return
        }

        val now = System.currentTimeMillis()
        val isRecentScrollUp = (now - lastScrollUpTimestamp) < scrollUpReactionDurationMs

        withContext(Dispatchers.Main) {
            overlayManager.showTrackingPill(
                scrollCount = stats.scrollCount,
                scrollLimit = config.scrollLimit,
                timeSeconds = stats.timeSpentInSeconds.toInt(),
                timeLimitMinutes = config.timeLimitInMinutes,
                limitType = config.limitType,
                isRecentScrollUp = isRecentScrollUp,
                packageName = config.packageName,
                onSettingsClick = {
                    try {
                        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        if (launchIntent != null) {
                            startActivity(launchIntent)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            )
        }
    }

    private fun getCurrentDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    override fun onInterrupt() {
        dismissJob?.cancel()
        stopTimer()
        overlayManager.dismissOverlay()
        overlayManager.dismissTrackingPill()
    }

    override fun onDestroy() {
        super.onDestroy()
        dismissJob?.cancel()
        stopTimer()
        overlayManager.dismissOverlay()
        overlayManager.dismissTrackingPill()
        serviceScope.cancel()
    }
}