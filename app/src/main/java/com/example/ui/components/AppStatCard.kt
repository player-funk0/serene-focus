package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AvTimer
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entities.AppConfigEntity
import com.example.data.local.entities.DailyStatsEntity
import com.example.data.local.entities.LimitType
import kotlin.math.roundToInt

fun isTargetSocialApp(packageName: String, appName: String): Boolean {
    val pkg = packageName.lowercase()
    val name = appName.lowercase()
    return pkg.contains("tiktok") || pkg.contains("musically") || pkg.contains("trill") ||
           pkg.contains("instagram") || pkg.contains("youtube") ||
           name.contains("tiktok") || name.contains("instagram") || name.contains("youtube")
}

fun isLimitReachedToday(config: AppConfigEntity, stats: DailyStatsEntity?): Boolean {
    if (stats == null) return false
    val scrollLimitReached = config.scrollLimit > 0 && stats.scrollCount >= config.scrollLimit
    val timeLimitSeconds = config.timeLimitInMinutes * 60L
    val timeLimitReached = config.timeLimitInMinutes > 0 && stats.timeSpentInSeconds >= timeLimitSeconds
    return scrollLimitReached || timeLimitReached
}

@Composable
fun AppStatCard(
    appConfig: AppConfigEntity,
    dailyStats: DailyStatsEntity?,
    onSaveLimits: (scrollLimit: Int, timeLimit: Int, limitType: String, isHardStopEnabled: Boolean, isDailyResetEnabled: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local interactive states initialized to actual config values
    var scrollSliderValue by remember(appConfig) { mutableFloatStateOf(appConfig.scrollLimit.toFloat()) }
    var timeSliderValue by remember(appConfig) { mutableFloatStateOf(appConfig.timeLimitInMinutes.toFloat()) }
    var selectedLimitType by remember(appConfig) { mutableStateOf(appConfig.limitType) }
    
    // Switch states
    var hardStopEnabled by remember(appConfig) { mutableStateOf(true) }
    var dailyResetEnabled by remember(appConfig) { mutableStateOf(appConfig.isDailyResetEnabled) }

    val actualScrolls = dailyStats?.scrollCount ?: 0
    val actualTimeSeconds = dailyStats?.timeSpentInSeconds ?: 0L
    val actualTimeMins = (actualTimeSeconds / 60).toInt()

    val isTargetSocial = remember(appConfig.packageName, appConfig.appName) {
        isTargetSocialApp(appConfig.packageName, appConfig.appName)
    }
    val isLimitReached = remember(appConfig, dailyStats) {
        isLimitReachedToday(appConfig, dailyStats)
    }
    val isExtensionLocked = isTargetSocial && isLimitReached

    // Aggregate progress evaluation
    val scrollRatio = if (scrollSliderValue > 0) actualScrolls / scrollSliderValue else 0f
    val timeRatio = if (timeSliderValue > 0) actualTimeMins / timeSliderValue else 0f
    val maxProgressRatio = when (selectedLimitType) {
        LimitType.SCROLL -> scrollRatio
        LimitType.TIME -> timeRatio
        else -> maxOf(scrollRatio, timeRatio)
    }
    val percentageUsed = (maxProgressRatio * 100).roundToInt().coerceIn(0, 100)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surface)
            .animateContentSize(
                animationSpec = tween(
                    durationMillis = 200,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Warning banner when limit reached for target social apps
        if (isExtensionLocked) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFB74D)),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFFE65100),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Daily Limit Reached Today 🔒",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100)
                        )
                        Text(
                            text = "Limits for ${appConfig.appName} cannot be extended or lifted once reached for today. Resetting automatically at midnight.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFBF360C)
                        )
                    }
                }
            }
        }
        // App Header Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = appConfig.appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = appConfig.appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val statusSubtitle = when (selectedLimitType) {
                    LimitType.TIME -> "${actualTimeMins}m / ${timeSliderValue.roundToInt()}m used"
                    LimitType.BOTH -> "$actualScrolls / ${scrollSliderValue.roundToInt()} scrolls • ${actualTimeMins}m / ${timeSliderValue.roundToInt()}m"
                    else -> "$actualScrolls / ${scrollSliderValue.roundToInt()} scrolls used"
                }
                Text(
                    text = statusSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Limit Mode Selector
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LIMIT TYPE",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val types = listOf(
                        LimitType.SCROLL to "Scroll",
                        LimitType.TIME to "Time",
                        LimitType.BOTH to "Both"
                    )
                    types.forEach { (typeKey, label) ->
                        val isSelected = selectedLimitType == typeKey
                        val animBgColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
                            animationSpec = tween(durationMillis = 220),
                            label = "limitTypeBg"
                        )
                        val animTextColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(durationMillis = 220),
                            label = "limitTypeText"
                        )
                        val animBorderColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                            animationSpec = tween(durationMillis = 220),
                            label = "limitTypeBorder"
                        )
                        Surface(
                            onClick = { selectedLimitType = typeKey },
                            shape = MaterialTheme.shapes.medium,
                            color = animBgColor,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                animBorderColor
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = label,
                                color = animTextColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Scroll Limit Slider Section
                if (selectedLimitType == LimitType.SCROLL || selectedLimitType == LimitType.BOTH) {
                    Text(
                        text = "DAILY SCROLL LIMIT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = scrollSliderValue.roundToInt().toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "scrolls",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Slider(
                        value = scrollSliderValue,
                        onValueChange = { newValue ->
                            if (isExtensionLocked && newValue > appConfig.scrollLimit.toFloat()) {
                                scrollSliderValue = appConfig.scrollLimit.toFloat()
                            } else {
                                scrollSliderValue = newValue
                            }
                        },
                        valueRange = 50f..1000f,
                        steps = 19, // steps of 50
                        colors = SliderDefaults.colors(
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                            thumbColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("50", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("200", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("500", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("1000", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    if (selectedLimitType == LimitType.BOTH) {
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }

                // Time Limit Slider Section
                if (selectedLimitType == LimitType.TIME || selectedLimitType == LimitType.BOTH) {
                    Text(
                        text = "DAILY TIME LIMIT",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = timeSliderValue.roundToInt().toString(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 42.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "min",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Slider(
                        value = timeSliderValue,
                        onValueChange = { newValue ->
                            if (isExtensionLocked && newValue > appConfig.timeLimitInMinutes.toFloat()) {
                                timeSliderValue = appConfig.timeLimitInMinutes.toFloat()
                            } else {
                                timeSliderValue = newValue
                            }
                        },
                        valueRange = 5f..180f,
                        steps = 34, // steps of 5 min
                        colors = SliderDefaults.colors(
                            activeTrackColor = MaterialTheme.colorScheme.secondary,
                            thumbColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("5m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("30m", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("1h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("3h", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = when (selectedLimitType) {
                        LimitType.SCROLL -> "We will notify and block this application once you exceed your scroll limit."
                        LimitType.TIME -> "We will notify and block this application once you exceed your time limit."
                        else -> "We will notify and block this application once you exceed either your scroll or time limit."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Hard Stop (Permanently Enforced)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Hard Stop Enforced",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Hard Stop Enforced", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Closes app instantly when limit is reached", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = "Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Toggle: Daily Reset
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Daily Reset",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("Daily Reset", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text("Refreshes at midnight cleanly", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Switch(
                    checked = dailyResetEnabled,
                    onCheckedChange = { dailyResetEnabled = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Inner circular display showing live progress
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(modifier = Modifier.size(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressBar(
                        progress = maxProgressRatio,
                        centerTitle = "$percentageUsed%",
                        centerSubtitle = "USED",
                        modifier = Modifier.fillMaxSize(),
                        strokeWidth = 16f,
                        activeColor = MaterialTheme.colorScheme.secondary,
                        inactiveColor = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "You've spent $actualTimeMins mins and completed $actualScrolls scrolls on ${appConfig.appName} today.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 22.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Save boundaries action
        Button(
            onClick = {
                onSaveLimits(
                    scrollSliderValue.roundToInt(),
                    timeSliderValue.roundToInt(),
                    selectedLimitType,
                    hardStopEnabled,
                    dailyResetEnabled
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "Save limits")
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "Apply Limit Settings",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
