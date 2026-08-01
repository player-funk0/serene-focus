package com.example.ui.screens.settings
 
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import com.example.data.local.entities.AppConfigEntity
import com.example.data.local.entities.DailyStatsEntity
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.text.SimpleDateFormat
import com.example.viewmodel.DayHabitData
import com.example.viewmodel.FocusViewModel
import com.example.viewmodel.WeeklyScrollTrend
import com.example.services.TrackingPillContent

@Composable
fun SettingsScreen(
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notificationsEnabled by viewModel.isNotificationsEnabled.collectAsState()
    val nudgesEnabled by viewModel.isNudgesEnabled.collectAsState()
    val weeklyDigestEnabled by viewModel.isWeeklyDigestEnabled.collectAsState()
    val motivationalNotifsEnabled by viewModel.isMotivationalNotifsEnabled.collectAsState()
    val selectedThemeState by viewModel.selectedTheme.collectAsState()
    val pillBgStyleState by viewModel.pillBgStyle.collectAsState()
    val insightsState by viewModel.focusInsightsState.collectAsState()
    val allDailyStats by viewModel.allDailyStats.collectAsState()
    val monitoredConfigs by viewModel.monitoredConfigs.collectAsState()

    var showNotificationDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showMonthlyScheduleDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Broad Header Section
        item {
            Column {
                Text(
                    text = "Your Focus Insights",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))

                val headerMessage = when {
                    insightsState.improvementPercent > 0 -> "This week, your digital mindfulness has improved by ${insightsState.improvementPercent}% compared to last. Keep it up."
                    insightsState.improvementPercent < 0 -> "Your scrolling activity increased by ${-insightsState.improvementPercent}% compared to last week. Take a breath and reset."
                    else -> "Your digital mindfulness tracking is active. Real-time stats update as you focus."
                }

                Text(
                    text = headerMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        // Custom Bar Chart Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Weekly Scroll Habits",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Average: ${insightsState.dailyAverageFormatted}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary, shape = CircleShape)
                                .clickable { showMonthlyScheduleDialog = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = "Calendar Icon",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // Draw weekly habit bars
                    WeeklyHabitBars(habits = insightsState.weekHabits)
                }
            }
        }

        // Numerical Peak metrics block - Session Peak and Mindfulness Score (Side-by-side)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Session Peak
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Session Peak Icon",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Session Peak",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = insightsState.sessionPeakFormatted,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Mindfulness Score
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Icon(
                            imageVector = Icons.Default.Eco,
                            contentDescription = "Mindfulness Score Icon",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Mindfulness Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${insightsState.mindfulnessScore}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Section Title
        item {
            Text(
                text = "Preferences & Account",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
            )
        }

        // Item: Battery Saver & Background Execution (No Restrictions)
        item {
            val isBatteryOptUnrestricted = remember { mutableStateOf(viewModel.checkBatteryOptimizationPermission(context)) }

            DisposableEffect(Unit) {
                isBatteryOptUnrestricted.value = viewModel.checkBatteryOptimizationPermission(context)
                onDispose { }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable {
                            viewModel.requestBatteryOptimization(context)
                            isBatteryOptUnrestricted.value = viewModel.checkBatteryOptimizationPermission(context)
                        }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                if (isBatteryOptUnrestricted.value) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BatteryFull,
                            contentDescription = "Battery Saver",
                            tint = if (isBatteryOptUnrestricted.value) Color(0xFF10B981) else Color(0xFFF59E0B)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Battery Saver: No Restrictions",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (isBatteryOptUnrestricted.value)
                                "No restrictions • App won't be killed in background"
                            else
                                "Tap to enable 'No restrictions' for continuous scroll tracking",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBatteryOptUnrestricted.value) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Navigate icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Item: Auto-Start Permission
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable {
                            viewModel.openAutoStartSettings(context)
                        }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFFEFF6FF), shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Autorenew,
                            contentDescription = "Auto-Start Settings",
                            tint = Color(0xFF3B82F6)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Auto-Start Permission",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Reason: For automatically start after reboot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Navigate icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Item: Notification Preferences
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable { showNotificationDialog = true }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Notification Preferences",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (notificationsEnabled) "Gentle nudges and weekly reports active" else "Notifications disabled",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Navigate icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Item: Theme Selector
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (selectedThemeState) {
                                    "light" -> Icons.Default.LightMode
                                    "dark" -> Icons.Default.DarkMode
                                    else -> Icons.Default.Settings
                                },
                                contentDescription = "Theme Icon",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "App Theme Mode",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                when (selectedThemeState) {
                                    "light" -> "Force elegant light mode style"
                                    "dark" -> "Deep high-contrast dark theme mode"
                                    else -> "Automatically sync with system theme"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(
                            Triple("system", "System", Icons.Default.Settings),
                            Triple("light", "Light", Icons.Default.LightMode),
                            Triple("dark", "Dark", Icons.Default.DarkMode)
                        ).forEach { (id, label, icon) ->
                            val isSelected = selectedThemeState == id
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.updateSelectedTheme(id) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            }
        }

        // Item: Tracker Overlay Pill Background Customization
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = "Pill Style",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Tracker Overlay Background",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Customize floating pill theme, transparency & style",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Real-Time Live Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B1C22))
                            .padding(vertical = 20.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "LIVE PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TrackingPillContent(
                                scrollCount = 0,
                                scrollLimit = 500,
                                timeSeconds = 0,
                                timeLimitMinutes = 30,
                                limitType = com.example.data.local.entities.LimitType.SCROLL,
                                isRecentScrollUp = false,
                                pillBgStyle = pillBgStyleState,
                                onSettingsClick = {}
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Style Options Grid
                    val styles = listOf(
                        Triple("dark", "Dark Obsidian", "Classic dark pill with contrast text"),
                        Triple("glass", "Glassmorphic", "Semi-transparent modern overlay"),
                        Triple("amoled", "Deep AMOLED", "Pitch black for OLED screens"),
                        Triple("amber", "Warm Amber", "Sunset gold & warm copper glow"),
                        Triple("emerald", "Serene Mint", "Emerald green & calming mint"),
                        Triple("frost", "Light Frost", "Clean high-contrast light theme")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        styles.chunked(2).forEach { rowStyles ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowStyles.forEach { (id, label, desc) ->
                                    val isSelected = pillBgStyleState == id
                                    val cardBgColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        animationSpec = tween(durationMillis = 220),
                                        label = "pillStyleCardBg"
                                    )
                                    val cardBorderColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        animationSpec = tween(durationMillis = 220),
                                        label = "pillStyleCardBorder"
                                    )
                                    Surface(
                                        onClick = { viewModel.updatePillBgStyle(id) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = cardBgColor,
                                        border = androidx.compose.foundation.BorderStroke(2.dp, cardBorderColor),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Selected",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                                if (rowStyles.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Item: Export Data
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable { showExportDialog = true }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Export icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Export Data",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Download your insights (CSV/JSON)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Navigate icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Item: About Serene Focus
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable { showAboutDialog = true }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "About icon",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "About Serene Focus",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "v${com.example.BuildConfig.VERSION_NAME} • Built for tranquility",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Navigate icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Item: Company & Partner (Obrynex)
        item {
            val context = LocalContext.current
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://web.obrynex.workers.dev"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                // Graceful fallback
                            }
                        }
                        .padding(16.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFFECFDF5), shape = CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Website icon",
                            tint = Color(0xFF10B981)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Obrynex",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "web.obrynex.workers.dev",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF10B981)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open Website Link icon",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Clear focus data / master reset link (Red accent styling)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .clickable { showResetDialog = true },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.HighlightOff,
                    contentDescription = "Purge data",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Purge All Focus Data",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Notification Preferences Dialog
    if (showNotificationDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text("Notification Preferences", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Master Notifications", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text("Enable or disable all app notifications", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { viewModel.toggleNotifications(it) }
                        )
                    }
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Limit Nudges", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text("Alert when approaching scroll or time limits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notificationsEnabled && nudgesEnabled,
                            enabled = notificationsEnabled,
                            onCheckedChange = { viewModel.toggleNudges(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Weekly Mindfulness Digest", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text("Summary reports sent every Sunday evening", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notificationsEnabled && weeklyDigestEnabled,
                            enabled = notificationsEnabled,
                            onCheckedChange = { viewModel.toggleWeeklyDigest(it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Motivational Scroll Progress", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            Text("Praise when today's scrolling is lower than yesterday's", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = notificationsEnabled && motivationalNotifsEnabled,
                            enabled = notificationsEnabled,
                            onCheckedChange = { viewModel.toggleMotivationalNotifs(it) }
                        )
                    }
                    HorizontalDivider(color = Color(0xFFEEEEEE))
                    OutlinedButton(
                        onClick = {
                            viewModel.triggerMotivationalNotification(forced = true)
                        },
                        enabled = notificationsEnabled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Test Motivational Notification")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationDialog = false }) {
                    Text("Done", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Export Data Dialog
    if (showExportDialog) {
        val context = LocalContext.current
        val monitoredConfigs by viewModel.monitoredConfigs.collectAsState()
        val statsList by viewModel.currentDateStats.collectAsState()
        var showPreview by remember { mutableStateOf(false) }
        var previewType by remember { mutableStateOf("CSV") }

        fun copyDataToClipboard(label: String, text: String) {
            try {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText(label, text)
                clipboard.setPrimaryClip(clip)
                android.widget.Toast.makeText(context, "$label copied to clipboard!", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Failed to copy: ${e.localizedMessage}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        fun shareDataText(title: String, text: String) {
            // Always copy to clipboard first as a guaranteed fallback!
            copyDataToClipboard(title, text)
            try {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_TEXT, text)
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    type = "text/plain"
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooserIntent = Intent.createChooser(sendIntent, title).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooserIntent)
            } catch (e: Exception) {
                // Clipboard already holds the text!
            }
        }

        fun shareExportFile(fileName: String, content: String, mimeType: String) {
            try {
                val exportDir = File(context.cacheDir, "exports")
                if (!exportDir.exists()) exportDir.mkdirs()
                val file = File(exportDir, fileName)
                file.writeText(content)

                val fileUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    putExtra(Intent.EXTRA_STREAM, fileUri)
                    putExtra(Intent.EXTRA_SUBJECT, "Serene Focus Export - $fileName")
                    type = mimeType
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }

                val chooserIntent = Intent.createChooser(sendIntent, "Share $fileName").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooserIntent)
            } catch (e: Exception) {
                // Fallback to text sharing if file creation fails
                shareDataText(fileName, content)
            }
        }

        fun formatDuration(totalSeconds: Long): String {
            if (totalSeconds <= 0) return "0s"
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return when {
                hours > 0 -> String.format(Locale.getDefault(), "%dh %02dm %02ds", hours, minutes, seconds)
                minutes > 0 -> String.format(Locale.getDefault(), "%dm %02ds", minutes, seconds)
                else -> "${seconds}s"
            }
        }

        fun escapeCsv(text: String): String {
            val clean = text.replace("\"", "\"\"")
            return if (clean.contains(",") || clean.contains("\"") || clean.contains("\n")) "\"$clean\"" else clean
        }

        fun escapeJson(text: String): String {
            return text.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
        }

        val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
        val configMap = remember(monitoredConfigs) { monitoredConfigs.associateBy { it.packageName } }

        // Structured export items
        val exportRecords = remember(allDailyStats, monitoredConfigs, statsList) {
            val records = mutableListOf<ExportRecord>()
            val exportedKeys = mutableSetOf<String>()

            allDailyStats.forEach { stat ->
                val config = configMap[stat.packageName]
                val appName = config?.appName ?: stat.packageName.split(".").last().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                val scrollLimit = config?.scrollLimit ?: 0
                val timeLimitMin = config?.timeLimitInMinutes ?: 0
                val limitType = config?.limitType ?: "SCROLL_COUNT"

                records.add(
                    ExportRecord(
                        date = stat.dateString,
                        packageName = stat.packageName,
                        appName = appName,
                        scrollCount = stat.scrollCount,
                        timeSpentSeconds = stat.timeSpentInSeconds,
                        timeSpentFormatted = formatDuration(stat.timeSpentInSeconds),
                        scrollLimit = scrollLimit,
                        timeLimitMinutes = timeLimitMin,
                        limitType = limitType
                    )
                )
                exportedKeys.add("${stat.dateString}_${stat.packageName}")
            }

            monitoredConfigs.forEach { config ->
                val key = "${todayStr}_${config.packageName}"
                if (!exportedKeys.contains(key)) {
                    val stat = statsList.find { it.packageName == config.packageName }
                    val count = stat?.scrollCount ?: 0
                    val timeSec = stat?.timeSpentInSeconds ?: 0
                    records.add(
                        ExportRecord(
                            date = todayStr,
                            packageName = config.packageName,
                            appName = config.appName,
                            scrollCount = count,
                            timeSpentSeconds = timeSec,
                            timeSpentFormatted = formatDuration(timeSec),
                            scrollLimit = config.scrollLimit,
                            timeLimitMinutes = config.timeLimitInMinutes,
                            limitType = config.limitType
                        )
                    )
                }
            }
            records.sortedWith(compareByDescending<ExportRecord> { it.date }.thenBy { it.appName })
        }

        val csvData = remember(exportRecords) {
            buildString {
                appendLine("Date,App Name,Package Name,Scroll Count,Time Spent (s),Time Spent (Formatted),Scroll Limit,Time Limit (min),Limit Type")
                exportRecords.forEach { rec ->
                    appendLine("${rec.date},${escapeCsv(rec.appName)},${escapeCsv(rec.packageName)},${rec.scrollCount},${rec.timeSpentSeconds},${escapeCsv(rec.timeSpentFormatted)},${rec.scrollLimit},${rec.timeLimitMinutes},${rec.limitType}")
                }
            }
        }

        val jsonData = remember(exportRecords) {
            buildString {
                append("[\n")
                val formattedEntries = exportRecords.map { rec ->
                    """  {
    "date": "${escapeJson(rec.date)}",
    "appName": "${escapeJson(rec.appName)}",
    "packageName": "${escapeJson(rec.packageName)}",
    "scrollCount": ${rec.scrollCount},
    "timeSpentSeconds": ${rec.timeSpentSeconds},
    "timeSpentFormatted": "${escapeJson(rec.timeSpentFormatted)}",
    "scrollLimit": ${rec.scrollLimit},
    "timeLimitMinutes": ${rec.timeLimitMinutes},
    "limitType": "${escapeJson(rec.limitType)}"
  }"""
                }
                append(formattedEntries.joinToString(",\n"))
                append("\n]")
            }
        }

        val summaryTextData = remember(exportRecords) {
            buildString {
                appendLine("📱 SERENE FOCUS - USAGE & FOCUS REPORT")
                appendLine("=========================================")
                appendLine("Export Date: $todayStr")
                appendLine("Total Records: ${exportRecords.size}")
                appendLine("-----------------------------------------")

                val groupedByDate = exportRecords.groupBy { it.date }
                groupedByDate.forEach { (date, recs) ->
                    appendLine("\n📅 Date: $date")
                    recs.forEach { r ->
                        val limitDesc = when (r.limitType) {
                            "SCROLL_COUNT" -> "${r.scrollLimit} scrolls limit"
                            "TIME_LIMIT" -> "${r.timeLimitMinutes} mins limit"
                            else -> "Monitored"
                        }
                        appendLine("  • ${r.appName} (${r.packageName})")
                        appendLine("    - Scrolls: ${r.scrollCount} | Time: ${r.timeSpentFormatted}")
                        appendLine("    - Budget/Limit: $limitDesc")
                    }
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Export Focus Data", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Export all app limits, scroll counts, and time tracking logs to CSV or JSON format.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            shareExportFile("serene_focus_export_$todayStr.csv", csvData, "text/csv")
                            showExportDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(imageVector = Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share CSV File (.csv)")
                    }

                    Button(
                        onClick = {
                            shareExportFile("serene_focus_export_$todayStr.json", jsonData, "application/json")
                            showExportDialog = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Icon(imageVector = Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share JSON File (.json)")
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            onClick = { copyDataToClipboard("CSV Data", csvData) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Copy CSV", fontSize = 11.sp)
                        }

                        TextButton(
                            onClick = { copyDataToClipboard("JSON Data", jsonData) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Copy JSON", fontSize = 11.sp)
                        }

                        TextButton(
                            onClick = { copyDataToClipboard("Summary Text", summaryTextData) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Copy Summary", fontSize = 11.sp)
                        }
                    }

                    TextButton(
                        onClick = { showPreview = !showPreview },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(if (showPreview) "Hide Raw Preview" else "View Raw Preview")
                    }

                    if (showPreview) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = previewType == "CSV",
                                onClick = { previewType = "CSV" },
                                label = { Text("CSV", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = previewType == "JSON",
                                onClick = { previewType = "JSON" },
                                label = { Text("JSON", fontSize = 12.sp) }
                            )
                            FilterChip(
                                selected = previewType == "Summary",
                                onClick = { previewType = "Summary" },
                                label = { Text("Summary", fontSize = 12.sp) }
                            )
                        }

                        val currentPreviewText = when (previewType) {
                            "CSV" -> csvData
                            "JSON" -> jsonData
                            else -> summaryTextData
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$previewType Preview",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { copyDataToClipboard("$previewType Data", currentPreviewText) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy preview",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Text(
                                    text = currentPreviewText,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text("Close")
                }
            },
            confirmButton = {}
        )
    }

    // About Serene Focus Dialog
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            icon = {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Spa,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Serene Focus", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                    Text("v${com.example.BuildConfig.VERSION_NAME} • Built for tranquility", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        "Serene Focus is designed to foster digital tranquility and mindful device usage. By tracking physical scroll gestures and screen time limits, it gently nudges you to stay present and aligned with your daily focus goals.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gesture & Time Limit Tracking", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Floating Screen Overlay Guard", style = MaterialTheme.typography.labelMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("100% Offline & Private", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("Close", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Material 3 Master Reset Confirmation dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Purge All Historical Analytics?", fontWeight = FontWeight.Bold) },
            text = { Text("This will permanently delete all local daily scroll recordings, monitored limits, and diagnostic tracking parameters to let you start completely fresh. This action is 100% offline and irreversible.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.masterReset()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Yes, Start Fresh", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showMonthlyScheduleDialog) {
        MonthlyScheduleDialog(
            allDailyStats = allDailyStats,
            monitoredConfigs = monitoredConfigs,
            onDismiss = { showMonthlyScheduleDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyScheduleDialog(
    allDailyStats: List<DailyStatsEntity>,
    monitoredConfigs: List<AppConfigEntity>,
    onDismiss: () -> Unit
) {
    var displayMonthCalendar by remember { mutableStateOf(Calendar.getInstance()) }
    var selectedDateString by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()))
    }

    val currentMonthSdf = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    val monthYearTitle = currentMonthSdf.format(displayMonthCalendar.time)

    // Calculate monthly summary
    val year = displayMonthCalendar.get(Calendar.YEAR)
    val month = displayMonthCalendar.get(Calendar.MONTH) // 0-indexed

    val monthStats = remember(displayMonthCalendar, allDailyStats) {
        val monthPrefix = String.format(Locale.getDefault(), "%04d-%02d", year, month + 1)
        allDailyStats.filter { it.dateString.startsWith(monthPrefix) }
    }

    val totalMonthScrolls = remember(monthStats) { monthStats.sumOf { it.scrollCount } }
    val totalMonthSeconds = remember(monthStats) { monthStats.sumOf { it.timeSpentInSeconds } }
    val monthMinutes = totalMonthSeconds / 60
    val monthTimeFormatted = if (monthMinutes >= 60) "${monthMinutes / 60}h ${monthMinutes % 60}m" else "${monthMinutes}m"

    val maxDaysInMonth = remember(displayMonthCalendar) {
        val calCopy = displayMonthCalendar.clone() as Calendar
        calCopy.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    // Days grid calculation
    val dayCells = remember(displayMonthCalendar, allDailyStats) {
        val calCopy = displayMonthCalendar.clone() as Calendar
        calCopy.set(Calendar.DAY_OF_MONTH, 1)
        // Convert to Monday=1..Sunday=7
        val firstDayOfWeekRaw = calCopy.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2...
        val offset = if (firstDayOfWeekRaw == Calendar.SUNDAY) 6 else firstDayOfWeekRaw - 2

        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val statsByDate = allDailyStats.groupBy { it.dateString }

        val list = mutableListOf<CalendarDayInfo?>()
        repeat(offset) { list.add(null) }

        for (day in 1..maxDaysInMonth) {
            val dayCal = calCopy.clone() as Calendar
            dayCal.set(Calendar.DAY_OF_MONTH, day)
            val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(dayCal.time)
            val dayStats = statsByDate[dateStr] ?: emptyList()
            val dayScrolls = dayStats.sumOf { it.scrollCount }
            val daySeconds = dayStats.sumOf { it.timeSpentInSeconds }

            list.add(
                CalendarDayInfo(
                    dayNumber = day,
                    dateString = dateStr,
                    scrolls = dayScrolls,
                    timeSeconds = daySeconds,
                    isToday = (dateStr == todayStr),
                    stats = dayStats
                )
            )
        }
        list
    }

    // Selected Date Details
    val selectedDayInfo = remember(selectedDateString, allDailyStats) {
        val dayStats = allDailyStats.filter { it.dateString == selectedDateString }
        val dayScrolls = dayStats.sumOf { it.scrollCount }
        val daySeconds = dayStats.sumOf { it.timeSpentInSeconds }
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val dayNum = try { selectedDateString.split("-").last().toInt() } catch (e: Exception) { 1 }
        CalendarDayInfo(
            dayNumber = dayNum,
            dateString = selectedDateString,
            scrolls = dayScrolls,
            timeSeconds = daySeconds,
            isToday = (selectedDateString == todayStr),
            stats = dayStats
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Monthly Schedule",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = monthYearTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .background(MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Month Navigation Controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val newCal = displayMonthCalendar.clone() as Calendar
                            newCal.add(Calendar.MONTH, -1)
                            displayMonthCalendar = newCal
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ChevronLeft, contentDescription = "Previous Month")
                    }

                    Text(
                        text = monthYearTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    IconButton(
                        onClick = {
                            val newCal = displayMonthCalendar.clone() as Calendar
                            newCal.add(Calendar.MONTH, 1)
                            displayMonthCalendar = newCal
                        }
                    ) {
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Next Month")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Monthly Summary Quick Pill Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Monthly Scrolls",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$totalMonthScrolls",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Screen Time",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = monthTimeFormatted,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Days of week header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { dayLabel ->
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 7-Column Calendar Grid
                val chunkedWeeks = dayCells.chunked(7)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunkedWeeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            for (cellIndex in 0..6) {
                                val dayInfo = week.getOrNull(cellIndex)
                                if (dayInfo != null) {
                                    val isSelected = (dayInfo.dateString == selectedDateString)
                                    val cellBg = when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        dayInfo.isToday -> MaterialTheme.colorScheme.primaryContainer
                                        dayInfo.scrolls > 300 -> Color(0xFFFFEDD5) // orange tint
                                        dayInfo.scrolls > 0 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                    }
                                    val cellTextColor = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        dayInfo.isToday -> MaterialTheme.colorScheme.primary
                                        dayInfo.scrolls > 300 -> Color(0xFFC2410C)
                                        dayInfo.scrolls > 0 -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cellBg)
                                            .border(
                                                width = if (dayInfo.isToday && !isSelected) 1.5.dp else 0.dp,
                                                color = if (dayInfo.isToday && !isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { selectedDateString = dayInfo.dateString },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "${dayInfo.dayNumber}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (dayInfo.isToday || isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = cellTextColor
                                            )
                                            if (dayInfo.scrolls > 0) {
                                                Text(
                                                    text = if (dayInfo.scrolls >= 1000) "${dayInfo.scrolls/1000}k" else "${dayInfo.scrolls}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                                    color = cellTextColor.copy(alpha = 0.9f)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(38.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Selected Date Detail Breakdown
                val selectedSdfInput = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
                val selectedSdfOutput = remember { SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()) }
                val formattedSelectedDate = try {
                    val d = selectedSdfInput.parse(selectedDateString)
                    if (d != null) selectedSdfOutput.format(d) else selectedDateString
                } catch (e: Exception) {
                    selectedDateString
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formattedSelectedDate,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (selectedDayInfo.isToday) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "Today",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val selTimeMin = selectedDayInfo.timeSeconds / 60
                        val selTimeFormatted = if (selTimeMin >= 60) "${selTimeMin / 60}h ${selTimeMin % 60}m" else if (selTimeMin > 0) "${selTimeMin}m" else "${selectedDayInfo.timeSeconds}s"

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Total Scrolls", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${selectedDayInfo.scrolls}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Screen Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(selTimeFormatted, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                            }
                        }

                        if (selectedDayInfo.stats.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text("Monitored App Breakdown:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))

                            selectedDayInfo.stats.forEach { stat ->
                                val appName = monitoredConfigs.find { it.packageName == stat.packageName }?.appName ?: stat.packageName.split(".").last().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                                val appTimeMin = stat.timeSpentInSeconds / 60
                                val appTimeStr = if (appTimeMin > 0) "${appTimeMin}m" else "${stat.timeSpentInSeconds}s"

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(appName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    }
                                    Text("${stat.scrollCount} scrolls • $appTimeStr", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else if (selectedDayInfo.scrolls == 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "No scroll activity recorded on this day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Close Schedule")
                }
            }
        }
    }
}

@Immutable
data class CalendarDayInfo(
    val dayNumber: Int,
    val dateString: String,
    val scrolls: Int,
    val timeSeconds: Long,
    val isToday: Boolean,
    val stats: List<DailyStatsEntity>
)

@Immutable
data class ExportRecord(
    val date: String,
    val packageName: String,
    val appName: String,
    val scrollCount: Int,
    val timeSpentSeconds: Long,
    val timeSpentFormatted: String,
    val scrollLimit: Int,
    val timeLimitMinutes: Int,
    val limitType: String
)

@Composable
fun WeeklyHabitBars(
    habits: List<DayHabitData>,
    modifier: Modifier = Modifier
) {
    val displayHabits = remember(habits) {
        if (habits.isNotEmpty()) {
            habits
        } else {
            (0..6).map { daysAgo ->
                val cal = java.util.Calendar.getInstance()
                cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
                val dayLbl = java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(cal.time).take(1).uppercase()
                val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(cal.time)
                val fullDateLbl = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(cal.time)
                DayHabitData(dateStr, dayLbl, fullDateLbl, 0, 0, 0f, 0f, daysAgo == 0)
            }.reversed()
        }
    }

    var selectedMetric by remember { mutableStateOf("scrolls") } // "scrolls" or "time"
    var selectedDay by remember(displayHabits) { mutableStateOf(displayHabits.find { it.isToday } ?: displayHabits.lastOrNull()) }

    Column(modifier = modifier.fillMaxWidth()) {
        // Metric Switcher Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    val isScrollsSelected = selectedMetric == "scrolls"
                    val scrollsBg by animateColorAsState(
                        targetValue = if (isScrollsSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(250),
                        label = "ScrollsBg"
                    )
                    val scrollsText by animateColorAsState(
                        targetValue = if (isScrollsSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(250),
                        label = "ScrollsText"
                    )

                    Surface(
                        shape = CircleShape,
                        color = scrollsBg,
                        modifier = Modifier
                            .clickable { selectedMetric = "scrolls" }
                    ) {
                        Text(
                            text = "Scrolls",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = scrollsText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    val isTimeSelected = selectedMetric == "time"
                    val timeBg by animateColorAsState(
                        targetValue = if (isTimeSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(250),
                        label = "TimeBg"
                    )
                    val timeText by animateColorAsState(
                        targetValue = if (isTimeSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(250),
                        label = "TimeText"
                    )

                    Surface(
                        shape = CircleShape,
                        color = timeBg,
                        modifier = Modifier
                            .clickable { selectedMetric = "time" }
                    ) {
                        Text(
                            text = "Time",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = timeText,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Detail Inspector Pill
        selectedDay?.let { day ->
            val formattedTime = if (day.timeSpentSeconds >= 60) {
                "${day.timeSpentSeconds / 60}m ${day.timeSpentSeconds % 60}s"
            } else if (day.timeSpentSeconds > 0) {
                "${day.timeSpentSeconds}s"
            } else {
                "0m"
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (day.isToday) "Today (${day.fullDateLabel})" else day.fullDateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${day.scrollCount} scrolls • $formattedTime",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Chart Bars Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            displayHabits.forEach { dayData ->
                val ratio = if (selectedMetric == "scrolls") dayData.fillRatio else dayData.timeFillRatio
                val isSelected = selectedDay?.dateString == dayData.dateString

                val animatedHeightRatio by animateFloatAsState(
                    targetValue = ratio.coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 600),
                    label = "barHeightRatio_${dayData.dayLabel}_$selectedMetric"
                )

                val valLabel = if (selectedMetric == "scrolls") {
                    if (dayData.scrollCount > 0) "${dayData.scrollCount}" else "0"
                } else {
                    if (dayData.timeSpentSeconds >= 60) {
                        "${dayData.timeSpentSeconds / 60}m"
                    } else if (dayData.timeSpentSeconds > 0) {
                        "${dayData.timeSpentSeconds}s"
                    } else {
                        "0"
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { selectedDay = dayData }
                ) {
                    // Top Value Label
                    Text(
                        text = valLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )

                    // Vertical Bar Container
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else Color(0xFFEEF2F6)
                            ),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (animatedHeightRatio > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(animatedHeightRatio)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (dayData.isToday) {
                                            MaterialTheme.colorScheme.primary
                                        } else if (isSelected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            Color(0xFF78909C)
                                        }
                                    )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Day Letter Label
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (dayData.isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dayData.dayLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (dayData.isToday || isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = if (dayData.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
