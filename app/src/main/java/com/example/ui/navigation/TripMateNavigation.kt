package com.example.ui.navigation

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.viewmodel.TripMateViewModel

object TripMateRoutes {
    const val HOME = "home"
    const val MY_TRIPS = "my_trips"
    const val DISCOVER = "discover"
    const val EXPENSES = "expenses"
    const val PROFILE = "profile"
    const val CREATE_WIZARD = "create_wizard"
    const val TRIP_DETAIL = "trip_detail/{tripId}"

    fun tripDetail(tripId: String) = "trip_detail/$tripId"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val mainTabs = listOf(
    BottomNavTab(TripMateRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavTab(TripMateRoutes.MY_TRIPS, "My Trips", Icons.Rounded.Luggage, Icons.Outlined.Luggage),
    BottomNavTab(TripMateRoutes.DISCOVER, "Discover", Icons.Rounded.Explore, Icons.Outlined.Explore),
    BottomNavTab(TripMateRoutes.EXPENSES, "Expenses", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    BottomNavTab(TripMateRoutes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun TripMateMainShell(
    viewModel: TripMateViewModel,
    onRequestAuthScreen: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val detailState by viewModel.selectedTripDetail.collectAsStateWithLifecycle()
    val wizardState by viewModel.wizardState.collectAsStateWithLifecycle()
    val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val allSavedPlaces by viewModel.allSavedPlaces.collectAsStateWithLifecycle()
    val allExpenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.statusBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        if (!bannerMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(bannerMessage!!)
            viewModel.clearBanner()
        }
    }

    val showMainNav = currentRoute in mainTabs.map { it.route }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showMainNav && !useNavRail) {
                    NavigationBar {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showMainNav && useNavRail) {
                    NavigationRail {
                        mainTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (com.example.data.remote.AppModeConfig.IS_MANUAL_MODE_ACTIVE) {
                        com.example.ui.components.ManualModeIndicatorBar(compact = true)
                    }
                    NavHost(
                        navController = navController,
                        startDestination = TripMateRoutes.HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                    composable(TripMateRoutes.HOME) {
                        HomeScreen(
                            displayName = viewModel.currentUserDisplayName,
                            defaultCurrencyCode = preferences.defaultCurrencyCode,
                            homeState = homeState,
                            isOnline = isOnline,
                            isAuthenticated = viewModel.isAuthenticated,
                            onCreateTripClick = {
                                viewModel.resetWizard()
                                navController.navigate(TripMateRoutes.CREATE_WIZARD)
                            },
                            onTripClick = { tripId ->
                                viewModel.selectTrip(tripId)
                                navController.navigate(TripMateRoutes.tripDetail(tripId))
                            },
                            onOpenMyTrips = { navigateTopTab(TripMateRoutes.MY_TRIPS) },
                            onOpenDiscover = { navigateTopTab(TripMateRoutes.DISCOVER) },
                            onOpenExpenses = { navigateTopTab(TripMateRoutes.EXPENSES) }
                        )
                    }

                    composable(TripMateRoutes.MY_TRIPS) {
                        MyTripsScreen(
                            homeState = homeState,
                            onCreateTripClick = {
                                viewModel.resetWizard()
                                navController.navigate(TripMateRoutes.CREATE_WIZARD)
                            },
                            onTripClick = { tripId ->
                                viewModel.selectTrip(tripId)
                                navController.navigate(TripMateRoutes.tripDetail(tripId))
                            },
                            onDeleteTrip = { tripId -> viewModel.deleteTrip(tripId) }
                        )
                    }

                    composable(TripMateRoutes.DISCOVER) {
                        DiscoverScreen(
                            discoveryState = discoveryState,
                            homeState = homeState,
                            savedPlaces = allSavedPlaces,
                            defaultCurrencyCode = preferences.defaultCurrencyCode,
                            viewModel = viewModel
                        )
                    }

                    composable(TripMateRoutes.EXPENSES) {
                        ExpensesScreen(
                            homeState = homeState,
                            allExpenses = allExpenses,
                            defaultCurrencyCode = preferences.defaultCurrencyCode,
                            onOpenTripBudget = { tripId ->
                                viewModel.selectTrip(tripId)
                                navController.navigate(TripMateRoutes.tripDetail(tripId))
                            }
                        )
                    }

                    composable(TripMateRoutes.PROFILE) {
                        ProfileScreen(
                            displayName = viewModel.currentUserDisplayName,
                            email = viewModel.currentUserEmail,
                            isAuthenticated = viewModel.isAuthenticated,
                            isOnline = isOnline,
                            preferences = preferences,
                            viewModel = viewModel,
                            onSignedOutOrSwitchToAuth = onRequestAuthScreen
                        )
                    }

                    composable(TripMateRoutes.CREATE_WIZARD) {
                        CreateTripWizardScreen(
                            wizardState = wizardState,
                            discoveryState = discoveryState,
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onTripSaved = { tripId ->
                                viewModel.selectTrip(tripId)
                                navController.navigate(TripMateRoutes.tripDetail(tripId)) {
                                    popUpTo(TripMateRoutes.CREATE_WIZARD) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(TripMateRoutes.TRIP_DETAIL) { entry ->
                        val tripId = entry.arguments?.getString("tripId").orEmpty()
                        LaunchedEffect(tripId) {
                            if (tripId.isNotBlank()) viewModel.selectTrip(tripId)
                        }
                        TripDetailScreen(
                            detail = detailState,
                            viewModel = viewModel,
                            onNavigateBack = { navController.popBackStack() },
                            onEditInWizard = { id ->
                                viewModel.loadTripIntoWizard(id)
                                navController.navigate(TripMateRoutes.CREATE_WIZARD)
                            },
                            onOpenDiscoverForDestination = { destId, name, lat, lng ->
                                viewModel.setDiscoveryDestination(destId, name, lat, lng, autoLoadStays = true)
                                navigateTopTab(TripMateRoutes.DISCOVER)
                            }
                        )
                    }
                    }
                }
            }
        }
    }
}
