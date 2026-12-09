package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.*
import com.example.data.repository.TripRepository
import com.example.domain.calculations.*
import com.example.domain.models.*
import com.example.services.ConnectivityMonitor
import com.example.utils.DateUtils
import com.example.utils.Validators
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

data class TripCardSummary(
    val trip: Trip,
    val destinations: List<Destination>,
    val vehicleCount: Int,
    val estimatedBudgetMinor: Long,
    val actualSpentMinor: Long
)

data class HomeDashboardState(
    val upcomingTrips: List<TripCardSummary> = emptyList(),
    val activeTrips: List<TripCardSummary> = emptyList(),
    val previousTrips: List<TripCardSummary> = emptyList(),
    val draftTrips: List<TripCardSummary> = emptyList(),
    val allTrips: List<TripCardSummary> = emptyList(),
    val totalTravelSpendingMinor: Long = 0L,
    val totalEstimatedBudgetMinor: Long = 0L,
    val totalVehiclesCount: Int = 0,
    val savedDestinationsCount: Int = 0,
    val savedStays: List<Accommodation> = emptyList(),
    val recentExpenses: List<Expense> = emptyList(),
    val allVehicles: List<Vehicle> = emptyList()
)

data class TripWizardState(
    val editingTripId: String = UUID.randomUUID().toString(),
    val currentStep: Int = 0, // 0: Basics, 1: Route & Stops, 2: Vehicles & Passengers, 3: Budget & Review
    val name: String = "",
    val description: String = "",
    val startDateEpochDay: Long = DateUtils.todayEpochDay() + 3L,
    val endDateEpochDay: Long = DateUtils.todayEpochDay() + 5L,
    val travellerCount: Int = 2,
    val tripType: TripType = TripType.ROAD_TRIP,
    val currencyCode: String = CurrencyOption.INR.code,
    val startingLocationName: String = "",
    val startingLat: Double? = null,
    val startingLng: Double? = null,
    val meetingPointName: String = "",
    val returnLocationName: String = "",
    val isRoundTrip: Boolean = false,
    val destinations: List<Destination> = emptyList(),
    val routeLegs: List<RouteLeg> = emptyList(),
    val vehicles: List<Vehicle> = emptyList(),
    val passengers: List<Passenger> = emptyList(),
    val dailyFoodBudgetPerPersonMinor: Long = 80000L, // ₹800 editable default
    val routeStatusMessage: String? = null,
    val isLoadingRoute: Boolean = false,
    val validationError: String? = null,
    val duplicateWarning: String? = null
) {
    val numberOfDays: Int
        get() = DateUtils.calculateDaysInclusive(startDateEpochDay, endDateEpochDay).coerceAtLeast(1)
}

data class TripDetailUiState(
    val trip: Trip? = null,
    val members: List<TripMember> = emptyList(),
    val destinations: List<Destination> = emptyList(),
    val routeLegs: List<RouteLeg> = emptyList(),
    val vehicles: List<Vehicle> = emptyList(),
    val passengers: List<Passenger> = emptyList(),
    val accommodations: List<Accommodation> = emptyList(),
    val savedPlaces: List<SavedPlace> = emptyList(),
    val itineraryItems: List<ItineraryItem> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val expenseParticipants: List<ExpenseParticipant> = emptyList(),
    val settlements: List<Settlement> = emptyList(),
    val checklistItems: List<ChecklistItem> = emptyList(),
    val journalEntries: List<TravelJournalEntry> = emptyList(),
    val budgetSummary: TripBudgetSummary? = null,
    val groupExpenseSummary: GroupExpenseSummary? = null,
    val passengerAllocation: PassengerAllocationSummary? = null,
    val isCurrentUserCreator: Boolean = true
)

data class DiscoveryUiState(
    val selectedDestinationId: String? = null,
    val selectedDestinationName: String = "",
    val selectedLat: Double? = null,
    val selectedLng: Double? = null,
    val activeCategory: DiscoveryCategory = DiscoveryCategory.STAYS,
    val radiusMeters: Int = 5000,
    val minRatingFilter: Double = 0.0,
    val maxPriceMinorFilter: Long? = null,
    val categoryFilter: String = "",
    val searchQuery: String = "",
    val autocompleteSuggestions: List<PlaceSuggestion> = emptyList(),
    val autocompleteError: String? = null,
    val resultsByCategory: Map<DiscoveryCategory, DiscoveryResult> = emptyMap()
)

