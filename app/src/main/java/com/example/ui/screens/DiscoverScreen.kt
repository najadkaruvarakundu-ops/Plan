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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.remote.DiscoveryResult
import com.example.domain.models.*
import com.example.services.MapsNavigationHelper
import com.example.ui.components.ApiConfigNoticeCard
import com.example.ui.components.GoogleAttributionFooter
import com.example.ui.components.SectionHeader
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
    var stayCandidate by remember { mutableStateOf<SavedPlace?>(null) }
    var fuelStationCandidate by remember { mutableStateOf<SavedPlace?>(null) }
    var activityCandidate by remember { mutableStateOf<SavedPlace?>(null) }

    val activeTrip = homeState.allTrips.firstOrNull { it.trip.id == viewModel.selectedTripId.value }?.trip
        ?: homeState.allTrips.firstOrNull()?.trip

    val activeResult = discoveryState.resultsByCategory[discoveryState.activeCategory] ?: DiscoveryResult.Idle

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Destination Discovery", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Explore Stays, Attractions, Restaurants, Activities & Fuel Stations — zero invented prices",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Destination Search Box (Places Autocomplete)
        item {
            OutlinedTextField(
                value = searchInput,
                onValueChange = {
                    searchInput = it
                    viewModel.searchPlaceAutocomplete(it)
                },
                label = { Text("Search Destination (Google Places)") },
                placeholder = { Text("e.g., Munnar, Wayanad, Coorg, Leh") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discover_search_input")
            )
            if (discoveryState.autocompleteSuggestions.isNotEmpty()) {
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

        // Active Destination Banner + Radius Selector
        if (discoveryState.selectedDestinationName.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Exploring Around", style = MaterialTheme.typography.labelSmall)
                            Text(discoveryState.selectedDestinationName, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "${discoveryState.radiusMeters / 1000} km radius",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 5 Discovery Category Tabs
        item {
            ScrollableTabRow(
                selectedTabIndex = DiscoveryCategory.entries.indexOf(discoveryState.activeCategory),
                edgePadding = 0.dp
            ) {
                DiscoveryCategory.entries.forEach { cat ->
                    Tab(
                        selected = discoveryState.activeCategory == cat,
                        onClick = { viewModel.selectDiscoveryCategory(cat) },
                        text = { Text(cat.label) },
                        modifier = Modifier.testTag("discover_tab_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Radius & Rating Filters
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

        // Live Places Discovery Result State
        when (activeResult) {
            DiscoveryResult.Idle -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Select or search a destination above", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Accommodation loads automatically within 5 km when a destination is selected; Attractions, Restaurants, Activities, and Fuel Stations load on demand to save API quota.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            DiscoveryResult.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }

            is DiscoveryResult.NotConfigured -> {
                item {
                    ApiConfigNoticeCard(
                        title = "Google Places API Not Configured",
                        message = activeResult.message
                    )
                }
            }

            is DiscoveryResult.Empty -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(activeResult.message, style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { viewModel.updateDiscoveryRadius((activeResult.radiusMeters * 2).coerceAtMost(50000)) }) {
                                Text("Expand Search Radius")
                            }
                        }
                    }
                }
            }

            is DiscoveryResult.Error -> {
                item {
                    ApiConfigNoticeCard(title = "Discovery Notice", message = activeResult.message)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.loadDiscoveryCategory(discoveryState.activeCategory) }) {
                        Text("Retry Search")
                    }
                }
            }

            is DiscoveryResult.Success -> {
                val filteredPlaces = activeResult.places.filter {
                    (it.rating ?: 5.0) >= discoveryState.minRatingFilter
                }
                items(filteredPlaces, key = { it.placeId.ifBlank { it.id } }) { place ->
                    DiscoveredPlaceCard(
                        place = place,
                        currencyCode = activeTrip?.currencyCode ?: defaultCurrencyCode,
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
        }

        // Saved Places Library (Always available offline)
        if (savedPlaces.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                SectionHeader(title = "Your Saved Spots (${savedPlaces.size})", subtitle = "Available offline anytime")
            }
            items(savedPlaces.take(10), key = { it.id }) { place ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(place.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${place.category.label} • ${place.address}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!place.manualFuelPriceNote.isNullOrBlank()) {
                                Text("Recorded price: ${place.manualFuelPriceNote}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteSavedPlace(place.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove saved place")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    // Save Stay Dialog (Stay Discovery & Saving — NO booking/payments)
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

    // Record Fuel Station Price Manually (Never fabricate live fuel prices!)
    if (fuelStationCandidate != null) {
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { fuelStationCandidate = null },
            title = { Text("Save Fuel Station") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(fuelStationCandidate!!.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Live pump prices are not provided by Places API. Optionally record a price you verified at this station.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

    // Save Activity with optional manual fee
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
                } else if (!place.priceLevelText.isNullOrBlank()) {
                    Text(place.priceLevelText, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (!place.openingHoursText.isNullOrBlank()) {
                Text(place.openingHoursText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!place.phoneNumber.isNullOrBlank()) {
                Text("Phone: ${place.phoneNumber}", style = MaterialTheme.typography.labelSmall)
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
                    Text("Map")
                }
            }
        }
    }
}
