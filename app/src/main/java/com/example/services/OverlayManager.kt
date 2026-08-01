package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import coil.ImageLoader
import coil.imageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.R
import com.example.data.local.entities.LimitType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.lerp as lerpOffset
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

class OverlayManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: ComposeView? = null
    private var overlayLifecycleOwner: MyLifecycleOwner? = null

    private var pillView: ComposeView? = null
    private var pillLifecycleOwner: MyLifecycleOwner? = null

    var targetPackageName: String? = null
        private set

    @Volatile
    var currentForegroundPackage: String? = null
        private set

    @Volatile
    private var monitoredPackages: Set<String>? = null

    @Volatile
    private var specificTrackedPackages: Set<String>? = null

    @Volatile
    private var timeOnlyPackages: Set<String>? = null

    /**
     * Sets monitored applications from repository.
     */
    fun setMonitoredApplications(packageNames: Collection<String>?) {
        monitoredPackages = if (packageNames.isNullOrEmpty()) null else HashSet(packageNames)
        currentForegroundPackage?.let { pkg ->
            if (!isPackageAllowedForTracker(pkg)) {
                dismissOverlay()
                dismissTrackingPill()
            }
        }
    }

    /**
     * Sets specific applications allowed to show the tracking overlay.
     * Pass null or empty collection to allow all monitored applications.
     */
    fun setSpecificTrackedApplications(packageNames: Collection<String>?) {
        specificTrackedPackages = if (packageNames.isNullOrEmpty()) null else HashSet(packageNames)
        // If current active app is not allowed, dismiss the pill
        currentForegroundPackage?.let { pkg ->
            if (!isPackageAllowedForTracker(pkg)) {
                dismissOverlay()
                dismissTrackingPill()
            }
        }
    }

    /**
     * Sets specific applications that should display time tracker only in the pill overlay.
     */
    fun setTimeOnlyApplications(packageNames: Collection<String>?) {
        timeOnlyPackages = if (packageNames.isNullOrEmpty()) null else HashSet(packageNames)
    }

    /**
     * Checks if a given package is allowed to show the floating tracker pill.
     */
    fun isPackageAllowedForTracker(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        val lower = packageName.lowercase()
        if (lower.contains("launcher") || 
            lower.contains("home") || 
            packageName == "com.google.android.googlequicksearchbox" ||
            packageName == "com.android.launcher3" ||
            packageName == "com.google.android.apps.nexuslauncher" ||
            packageName == "com.miui.home" ||
            packageName == "com.mi.android.globallauncher" ||
            packageName == "com.sec.android.app.launcher" ||
            packageName == "com.huawei.android.launcher" ||
            packageName == "com.oppo.launcher" ||
            packageName == "com.oneplus.launcher" ||
            packageName == "com.nothing.launcher" ||
            packageName == "com.android.systemui" ||
            packageName == "android") {
            return false
        }
        val monitored = monitoredPackages
        if (monitored != null && !monitored.contains(packageName)) {
            return false
        }
        val allowed = specificTrackedPackages
        if (allowed != null && !allowed.contains(packageName)) {
            return false
        }
        return true
    }

    /**
     * Checks if a given package is set to show time tracking only.
     */
    fun isTimeOnlyForPackage(packageName: String?): Boolean {
        val timeOnly = timeOnlyPackages ?: return false
        if (packageName == null) return false
        return timeOnly.contains(packageName)
    }

    fun isPillShowing(): Boolean {
        return pillView != null && pillView?.isAttachedToWindow == true
    }

    fun isOverlayShowing(): Boolean {
        return overlayView != null && overlayView?.isAttachedToWindow == true
    }

    fun onPackageChanged(newPackageName: String) {
        if (newPackageName.isBlank()) return
        currentForegroundPackage = newPackageName

        if (!isPackageAllowedForTracker(newPackageName)) {
            dismissOverlay()
            dismissTrackingPill()
            return
        }

        val currentTarget = targetPackageName
        if (currentTarget != null && currentTarget != newPackageName) {
            dismissOverlay()
            dismissTrackingPill()
            targetPackageName = newPackageName
        }
    }

    fun showOverlay(appName: String, limitReason: String, packageName: String? = null, onDismiss: () -> Unit) {
        if (!Settings.canDrawOverlays(context)) return

        if (packageName != null) {
            targetPackageName = packageName
        }

        if (overlayView != null) {
            if (overlayView?.isAttachedToWindow == true) {
                return
            } else {
                dismissOverlay()
            }
        }

        dismissTrackingPill()

        val typeParam = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            typeParam,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.FILL
        }

        val composeView = ComposeView(context).apply {
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, _ ->
                keyCode == android.view.KeyEvent.KEYCODE_BACK
            }
            setContent {
                MaterialTheme {
                    MindfulOverlayContent(appName, limitReason, onReturnHome = {
                        onDismiss()
                        dismissOverlay()
                        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        try {
                            context.startActivity(homeIntent)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    })
                }
            }
        }

        val mockLifecycleOwner = MyLifecycleOwner()

        composeView.setViewTreeLifecycleOwner(mockLifecycleOwner)
        composeView.setViewTreeViewModelStoreOwner(mockLifecycleOwner)
        composeView.setViewTreeSavedStateRegistryOwner(mockLifecycleOwner)

        try {
            if (!Settings.canDrawOverlays(context)) {
                dismissOverlay()
                return
            }
            windowManager.addView(composeView, params)

            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            overlayView = composeView
            overlayLifecycleOwner = mockLifecycleOwner
        } catch (e: WindowManager.BadTokenException) {
            e.printStackTrace()
            dismissOverlay()
        } catch (e: SecurityException) {
            e.printStackTrace()
            dismissOverlay()
        } catch (e: Exception) {
            e.printStackTrace()
            dismissOverlay()
        }
    }

    fun dismissOverlay() {
        overlayView?.let { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            overlayView = null
        }
        overlayLifecycleOwner?.let { owner ->
            try {
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                owner.clear()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            overlayLifecycleOwner = null
        }
        if (!isPillShowing()) {
            targetPackageName = null
        }
    }

    private val pillScrollCountState = mutableIntStateOf(0)
    private val pillScrollLimitState = mutableIntStateOf(0)
    private val pillTimeSecondsState = mutableIntStateOf(0)
    private val pillTimeLimitMinutesState = mutableIntStateOf(0)
    private val pillLimitTypeState = mutableStateOf(LimitType.BOTH)
    private val pillIsRecentScrollUpState = mutableStateOf(false)
    private val pillBgStyleState = mutableStateOf("dark")
    private var pillOnSettingsClick: () -> Unit = {}

    fun setPillBgStyle(style: String) {
        pillBgStyleState.value = style
    }

    fun showTrackingPill(
        scrollCount: Int,
        scrollLimit: Int,
        timeSeconds: Int,
        timeLimitMinutes: Int,
        limitType: String = LimitType.BOTH,
        isRecentScrollUp: Boolean = false,
        packageName: String? = null,
        onSettingsClick: () -> Unit
    ) {
        if (!Settings.canDrawOverlays(context)) return

        val foregroundPkg = currentForegroundPackage
        val pkgToTrack = packageName ?: targetPackageName

        if (!isPackageAllowedForTracker(foregroundPkg) || !isPackageAllowedForTracker(pkgToTrack)) {
            dismissTrackingPill()
            return
        }

        if (packageName != null && foregroundPkg != null && foregroundPkg != packageName) {
            dismissTrackingPill()
            return
        }

        if (packageName != null) {
            targetPackageName = packageName
        }

        val effectiveLimitType = if (isTimeOnlyForPackage(pkgToTrack)) {
            LimitType.TIME
        } else {
            limitType
        }

        if (overlayView != null) {
            if (overlayView?.isAttachedToWindow == true) {
                dismissTrackingPill()
                return
            } else {
                dismissOverlay()
            }
        }

        pillOnSettingsClick = onSettingsClick

        if (pillView != null) {
            if (pillView?.isAttachedToWindow == true) {
                pillScrollCountState.intValue = scrollCount
                pillScrollLimitState.intValue = scrollLimit
                pillTimeSecondsState.intValue = timeSeconds
                pillTimeLimitMinutesState.intValue = timeLimitMinutes
                pillLimitTypeState.value = effectiveLimitType
                pillIsRecentScrollUpState.value = isRecentScrollUp
                return
            } else {
                dismissTrackingPill()
            }
        }

        pillScrollCountState.intValue = scrollCount
        pillScrollLimitState.intValue = scrollLimit
        pillTimeSecondsState.intValue = timeSeconds
        pillTimeLimitMinutesState.intValue = timeLimitMinutes
        pillLimitTypeState.value = effectiveLimitType
        pillIsRecentScrollUpState.value = isRecentScrollUp

        val typeParam = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val yOffsetPx = (56 * context.resources.displayMetrics.density).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            typeParam,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = yOffsetPx
        }

        val composeView = ComposeView(context).apply {
            setContent {
                MaterialTheme {
                    TrackingPillContent(
                        scrollCount = pillScrollCountState.intValue,
                        scrollLimit = pillScrollLimitState.intValue,
                        timeSeconds = pillTimeSecondsState.intValue,
                        timeLimitMinutes = pillTimeLimitMinutesState.intValue,
                        limitType = pillLimitTypeState.value,
                        isRecentScrollUp = pillIsRecentScrollUpState.value,
                        pillBgStyle = pillBgStyleState.value,
                        onSettingsClick = { pillOnSettingsClick() }
                    )
                }
            }
        }

        val mockLifecycleOwner = MyLifecycleOwner()

        composeView.setViewTreeLifecycleOwner(mockLifecycleOwner)
        composeView.setViewTreeViewModelStoreOwner(mockLifecycleOwner)
        composeView.setViewTreeSavedStateRegistryOwner(mockLifecycleOwner)

        try {
            if (!Settings.canDrawOverlays(context)) {
                dismissTrackingPill()
                return
            }
            windowManager.addView(composeView, params)

            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            mockLifecycleOwner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            pillView = composeView
            pillLifecycleOwner = mockLifecycleOwner
        } catch (e: WindowManager.BadTokenException) {
            e.printStackTrace()
            dismissTrackingPill()
        } catch (e: SecurityException) {
            e.printStackTrace()
            dismissTrackingPill()
        } catch (e: Exception) {
            e.printStackTrace()
            dismissTrackingPill()
        }
    }

    fun dismissTrackingPill() {
        pillView?.let { view ->
            try {
                if (view.isAttachedToWindow) {
                    windowManager.removeViewImmediate(view)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            pillView = null
        }
        pillLifecycleOwner?.let { owner ->
            try {
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                owner.lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                owner.clear()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            pillLifecycleOwner = null
        }
        if (!isOverlayShowing()) {
            targetPackageName = null
        }
    }
}

@Composable
fun TrackingPillContent(
    scrollCount: Int,
    scrollLimit: Int,
    timeSeconds: Int,
    timeLimitMinutes: Int,
    limitType: String,
    isRecentScrollUp: Boolean = false,
    pillBgStyle: String = "dark",
    onSettingsClick: () -> Unit
) {
    val usageRatio = when (limitType) {
        LimitType.SCROLL -> if (scrollLimit > 0) scrollCount.toFloat() / scrollLimit else 0f
        LimitType.TIME -> {
            val limitSec = timeLimitMinutes * 60f
            if (limitSec > 0) timeSeconds.toFloat() / limitSec else 0f
        }
        else -> { // BOTH
            val scrollRatio = if (scrollLimit > 0) scrollCount.toFloat() / scrollLimit else 0f
            val limitSec = timeLimitMinutes * 60f
            val timeRatio = if (limitSec > 0) timeSeconds.toFloat() / limitSec else 0f
            maxOf(scrollRatio, timeRatio)
        }
    }

    val proportion = (1f - usageRatio).coerceIn(0f, 1f)
    val rawDecayAmount = (1f - proportion).coerceIn(0f, 1f)

    val pillScale by animateFloatAsState(
        targetValue = if (isRecentScrollUp) 1.05f else 1.0f,
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "pillScale"
    )

    val (baseBg, endBg, baseText, endText, borderColor) = when (pillBgStyle.lowercase()) {
        "glass" -> Quintuple(
            Color(0xCC18181B), Color(0xE60A0A0C),
            Color(0xFFFFCC80), Color(0xFFCCCCCC),
            Color(0x66FFFFFF)
        )
        "amoled" -> Quintuple(
            Color(0xFF000000), Color(0xFF000000),
            Color(0xFFFFB74D), Color(0xFF9E9E9E),
            Color(0xFF222222)
        )
        "amber" -> Quintuple(
            Color(0xFF2C1E11), Color(0xFF181008),
            Color(0xFFFFD54F), Color(0xFFD7CCC8),
            Color(0xFF8D6E63)
        )
        "emerald" -> Quintuple(
            Color(0xFF0D231E), Color(0xFF061310),
            Color(0xFF80CBC4), Color(0xFFB2DFDB),
            Color(0xFF004D40)
        )
        "frost" -> Quintuple(
            Color(0xF0F0F2F5), Color(0xE0E0E0E0),
            Color(0xFF1A237E), Color(0xFF37474F),
            Color(0xFFB0BEC5)
        )
        else -> Quintuple( // "dark"
            Color(0xFF121212), Color(0xFF000000),
            Color(0xFFFFB74D), Color(0xFFA0A0AB),
            Color(0xFF333333)
        )
    }

    val pillBgColor = lerp(baseBg, endBg, rawDecayAmount)
    val textColor = lerp(baseText, endText, rawDecayAmount)

    Surface(
        color = pillBgColor,
        shape = RoundedCornerShape(percent = 50),
        shadowElevation = 4.dp,
        modifier = Modifier
            .wrapContentSize()
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
            }
            .border(1.dp, borderColor, RoundedCornerShape(percent = 50))
            .clickable(onClick = onSettingsClick)
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            val context = LocalContext.current
            val brainGifRes = when {
                usageRatio >= 1.0f -> R.drawable.brain_3
                usageRatio >= 0.5f -> R.drawable.brain_2
                else -> R.drawable.brain_1
            }

            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(brainGifRes)
                    .crossfade(false)
                    .build(),
                imageLoader = context.imageLoader,
                contentDescription = "Brain Status",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(38.dp)
            )

            Spacer(modifier = Modifier.width(12.dp))

            val displayText = when (limitType) {
                LimitType.TIME -> {
                    val m = timeSeconds / 60
                    val s = timeSeconds % 60
                    val timeStr = "%d:%02d".format(m, s)
                    if (timeLimitMinutes > 0) {
                        "$timeStr / ${timeLimitMinutes}m"
                    } else {
                        timeStr
                    }
                }
                LimitType.BOTH -> {
                    val m = timeSeconds / 60
                    val s = timeSeconds % 60
                    val timeStr = "%d:%02d".format(m, s)
                    val scrollPart = if (scrollLimit > 0) "$scrollCount/$scrollLimit" else "$scrollCount"
                    val timePart = if (timeLimitMinutes > 0) "$timeStr/${timeLimitMinutes}m" else timeStr
                    "$scrollPart • $timePart"
                }
                else -> { // LimitType.SCROLL
                    if (scrollLimit > 0) {
                        "$scrollCount / $scrollLimit"
                    } else {
                        "$scrollCount"
                    }
                }
            }

            Text(
                text = displayText,
                color = textColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp
            )
        }
    }
}