@OptIn(ExperimentalCoroutinesApi::class)
class TripMateViewModel(
    private val repository: TripRepository,
    private val cloudSync: FirestoreSyncService?,
    private val placesService: PlacesProvider,
    private val routesRepository: RoutesProvider,
    private val preferencesRepo: UserPreferencesRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    val currentUserId: String?, // null when in Local Guest / Draft mode
    val currentUserDisplayName: String,
    val currentUserEmail: String
) : ViewModel() {

    companion object {
        private const val TAG = "TripMateViewModel"
    }

    val isAuthenticated: Boolean get() = !currentUserId.isNullOrBlank()

    val preferences: StateFlow<AppPreferences> = preferencesRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _selectedTripId = MutableStateFlow<String?>(null)
    val selectedTripId: StateFlow<String?> = _selectedTripId.asStateFlow()

    private val _wizardState = MutableStateFlow(TripWizardState())
    val wizardState: StateFlow<TripWizardState> = _wizardState.asStateFlow()

    private val _discoveryState = MutableStateFlow(DiscoveryUiState())
    val discoveryState: StateFlow<DiscoveryUiState> = _discoveryState.asStateFlow()

    val checklistTemplates: StateFlow<List<ChecklistItem>> = repository.observeChecklistTemplates()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allSavedPlaces: StateFlow<List<SavedPlace>> = repository.observeAllSavedPlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allExpenses: StateFlow<List<Expense>> = repository.observeAllExpenses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Combine local Room streams for responsive offline-first Home Dashboard
    val homeState: StateFlow<HomeDashboardState> = combine(
        repository.observeAllTrips(),
        repository.observeAllDestinations(),
        repository.observeAllVehicles(),
        repository.observeAllRouteLegs(),
        repository.observeAllAccommodations(),
        repository.observeAllItineraryItems(),
        repository.observeAllExpenses()
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val trips = arr[0] as List<Trip>
        @Suppress("UNCHECKED_CAST")
        val allDests = arr[1] as List<Destination>
        @Suppress("UNCHECKED_CAST")
        val allVehicles = arr[2] as List<Vehicle>
        @Suppress("UNCHECKED_CAST")
        val allLegs = arr[3] as List<RouteLeg>
        @Suppress("UNCHECKED_CAST")
        val allStays = arr[4] as List<Accommodation>
        @Suppress("UNCHECKED_CAST")
        val allItin = arr[5] as List<ItineraryItem>
        @Suppress("UNCHECKED_CAST")
        val allExp = arr[6] as List<Expense>

        val summaries = trips.map { trip ->
            val tDests = allDests.filter { it.tripId == trip.id }
            val tVehicles = allVehicles.filter { it.tripId == trip.id }
            val tLegs = allLegs.filter { it.tripId == trip.id }
            val tStays = allStays.filter { it.tripId == trip.id }
            val tItin = allItin.filter { it.tripId == trip.id }
            val tExp = allExp.filter { it.tripId == trip.id }
            val budget = BudgetCalculator.calculateTripBudget(trip, tVehicles, tLegs, tStays, tItin, tExp)
            TripCardSummary(
                trip = trip,
                destinations = tDests,
                vehicleCount = tVehicles.size,
                estimatedBudgetMinor = budget.totalEstimatedCostMinor,
                actualSpentMinor = budget.totalActualExpenseMinor
            )
        }

        HomeDashboardState(
            upcomingTrips = summaries.filter { !it.trip.isDraft && it.trip.status == TripStatus.UPCOMING },
            activeTrips = summaries.filter { !it.trip.isDraft && it.trip.status == TripStatus.ACTIVE },
            previousTrips = summaries.filter { !it.trip.isDraft && it.trip.status == TripStatus.COMPLETED },
            draftTrips = summaries.filter { it.trip.isDraft || it.trip.status == TripStatus.DRAFT },
            allTrips = summaries,
            totalTravelSpendingMinor = allExp.sumOf { it.amountMinor },
            totalEstimatedBudgetMinor = summaries.sumOf { it.estimatedBudgetMinor },
            totalVehiclesCount = allVehicles.size,
            savedDestinationsCount = allDests.size,
            savedStays = allStays.take(10),
            recentExpenses = allExp.take(10),
            allVehicles = allVehicles
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), HomeDashboardState())

    val selectedTripDetail: StateFlow<TripDetailUiState> = _selectedTripId
        .flatMapLatest { tripId ->
            if (tripId.isNullOrBlank()) {
                flowOf(TripDetailUiState())
            } else {
                combine(
                    repository.observeTrip(tripId),
                    repository.observeMembers(tripId),
                    repository.observeDestinations(tripId),
                    repository.observeRouteLegs(tripId),
                    repository.observeVehicles(tripId),
                    repository.observePassengers(tripId),
                    repository.observeAccommodations(tripId),
                    repository.observeSavedPlacesForTrip(tripId),
                    repository.observeItinerary(tripId),
                    repository.observeExpenses(tripId),
                    repository.observeExpenseParticipants(tripId),
                    repository.observeSettlements(tripId),
                    repository.observeChecklist(tripId),
                    repository.observeJournal(tripId)
                ) { arr ->
                    @Suppress("UNCHECKED_CAST")
                    val trip = arr[0] as Trip?
                    @Suppress("UNCHECKED_CAST")
                    val members = arr[1] as List<TripMember>
                    @Suppress("UNCHECKED_CAST")
                    val dests = arr[2] as List<Destination>
                    @Suppress("UNCHECKED_CAST")
                    val legs = arr[3] as List<RouteLeg>
                    @Suppress("UNCHECKED_CAST")
                    val vehicles = arr[4] as List<Vehicle>
                    @Suppress("UNCHECKED_CAST")
                    val passengers = arr[5] as List<Passenger>
                    @Suppress("UNCHECKED_CAST")
                    val stays = arr[6] as List<Accommodation>
                    @Suppress("UNCHECKED_CAST")
                    val places = arr[7] as List<SavedPlace>
                    @Suppress("UNCHECKED_CAST")
                    val itin = arr[8] as List<ItineraryItem>
                    @Suppress("UNCHECKED_CAST")
                    val expenses = arr[9] as List<Expense>
                    @Suppress("UNCHECKED_CAST")
                    val participants = arr[10] as List<ExpenseParticipant>
                    @Suppress("UNCHECKED_CAST")
                    val settlements = arr[11] as List<Settlement>
                    @Suppress("UNCHECKED_CAST")
                    val checklist = arr[12] as List<ChecklistItem>
                    @Suppress("UNCHECKED_CAST")
                    val journal = arr[13] as List<TravelJournalEntry>

                    val budget = trip?.let {
                        BudgetCalculator.calculateTripBudget(it, vehicles, legs, stays, itin, expenses)
                    }
                    val allMemberPairs = buildList {
                        members.forEach { add(it.id to it.displayName) }
                        passengers.forEach { p ->
                            if (none { it.second.equals(p.name, ignoreCase = true) }) {
                                add(p.id to p.name)
                            }
                        }
                        if (isEmpty() && trip != null) {
                            add((currentUserId ?: "local_guest") to currentUserDisplayName)
                        }
                    }
                    val groupExp = ExpenseSplitter.calculateGroupBalances(expenses, participants, allMemberPairs)
                    val allocation = trip?.let {
                        PassengerAllocator.evaluate(it.travellerCount, vehicles, passengers)
                    }
                    val isCreator = trip == null ||
                        trip.creatorUid == (currentUserId ?: "local_guest") ||
                        trip.creatorUid == "local_guest"

                    TripDetailUiState(
                        trip = trip,
                        members = members,
                        destinations = dests,
                        routeLegs = legs,
                        vehicles = vehicles,
                        passengers = passengers,
                        accommodations = stays,
                        savedPlaces = places,
                        itineraryItems = itin,
                        expenses = expenses,
                        expenseParticipants = participants,
                        settlements = settlements,
                        checklistItems = checklist,
                        journalEntries = journal,
                        budgetSummary = budget,
                        groupExpenseSummary = groupExp,
                        passengerAllocation = allocation,
                        isCurrentUserCreator = isCreator
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TripDetailUiState())

    init {
        viewModelScope.launch {
            val existingTemplates = repository.observeChecklistTemplates().first()
            repository.seedDefaultChecklistTemplatesIfEmpty(existingTemplates)
        }

        if (!currentUserId.isNullOrBlank() && cloudSync != null) {
            // Sync user profile
            viewModelScope.launch {
                val prefs = preferencesRepo.preferences.first()
                cloudSync.upsertUserProfile(
                    UserProfile(
                        uid = currentUserId,
                        displayName = currentUserDisplayName,
                        email = currentUserEmail,
                        defaultCurrency = prefs.defaultCurrencyCode
                    )
                )
            }
            // Observe cloud trips with two-tier Flow error unwrapping
            viewModelScope.launch {
                cloudSync.observeTripsForUser(currentUserId)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        Log.w(TAG, "Cloud trip sync listener error", fsErr ?: error)
                        _statusBanner.value = "Offline or sync paused: ${(fsErr ?: error).localizedMessage ?: "local data active"}"
                    }
                    .collect { remoteTrips ->
                        repository.mergeRemoteTrips(remoteTrips)
                    }
            }
            // Auto-sync pending edits when connectivity returns
            viewModelScope.launch {
                isOnline.filter { it }.collect {
                    val count = repository.syncPendingChanges(currentUserId)
                    if (count > 0) {
                        _statusBanner.value = "Synced $count pending trip(s) to Cloud Firestore."
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showMessage(msg: String) {
        _statusBanner.value = msg
    }

    fun selectTrip(tripId: String) {
        _selectedTripId.value = tripId
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { preferencesRepo.setDarkTheme(enabled) }
    }

    fun setDefaultCurrency(code: String) {
        viewModelScope.launch {
            preferencesRepo.setDefaultCurrency(code)
            if (!currentUserId.isNullOrBlank() && cloudSync != null) {
                cloudSync.upsertUserProfile(
                    UserProfile(
                        uid = currentUserId,
                        displayName = currentUserDisplayName,
                        email = currentUserEmail,
                        defaultCurrency = code
                    )
                )
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            if (!isAuthenticated) {
                _statusBanner.value = "Sign in with Google to sync trips to Cloud Firestore."
                return@launch
            }
            val synced = repository.syncPendingChanges(currentUserId)
            _statusBanner.value = if (synced > 0) {
                "Successfully synced $synced trip(s)."
            } else {
                "All cloud trips are up to date."
            }
        }
    }

    // --- Trip Creation Wizard ---

    fun resetWizard() {
        val defaultCurrency = preferences.value.defaultCurrencyCode
        _wizardState.value = TripWizardState(
            editingTripId = UUID.randomUUID().toString(),
            currencyCode = defaultCurrency,
            passengers = listOf(
                Passenger(
                    name = currentUserDisplayName,
                    linkedUserUid = currentUserId,
                    isCreator = true
                )
            )
        )
    }

    fun loadTripIntoWizard(tripId: String) {
        viewModelScope.launch {
            val detail = selectedTripDetail.value
            val trip = detail.trip?.takeIf { it.id == tripId } ?: return@launch
            _wizardState.value = TripWizardState(
                editingTripId = trip.id,
                currentStep = 0,
                name = trip.name,
                description = trip.description,
                startDateEpochDay = trip.startDateEpochDay,
                endDateEpochDay = trip.endDateEpochDay,
                travellerCount = trip.travellerCount,
                tripType = trip.tripType,
                currencyCode = trip.currencyCode,
                startingLocationName = trip.startingLocationName,
                startingLat = trip.startingLat,
                startingLng = trip.startingLng,
                meetingPointName = trip.meetingPointName,
                returnLocationName = trip.returnLocationName,
                isRoundTrip = trip.isRoundTrip,
                destinations = detail.destinations,
                routeLegs = detail.routeLegs,
                vehicles = detail.vehicles,
                passengers = detail.passengers,
                dailyFoodBudgetPerPersonMinor = trip.dailyFoodBudgetPerPersonMinor
            )
        }
    }

    fun updateWizard(transform: (TripWizardState) -> TripWizardState) {
        _wizardState.update { state ->
            val updated = transform(state)
            val dups = Validators.detectDuplicateDestinations(updated.destinations)
            val returnStop = if (updated.isRoundTrip) updated.returnLocationName else ""
            val refreshedLegs = if (
                updated.startingLocationName != state.startingLocationName ||
                updated.isRoundTrip != state.isRoundTrip ||
                updated.returnLocationName != state.returnLocationName
            ) {
                rebuildEmptyLegsIfNeeded(
                    updated.editingTripId,
                    updated.startingLocationName,
                    updated.destinations,
                    returnStop,
                    updated.routeLegs
                )
            } else {
                updated.routeLegs
            }
            updated.copy(
                routeLegs = refreshedLegs,
                validationError = null,
                duplicateWarning = if (dups.isNotEmpty()) {
                    "Duplicate destination detected: ${dups.joinToString(", ")}"
                } else null
            )
        }
    }

    fun goToWizardStep(step: Int) {
        val current = _wizardState.value
        if (step > current.currentStep && current.currentStep == 0) {
            val check = Validators.validateTripBasics(
                current.name,
                current.startDateEpochDay,
                current.endDateEpochDay,
                current.travellerCount,
                allowDraft = false
            )
            if (!check.isValid) {
                _wizardState.update { it.copy(validationError = check.errorMessage) }
                return
            }
        }
        _wizardState.update { it.copy(currentStep = step.coerceIn(0, 3), validationError = null) }
    }

    fun addDestinationToWizard(
        name: String,
        address: String = "",
        placeId: String? = null,
        lat: Double? = null,
        lng: Double? = null
    ) {
        if (name.trim().isEmpty()) return
        val dest = Destination(
            tripId = _wizardState.value.editingTripId,
            placeId = placeId,
            name = name.trim(),
            address = address.trim(),
            latitude = lat,
            longitude = lng,
            orderIndex = _wizardState.value.destinations.size
        )
        updateWizard { st ->
            val newDests = st.destinations + dest
            val returnStop = if (st.isRoundTrip) st.returnLocationName else ""
            st.copy(
                destinations = newDests,
                routeLegs = rebuildEmptyLegsIfNeeded(st.editingTripId, st.startingLocationName, newDests, returnStop, st.routeLegs)
            )
        }
        // Only trigger live nearby search if Places SDK is enabled
        if (placesService.isLiveApiEnabled && lat != null && lng != null) {
            setDiscoveryDestination(dest.id, dest.name, lat, lng, autoLoadStays = true)
        }
    }

    fun moveWizardDestination(fromIndex: Int, toIndex: Int) {
        updateWizard { st ->
            if (fromIndex !in st.destinations.indices || toIndex !in st.destinations.indices) return@updateWizard st
            val mutable = st.destinations.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            val reindexed = mutable.mapIndexed { idx, d -> d.copy(orderIndex = idx) }
            st.copy(
                destinations = reindexed,
                routeLegs = rebuildEmptyLegsIfNeeded(st.editingTripId, st.startingLocationName, reindexed, st.returnLocationName, st.routeLegs)
            )
        }
    }

    fun removeWizardDestination(destinationId: String) {
        updateWizard { st ->
            val filtered = st.destinations.filterNot { it.id == destinationId }
                .mapIndexed { idx, d -> d.copy(orderIndex = idx) }
            st.copy(
                destinations = filtered,
                routeLegs = rebuildEmptyLegsIfNeeded(st.editingTripId, st.startingLocationName, filtered, st.returnLocationName, st.routeLegs)
            )
        }
    }

    fun updateWizardLegDistance(legId: String, distanceKm: Double?, durationMinutes: Int?) {
        updateWizard { st ->
            st.copy(
                routeLegs = st.routeLegs.map { leg ->
                    if (leg.id == legId) {
                        leg.copy(
                            distanceKm = distanceKm?.takeIf { it > 0.0 },
                            durationMinutes = durationMinutes?.takeIf { it > 0 },
                            isVerifiedRoadRoute = false
                        )
                    } else leg
                }
            )
        }
    }

    fun fetchWizardRoadRoutes() {
        val st = _wizardState.value
        val points = buildList {
            if (st.startingLocationName.isNotBlank()) {
                add(RoutePointDto(st.startingLocationName, st.startingLat, st.startingLng))
            }
            st.destinations.sortedBy { it.orderIndex }.forEach {
                add(RoutePointDto(it.name, it.latitude, it.longitude))
            }
            if (st.isRoundTrip && st.returnLocationName.isNotBlank()) {
                add(RoutePointDto(st.returnLocationName, null, null))
            }
        }
        if (points.size < 2) {
            _wizardState.update { it.copy(routeStatusMessage = "Add a starting location and at least one destination to calculate road routes.") }
            return
        }

        viewModelScope.launch {
            _wizardState.update { it.copy(isLoadingRoute = true, routeStatusMessage = null) }
            val req = RouteComputeRequestDto(
                origin = points.first(),
                destination = points.last(),
                intermediates = if (points.size > 2) points.subList(1, points.size - 1) else emptyList(),
                travelMode = if (st.tripType == TripType.BIKE_TRIP) "TWO_WHEELER" else "DRIVE"
            )
            when (val res = routesRepository.computeRoadRoute(req)) {
                is RouteFetchResult.Success -> {
                    val mapped = res.response.legs.mapIndexed { idx, dto ->
                        val isRet = st.isRoundTrip && idx == res.response.legs.lastIndex
                        RouteLeg(
                            tripId = st.editingTripId,
                            vehicleId = null,
                            fromName = dto.fromName,
                            toName = dto.toName,
                            distanceKm = dto.distanceMeters / 1000.0,
                            durationMinutes = (dto.durationSeconds / 60L).toInt(),
                            encodedPolyline = dto.encodedPolyline,
                            isReturnLeg = isRet,
                            isVerifiedRoadRoute = true,
                            orderIndex = idx
                        )
                    }
                    _wizardState.update {
                        it.copy(
                            isLoadingRoute = false,
                            routeLegs = mapped,
                            routeStatusMessage = "Verified road route calculated via Google Routes proxy."
                        )
                    }
                }
                is RouteFetchResult.ManualMode -> {
                    val skeleton = rebuildEmptyLegsIfNeeded(st.editingTripId, st.startingLocationName, st.destinations, if (st.isRoundTrip) st.returnLocationName else "", st.routeLegs)
                    _wizardState.update {
                        it.copy(
                            isLoadingRoute = false,
                            routeLegs = skeleton,
                            routeStatusMessage = res.message
                        )
                    }
                }
                is RouteFetchResult.NotConfigured -> {
                    val skeleton = rebuildEmptyLegsIfNeeded(st.editingTripId, st.startingLocationName, st.destinations, if (st.isRoundTrip) st.returnLocationName else "", st.routeLegs)
                    _wizardState.update {
                        it.copy(
                            isLoadingRoute = false,
                            routeLegs = skeleton,
                            routeStatusMessage = res.message
                        )
                    }
                }
                is RouteFetchResult.Error -> {
                    _wizardState.update {
                        it.copy(
                            isLoadingRoute = false,
                            routeStatusMessage = "Route calculation error: ${res.message}"
                        )
                    }
                }
            }
        }
    }

    private fun rebuildEmptyLegsIfNeeded(
        tripId: String,
        startName: String,
        destinations: List<Destination>,
        returnName: String,
        existing: List<RouteLeg>
    ): List<RouteLeg> {
        val stops = buildList {
            if (startName.isNotBlank()) add(startName)
            destinations.sortedBy { it.orderIndex }.forEach { add(it.name) }
            if (returnName.isNotBlank()) add(returnName)
        }
        if (stops.size < 2) return emptyList()
        val existingByPair = existing.filter { it.vehicleId == null }.associateBy { "${it.fromName}->${it.toName}" }
        val result = mutableListOf<RouteLeg>()
        for (i in 0 until stops.lastIndex) {
            val from = stops[i]
            val to = stops[i + 1]
            val isRet = returnName.isNotBlank() && i == stops.lastIndex - 1
            val prev = existingByPair["$from->$to"]
            result.add(
                prev?.copy(orderIndex = i, isReturnLeg = isRet) ?: RouteLeg(
                    tripId = tripId,
                    vehicleId = null,
                    fromName = from,
                    toName = to,
                    isReturnLeg = isRet,
                    orderIndex = i
                )
            )
        }
        return result
    }

    fun addOrUpdateWizardVehicle(vehicle: Vehicle) {
        updateWizard { st ->
            val exists = st.vehicles.any { it.id == vehicle.id }
            val list = if (exists) {
                st.vehicles.map { if (it.id == vehicle.id) vehicle else it }
            } else {
                st.vehicles + vehicle.copy(tripId = st.editingTripId)
            }
            st.copy(vehicles = list)
        }
    }

    fun removeWizardVehicle(vehicleId: String) {
        updateWizard { st ->
            st.copy(
                vehicles = st.vehicles.filterNot { it.id == vehicleId },
                passengers = st.passengers.map { p ->
                    if (p.assignedVehicleId == vehicleId) p.copy(assignedVehicleId = null) else p
                }
            )
        }
    }

    fun addWizardPassenger(name: String, vehicleId: String?) {
        if (name.trim().isEmpty()) return
        updateWizard { st ->
            st.copy(
                passengers = st.passengers + Passenger(
                    tripId = st.editingTripId,
                    name = name.trim(),
                    assignedVehicleId = vehicleId
                )
            )
        }
    }

    fun assignWizardPassenger(passengerId: String, vehicleId: String?) {
        updateWizard { st ->
            st.copy(
                passengers = st.passengers.map { p ->
                    if (p.id == passengerId) p.copy(assignedVehicleId = vehicleId) else p
                }
            )
        }
    }

    fun removeWizardPassenger(passengerId: String) {
        updateWizard { st ->
            st.copy(passengers = st.passengers.filterNot { it.id == passengerId })
        }
    }

    fun saveWizardTrip(asDraft: Boolean, onSaved: (String) -> Unit) {
        val st = _wizardState.value
        val check = Validators.validateTripBasics(
            st.name,
            st.startDateEpochDay,
            st.endDateEpochDay,
            st.travellerCount,
            allowDraft = asDraft
        )
        if (!check.isValid) {
            _wizardState.update { it.copy(validationError = check.errorMessage) }
            return
        }

        viewModelScope.launch {
            val today = DateUtils.todayEpochDay()
            val derivedStatus = when {
                asDraft -> TripStatus.DRAFT
                st.endDateEpochDay < today -> TripStatus.COMPLETED
                st.startDateEpochDay <= today && st.endDateEpochDay >= today -> TripStatus.ACTIVE
                else -> TripStatus.UPCOMING
            }

            val trip = Trip(
                id = st.editingTripId,
                creatorUid = currentUserId ?: "local_guest",
                name = st.name.trim(),
                description = st.description.trim(),
                startDateEpochDay = st.startDateEpochDay,
                endDateEpochDay = st.endDateEpochDay,
                numberOfDays = st.numberOfDays,
                travellerCount = st.travellerCount,
                tripType = st.tripType,
                currencyCode = st.currencyCode,
                status = derivedStatus,
                dailyFoodBudgetPerPersonMinor = st.dailyFoodBudgetPerPersonMinor,
                startingLocationName = st.startingLocationName.trim(),
                startingLat = st.startingLat,
                startingLng = st.startingLng,
                meetingPointName = st.meetingPointName.trim(),
                returnLocationName = if (st.isRoundTrip) st.returnLocationName.trim() else "",
                isRoundTrip = st.isRoundTrip,
                isDraft = asDraft,
                memberUids = listOfNotNull(currentUserId ?: "local_guest")
            )

            repository.saveTrip(trip, currentUserId)
            repository.replaceDestinations(trip.id, st.destinations)
            val legs = st.routeLegs.ifEmpty {
                rebuildEmptyLegsIfNeeded(trip.id, trip.startingLocationName, st.destinations, trip.returnLocationName, emptyList())
            }
            repository.replaceRouteLegs(trip.id, legs)

            st.vehicles.forEach { repository.saveVehicle(it.copy(tripId = trip.id)) }
            st.passengers.forEach { repository.savePassenger(it.copy(tripId = trip.id)) }

            // Ensure creator is registered as a TripMember
            repository.saveMember(
                TripMember(
                    id = "creator_${trip.id}",
                    tripId = trip.id,
                    userUid = currentUserId ?: "local_guest",
                    displayName = currentUserDisplayName,
                    email = currentUserEmail.takeIf { it.isNotBlank() },
                    role = GroupRole.CREATOR
                )
            )

            _selectedTripId.value = trip.id
            _statusBanner.value = if (asDraft) "Draft saved locally." else "Trip '${trip.name}' saved!"
            onSaved(trip.id)
        }
    }

    // --- Trip Detail Actions ---

    fun deleteTrip(tripId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTrip(tripId, currentUserId)
            if (_selectedTripId.value == tripId) _selectedTripId.value = null
            _statusBanner.value = "Trip deleted."
            onDeleted()
        }
    }

    fun updateTripStatus(trip: Trip, newStatus: TripStatus) {
        viewModelScope.launch {
            repository.saveTrip(trip.copy(status = newStatus, isDraft = newStatus == TripStatus.DRAFT), currentUserId)
        }
    }

    fun updateTripFoodBudget(trip: Trip, dailyFoodPerPersonMinor: Long) {
        viewModelScope.launch {
            repository.saveTrip(trip.copy(dailyFoodBudgetPerPersonMinor = dailyFoodPerPersonMinor.coerceAtLeast(0L)), currentUserId)
            _statusBanner.value = "Food budget updated."
        }
    }

    fun addDestinationToTrip(tripId: String, name: String, address: String = "", lat: Double? = null, lng: Double? = null) {
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            val detail = selectedTripDetail.value
            val dest = Destination(
                tripId = tripId,
                name = name.trim(),
                address = address.trim(),
                latitude = lat,
                longitude = lng,
                orderIndex = detail.destinations.size
            )
            repository.saveDestination(dest)
            val trip = detail.trip
            if (trip != null) {
                val updatedDests = detail.destinations + dest
                val newLegs = rebuildEmptyLegsIfNeeded(tripId, trip.startingLocationName, updatedDests, trip.returnLocationName, detail.routeLegs)
                repository.replaceRouteLegs(tripId, newLegs)
            }
            if (lat != null && lng != null) {
                setDiscoveryDestination(dest.id, dest.name, lat, lng, autoLoadStays = true)
            }
        }
    }

    fun reorderTripDestinations(tripId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            val detail = selectedTripDetail.value
            val list = detail.destinations.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices) return@launch
            val item = list.removeAt(fromIndex)
            list.add(toIndex, item)
            repository.replaceDestinations(tripId, list)
            detail.trip?.let { trip ->
                val newLegs = rebuildEmptyLegsIfNeeded(tripId, trip.startingLocationName, list, trip.returnLocationName, detail.routeLegs)
                repository.replaceRouteLegs(tripId, newLegs)
            }
        }
    }

    fun removeDestinationFromTrip(tripId: String, destinationId: String) {
        viewModelScope.launch {
            repository.deleteDestination(destinationId)
            val detail = selectedTripDetail.value
            val remaining = detail.destinations.filterNot { it.id == destinationId }
            repository.replaceDestinations(tripId, remaining)
            detail.trip?.let { trip ->
                val newLegs = rebuildEmptyLegsIfNeeded(tripId, trip.startingLocationName, remaining, trip.returnLocationName, detail.routeLegs)
                repository.replaceRouteLegs(tripId, newLegs)
            }
        }
    }

    fun updateTripRouteEndpoints(
        trip: Trip,
        startingLocation: String,
        isRoundTrip: Boolean,
        returnLocation: String
    ) {
        viewModelScope.launch {
            val cleanStart = startingLocation.trim()
            val cleanReturn = if (isRoundTrip) returnLocation.trim() else ""
            val updatedTrip = trip.copy(
                startingLocationName = cleanStart,
                isRoundTrip = isRoundTrip,
                returnLocationName = cleanReturn
            )
            repository.saveTrip(updatedTrip, currentUserId)
            val detail = selectedTripDetail.value
            val newLegs = rebuildEmptyLegsIfNeeded(
                trip.id,
                cleanStart,
                detail.destinations,
                cleanReturn,
                detail.routeLegs
            )
            repository.replaceRouteLegs(trip.id, newLegs)
            _statusBanner.value = "Route endpoints updated."
        }
    }

    fun updateRouteLegManualDistance(tripId: String, legId: String, distanceKm: Double?, durationMinutes: Int?) {
        viewModelScope.launch {
            val updated = selectedTripDetail.value.routeLegs.map { leg ->
                if (leg.id == legId) {
                    leg.copy(
                        distanceKm = distanceKm?.takeIf { it > 0.0 },
                        durationMinutes = durationMinutes?.takeIf { it > 0 },
                        isVerifiedRoadRoute = false
                    )
                } else leg
            }
            repository.replaceRouteLegs(tripId, updated)
        }
    }

    fun saveVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            repository.saveVehicle(vehicle)
            _statusBanner.value = "Vehicle '${vehicle.displayName}' saved."
        }
    }

    fun deleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            repository.deleteVehicle(vehicleId)
        }
    }

    fun savePassenger(passenger: Passenger) {
        viewModelScope.launch { repository.savePassenger(passenger) }
    }

    fun deletePassenger(passengerId: String) {
        viewModelScope.launch { repository.deletePassenger(passengerId) }
    }

    fun addTripMember(tripId: String, name: String, role: GroupRole) {
        if (name.trim().isEmpty()) return
        viewModelScope.launch {
            val member = TripMember(
                tripId = tripId,
                userUid = "member_${UUID.randomUUID().toString().take(8)}",
                displayName = name.trim(),
                role = role
            )
            repository.saveMember(member)
            repository.savePassenger(Passenger(tripId = tripId, name = name.trim(), linkedUserUid = member.userUid))
            _statusBanner.value = "Added ${member.displayName} (${role.label})."
        }
    }

    fun removeTripMember(memberId: String) {
        viewModelScope.launch { repository.deleteMember(memberId) }
    }

    // --- Accommodation & Saved Places ---

    fun saveAccommodation(stay: Accommodation) {
        viewModelScope.launch {
            repository.saveAccommodation(stay)
            _statusBanner.value = "Stay '${stay.propertyName}' saved to trip budget."
        }
    }

    fun deleteAccommodation(stayId: String) {
        viewModelScope.launch { repository.deleteAccommodation(stayId) }
    }

    fun saveDiscoveredPlace(place: SavedPlace, tripId: String? = _selectedTripId.value) {
        viewModelScope.launch {
            repository.savePlace(place.copy(tripId = tripId))
            _statusBanner.value = "Saved '${place.name}'."
        }
    }

    fun deleteSavedPlace(id: String) {
        viewModelScope.launch { repository.deleteSavedPlace(id) }
    }

    // --- Itinerary ---

    fun saveItineraryItem(item: ItineraryItem) {
        viewModelScope.launch {
            repository.saveItineraryItem(item)
            _statusBanner.value = "Itinerary item saved."
        }
    }

    fun deleteItineraryItem(itemId: String) {
        viewModelScope.launch { repository.deleteItineraryItem(itemId) }
    }

    fun moveItineraryItem(item: ItineraryItem, deltaOrder: Int) {
        viewModelScope.launch {
            val sameDay = selectedTripDetail.value.itineraryItems
                .filter { it.dayNumber == item.dayNumber }
                .sortedBy { it.orderIndex }
                .toMutableList()
            val idx = sameDay.indexOfFirst { it.id == item.id }
            val target = idx + deltaOrder
            if (idx !in sameDay.indices || target !in sameDay.indices) return@launch
            val moved = sameDay.removeAt(idx)
            sameDay.add(target, moved)
            repository.saveItineraryItems(sameDay.mapIndexed { i, it -> it.copy(orderIndex = i) })
        }
    }

    fun moveItineraryItemToDay(item: ItineraryItem, newDay: Int) {
        viewModelScope.launch {
            val trip = selectedTripDetail.value.trip
            val targetDate = if (trip != null && trip.startDateEpochDay > 0L) {
                trip.startDateEpochDay + (newDay - 1).coerceAtLeast(0)
            } else item.dateEpochDay
            repository.saveItineraryItem(item.copy(dayNumber = newDay.coerceAtLeast(1), dateEpochDay = targetDate))
        }
    }

    // --- Expenses & Settlements ---

    fun saveExpenseWithSplit(
        expense: Expense,
        selectedParticipants: List<Pair<String, String>>,
        customSharesMinor: Map<String, Long> = emptyMap()
    ): Result<Unit> {
        val check = Validators.validateExpense(expense.description, expense.amountMinor)
        if (!check.isValid) {
            return Result.failure(IllegalArgumentException(check.errorMessage ?: "Invalid expense"))
        }

        val participants: List<ExpenseParticipant> = when {
            !expense.isShared || expense.splitMethod == SplitMethod.PERSONAL -> {
                listOf(
                    ExpenseParticipant(
                        expenseId = expense.id,
                        tripId = expense.tripId,
                        participantId = expense.payerId,
                        participantName = expense.payerName,
                        shareAmountMinor = expense.amountMinor
                    )
                )
            }
            expense.splitMethod == SplitMethod.CUSTOM -> {
                val triples = selectedParticipants.map { (id, name) ->
                    Triple(id, name, customSharesMinor[id] ?: 0L)
                }
                val res = ExpenseSplitter.splitCustom(expense.id, expense.tripId, expense.amountMinor, triples)
                if (res.isFailure) return Result.failure(res.exceptionOrNull()!!)
                res.getOrThrow()
            }
            else -> {
                ExpenseSplitter.splitEqually(expense.id, expense.tripId, expense.amountMinor, selectedParticipants)
            }
        }

        viewModelScope.launch {
            val trip = selectedTripDetail.value.trip
            repository.saveExpense(expense, participants, trip, currentUserId)
            _statusBanner.value = "Expense '${expense.description}' logged."
        }
        return Result.success(Unit)
    }

    fun deleteExpense(tripId: String, expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(tripId, expenseId, currentUserId)
            _statusBanner.value = "Expense removed."
        }
    }

    fun confirmSettlement(transfer: SuggestedTransfer, tripId: String) {
        viewModelScope.launch {
            val trip = selectedTripDetail.value.trip
            val settlement = Settlement(
                tripId = tripId,
                fromParticipantId = transfer.fromParticipantId,
                fromName = transfer.fromName,
                toParticipantId = transfer.toParticipantId,
                toName = transfer.toName,
                amountMinor = transfer.amountMinor,
                isSettled = true,
                confirmedByUid = currentUserId ?: "local_guest"
            )
            repository.saveSettlement(settlement, trip, currentUserId)
            _statusBanner.value = "Settlement confirmed: ${transfer.fromName} -> ${transfer.toName}"
        }
    }

    // --- Checklist & Journal ---

    fun addChecklistItem(tripId: String?, title: String, category: String = "Essentials", templateName: String? = null) {
        if (title.trim().isEmpty()) return
        viewModelScope.launch {
            repository.saveChecklistItem(
                ChecklistItem(
                    tripId = tripId,
                    templateName = templateName,
                    title = title.trim(),
                    category = category
                )
            )
        }
    }

    fun toggleChecklistItem(item: ChecklistItem) {
        viewModelScope.launch {
            repository.saveChecklistItem(item.copy(isCompleted = !item.isCompleted))
        }
    }

    fun deleteChecklistItem(id: String) {
        viewModelScope.launch { repository.deleteChecklistItem(id) }
    }

    fun applyChecklistTemplateToTrip(tripId: String, templateName: String) {
        viewModelScope.launch {
            val items = checklistTemplates.value
                .filter { it.templateName == templateName }
                .map {
                    ChecklistItem(
                        tripId = tripId,
                        title = it.title,
                        category = it.category,
                        isCompleted = false
                    )
                }
            if (items.isNotEmpty()) {
                repository.saveChecklistItems(items)
                _statusBanner.value = "Applied '$templateName' (${items.size} items)."
            }
        }
    }

    fun saveJournalEntry(entry: TravelJournalEntry) {
        viewModelScope.launch {
            repository.saveJournalEntry(entry.copy(createdByUid = currentUserId ?: "local_guest"))
            _statusBanner.value = "Journal memory saved."
        }
    }

    fun deleteJournalEntry(id: String) {
        viewModelScope.launch { repository.deleteJournalEntry(id) }
    }

    // --- Places Autocomplete & 5-Tab Discovery ---

    fun searchPlaceAutocomplete(query: String) {
        _discoveryState.update { it.copy(searchQuery = query, autocompleteError = null) }
        if (!placesService.isLiveApiEnabled || query.trim().length < 2) {
            _discoveryState.update { it.copy(autocompleteSuggestions = emptyList()) }
            return
        }
        viewModelScope.launch {
            val res = placesService.searchAutocomplete(query)
            res.onSuccess { list ->
                _discoveryState.update { it.copy(autocompleteSuggestions = list, autocompleteError = null) }
            }.onFailure { err ->
                _discoveryState.update {
                    it.copy(
                        autocompleteSuggestions = emptyList(),
                        autocompleteError = err.localizedMessage
                    )
                }
            }
        }
    }

    fun resolvePlaceSuggestion(suggestion: PlaceSuggestion, onResolved: (ResolvedPlace) -> Unit) {
        viewModelScope.launch {
            val res = placesService.fetchPlaceDetails(suggestion.placeId)
            res.onSuccess { resolved ->
                _discoveryState.update { it.copy(autocompleteSuggestions = emptyList()) }
                onResolved(resolved)
            }.onFailure {
                onResolved(ResolvedPlace(suggestion.placeId, suggestion.primaryText, suggestion.secondaryText, null, null))
            }
        }
    }

    fun setDiscoveryDestination(
        destinationId: String?,
        name: String,
        lat: Double?,
        lng: Double?,
        autoLoadStays: Boolean = true
    ) {
        _discoveryState.update {
            it.copy(
                selectedDestinationId = destinationId,
                selectedDestinationName = name,
                selectedLat = lat,
                selectedLng = lng,
                activeCategory = DiscoveryCategory.STAYS,
                radiusMeters = 5000,
                resultsByCategory = emptyMap()
            )
        }
        if (autoLoadStays) {
            loadDiscoveryCategory(DiscoveryCategory.STAYS, radiusOverride = 5000)
        }
    }

    fun selectDiscoveryCategory(category: DiscoveryCategory) {
        val current = _discoveryState.value
        _discoveryState.update { it.copy(activeCategory = category) }
        // Load on demand only if live API is enabled and not yet loaded
        if (placesService.isLiveApiEnabled && current.resultsByCategory[category] == null) {
            loadDiscoveryCategory(category)
        }
    }

    fun updateDiscoveryRadius(radiusMeters: Int) {
        val cat = _discoveryState.value.activeCategory
        _discoveryState.update { it.copy(radiusMeters = radiusMeters.coerceIn(1000, 50000)) }
        if (placesService.isLiveApiEnabled) {
            loadDiscoveryCategory(cat, radiusOverride = radiusMeters)
        }
    }

    fun updateDiscoveryFilters(minRating: Double? = null, maxPriceMinor: Long? = null, categoryFilter: String? = null) {
        _discoveryState.update { st ->
            st.copy(
                minRatingFilter = minRating ?: st.minRatingFilter,
                maxPriceMinorFilter = maxPriceMinor,
                categoryFilter = categoryFilter ?: st.categoryFilter
            )
        }
    }

    fun loadDiscoveryCategory(category: DiscoveryCategory, radiusOverride: Int? = null) {
        val st = _discoveryState.value
        val radius = radiusOverride ?: st.radiusMeters
        val lat = st.selectedLat
        val lng = st.selectedLng

        if (!placesService.isLiveApiEnabled) {
            _discoveryState.update {
                it.copy(
                    resultsByCategory = it.resultsByCategory + (category to DiscoveryResult.ManualMode(
                        "Manual Mode is active (no Google Places API key required). Add your own ${category.label.lowercase()} manually below."
                    ))
                )
            }
            return
        }

        if (lat == null || lng == null) {
            _discoveryState.update {
                it.copy(
                    resultsByCategory = it.resultsByCategory + (category to DiscoveryResult.Error(
                        "Select a destination with map coordinates using Places Search to run Nearby Search within ${radius / 1000} km."
                    ))
                )
            }
            return
        }

        viewModelScope.launch {
            _discoveryState.update {
                it.copy(resultsByCategory = it.resultsByCategory + (category to DiscoveryResult.Loading))
            }
            val result = placesService.searchNearby(lat, lng, category, radius)
            _discoveryState.update {
                it.copy(resultsByCategory = it.resultsByCategory + (category to result))
            }
        }
    }
}
