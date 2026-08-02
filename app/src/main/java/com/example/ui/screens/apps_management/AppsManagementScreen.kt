package com.example.ui.screens.apps_management

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.example.data.local.entities.LimitType
import com.example.ui.components.AppStatCard
import com.example.viewmodel.FocusViewModel

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState

fun getAppCategory(packageName: String, appName: String): String {
    val pkg = packageName.lowercase()
    val name = appName.lowercase()
    val isSocial = pkg.contains("facebook") || pkg.contains("twitter") || pkg.contains("instagram") ||
                   pkg.contains("tiktok") || pkg.contains("snapchat") || pkg.contains("reddit") ||
                   pkg.contains("youtube") || pkg.contains("linkedin") || pkg.contains("whatsapp") ||
                   pkg.contains("telegram") || pkg.contains("messenger") || pkg.contains("chat") ||
                   pkg.contains("viber") || pkg.contains("pinterest") || pkg.contains("discord") ||
                   pkg.contains("social") || pkg.contains("meta") ||
                   name.contains("facebook") || name.contains("twitter") || name.contains("instagram") ||
                   name.contains("tiktok") || name.contains("snapchat") || name.contains("reddit") ||
                   name.contains("youtube") || name.contains("linkedin") || name.contains("whatsapp") ||
                   name.contains("telegram") || name.contains("messenger") || name.contains("chat") ||
                   name.contains("discord") || name.contains("social")

    if (isSocial) return "Social Media"

    val isProductivity = pkg.contains("gmail") || pkg.contains("outlook") || pkg.contains("calendar") ||
                         pkg.contains("keep") || pkg.contains("drive") || pkg.contains("docs") ||
                         pkg.contains("sheets") || pkg.contains("slides") || pkg.contains("notion") ||
                         pkg.contains("slack") || pkg.contains("todo") || pkg.contains("task") ||
                         pkg.contains("calculator") || pkg.contains("notes") || pkg.contains("office") ||
                         pkg.contains("word") || pkg.contains("excel") || pkg.contains("confluence") ||
                         pkg.contains("zoom") || pkg.contains("teams") || pkg.contains("pdf") ||
                         pkg.contains("studio") || pkg.contains("browser") || pkg.contains("chrome") ||
                         pkg.contains("firefox") || pkg.contains("mail") ||
                         name.contains("gmail") || name.contains("outlook") ||
                         name.contains("calendar") || name.contains("keep") || name.contains("drive") ||
                         name.contains("docs") || name.contains("sheets") || name.contains("notion") ||
                         name.contains("slack") || name.contains("todo") || name.contains("task") ||
                         name.contains("calculator") || name.contains("notes") || name.contains("office") ||
                         name.contains("zoom") || name.contains("teams") || name.contains("browser") ||
                         name.contains("chrome") || name.contains("mail") || name.contains("pdf")

    if (isProductivity) return "Productivity"

    val isGame = pkg.contains("game") || pkg.contains("candy") || pkg.contains("clash") ||
                 pkg.contains("pubg") || pkg.contains("roblox") || pkg.contains("minecraft") ||
                 pkg.contains("subway") || pkg.contains("temple") || pkg.contains("chess") ||
                 pkg.contains("poker") || pkg.contains("casino") || pkg.contains("puzzle") ||
                 pkg.contains("arcade") || pkg.contains("racing") || pkg.contains("sim") ||
                 name.contains("game") || name.contains("candy") || name.contains("clash") ||
                 name.contains("pubg") || name.contains("roblox") || name.contains("minecraft") ||
                 name.contains("subway") || name.contains("chess") || name.contains("poker") ||
                 name.contains("puzzle")

    if (isGame) return "Games"

    return "Other"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsManagementScreen(
    viewModel: FocusViewModel,
    modifier: Modifier = Modifier
) {
    val appsConfigs by viewModel.installedAppsConfigs.collectAsState()
    val statsList by viewModel.currentDateStats.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val statsMap = remember(statsList) { statsList.associateBy { it.packageName } }

    // Track which package row is currently open/expanded
    var expandedPackageName by remember { mutableStateOf<String?>(null) }

    // Category Selector
    var selectedCategoryIndex by remember { mutableIntStateOf(0) }
    val categories = listOf("All Apps", "Social Media", "Productivity", "Games")

    // Add Custom/Unlisted App Dialog States
    var showAddDialog by remember { mutableStateOf(false) }
    var newAppName by remember { mutableStateOf("") }
    var newPackageName by remember { mutableStateOf("") }
    var newScrollLimit by remember { mutableStateOf("500") }
    var newTimeLimit by remember { mutableStateOf("30") }
    var newLimitType by remember { mutableStateOf(LimitType.BOTH) }
    var newErrorMsg by remember { mutableStateOf("") }

    // Pre-calculate app categories map to optimize list filtering performance on low-end devices
    val categoryMap = remember(appsConfigs) {
        appsConfigs.associate { it.packageName to getAppCategory(it.packageName, it.appName) }
    }

    // Filter apps list based on categories and search queries
    val filteredAppsConfigs = remember(appsConfigs, categoryMap, selectedCategoryIndex, searchQuery) {
        val baseList = when (selectedCategoryIndex) {
            0 -> appsConfigs
            1 -> appsConfigs.filter { categoryMap[it.packageName] == "Social Media" }
            2 -> appsConfigs.filter { categoryMap[it.packageName] == "Productivity" }
            3 -> appsConfigs.filter { categoryMap[it.packageName] == "Games" }
            else -> appsConfigs
        }
        if (searchQuery.isBlank()) {
            baseList
        } else {
            baseList.filter {
                it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Expanded main heading
        item(key = "heading") {
            Column {
                Text(
                    text = "App Management",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Decide which apps should be mindful of your scroll time. Toggling tracking helps Serene Focus learn your habits.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 22.sp
                )
            }
        }

        // Search text field
        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = { Text("Search installed apps...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search icon") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.secondary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.tertiary,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                singleLine = true
            )
        }

        // Filter chips row
        item(key = "filter_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEachIndexed { index, label ->
                    val isSelected = selectedCategoryIndex == index
                    
                    val animatedBgColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        animationSpec = tween(durationMillis = 250),
                        label = "ChipBgColor"
                    )
                    val animatedTextColor by animateColorAsState(
                        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(durationMillis = 250),
                        label = "ChipTextColor"
                    )
                    val animatedBorderColor by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                        animationSpec = tween(durationMillis = 250),
                        label = "ChipBorderColor"
                    )
                    val animatedElevation by animateDpAsState(
                        targetValue = if (isSelected) 3.dp else 0.dp,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
                        label = "ChipElevation"
                    )

                    Surface(
                        onClick = { selectedCategoryIndex = index },
                        shape = MaterialTheme.shapes.medium,
                        color = animatedBgColor,
                        shadowElevation = animatedElevation,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            animatedBorderColor
                        ),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = label,
                            color = animatedTextColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Apps list entries
        if (filteredAppsConfigs.isEmpty()) {
            item(key = "empty_apps") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "🔍",
                            fontSize = 32.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isNotBlank()) "No apps found matching searches." else "No apps found in this category.",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredAppsConfigs,
                key = { it.packageName },
                contentType = { "app_config" }
            ) { config ->
                // Custom Expanded Row Card containing Row details or full detail card
                val isExpanded = expandedPackageName == config.packageName
                val associatedStat = statsMap[config.packageName]

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .animateContentSize(
                            animationSpec = tween(
                                durationMillis = 200,
                                easing = androidx.compose.animation.core.FastOutSlowInEasing
                            )
                        ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Regular summary row
                        Row(
                            modifier = Modifier
                                .clickable {
                                    expandedPackageName = if (isExpanded) null else config.packageName
                                }
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(MaterialTheme.colorScheme.tertiary, shape = CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = config.appName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            val isTargetSocial = com.example.ui.components.isTargetSocialApp(config.packageName, config.appName)
                            val isLimitReached = com.example.ui.components.isLimitReachedToday(config, associatedStat)
                            val isLockedForToday = isTargetSocial && isLimitReached

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config.appName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (config.isMonitored) {
                                        val baseText = when (config.limitType) {
                                            LimitType.SCROLL -> "LIMIT: ${config.scrollLimit} SCROLLS"
                                            LimitType.TIME -> "LIMIT: ${config.timeLimitInMinutes} MIN"
                                            else -> "LIMIT: ${config.scrollLimit} SCROLLS / ${config.timeLimitInMinutes} MIN"
                                        }
                                        if (isLockedForToday) "$baseText • LOCKED TODAY 🔒" else baseText
                                    } else {
                                        "Tracking disabled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLockedForToday) Color(0xFFE65100) else if (config.isMonitored) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            // Switch to quickly toggle monitoring status
                            Switch(
                                checked = config.isMonitored,
                                enabled = !isLockedForToday || !config.isMonitored,
                                onCheckedChange = { isChecked ->
                                    if (isLockedForToday && !isChecked) {
                                        return@Switch
                                    }
                                    viewModel.toggleMonitoring(config.packageName, isChecked)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = if (isLockedForToday) Color.Gray else MaterialTheme.colorScheme.secondary
                                )
                            )
                        }

                        // Collapsible expanded details editor with hand-tuned cinematic spring curves
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeIn(animationSpec = tween(durationMillis = 250)),
                            exit = shrinkVertically(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ) + fadeOut(animationSpec = tween(durationMillis = 200))
                        ) {
                            AppStatCard(
                                appConfig = config,
                                dailyStats = associatedStat,
                                onSaveLimits = { scrollLimit, timeLimit, limitType, isHardStop, isDailyReset ->
                                    viewModel.updateLimits(config.packageName, scrollLimit, timeLimit, limitType, isHardStop, isDailyReset)
                                    expandedPackageName = null // collapse on save
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0x05142D6A)) // very light indigo tint
                            )
                        }
                    }
                }
            }
        }

        // Add Unlisted App Row button
        item {
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(54.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add unlisted app icon",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Add Unlisted App",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Modern custom alert dialog to define custom unlisted packaging properties offline
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                newErrorMsg = ""
            },
            title = {
                Text(
                    text = "Add Unlisted Custom App",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Specify coordinates to bypass discovery and register tracking policies directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newAppName,
                        onValueChange = { newAppName = it },
                        label = { Text("App Name (e.g. Threads)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newPackageName,
                        onValueChange = { newPackageName = it },
                        label = { Text("Package (e.g. com.instagram.barcelona)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Text(
                        text = "Limit Type",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                            val isSelected = newLimitType == typeKey
                            Surface(
                                onClick = { newLimitType = typeKey },
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                    }
                    if (newLimitType == LimitType.SCROLL || newLimitType == LimitType.BOTH) {
                        OutlinedTextField(
                            value = newScrollLimit,
                            onValueChange = { newScrollLimit = it },
                            label = { Text("Daily Scroll Limit (Gestures)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    if (newLimitType == LimitType.TIME || newLimitType == LimitType.BOTH) {
                        OutlinedTextField(
                            value = newTimeLimit,
                            onValueChange = { newTimeLimit = it },
                            label = { Text("Daily Screen Time Limit (Minutes)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    if (newErrorMsg.isNotEmpty()) {
                        Text(
                            text = newErrorMsg,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newAppName.isBlank()) {
                            newErrorMsg = "App Name is required."
                            return@Button
                        }
                        if (newPackageName.isBlank() || !newPackageName.contains(".")) {
                            newErrorMsg = "Enter a valid Packagename (e.g. com.target.app)."
                            return@Button
                        }
                        val scrolls = if (newLimitType == LimitType.TIME) 500 else (newScrollLimit.toIntOrNull() ?: -1)
                        if ((newLimitType == LimitType.SCROLL || newLimitType == LimitType.BOTH) && scrolls <= 0) {
                            newErrorMsg = "Daily Scroll Limit must be a positive number."
                            return@Button
                        }
                        val minutes = if (newLimitType == LimitType.SCROLL) 30 else (newTimeLimit.toIntOrNull() ?: -1)
                        if ((newLimitType == LimitType.TIME || newLimitType == LimitType.BOTH) && minutes <= 0) {
                            newErrorMsg = "Daily time limit must be a positive number."
                            return@Button
                        }

                        viewModel.addUnlistedApp(
                            packageName = newPackageName.trim(),
                            appName = newAppName.trim(),
                            scrollLimit = scrolls,
                            timeLimitInMinutes = minutes,
                            limitType = newLimitType
                        )
                        showAddDialog = false
                        newAppName = ""
                        newPackageName = ""
                        newScrollLimit = "500"
                        newTimeLimit = "30"
                        newErrorMsg = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Add App")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddDialog = false
                        newErrorMsg = ""
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