@Composable
fun MindfulOverlayContent(appName: String, limitReason: String, onReturnHome: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
    }

    val alphaAnim by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(350, easing = FastOutSlowInEasing),
        label = "mindfulAlpha"
    )

    val scaleAnim by animateFloatAsState(
        targetValue = if (visible) 1f else 0.92f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mindfulScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = alphaAnim * 0.95f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
            },
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .padding(16.dp)
                .graphicsLayer {
                    alpha = alphaAnim
                    scaleX = scaleAnim
                    scaleY = scaleAnim
                }
                .border(1.dp, Color(0xFF2B2B2B), shape = MaterialTheme.shapes.extraLarge),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF0D0D0D)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 36.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "SERENE FOCUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF80CBC4),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                val context = LocalContext.current
                val imageLoader = remember(context) {
                    ImageLoader.Builder(context)
                        .components {
                            if (Build.VERSION.SDK_INT >= 28) {
                                add(ImageDecoderDecoder.Factory())
                            } else {
                                add(GifDecoder.Factory())
                            }
                        }
                        .build()
                }

                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(R.drawable.brain_3)
                        .crossfade(true)
                        .build(),
                    imageLoader = imageLoader,
                    contentDescription = "Exhausted brain GIF",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(100.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "A Moment to Breathe",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "You've reached your designated limit for $appName ($limitReason).\n\nThis application has been closed and locked for today, and it will automatically reopen for use the next day.\n\nTake a deep breath and return to the world around you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC5C5D2),
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                Button(
                    onClick = onReturnHome,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF262626)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    Text(
                        text = "Return to Awareness",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

class MyLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    val lifecycleRegistry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = lifecycleRegistry

    private val mockViewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore = mockViewModelStore

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    init {
        savedStateRegistryController.performRestore(null)
    }
    override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry

    fun clear() {
        mockViewModelStore.clear()
    }
}

data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
