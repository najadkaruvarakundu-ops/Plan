package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TripMateDatabase
import com.example.data.repository.TripRepository
import com.example.domain.models.Accommodation
import com.example.domain.models.Destination
import com.example.domain.models.Expense
import com.example.domain.models.ExpenseCategory
import com.example.domain.models.FuelType
import com.example.domain.models.Trip
import com.example.domain.models.TripStatus
import com.example.domain.models.Vehicle
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyTripsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.TripMateTheme
import com.example.viewmodel.HomeDashboardState
import com.example.viewmodel.TripCardSummary
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TripMateRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: TripMateDatabase
    private lateinit var repository: TripRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, TripMateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TripRepository(db.dao(), cloudSync = null)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room repository persists and retrieves trips, destinations, vehicles, stays, and expenses`() = runTest {
        val trip = Trip(
            id = "trip_munnar",
            creatorUid = "local_guest",
            name = "Munnar Road Trip",
            travellerCount = 4,
            numberOfDays = 3,
            status = TripStatus.UPCOMING
        )
        repository.saveTrip(trip, currentUserUid = null)
        repository.saveDestination(Destination(tripId = trip.id, name = "Munnar", orderIndex = 0))
        repository.saveVehicle(
            Vehicle(
                tripId = trip.id,
                displayName = "Creta Diesel",
                fuelType = FuelType.DIESEL,
                efficiencyKmPerUnit = 18.0,
                fuelPriceMinorPerUnit = 9500L
            )
        )
        repository.saveAccommodation(
            Accommodation(
                tripId = trip.id,
                propertyName = "Tea Valley Resort",
                numberOfNights = 2,
                numberOfRooms = 2,
                nightlyRateMinor = 320000L
            )
        )
        val exp = Expense(
            tripId = trip.id,
            description = "Highway Toll",
            category = ExpenseCategory.TOLL,
            amountMinor = 45000L
        )
        repository.saveExpense(exp, emptyList(), trip, currentUserUid = null)

        val trips = repository.observeAllTrips().first()
        val dests = repository.observeDestinations(trip.id).first()
        val vehicles = repository.observeVehicles(trip.id).first()
        val stays = repository.observeAccommodations(trip.id).first()
        val expenses = repository.observeExpenses(trip.id).first()

        assertEquals(1, trips.size)
        assertEquals("Munnar Road Trip", trips.first().name)
        assertEquals(1, dests.size)
        assertEquals("Munnar", dests.first().name)
        assertEquals(1, vehicles.size)
        assertEquals("Creta Diesel", vehicles.first().displayName)
        assertEquals(1, stays.size)
        assertEquals(1280000L, stays.first().totalStayExpenseMinor)
        assertEquals(1, expenses.size)
        assertEquals(45000L, expenses.first().amountMinor)
    }

    @Test
    fun `splash screen renders TripMate branding and tagline`() {
        composeRule.setContent {
            TripMateTheme(darkTheme = true) {
                SplashScreen(onSplashFinished = {})
            }
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
        composeRule.onNodeWithText("TripMate").assertExists()
        composeRule.onNodeWithText("Plan. Explore. Calculate. Travel.").assertExists()
    }

    @Test
    fun `home screen renders empty state and invokes create trip callback`() {
        var createClicked = false
        composeRule.setContent {
            TripMateTheme(darkTheme = true) {
                HomeScreen(
                    displayName = "Aarav",
                    defaultCurrencyCode = "INR",
                    homeState = HomeDashboardState(),
                    isOnline = true,
                    isAuthenticated = false,
                    onCreateTripClick = { createClicked = true },
                    onTripClick = {},
                    onOpenMyTrips = {},
                    onOpenDiscover = {},
                    onOpenExpenses = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("home_create_trip_button").performClick()
        assertTrue(createClicked)
    }

    @Test
    fun `my trips screen displays trip card summary and opens trip on click`() {
        var openedTripId: String? = null
        val summary = TripCardSummary(
            trip = Trip(
                id = "t_coorg",
                name = "Coorg Coffee Trail",
                travellerCount = 3,
                status = TripStatus.UPCOMING
            ),
            destinations = listOf(Destination(tripId = "t_coorg", name = "Madikeri")),
            vehicleCount = 1,
            estimatedBudgetMinor = 1500000L,
            actualSpentMinor = 250000L
        )
        composeRule.setContent {
            TripMateTheme(darkTheme = false) {
                MyTripsScreen(
                    homeState = HomeDashboardState(
                        upcomingTrips = listOf(summary),
                        allTrips = listOf(summary)
                    ),
                    onTripClick = { openedTripId = it },
                    onCreateTripClick = {},
                    onDeleteTrip = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Coorg Coffee Trail").assertIsDisplayed()
        composeRule.onNodeWithTag("trip_card_t_coorg").performClick()
        assertEquals("t_coorg", openedTripId)
    }

    @Test
    fun `expenses screen displays formatted totals and logged expense entries`() {
        val expense = Expense(
            id = "exp_1",
            tripId = "t1",
            description = "Fuel Refill at NH66",
            category = ExpenseCategory.FUEL,
            amountMinor = 240000L,
            payerName = "Aarav"
        )
        composeRule.setContent {
            TripMateTheme(darkTheme = true) {
                ExpensesScreen(
                    homeState = HomeDashboardState(
                        totalTravelSpendingMinor = 240000L,
                        totalEstimatedBudgetMinor = 1200000L
                    ),
                    allExpenses = listOf(expense),
                    defaultCurrencyCode = "INR",
                    onOpenTripBudget = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("expenses_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Fuel Refill at NH66").assertIsDisplayed()
        composeRule.onAllNodesWithText("₹2,400").onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("₹12,000").assertIsDisplayed()
    }

    @Test
    fun `manual mode indicator renders clearly and modular providers require no external API keys`() = runTest {
        assertTrue(com.example.data.remote.AppModeConfig.IS_MANUAL_MODE_ACTIVE)
        val placesProvider = com.example.data.remote.PlacesDiscoveryService()
        val routesProvider = com.example.data.remote.RoutesApiRepository()

        assertTrue(!placesProvider.isLiveApiEnabled)
        assertTrue(!routesProvider.isLiveRoutesEnabled)

        val nearbyResult = placesProvider.searchNearby(
            10.0, 77.0, com.example.domain.models.DiscoveryCategory.ATTRACTIONS
        )
        assertTrue(nearbyResult is com.example.data.remote.DiscoveryResult.ManualMode)

        val routeResult = routesProvider.computeRoadRoute(
            com.example.data.remote.RouteComputeRequestDto(
                origin = com.example.data.remote.RoutePointDto("Kochi", null, null),
                destination = com.example.data.remote.RoutePointDto("Munnar", null, null)
            )
        )
        assertTrue(routeResult is com.example.data.remote.RouteFetchResult.ManualMode)

        // Verify Google Maps Intent URI builds cleanly without any API key
        val uri = com.example.services.MapsNavigationHelper.buildGoogleMapsDirectionsUri(
            origin = "Kochi",
            stops = listOf("Adimali"),
            destination = "Munnar"
        )
        assertTrue(uri.toString().contains("origin=Kochi"))
        assertTrue(uri.toString().contains("destination=Munnar"))
        assertTrue(uri.toString().contains("waypoints=Adimali"))

        // Verify manual spots (attraction, restaurant, activity, fuel station) persist in Room
        repository.savePlace(
            com.example.domain.models.SavedPlace(
                name = "Top Station Viewpoint",
                category = com.example.domain.models.DiscoveryCategory.ATTRACTIONS,
                subCategory = "Viewpoint",
                address = "Munnar",
                manualEstimatedFeeMinor = 5000L,
                attributionText = "Manual Entry"
            )
        )
        repository.savePlace(
            com.example.domain.models.SavedPlace(
                name = "IndianOil NH85",
                category = com.example.domain.models.DiscoveryCategory.FUEL,
                subCategory = "Petrol / Diesel Pump",
                address = "Adimali",
                manualFuelPriceNote = "Petrol ₹105.50/L",
                attributionText = "Manual Entry"
            )
        )
        val savedPlaces = repository.observeAllSavedPlaces().first()
        assertEquals(2, savedPlaces.size)

        // Verify Manual Mode Indicator UI renders cleanly
        composeRule.setContent {
            TripMateTheme(darkTheme = true) {
                com.example.ui.components.ManualModeIndicatorBar(compact = false)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_mode_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("Manual Mode").assertIsDisplayed()
        composeRule.onNodeWithText("No API Keys Needed").assertIsDisplayed()
    }
}
