package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.MatchRepository
import com.example.model.Sport
import com.example.ui.history.HistoryScreen
import com.example.ui.history.HistoryViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.match.LiveMatchScreen
import com.example.ui.match.MatchViewModel
import com.example.ui.rules.RulesScreen
import com.example.ui.setup.SetupScreen
import com.example.ui.setup.SetupViewModel
import com.example.ui.summary.SummaryScreen
import com.example.ui.summary.SummaryViewModel
import com.example.ui.theme.ObsidianNight

const val ROUTE_HOME = "home"
const val ROUTE_HISTORY = "history"
const val ROUTE_RULES = "rules"
const val ROUTE_SETUP = "setup?sport={sport}&preset={preset}&rematch={rematch}"
const val ROUTE_MATCH = "match/{matchId}"
const val ROUTE_SUMMARY = "summary/{matchId}"

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelTabs = listOf(
    TopLevelTab(
        route = ROUTE_HOME,
        labelRes = R.string.nav_play,
        selectedIcon = Icons.Filled.SportsTennis,
        unselectedIcon = Icons.Outlined.SportsTennis,
        testTag = "nav_tab_play"
    ),
    TopLevelTab(
        route = ROUTE_HISTORY,
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history"
    ),
    TopLevelTab(
        route = ROUTE_RULES,
        labelRes = R.string.nav_rules,
        selectedIcon = Icons.Filled.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook,
        testTag = "nav_tab_rules"
    )
)

@Composable
fun CourtPulseApp(repository: MatchRepository) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showChrome = currentRoute in listOf(ROUTE_HOME, ROUTE_HISTORY, ROUTE_RULES)

    val viewModelFactory = remember(repository) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when (modelClass) {
                    HomeViewModel::class.java -> HomeViewModel(repository) as T
                    SetupViewModel::class.java -> SetupViewModel(repository) as T
                    MatchViewModel::class.java -> MatchViewModel(repository) as T
                    SummaryViewModel::class.java -> SummaryViewModel(repository) as T
                    HistoryViewModel::class.java -> HistoryViewModel(repository) as T
                    else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }

    val homeViewModel: HomeViewModel = viewModel(factory = viewModelFactory)
    val historyViewModel: HistoryViewModel = viewModel(factory = viewModelFactory)
    val sharedSetupViewModel: SetupViewModel = viewModel(factory = viewModelFactory)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val navigateTopLevel: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val navHostContent: @Composable (Modifier) -> Unit = { hostModifier ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_HOME,
                modifier = hostModifier
            ) {
                composable(ROUTE_HOME) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        onStartNewMatch = { sport, presetId ->
                            sharedSetupViewModel.initialize(sport, presetId)
                            val presetArg = presetId.orEmpty()
                            navController.navigate("setup?sport=${sport.name}&preset=$presetArg&rematch=false")
                        },
                        onResumeMatch = { matchId ->
                            navController.navigate("match/$matchId")
                        },
                        onOpenSummary = { matchId ->
                            navController.navigate("summary/$matchId")
                        },
                        onOpenHistory = {
                            navigateTopLevel(ROUTE_HISTORY)
                        }
                    )
                }

                composable(ROUTE_HISTORY) {
                    HistoryScreen(
                        viewModel = historyViewModel,
                        onOpenSummary = { matchId ->
                            navController.navigate("summary/$matchId")
                        }
                    )
                }

                composable(ROUTE_RULES) {
                    RulesScreen()
                }

                composable(
                    route = ROUTE_SETUP,
                    arguments = listOf(
                        navArgument("sport") { type = NavType.StringType; defaultValue = Sport.PADEL.name },
                        navArgument("preset") { type = NavType.StringType; defaultValue = "" },
                        navArgument("rematch") { type = NavType.BoolType; defaultValue = false }
                    )
                ) {
                    SetupScreen(
                        viewModel = sharedSetupViewModel,
                        onBack = { navController.popBackStack() },
                        onMatchCreated = { newMatchId ->
                            navController.navigate("match/$newMatchId") {
                                popUpTo(ROUTE_HOME) { inclusive = false }
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_MATCH,
                    arguments = listOf(navArgument("matchId") { type = NavType.LongType })
                ) { entry ->
                    val matchId = entry.arguments?.getLong("matchId") ?: return@composable
                    val matchViewModel: MatchViewModel = viewModel(
                        viewModelStoreOwner = entry,
                        factory = viewModelFactory
                    )
                    LaunchedEffect(matchId) {
                        matchViewModel.loadMatch(matchId)
                    }
                    LiveMatchScreen(
                        viewModel = matchViewModel,
                        onBack = {
                            navController.popBackStack(ROUTE_HOME, inclusive = false)
                        },
                        onOpenSummary = { summaryId ->
                            navController.navigate("summary/$summaryId") {
                                popUpTo(ROUTE_HOME) { inclusive = false }
                            }
                        }
                    )
                }

                composable(
                    route = ROUTE_SUMMARY,
                    arguments = listOf(navArgument("matchId") { type = NavType.LongType })
                ) { entry ->
                    val matchId = entry.arguments?.getLong("matchId") ?: return@composable
                    val summaryViewModel: SummaryViewModel = viewModel(
                        viewModelStoreOwner = entry,
                        factory = viewModelFactory
                    )
                    LaunchedEffect(matchId) {
                        summaryViewModel.load(matchId)
                    }
                    SummaryScreen(
                        viewModel = summaryViewModel,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navigateTopLevel(ROUTE_HOME)
                            }
                        },
                        onRematch = { config ->
                            sharedSetupViewModel.initializeFromConfig(config)
                            navController.navigate("setup?sport=${config.sport.name}&preset=&rematch=true")
                        }
                    )
                }
            }
        }

        if (showChrome && useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    TopLevelTabs.forEach { tab ->
                        val selected = backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
                navHostContent(
                    Modifier
                        .weight(1f)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                )
            }
        } else {
            Scaffold(
                containerColor = ObsidianNight,
                contentWindowInsets = if (showChrome) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (showChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopLevelTabs.forEach { tab ->
                                val selected = backStackEntry?.destination?.hierarchy?.any { it.route == tab.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                navHostContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}
