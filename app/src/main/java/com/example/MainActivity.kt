package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.app_db.AppDatabase
import com.example.data.local.datastore.UserPreferences
import com.example.data.repository.FocusRepository
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.apps_management.AppsManagementScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.viewmodel.FocusViewModel
import com.example.viewmodel.FocusViewModelFactory

class MainActivity : ComponentActivity() {

    private val focusRepository by lazy {
        val db = AppDatabase.getDatabase(applicationContext)
        val userPrefs = UserPreferences(applicationContext)
        FocusRepository(
            context = applicationContext,
            appConfigDao = db.appConfigDao(),
            dailyStatsDao = db.dailyStatsDao(),
            userPreferences = userPrefs
        )
    }

    private val viewModel: FocusViewModel by viewModels {
        FocusViewModelFactory(focusRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        com.example.utils.NotificationHelper.createNotificationChannel(applicationContext)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                val requestPermissionLauncher = registerForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { _ -> }
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val themePref by viewModel.selectedTheme.collectAsState()
            val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
            val darkTheme = when (themePref) {
                "light" -> false
                "dark" -> true
                else -> systemDark
            }

            MyApplicationTheme(darkTheme = darkTheme) {
                val isOnboardedState by viewModel.isOnboarded.collectAsState()

                when (isOnboardedState) {
                    null -> {
                        // Loading preferences from storage
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    false -> {
                        OnboardingScreen(
                            viewModel = viewModel,
                            onComplete = {
                                viewModel.completeOnboarding()
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                        )
                    }
                    true -> {
                        MainAppLayout(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun MainAppLayout(viewModel: FocusViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                // 1. Home Item
                NavigationBarItem(
                    selected = currentRoute == "home",
                    onClick = {
                        if (currentRoute != "home") {
                            navController.navigate("home") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.GridView,
                            contentDescription = "Home tab"
                        )
                    },
                    label = { Text("Home", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.tertiary
                    )
                )

                // 2. Apps Item
                NavigationBarItem(
                    selected = currentRoute == "apps",
                    onClick = {
                        if (currentRoute != "apps") {
                            navController.navigate("apps") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Apps,
                            contentDescription = "Apps tab"
                        )
                    },
                    label = { Text("Apps", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.tertiary
                    )
                )

                // 3. Settings Item
                NavigationBarItem(
                    selected = currentRoute == "settings",
                    onClick = {
                        if (currentRoute != "settings") {
                            navController.navigate("settings") {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings tab"
                        )
                    },
                    label = { Text("Settings", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.tertiary
                    )
                )
            }
        }
    ) { innerPadding ->
        val routeOrder = mapOf("home" to 0, "apps" to 1, "settings" to 2)

        NavHost(
            navController = navController,
            startDestination = "home",
            enterTransition = {
                val initialRoute = initialState.destination.route ?: "home"
                val targetRoute = targetState.destination.route ?: "home"
                val initialOrder = routeOrder[initialRoute] ?: 0
                val targetOrder = routeOrder[targetRoute] ?: 0
                val direction = if (targetOrder > initialOrder) {
                    AnimatedContentTransitionScope.SlideDirection.Left
                } else {
                    AnimatedContentTransitionScope.SlideDirection.Right
                }
                fadeIn(animationSpec = tween(300)) + slideIntoContainer(
                    towards = direction,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f)
                )
            },
            exitTransition = {
                val initialRoute = initialState.destination.route ?: "home"
                val targetRoute = targetState.destination.route ?: "home"
                val initialOrder = routeOrder[initialRoute] ?: 0
                val targetOrder = routeOrder[targetRoute] ?: 0
                val direction = if (targetOrder > initialOrder) {
                    AnimatedContentTransitionScope.SlideDirection.Left
                } else {
                    AnimatedContentTransitionScope.SlideDirection.Right
                }
                fadeOut(animationSpec = tween(300)) + slideOutOfContainer(
                    towards = direction,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f)
                )
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(250)) + slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f)
                )
            },
            popExitTransition = {
                fadeOut(animationSpec = tween(250)) + slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f)
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToApps = {
                        navController.navigate("apps") {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToInsights = {
                        navController.navigate("settings") {
                            popUpTo(navController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            composable("apps") {
                AppsManagementScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }

            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
