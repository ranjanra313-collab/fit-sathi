package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.remote.FirestoreFitnessRepository
import com.example.ui.FitSathiViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.WatchAndProfileScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.FitSathiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_HOME = "home"
private const val ROUTE_WORKOUTS = "workouts"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_WATCH = "watch"

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val AppTabs = listOf(
    BottomTab(ROUTE_HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BottomTab(ROUTE_WORKOUTS, "Workouts", Icons.Filled.FitnessCenter, Icons.Outlined.FitnessCenter, "nav_workouts"),
    BottomTab(ROUTE_HISTORY, "History", Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_history"),
    BottomTab(ROUTE_WATCH, "Watch", Icons.Filled.Watch, Icons.Outlined.Watch, "nav_watch"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitSathiRoot()
        }
    }
}

@Composable
fun FitSathiRoot() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        FitSathiTheme(darkTheme = false) {
            AuthScreen(onAuthSuccess = {})
        }
    } else {
        key(user.uid) {
            AuthenticatedFitSathiHost(user = user)
        }
    }
}

@Composable
private fun AuthenticatedFitSathiHost(user: FirebaseUser) {
    val viewModel: FitSathiViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FitSathiViewModel(
                    appContext = app.applicationContext,
                    firestoreRepository = FirestoreFitnessRepository(db),
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName,
                )
            }
        }
    )

    val appPrefs by viewModel.appPreferences.collectAsStateWithLifecycle()

    FitSathiTheme(darkTheme = appPrefs.isDarkMode) {
        FitSathiApp(
            viewModel = viewModel,
            isDarkMode = appPrefs.isDarkMode,
            accountEmail = user.email,
        )
    }
}

@Composable
fun FitSathiApp(
    viewModel: FitSathiViewModel,
    isDarkMode: Boolean,
    accountEmail: String?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val todayMetrics by viewModel.todayMetrics.collectAsStateWithLifecycle()
    val last7Days by viewModel.last7Days.collectAsStateWithLifecycle()
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()
    val watchState by viewModel.watchState.collectAsStateWithLifecycle()
    val activeWorkout by viewModel.activeWorkout.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                    ) {
                        AppTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            userProfile = userProfile,
                            todayMetrics = todayMetrics,
                            watchState = watchState,
                            isDarkMode = isDarkMode,
                            onToggleDarkMode = viewModel::toggleDarkMode,
                            onStartWatchScan = viewModel::startWatchScan,
                            onSelectWatch = viewModel::connectToWatch,
                            onDisconnectWatch = viewModel::disconnectWatch,
                            onToggleDemoMode = viewModel::setDemoWatchMode,
                            onBluetoothPermissionDenied = viewModel::onBluetoothPermissionDenied,
                            onAddWaterGlass = viewModel::addWaterGlass,
                            onOpenWatchTab = { navigateToTab(ROUTE_WATCH) },
                        )
                    }
                    composable(ROUTE_WORKOUTS) {
                        WorkoutsScreen(
                            activeWorkout = activeWorkout,
                            savedWorkouts = workouts,
                            onSelectType = viewModel::selectWorkoutType,
                            onStartWorkout = viewModel::startWorkout,
                            onTogglePause = viewModel::togglePauseWorkout,
                            onStopAndSave = viewModel::stopAndSaveWorkout,
                            onDeleteWorkout = viewModel::deleteWorkout,
                        )
                    }
                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            last7Days = last7Days,
                            dailyStepGoal = userProfile.dailyStepGoal,
                        )
                    }
                    composable(ROUTE_WATCH) {
                        WatchAndProfileScreen(
                            watchState = watchState,
                            userProfile = userProfile,
                            accountEmail = accountEmail,
                            isDarkMode = isDarkMode,
                            onStartScan = viewModel::startWatchScan,
                            onSelectWatch = viewModel::connectToWatch,
                            onDisconnect = viewModel::disconnectWatch,
                            onToggleDemoMode = viewModel::setDemoWatchMode,
                            onPermissionsDenied = viewModel::onBluetoothPermissionDenied,
                            onSaveProfile = viewModel::saveUserProfile,
                            onSetDarkMode = viewModel::setDarkMode,
                            onSignOutClick = {
                                viewModel.shutdownWatchSources()
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                        )
                    }
                }
            }
        }
    }
}
