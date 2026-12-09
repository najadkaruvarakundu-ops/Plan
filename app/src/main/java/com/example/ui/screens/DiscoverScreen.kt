package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.remote.AppModeConfig
import com.example.data.remote.DiscoveryResult
import com.example.domain.models.*
import com.example.services.MapsNavigationHelper
import com.example.ui.components.ApiConfigNoticeCard
import com.example.ui.components.GoogleAttributionFooter
import com.example.ui.components.ManualModeIndicatorBar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.DiscoveryUiState
import com.example.viewmodel.HomeDashboardState
import com.example.viewmodel.TripMateViewModel
import java.util.Locale

@Composable
fun DiscoverScreen(
    discoveryState: DiscoveryUiState,
    homeState: HomeDashboardState,
    savedPlaces: List<SavedPlace>,
    defaultCurrencyCode: String,
    viewModel: TripMateViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var searchInput by remember { mutableStateOf(discoveryState.searchQuery) }
    var customRadiusText by remember { mutableStateOf((discoveryState.radiusMeters / 1000).toString()) }
    var selectedTripIdForManual by remember(homeState.allTrips, viewModel.selectedTripId.value) {
        mutableStateOf(
            homeState.allTrips.firstOrNull { it.trip.id == viewModel.selectedTripId.value }?.trip?.id
                ?: homeState.allTrips.firstOrNull()?.trip?.id
        )
    }

    var showManualStayDialog by remember { mutableStateOf(false) }
    var editingStay by remember { mutableStateOf<Accommodation?>(null) }
    var showManualSpotDialog by remember { mutableStateOf(false) }
    var stayCandidate by remember { mutableStateOf<SavedPlace?>(null) }
    var fuelStationCandidate by remember { mutableStateOf<SavedPlace?>(null) }
    var activityCandidate by remember { mutableStateOf<SavedPlace?>(null) }

    val activeTrip = homeState.allTrips.firstOrNull { it.trip.id == selectedTripIdForManual }?.trip
        ?: homeState.allTrips.firstOrNull()?.trip
    val activeCurrency = activeTrip?.currencyCode ?: defaultCurrencyCode
    val activeCategory = discoveryState.activeCategory
    val activeResult = discoveryState.resultsByCategory[activeCategory] ?: DiscoveryResult.Idle

    val filteredSavedPlaces = remember(savedPlaces, activeCategory, searchInput) {
        val query = searchInput.trim().lowercase()
        savedPlaces.filter { place ->
            place.category == activeCategory && (
                query.isEmpty() ||
                    place.name.lowercase().contains(query) ||
                    place.address.lowercase().contains(query) ||
                    place.subCategory.lowercase().contains(query)
                )
        }
    }

    val filteredSavedStays = remember(homeState.savedStays, searchInput) {
        val query = searchInput.trim().lowercase()
        homeState.savedStays.filter { stay ->
            query.isEmpty() ||
                stay.propertyName.lowercase().contains(query) ||
                stay.destinationName.lowercase().contains(query) ||
                stay.category.lowercase().contains(query)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Explore & Saved Spots", style = MaterialTheme.typography.headlineLarge)
            Text(
                if (AppModeConfig.IS_MANUAL_MODE_ACTIVE) {
                    "Manually add & organize Stays, Attractions, Restaurants, Activities & Fuel Stations — zero fake ratings or prices"
                } else {
                    "Explore Stays, Attractions, Restaurants, Activities & Fuel Stations — zero invented prices"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (AppModeConfig.IS_MANUAL_MODE_ACTIVE) {
            item { ManualModeIndicatorBar(compact = false) }
        }

        // Filter / Search Box
        item {
            OutlinedTextField(
                value = searchInput,
                onValueChange = {
                    searchInput = it
                    if (AppModeConfig.IS_PLACES_SDK_ENABLED) {
                        viewModel.searchPlaceAutocomplete(it)
                    }
                },
                label = {
                    Text(
                        if (AppModeConfig.IS_PLACES_SDK_ENABLED) "Search Destination (Google Places)"
                        else "Filter Your Saved Stays & Spots"
                    )
                },
                placeholder = { Text("e.g., Munnar, Tea Valley Resort, IndianOil...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchInput.isNotEmpty()) {
                        IconButton(onClick = { searchInput = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input")
            )

            if (AppModeConfig.IS_PLACES_SDK_ENABLED && discoveryState.autocompleteSuggestions.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        discoveryState.autocompleteSuggestions.take(5).forEach { suggestion ->
                            TextButton(
                                onClick = {
                                    viewModel.resolvePlaceSuggestion(suggestion) { resolved ->
                                        searchInput = resolved.name.ifBlank { suggestion.primaryText }
                                        viewModel.setDiscoveryDestination(
                                            destinationId = null,
                                            name = resolved.name.ifBlank { suggestion.primaryText },
                                            lat = resolved.latitude,
                                            lng = resolved.longitude,
                                            autoLoadStays = true
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(suggestion.fullText, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Trip selector so manual stays & spots link cleanly to the user's chosen trip
        if (homeState.allTrips.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Link Added Items to Trip:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(homeState.allTrips, key = { it.trip.id }) { summary ->
                            FilterChip(
                                selected = activeTrip?.id == summary.trip.id,
                                onClick = {
                                    selectedTripIdForManual = summary.trip.id
                                    viewModel.selectTrip(summary.trip.id)
                                },
                                label = { Text(summary.trip.name) }
                            )
                        }
                    }
                }
            }
        }

        // 5 Category Tabs
        item {
            ScrollableTabRow(
                selectedTabIndex = DiscoveryCategory.entries.indexOf(activeCategory),
                edgePadding = 0.dp
            ) {
                DiscoveryCategory.entries.forEach { cat ->
                    Tab(
                        selected = activeCategory == cat,
                        onClick = { viewModel.selectDiscoveryCategory(cat) },
                        text = { Text(cat.label) },
                        modifier = Modifier.testTag("discover_tab_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Primary Manual Add Action for the active category (Works 100% API-independent!)
        item {
            val addLabel = when (activeCategory) {
                DiscoveryCategory.STAYS -> "Add Hotel / Homestay Manually"
                DiscoveryCategory.ATTRACTIONS -> "Add Tourist Attraction Manually"
                DiscoveryCategory.RESTAURANTS -> "Add Restaurant / Cafe Manually"
                DiscoveryCategory.ACTIVITIES -> "Add Activity Manually"
                DiscoveryCategory.FUEL -> "Add Fuel / EV Station Manually"
            }
            val addIcon = when (activeCategory) {
                DiscoveryCategory.STAYS -> Icons.Rounded.Hotel
                DiscoveryCategory.ATTRACTIONS -> Icons.Rounded.Landscape
                DiscoveryCategory.RESTAURANTS -> Icons.Rounded.Restaurant
                DiscoveryCategory.ACTIVITIES -> Icons.Rounded.Hiking
                DiscoveryCategory.FUEL -> Icons.Rounded.LocalGasStation
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        if (activeCategory == DiscoveryCategory.STAYS && activeTrip != null) {
                            showManualStayDialog = true
                        } else {
                            showManualSpotDialog = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("discover_add_manual_button")
                ) {
                    Icon(addIcon, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(addLabel)
                }

                if (discoveryState.selectedDestinationName.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            MapsNavigationHelper.openSinglePlaceInMaps(
                                context,
                                "${activeCategory.label} near ${discoveryState.selectedDestinationName}",
                                discoveryState.selectedLat,
                                discoveryState.selectedLng
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("discover_open_maps_intent_button")
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = "Open in Google Maps")
                    }
                }
            }
        }

        // Optional live Places radius/rating filters (shown ONLY when Places SDK is enabled)
        if (AppModeConfig.IS_PLACES_SDK_ENABLED) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5000, 10000, 25000).forEach { r ->
                            FilterChip(
                                selected = discoveryState.radiusMeters == r,
                                onClick = {
                                    customRadiusText = (r / 1000).toString()
                                    viewModel.updateDiscoveryRadius(r)
                                },
                                label = { Text("${r / 1000} km") }
                            )
                        }
                        OutlinedTextField(
                            value = customRadiusText,
                            onValueChange = {
                                customRadiusText = it
                                it.toIntOrNull()?.takeIf { km -> km in 1..50 }?.let { km ->
                                    viewModel.updateDiscoveryRadius(km * 1000)
                                }
                            },
                            label = { Text("Custom km") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(105.dp)
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0.0 to "Any Rating", 3.5 to "3.5★+", 4.0 to "4.0★+", 4.5 to "4.5★+")) { (rating, label) ->
                            FilterChip(
                                selected = discoveryState.minRatingFilter == rating,
                                onClick = { viewModel.updateDiscoveryFilters(minRating = rating) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            when (activeResult) {
                DiscoveryResult.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is DiscoveryResult.NotConfigured -> {
                    item { ApiConfigNoticeCard(title = "Places SDK Setup", message = activeResult.message) }
                }
                is DiscoveryResult.Error -> {
                    item { ApiConfigNoticeCard(title = "Discovery Notice", message = activeResult.message) }
                }
                is DiscoveryResult.Success -> {
                    val filteredPlaces = activeResult.places.filter { (it.rating ?: 5.0) >= discoveryState.minRatingFilter }
                    items(filteredPlaces, key = { it.placeId.ifBlank { it.id } }) { place ->
                        DiscoveredPlaceCard(
                            place = place,
                            currencyCode = activeCurrency,
                            onOpenMap = { MapsNavigationHelper.openSinglePlaceInMaps(context, place.name, place.latitude, place.longitude) },
                            onPrimaryAction = {
                                when (place.category) {
                                    DiscoveryCategory.STAYS -> stayCandidate = place
                                    DiscoveryCategory.FUEL -> fuelStationCandidate = place
                                    DiscoveryCategory.ACTIVITIES -> activityCandidate = place
                                    else -> viewModel.saveDiscoveredPlace(place, activeTrip?.id)
                                }
                            }
                        )
                    }
                    item { GoogleAttributionFooter() }
                }
                else -> Unit
            }
        }

        // STAYS TAB: Display all manually saved Accommodations (Room DB)
        if (activeCategory == DiscoveryCategory.STAYS) {
            item {
                SectionHeader(
                    title = "Saved Hotels & Homestays (${filteredSavedStays.size})",
                    subtitle = if (activeTrip == null) "Create a trip to include stay costs in trip budgets" else "Saved offline in Room & synced to trip budget"
                )
            }

            if (filteredSavedStays.isEmpty() && filteredSavedPlaces.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No stays added yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Tap 'Add Hotel / Homestay Manually' above to save property names, nights, rooms, and nightly prices. TripMate never shows fake hotel availability or invented prices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSavedStays, key = { it.id }) { stay ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stay.propertyName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${stay.category} • ${stay.destinationName.ifBlank { "Destination" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = { editingStay = stay }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit stay")
                                    }
                                    IconButton(onClick = { viewModel.deleteAccommodation(stay.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete stay", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Text(
                                "${DateUtils.formatDateRange(stay.checkInEpochDay, stay.checkOutEpochDay)} • ${stay.numberOfNights} night(s) × ${stay.numberOfRooms} room(s)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stay.nightlyRateMinor?.let {
                                        "Rate: ${CurrencyFormatter.format(it, activeCurrency)}/night"
                                    } ?: "Price not entered",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = CurrencyFormatter.format(stay.totalStayExpenseMinor, activeCurrency),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    MapsNavigationHelper.openSinglePlaceInMaps(
                                        context,
                                        "${stay.propertyName} ${stay.destinationName}",
                                        null,
                                        null
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open in Google Maps")
                            }
                        }
                    }
                }
            }
        }

        // ALL SAVED SPOTS FOR ACTIVE CATEGORY (Attractions, Restaurants, Activities, Fuel, or standalone Stays)
        if (activeCategory != DiscoveryCategory.STAYS || filteredSavedPlaces.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Saved ${activeCategory.label} (${filteredSavedPlaces.size})",
                    subtitle = "Stored locally in Room database — available offline"
                )
            }

            if (filteredSavedPlaces.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No ${activeCategory.label.lowercase()} saved yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Add your own ${activeCategory.label.lowercase()} manually above to build your offline travel guide and optionally add stops to your itinerary.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredSavedPlaces, key = { it.id }) { place ->
                    ManualSavedSpotCard(
                        place = place,
                        currencyCode = activeCurrency,
                        hasActiveTrip = activeTrip != null,
                        onOpenInMaps = {
                            MapsNavigationHelper.openSinglePlaceInMaps(
                                context,
                                "${place.name} ${place.address}".trim(),
                                place.latitude,
                                place.longitude
                            )
                        },
                        onAddToItinerary = {
                            if (activeTrip != null) {
                                viewModel.saveItineraryItem(
                                    ItineraryItem(
                                        tripId = activeTrip.id,
                                        dayNumber = 1,
                                        dateEpochDay = activeTrip.startDateEpochDay,
                                        destinationName = place.address,
                                        visitLocation = place.name,
                                        activityFeeMinor = place.manualEstimatedFeeMinor ?: 0L,
                                        notes = place.manualFuelPriceNote ?: ""
                                    )
                                )
                            }
                        },
                        onDelete = { viewModel.deleteSavedPlace(place.id) }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    // Manual Stay Dialog (directly saves to Room Accommodations & Trip Budget)
    if (showManualStayDialog && activeTrip != null) {
        StayEditorDialog(
            tripId = activeTrip.id,
            currencyCode = activeTrip.currencyCode,
            defaultDestName = discoveryState.selectedDestinationName.ifBlank { activeTrip.name },
            defaultCheckIn = activeTrip.startDateEpochDay,
            defaultCheckOut = (activeTrip.startDateEpochDay + 1L).coerceAtMost(activeTrip.endDateEpochDay),
            defaultGuests = activeTrip.travellerCount,
            onDismiss = { showManualStayDialog = false },
            onSave = { stay ->
                viewModel.saveAccommodation(stay)
                showManualStayDialog = false
            }
        )
    }

    if (editingStay != null) {
        StayEditorDialog(
            tripId = editingStay!!.tripId,
            currencyCode = activeCurrency,
            defaultDestName = editingStay!!.destinationName,
            defaultCheckIn = editingStay!!.checkInEpochDay,
            defaultCheckOut = editingStay!!.checkOutEpochDay,
            defaultGuests = editingStay!!.numberOfGuests,
            existingStay = editingStay,
            onDismiss = { editingStay = null },
            onSave = { stay ->
                viewModel.saveAccommodation(stay)
                editingStay = null
            }
        )
    }

    // Manual Spot Editor Dialog (Attractions, Restaurants, Activities, Fuel Stations, or standalone Stay note)
    if (showManualSpotDialog) {
        ManualSpotEditorDialog(
            category = activeCategory,
            defaultDestination = discoveryState.selectedDestinationName,
            currencyCode = activeCurrency,
            hasActiveTrip = activeTrip != null,
            onDismiss = { showManualSpotDialog = false },
            onSave = { savedPlace, alsoAddToItinerary ->
                viewModel.saveDiscoveredPlace(savedPlace, activeTrip?.id)
                if (alsoAddToItinerary && activeTrip != null) {
                    viewModel.saveItineraryItem(
                        ItineraryItem(
                            tripId = activeTrip.id,
                            dayNumber = 1,
                            dateEpochDay = activeTrip.startDateEpochDay,
                            destinationName = savedPlace.address,
                            visitLocation = savedPlace.name,
                            activityFeeMinor = savedPlace.manualEstimatedFeeMinor ?: 0L,
                            notes = savedPlace.manualFuelPriceNote.orEmpty()
                        )
                    )
                }
                showManualSpotDialog = false
            }
        )
    }

    // Optional live-place dialogs retained for future Places SDK re-enablement
    if (stayCandidate != null && activeTrip != null) {
        StayEditorDialog(
            tripId = activeTrip.id,
            currencyCode = activeTrip.currencyCode,
            defaultDestName = discoveryState.selectedDestinationName.ifBlank { activeTrip.name },
            defaultCheckIn = activeTrip.startDateEpochDay,
            defaultCheckOut = (activeTrip.startDateEpochDay + 1L).coerceAtMost(activeTrip.endDateEpochDay),
            defaultGuests = activeTrip.travellerCount,
            prefillName = stayCandidate!!.name,
            prefillAddress = stayCandidate!!.address,
            prefillPlaceId = stayCandidate!!.placeId,
            prefillRating = stayCandidate!!.rating,
            onDismiss = { stayCandidate = null },
            onSave = { stay ->
                viewModel.saveAccommodation(stay)
                stayCandidate = null
            }
        )
    }

    if (fuelStationCandidate != null) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { fuelStationCandidate = null },
            title = { Text("Save Fuel Station") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(fuelStationCandidate!!.name, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Recorded Fuel Price (Optional)") },
                        placeholder = { Text("e.g., Petrol ₹105.40/L, Diesel ₹93.20/L") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveDiscoveredPlace(
                        fuelStationCandidate!!.copy(manualFuelPriceNote = note.trim().takeIf { it.isNotEmpty() }),
                        activeTrip?.id
                    )
                    fuelStationCandidate = null
                }) { Text("Save Station") }
            },
            dismissButton = { TextButton(onClick = { fuelStationCandidate = null }) { Text("Cancel") } }
        )
    }

    if (activityCandidate != null) {
        var feeInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { activityCandidate = null },
            title = { Text("Save Activity / Add to Trip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(activityCandidate!!.name, style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(
                        value = feeInput,
                        onValueChange = { feeInput = it },
                        label = { Text("Manual Activity Fee (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val feeMinor = CurrencyFormatter.parseToMinorUnits(feeInput)
                    viewModel.saveDiscoveredPlace(
                        activityCandidate!!.copy(manualEstimatedFeeMinor = feeMinor),
                        activeTrip?.id
                    )
                    if (activeTrip != null) {
                        viewModel.saveItineraryItem(
                            ItineraryItem(
                                tripId = activeTrip.id,
                                dayNumber = 1,
                                dateEpochDay = activeTrip.startDateEpochDay,
                                destinationName = discoveryState.selectedDestinationName,
                                visitLocation = activityCandidate!!.name,
                                activityFeeMinor = feeMinor ?: 0L,
                                linkedPlaceId = activityCandidate!!.placeId
                            )
                        )
                    }
                    activityCandidate = null
                }) { Text("Save & Add to Itinerary") }
            },
            dismissButton = { TextButton(onClick = { activityCandidate = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ManualSavedSpotCard(
    place: SavedPlace,
    currencyCode: String,
    hasActiveTrip: Boolean,
    onOpenInMaps: () -> Unit,
    onAddToItinerary: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_spot_card_${place.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${place.subCategory.ifBlank { place.category.label }} • Manual Entry",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove saved place",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (place.address.isNotBlank()) {
                Text(
                    place.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (place.manualEstimatedFeeMinor != null && place.manualEstimatedFeeMinor > 0L) {
                Text(
                    text = "Manual Fee / Est. Cost: ${CurrencyFormatter.format(place.manualEstimatedFeeMinor, currencyCode)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            if (!place.manualFuelPriceNote.isNullOrBlank()) {
                Text(
                    text = if (place.category == DiscoveryCategory.FUEL) "Fuel / EV Price Note: ${place.manualFuelPriceNote}"
                    else "Notes: ${place.manualFuelPriceNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenInMaps) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open in Google Maps")
                }
                if (hasActiveTrip) {
                    FilledTonalButton(onClick = onAddToItinerary) {
                        Icon(Icons.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add to Itinerary")
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSpotEditorDialog(
    category: DiscoveryCategory,
    defaultDestination: String,
    currencyCode: String,
    hasActiveTrip: Boolean,
    onDismiss: () -> Unit,
    onSave: (SavedPlace, Boolean) -> Unit
) {
    val subCategories = remember(category) {
        when (category) {
            DiscoveryCategory.STAYS -> listOf("Hotel", "Homestay", "Resort", "Hostel", "Camping")
            DiscoveryCategory.ATTRACTIONS -> listOf("Viewpoint", "Waterfall", "Landmark", "Park", "Museum", "Beach")
            DiscoveryCategory.RESTAURANTS -> listOf("Local Restaurant", "Cafe", "Highway Dhaba", "Bakery", "Seafood")
            DiscoveryCategory.ACTIVITIES -> listOf("Trekking", "Boating", "Camping", "Safari", "Kayaking", "Sightseeing")
            DiscoveryCategory.FUEL -> listOf("Petrol / Diesel Pump", "CNG Station", "EV Fast Charger", "Highway Stop")
        }
    }

    var name by remember { mutableStateOf("") }
    var subCategory by remember { mutableStateOf(subCategories.first()) }
    var locationOrAddress by remember { mutableStateOf(defaultDestination) }
    var feeText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var alsoAddToItinerary by remember { mutableStateOf(category == DiscoveryCategory.ATTRACTIONS || category == DiscoveryCategory.ACTIVITIES) }

    val currSymbol = CurrencyOption.fromCode(currencyCode).symbol

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add ${category.label.removeSuffix("s")} Manually") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 420.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name *") },
                        placeholder = {
                            Text(
                                when (category) {
                                    DiscoveryCategory.STAYS -> "e.g., Hilltop Homestay"
                                    DiscoveryCategory.ATTRACTIONS -> "e.g., Top Station Viewpoint"
                                    DiscoveryCategory.RESTAURANTS -> "e.g., Saravana Bhavan"
                                    DiscoveryCategory.ACTIVITIES -> "e.g., Sunrise Jeep Trek"
                                    DiscoveryCategory.FUEL -> "e.g., IndianOil NH85"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_spot_name_input")
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subCategories) { sc ->
                            FilterChip(
                                selected = subCategory == sc,
                                onClick = { subCategory = sc },
                                label = { Text(sc) }
                            )
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = locationOrAddress,
                        onValueChange = { locationOrAddress = it },
                        label = { Text("Destination / Area / Address") },
                        placeholder = { Text("e.g., Munnar Town, Kerala") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (category != DiscoveryCategory.FUEL) {
                    item {
                        OutlinedTextField(
                            value = feeText,
                            onValueChange = { feeText = it },
                            label = {
                                Text(
                                    when (category) {
                                        DiscoveryCategory.STAYS -> "Estimated Nightly Rate ($currSymbol, Optional)"
                                        DiscoveryCategory.RESTAURANTS -> "Estimated Meal Budget ($currSymbol, Optional)"
                                        else -> "Entry / Activity Fee ($currSymbol, Optional)"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = {
                            Text(
                                if (category == DiscoveryCategory.FUEL) "Fuel / EV Price Note (Optional)"
                                else "Notes / Timings (Optional)"
                            )
                        },
                        placeholder = {
                            Text(
                                if (category == DiscoveryCategory.FUEL) "e.g., Petrol ₹105.50/L, 24x7 open"
                                else "e.g., Opens at 6:30 AM, cash only"
                            )
                        },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (hasActiveTrip && category != DiscoveryCategory.STAYS) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Also add to Trip Itinerary", style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = alsoAddToItinerary,
                                onCheckedChange = { alsoAddToItinerary = it }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) return@Button
                    val feeMinor = CurrencyFormatter.parseToMinorUnits(feeText)
                    val place = SavedPlace(
                        placeId = "",
                        name = name.trim(),
                        category = category,
                        subCategory = subCategory,
                        address = locationOrAddress.trim(),
                        rating = null, // Never fabricate live ratings
                        reviewCount = null,
                        verifiedFeeMinor = null,
                        manualEstimatedFeeMinor = feeMinor,
                        manualFuelPriceNote = noteText.trim().takeIf { it.isNotEmpty() },
                        attributionText = "Manual Entry"
                    )
                    onSave(place, alsoAddToItinerary)
                },
                modifier = Modifier.testTag("manual_spot_save_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DiscoveredPlaceCard(
    place: SavedPlace,
    currencyCode: String,
    onOpenMap: () -> Unit,
    onPrimaryAction: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium)
                    Text(place.subCategory, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (place.rating != null) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            text = String.format(Locale.US, "★ %.1f (%d)", place.rating, place.reviewCount ?: 0),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Text(place.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                place.distanceMeters?.let { m ->
                    Text(
                        String.format(Locale.US, "%.1f km away", m / 1000.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (place.category == DiscoveryCategory.STAYS) {
                    Text(
                        text = place.verifiedFeeMinor?.let { CurrencyFormatter.format(it, currencyCode) } ?: "Price not available",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPrimaryAction) {
                    Text(
                        when (place.category) {
                            DiscoveryCategory.STAYS -> "Save Stay"
                            DiscoveryCategory.FUEL -> "Save / Log Price"
                            DiscoveryCategory.ACTIVITIES -> "Add to Itinerary"
                            else -> "Save to Trip"
                        }
                    )
                }
                OutlinedButton(onClick = onOpenMap) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Open in Google Maps")
                }
            }
        }
    }
}
