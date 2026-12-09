package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import com.example.data.remote.PlacesDiscoveryService
import com.example.domain.calculations.BudgetCalculator
import com.example.domain.calculations.FuelCalculator
import com.example.domain.calculations.PassengerAllocator
import com.example.domain.models.*
import com.example.services.MapsNavigationHelper
import com.example.ui.components.ApiConfigNoticeCard
import com.example.ui.components.DatePickerField
import com.example.ui.components.GoogleAttributionFooter
import com.example.ui.components.ManualModeIndicatorBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.DiscoveryUiState
import com.example.viewmodel.TripMateViewModel
import com.example.viewmodel.TripWizardState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTripWizardScreen(
    wizardState: TripWizardState,
    discoveryState: DiscoveryUiState,
    viewModel: TripMateViewModel,
    onNavigateBack: () -> Unit,
    onTripSaved: (String) -> Unit
) {
    BackHandler {
        if (wizardState.currentStep > 0) {
            viewModel.goToWizardStep(wizardState.currentStep - 1)
        } else {
            onNavigateBack()
        }
    }

    val stepTitles = listOf("Trip Details", "Route & Stops", "Vehicles & Crew", "Budget & Save")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Create Trip", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Step ${wizardState.currentStep + 1} of 4 — ${stepTitles[wizardState.currentStep]}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (wizardState.currentStep > 0) viewModel.goToWizardStep(wizardState.currentStep - 1)
                        else onNavigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { viewModel.saveWizardTrip(asDraft = true, onSaved = onTripSaved) },
                        modifier = Modifier.testTag("wizard_save_draft_button")
                    ) {
                        Text("Save Draft")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (wizardState.currentStep > 0) {
                        OutlinedButton(
                            onClick = { viewModel.goToWizardStep(wizardState.currentStep - 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_prev_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Previous")
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }

                    if (wizardState.currentStep < 3) {
                        Button(
                            onClick = { viewModel.goToWizardStep(wizardState.currentStep + 1) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_next_button")
                        ) {
                            Text("Next Step")
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.saveWizardTrip(asDraft = false, onSaved = onTripSaved) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_publish_button")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save Trip")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("create_trip_wizard_screen")
        ) {
            LinearProgressIndicator(
                progress = { (wizardState.currentStep + 1) / 4f },
                modifier = Modifier.fillMaxWidth()
            )

            if (wizardState.validationError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = wizardState.validationError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (wizardState.currentStep) {
                0 -> WizardStep1Details(wizardState, viewModel)
                1 -> WizardStep2DestinationsAndRoute(wizardState, discoveryState, viewModel)
                2 -> WizardStep3VehiclesAndPassengers(wizardState, viewModel)
                3 -> WizardStep4BudgetReview(wizardState, viewModel)
            }
        }
    }
}

@Composable
private fun WizardStep1Details(
    state: TripWizardState,
    viewModel: TripMateViewModel
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedTextField(
                value = state.name,
                onValueChange = { v -> viewModel.updateWizard { it.copy(name = v) } },
                label = { Text("Trip Name *") },
                placeholder = { Text("e.g., Munnar & Wayanad Road Trip") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_trip_name_input")
            )
        }

        item {
            OutlinedTextField(
                value = state.description,
                onValueChange = { v -> viewModel.updateWizard { it.copy(description = v) } },
                label = { Text("Trip Description") },
                placeholder = { Text("Notes about route style, stops, or group goals") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatePickerField(
                    label = "Starting Date",
                    epochDay = state.startDateEpochDay,
                    onDateSelected = { start ->
                        viewModel.updateWizard {
                            val newEnd = if (it.endDateEpochDay < start) start else it.endDateEpochDay
                            it.copy(startDateEpochDay = start, endDateEpochDay = newEnd)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    testTag = "wizard_start_date"
                )
                DatePickerField(
                    label = "Ending Date",
                    epochDay = state.endDateEpochDay,
                    onDateSelected = { end -> viewModel.updateWizard { it.copy(endDateEpochDay = end) } },
                    modifier = Modifier.weight(1f),
                    testTag = "wizard_end_date"
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${state.numberOfDays} Day(s)", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Travellers:", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                viewModel.updateWizard {
                                    it.copy(travellerCount = (it.travellerCount - 1).coerceAtLeast(1))
                                }
                            },
                            modifier = Modifier.testTag("wizard_traveller_minus")
                        ) { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Decrease travellers") }
                        Text(
                            "${state.travellerCount}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                        IconButton(
                            onClick = {
                                viewModel.updateWizard {
                                    it.copy(travellerCount = (it.travellerCount + 1).coerceAtMost(200))
                                }
                            },
                            modifier = Modifier.testTag("wizard_traveller_plus")
                        ) { Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Increase travellers") }
                    }
                }
            }
        }

        item {
            Text("Trip Type", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TripType.entries) { type ->
                    FilterChip(
                        selected = state.tripType == type,
                        onClick = { viewModel.updateWizard { it.copy(tripType = type) } },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        item {
            Text("Currency (Default: INR ₹)", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CurrencyOption.entries) { curr ->
                    FilterChip(
                        selected = state.currencyCode == curr.code,
                        onClick = { viewModel.updateWizard { it.copy(currencyCode = curr.code) } },
                        label = { Text("${curr.symbol} ${curr.code}") }
                    )
                }
            }
        }
    }
}

@Composable
private fun WizardStep2DestinationsAndRoute(
    state: TripWizardState,
    discoveryState: DiscoveryUiState,
    viewModel: TripMateViewModel
) {
    val context = LocalContext.current
    var destInput by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            OutlinedTextField(
                value = state.startingLocationName,
                onValueChange = { v -> viewModel.updateWizard { it.copy(startingLocationName = v) } },
                label = { Text("Primary Starting Location") },
                placeholder = { Text("e.g., Calicut, Kerala") },
                leadingIcon = { Icon(Icons.Rounded.TripOrigin, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wizard_start_location_input")
            )
        }

        item {
            OutlinedTextField(
                value = state.meetingPointName,
                onValueChange = { v -> viewModel.updateWizard { it.copy(meetingPointName = v) } },
                label = { Text("Shared Meeting Point (Optional)") },
                placeholder = { Text("For multi-vehicle convergence, e.g., Thrissur Bypass") },
                leadingIcon = { Icon(Icons.Rounded.GroupWork, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Destination Search + Manual Add
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add Destinations (Manual Control)", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = destInput,
                            onValueChange = {
                                destInput = it
                                viewModel.searchPlaceAutocomplete(it)
                            },
                            placeholder = { Text("Search or type destination (e.g., Munnar)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("wizard_destination_input")
                        )
                        Button(
                            onClick = {
                                if (destInput.isNotBlank()) {
                                    viewModel.addDestinationToWizard(destInput)
                                    destInput = ""
                                }
                            },
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("wizard_add_destination_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add destination")
                        }
                    }

                    if (discoveryState.autocompleteSuggestions.isNotEmpty()) {
                        discoveryState.autocompleteSuggestions.take(4).forEach { suggestion ->
                            TextButton(
                                onClick = {
                                    viewModel.resolvePlaceSuggestion(suggestion) { resolved ->
                                        viewModel.addDestinationToWizard(
                                            name = resolved.name.ifBlank { suggestion.primaryText },
                                            address = resolved.address,
                                            placeId = resolved.placeId,
                                            lat = resolved.latitude,
                                            lng = resolved.longitude
                                        )
                                        destInput = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(suggestion.fullText, modifier = Modifier.weight(1f))
                            }
                        }
                        GoogleAttributionFooter()
                    }
                }
            }
        }

        if (state.duplicateWarning != null) {
            item {
                ApiConfigNoticeCard(title = "Duplicate Stop Warning", message = state.duplicateWarning)
            }
        }

        // Ordered Destinations List with Manual Reordering
        if (state.destinations.isNotEmpty()) {
            item {
                Text("Stop Order (${state.destinations.size} stops — tap arrows to reorder)", style = MaterialTheme.typography.titleSmall)
            }
            itemsIndexed(state.destinations, key = { _, d -> d.id }) { index, dest ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dest.name, style = MaterialTheme.typography.titleSmall)
                            if (dest.address.isNotBlank()) {
                                Text(dest.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(
                            onClick = { viewModel.moveWizardDestination(index, index - 1) },
                            enabled = index > 0
                        ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up") }
                        IconButton(
                            onClick = { viewModel.moveWizardDestination(index, index + 1) },
                            enabled = index < state.destinations.lastIndex
                        ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down") }
                        IconButton(onClick = { viewModel.removeWizardDestination(dest.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove stop", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Round-trip / Return Destination
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Add Return Destination (Round Trip)", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = state.isRoundTrip,
                            onCheckedChange = { checked ->
                                viewModel.updateWizard {
                                    it.copy(
                                        isRoundTrip = checked,
                                        returnLocationName = if (checked && it.returnLocationName.isBlank()) it.startingLocationName else it.returnLocationName
                                    )
                                }
                            }
                        )
                    }
                    if (state.isRoundTrip) {
                        OutlinedTextField(
                            value = state.returnLocationName,
                            onValueChange = { v -> viewModel.updateWizard { it.copy(returnLocationName = v) } },
                            label = { Text("Return Destination") },
                            placeholder = { Text("Actual return point (uses actual return leg km)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Manual Mode Route Summary + Optional Open in Google Maps Intent (Zero API keys required)
        item {
            if (AppModeConfig.IS_MANUAL_MODE_ACTIVE) {
                ManualModeIndicatorBar(compact = false)
            }
        }

        item {
            val totalKm = state.routeLegs.mapNotNull { it.distanceKm }.sum()
            val totalMin = state.routeLegs.mapNotNull { it.durationMinutes }.sum()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Auto-Calculated Total Distance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f km", totalKm),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("wizard_total_distance_text")
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Est. Travel Time",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (totalMin > 0) DateUtils.formatDurationMinutes(totalMin) else "Manual entry",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (AppModeConfig.IS_ROUTES_PROXY_ENABLED) {
                            Button(
                                onClick = { viewModel.fetchWizardRoadRoutes() },
                                enabled = !state.isLoadingRoute,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                if (state.isLoadingRoute) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AltRoute, contentDescription = null)
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Fetch Road Route")
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                MapsNavigationHelper.openRouteInGoogleMaps(
                                    context = context,
                                    startingLocation = state.startingLocationName,
                                    destinations = state.destinations,
                                    returnLocation = if (state.isRoundTrip) state.returnLocationName else null,
                                    isBikeTrip = state.tripType == TripType.BIKE_TRIP
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("wizard_open_google_maps_button")
                        ) {
                            Icon(Icons.Rounded.Navigation, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Open in Google Maps")
                        }
                    }
                }
            }
        }

        if (state.routeStatusMessage != null) {
            item {
                ApiConfigNoticeCard(title = "Route Distance Info", message = state.routeStatusMessage)
            }
        }

        // Individual Route Legs (Editable Road Distance & Duration)
        if (state.routeLegs.isNotEmpty()) {
            val totalKm = state.routeLegs.mapNotNull { it.distanceKm }.sum()
            val totalMin = state.routeLegs.mapNotNull { it.durationMinutes }.sum()
            item {
                Text(
                    text = String.format(
                        Locale.US,
                        "Route Legs — Total: %.1f km • Est. Time: %s",
                        totalKm,
                        DateUtils.formatDurationMinutes(totalMin)
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(state.routeLegs, key = { it.id }) { leg ->
                var kmText by remember(leg.id, leg.distanceKm) {
                    mutableStateOf(leg.distanceKm?.toString() ?: "")
                }
                var minText by remember(leg.id, leg.durationMinutes) {
                    mutableStateOf(leg.durationMinutes?.toString() ?: "")
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${leg.fromName} → ${leg.toName}${if (leg.isReturnLeg) " (Return)" else ""}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = kmText,
                                onValueChange = {
                                    kmText = it
                                    viewModel.updateWizardLegDistance(leg.id, it.toDoubleOrNull(), minText.toIntOrNull())
                                },
                                label = { Text("Road km") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minText,
                                onValueChange = {
                                    minText = it
                                    viewModel.updateWizardLegDistance(leg.id, kmText.toDoubleOrNull(), it.toIntOrNull())
                                },
                                label = { Text("Time (mins)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WizardStep3VehiclesAndPassengers(
    state: TripWizardState,
    viewModel: TripMateViewModel
) {
    var showVehicleDialog by remember { mutableStateOf(false) }
    var passengerInput by remember { mutableStateOf("") }

    val allocation = remember(state.travellerCount, state.vehicles, state.passengers) {
        PassengerAllocator.evaluate(state.travellerCount, state.vehicles, state.passengers)
    }
    val fuelSummary = remember(state.vehicles, state.routeLegs) {
        FuelCalculator.calculateGroupFuel(state.vehicles, state.routeLegs)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Vehicles (${state.vehicles.size})", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Support multiple bikes, cars & independent starting points",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { showVehicleDialog = true },
                    modifier = Modifier.testTag("wizard_add_vehicle_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Vehicle")
                }
            }
        }

        if (state.vehicles.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No vehicles added yet. Tap 'Add Vehicle' to configure mileage, fuel/electricity price, and starting point.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(state.vehicles, key = { it.id }) { vehicle ->
                val calc = fuelSummary.vehicleCalculations.firstOrNull { it.vehicleId == vehicle.id }
                val occ = allocation.vehicleOccupancies.firstOrNull { it.vehicleId == vehicle.id }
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
                            Text(
                                "${vehicle.displayName} (${vehicle.category.label})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(onClick = { viewModel.removeWizardVehicle(vehicle.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove vehicle", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Text(
                            text = "${vehicle.fuelType.label} • ${vehicle.efficiencyKmPerUnit} ${vehicle.fuelType.efficiencyUnit} • " +
                                "${CurrencyFormatter.format(vehicle.fuelPriceMinorPerUnit, state.currencyCode)}/${vehicle.fuelType.unitLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (vehicle.startingLocationName.isNotBlank()) {
                            Text(
                                text = "Starts from: ${vehicle.startingLocationName} (Approach: ${vehicle.individualApproachDistanceKm ?: 0.0} km)",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Text(
                            text = "Seats: ${occ?.assignedPassengers?.size ?: 0}/${vehicle.passengerCapacity} • " +
                                "Est. Fuel: ${calc?.estimatedFuelCostMinor?.let { CurrencyFormatter.format(it, state.currencyCode) } ?: "Add distance"}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (occ?.isOverCapacity == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Passenger Allocation Section
        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Travellers & Vehicle Allocation", style = MaterialTheme.typography.titleLarge)
            Text(
                "Total Travellers: ${state.travellerCount} • Named: ${state.passengers.size} • Unassigned: ${allocation.unassignedPassengers.size}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (allocation.warnings.isNotEmpty()) {
            item {
                ApiConfigNoticeCard(
                    title = "Passenger Allocation Notices",
                    message = allocation.warnings.joinToString("\n• ", prefix = "• ")
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = passengerInput,
                    onValueChange = { passengerInput = it },
                    placeholder = { Text("Traveller name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (passengerInput.isNotBlank()) {
                            viewModel.addWizardPassenger(passengerInput, state.vehicles.firstOrNull()?.id)
                            passengerInput = ""
                        }
                    },
                    modifier = Modifier.heightIn(min = 52.dp)
                ) { Text("Add") }
            }
        }

        items(state.passengers, key = { it.id }) { passenger ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(passenger.name, style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { viewModel.removeWizardPassenger(passenger.id) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove traveller")
                        }
                    }
                    if (state.vehicles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.vehicles) { v ->
                                FilterChip(
                                    selected = passenger.assignedVehicleId == v.id,
                                    onClick = { viewModel.assignWizardPassenger(passenger.id, v.id) },
                                    label = { Text(v.displayName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVehicleDialog) {
        VehicleEditorDialog(
            currencyCode = state.currencyCode,
            defaultStartLocation = state.startingLocationName,
            defaultMeetingPoint = state.meetingPointName,
            onDismiss = { showVehicleDialog = false },
            onSave = { vehicle ->
                viewModel.addOrUpdateWizardVehicle(vehicle)
                showVehicleDialog = false
            }
        )
    }
}

@Composable
private fun WizardStep4BudgetReview(
    state: TripWizardState,
    viewModel: TripMateViewModel
) {
    var foodText by remember(state.dailyFoodBudgetPerPersonMinor) {
        mutableStateOf((state.dailyFoodBudgetPerPersonMinor / 100L).toString())
    }

    val fuelSummary = remember(state.vehicles, state.routeLegs) {
        FuelCalculator.calculateGroupFuel(state.vehicles, state.routeLegs)
    }
    val totalFood = BudgetCalculator.calculateFoodBudget(
        state.dailyFoodBudgetPerPersonMinor,
        state.travellerCount,
        state.numberOfDays
    )
    val totalEstimated = fuelSummary.totalEstimatedFuelCostMinor + totalFood
    val perPerson = totalEstimated / state.travellerCount.coerceAtLeast(1)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Food Budget & Trip Summary", style = MaterialTheme.typography.titleLarge)
        }

        item {
            OutlinedTextField(
                value = foodText,
                onValueChange = { input ->
                    foodText = input
                    val minor = CurrencyFormatter.parseToMinorUnits(input) ?: 0L
                    viewModel.updateWizard { it.copy(dailyFoodBudgetPerPersonMinor = minor) }
                },
                label = { Text("Daily Food Budget per Person (${CurrencyOption.fromCode(state.currencyCode).symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Food Total: ${CurrencyFormatter.format(totalFood, state.currencyCode)} (${state.travellerCount} travellers × ${state.numberOfDays} days)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.name.ifBlank { "Untitled Trip" }, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${state.tripType.label} • ${DateUtils.formatDateRange(state.startDateEpochDay, state.endDateEpochDay)} (${state.numberOfDays} days)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    SummaryLine("Destinations", "${state.destinations.size} stops")
                    SummaryLine("Vehicles", "${state.vehicles.size} configured")
                    SummaryLine("Combined Distance", String.format(Locale.US, "%.1f km", fuelSummary.totalTripDistanceKm))
                    SummaryLine("Estimated Fuel", CurrencyFormatter.format(fuelSummary.totalEstimatedFuelCostMinor, state.currencyCode))
                    SummaryLine("Estimated Food", CurrencyFormatter.format(totalFood, state.currencyCode))
                    HorizontalDivider()
                    SummaryLine(
                        "Total Estimated Cost",
                        CurrencyFormatter.format(totalEstimated, state.currencyCode),
                        highlight = true
                    )
                    SummaryLine(
                        "Est. Cost per Person",
                        CurrencyFormatter.format(perPerson, state.currencyCode),
                        highlight = true
                    )
                }
            }
        }

        if (fuelSummary.warnings.isNotEmpty()) {
            item {
                ApiConfigNoticeCard(
                    title = "Fuel Calculation Notes",
                    message = fuelSummary.warnings.joinToString("\n• ", prefix = "• ")
                )
            }
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (highlight) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (highlight) {
                MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily)
            },
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VehicleEditorDialog(
    currencyCode: String,
    defaultStartLocation: String,
    defaultMeetingPoint: String,
    existingVehicle: Vehicle? = null,
    onDismiss: () -> Unit,
    onSave: (Vehicle) -> Unit
) {
    var name by remember { mutableStateOf(existingVehicle?.displayName ?: "") }
    var category by remember { mutableStateOf(existingVehicle?.category ?: VehicleCategory.MOTORCYCLE) }
    var fuelType by remember { mutableStateOf(existingVehicle?.fuelType ?: FuelType.PETROL) }
    var efficiencyText by remember {
        mutableStateOf((existingVehicle?.efficiencyKmPerUnit ?: category.defaultEfficiency).toString())
    }
    var priceText by remember {
        mutableStateOf(
            if (existingVehicle != null && existingVehicle.fuelPriceMinorPerUnit > 0L) {
                (existingVehicle.fuelPriceMinorPerUnit / 100.0).toString()
            } else ""
        )
    }
    var capacityText by remember {
        mutableStateOf((existingVehicle?.passengerCapacity ?: category.defaultCapacity).toString())
    }
    var startLoc by remember { mutableStateOf(existingVehicle?.startingLocationName ?: defaultStartLocation) }
    var meetingLoc by remember { mutableStateOf(existingVehicle?.meetingPointName ?: defaultMeetingPoint) }
    var approachKmText by remember { mutableStateOf(existingVehicle?.individualApproachDistanceKm?.toString() ?: "") }
    var returnKmText by remember { mutableStateOf(existingVehicle?.individualReturnDistanceKm?.toString() ?: "") }
    var notes by remember { mutableStateOf(existingVehicle?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val currSymbol = CurrencyOption.fromCode(currencyCode).symbol

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingVehicle == null) "Add Vehicle" else "Edit Vehicle") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 460.dp)
            ) {
                if (error != null) {
                    item {
                        Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Vehicle Display Name *") },
                        placeholder = { Text("e.g., Bike 1 — Himalayan / Car 1 — Innova") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VehicleCategory.entries) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = {
                                    category = cat
                                    if (existingVehicle == null) {
                                        efficiencyText = cat.defaultEfficiency.toString()
                                        capacityText = cat.defaultCapacity.toString()
                                    }
                                },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
                item {
                    Text("Fuel / Energy Type", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(FuelType.entries) { ft ->
                            FilterChip(
                                selected = fuelType == ft,
                                onClick = {
                                    fuelType = ft
                                    if (ft == FuelType.ELECTRIC && existingVehicle == null) {
                                        efficiencyText = "6.0"
                                    }
                                },
                                label = { Text(ft.label) }
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = efficiencyText,
                            onValueChange = { efficiencyText = it },
                            label = { Text("Mileage (${fuelType.efficiencyUnit}) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = { Text("Price ($currSymbol/${fuelType.unitLabel}) *") },
                            placeholder = { Text("e.g., 105") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it },
                        label = { Text("Passenger Capacity *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = startLoc,
                        onValueChange = { startLoc = it },
                        label = { Text("Vehicle Starting Location") },
                        placeholder = { Text("e.g., Malappuram / Manjeri") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = meetingLoc,
                        onValueChange = { meetingLoc = it },
                        label = { Text("Meeting Point") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = approachKmText,
                            onValueChange = { approachKmText = it },
                            label = { Text("Start->Meet km") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = returnKmText,
                            onValueChange = { returnKmText = it },
                            label = { Text("Return km") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val eff = efficiencyText.toDoubleOrNull()
                    val priceMinor = CurrencyFormatter.parseToMinorUnits(priceText) ?: 0L
                    val cap = capacityText.toIntOrNull() ?: 0
                    val valid = com.example.utils.Validators.validateVehicle(name, eff, priceMinor, cap)
                    if (!valid.isValid) {
                        error = valid.errorMessage
                        return@Button
                    }
                    onSave(
                        (existingVehicle ?: Vehicle()).copy(
                            displayName = name.trim(),
                            category = category,
                            fuelType = fuelType,
                            efficiencyKmPerUnit = eff!!,
                            fuelPriceMinorPerUnit = priceMinor,
                            passengerCapacity = cap,
                            startingLocationName = startLoc.trim(),
                            meetingPointName = meetingLoc.trim(),
                            individualApproachDistanceKm = approachKmText.toDoubleOrNull()?.takeIf { it >= 0.0 },
                            individualReturnDistanceKm = returnKmText.toDoubleOrNull()?.takeIf { it >= 0.0 },
                            notes = notes.trim()
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
