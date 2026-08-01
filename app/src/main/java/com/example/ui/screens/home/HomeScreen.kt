package com.example.ui.screens.home

import android.text.format.DateUtils
import com.example.data.local.entities.LimitType
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.CircularProgressBar
import com.example.viewmodel.FocusViewModel
import java.util.*

@Composable
fun HomeScreen(
    viewModel: FocusViewModel,
    onNavigateToApps: () -> Unit,
    onNavigateToInsights: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val monitoredConfigs by viewModel.monitoredConfigs.collectAsState()
    val currentDateStats by viewModel.currentDateStats.collectAsState()
    val topOffenders by viewModel.topOffenders.collectAsState()

    // 1. Calculate focus score percentage efficiently
    val statsMap = remember(currentDateStats) { currentDateStats.associateBy { it.packageName } }
    
    val (totalLimit, totalScrolls) = remember(monitoredConfigs, statsMap) {
        var limit = 0
        var scrolls = 0
        for (config in monitoredConfigs) {
            if (config.limitType == LimitType.SCROLL || config.limitType == LimitType.BOTH) {
                limit += config.scrollLimit
                val stat = statsMap[config.packageName]
                scrolls += stat?.scrollCount ?: 0
            }
        }
        limit to scrolls
    }

    val adherencePercent = remember(totalLimit, totalScrolls) {
        if (totalLimit > 0) {
            (1f - (totalScrolls.toFloat() / totalLimit)).coerceIn(0f, 1f)
        } else {
            1f
        }
    }

    // 2. Fetch daily cyclic minimalism quote efficiently
    val inspirationalQuote = remember {
        val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        DigitalMinimalismQuotes[dayOfYear % DigitalMinimalismQuotes.size]
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App header with status indicator (pulse)
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Serene Focus",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.02).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "MINDFUL PRESENCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = Color(0xFF818CF8) // indigo-400
                    )
                }
            }
        }

        // Circular focus score card (styled with rounded-[32px])
        item(key = "focus_score_card") {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(32.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(32.dp))
                    .clickable { onNavigateToInsights() }
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressBar(
                            progress = adherencePercent,
                            centerTitle = "${(adherencePercent * 100).toInt()}",
                            centerSubtitle = "Focus Score",
                            modifier = Modifier.fillMaxSize(),
                            strokeWidth = 32f, // matching the professional custom stroke width
                            activeColor = MaterialTheme.colorScheme.primary,
                            inactiveColor = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Daily Scroll Adherence",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (totalLimit > 0) {
                            "${totalScrolls} scrolls recorded today"
                        } else {
                            "Welcome. Start tracking apps to gauge progress."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "TOTAL SCROLLS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format("%,d", totalScrolls),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        VerticalDivider(modifier = Modifier.height(28.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "CEILING BUDGET",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (totalLimit > 0) String.format("%,d", totalLimit) else "N/A",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // "Manage App Budgets" navigation button
                    Button(
                        onClick = onNavigateToApps,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Text(
                            text = "Manage App Budgets",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Daily Reflection Card (styled exactly as a premium card with top-right glowing circle)
        item(key = "daily_reflection") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF1E1B4B)) // bg-indigo-900
            ) {
                // Glowing absolute decorative background circle
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .offset(x = 280.dp, y = (-20).dp)
                        .clip(CircleShape)
                        .background(Color(0xFF312E81).copy(alpha = 0.5f)) // bg-indigo-800
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "DAILY REFLECTION",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp
                        ),
                        color = Color(0xFFA5B4FC) // text-indigo-300
                    )

                    Text(
                        text = "\"$inspirationalQuote\"",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Normal,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = Color(0xFFF8FAFC), // slate-50 / indigo-50
                            lineHeight = 22.sp
                        )
                    )

                    Text(
                        text = "— Cal Newport",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFC7D2FE) // text-indigo-200
                    )
                }
            }
        }

        // Active Monitoring Heading
        item(key = "active_monitoring_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Monitoring",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "View All",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.clickable { onNavigateToApps() }
                )
            }
        }

        // List of top offenders
        if (monitoredConfigs.isEmpty()) {
            item(key = "empty_monitored") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(32.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "🌸",
                            fontSize = 32.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Serenity Active",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Toggle monitoring flags inside 'Apps' to track high-scroll platforms.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else if (topOffenders.isEmpty()) {
            item(key = "empty_top_offenders") {
                Text(
                    "No usage counters tracked yet for today.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(
                items = topOffenders,
                key = { it.first.packageName },
                contentType = { "top_offender" }
            ) { (config, stat, ratio) ->
                val initialLetter = config.appName.take(1).uppercase()
                
                // Smooth interpolation for progress bars optimized for mid/low-end devices
                val animatedProgress by animateFloatAsState(
                    targetValue = ratio.toFloat().coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 300, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    label = "Progress for ${config.packageName}"
                )

                // Pastel colors for a clean layout
                val (avatarBg, avatarText) = when (initialLetter.firstOrNull() ?: 'A') {
                    in 'A'..'G' -> Color(0xFFFFEDD5) to Color(0xFFEA580C) // orange
                    in 'H'..'N' -> Color(0xFFE0F2FE) to Color(0xFF0284C7) // sky
                    in 'O'..'T' -> Color(0xFFEEF2F6) to Color(0xFF4338CA) // indigo/blue
                    else -> Color(0xFFD1FAE5) to Color(0xFF059669) // emerald / green
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(avatarBg, shape = RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initialLetter,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                color = avatarText
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = config.appName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val statLabel = when (config.limitType) {
                                    LimitType.TIME -> {
                                        val m = stat.timeSpentInSeconds / 60
                                        val s = stat.timeSpentInSeconds % 60
                                        val timeStr = if (stat.timeSpentInSeconds < 60) "${s}s" else "${m}m"
                                        "$timeStr / ${config.timeLimitInMinutes}m"
                                    }
                                    LimitType.BOTH -> {
                                        val m = stat.timeSpentInSeconds / 60
                                        "${stat.scrollCount}/${config.scrollLimit} • ${m}m/${config.timeLimitInMinutes}m"
                                    }
                                    else -> { // LimitType.SCROLL
                                        "${stat.scrollCount} / ${config.scrollLimit}"
                                    }
                                }
                                Text(
                                    text = statLabel,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = if (ratio >= 0.9) Color(0xFFEF4444) else MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}
