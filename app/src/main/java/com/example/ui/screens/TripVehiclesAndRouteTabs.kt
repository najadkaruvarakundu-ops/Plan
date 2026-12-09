package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.domain.models.*
import com.example.services.MapsNavigationHelper
import com.example.ui.components.ApiConfigNoticeCard
import com.example.ui.components.ManualModeIndicatorBar
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.TripDetailUiState
import com.example.viewmodel.TripMateViewModel
import java.util.Locale

@Composable
fun TripRouteTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel,
    onDiscoverDestination: (destId: String, name: String, lat: Double?, lng: Double?) -> Unit
) {
    val context = LocalContext.current
    val trip = detail.trip ?: return
    var newDestName by remember { mutableStateOf("") }

    var showEditEndpointsDialog by remember { mutableStateOf(false) }

    val totalCommonKm = detail.routeLegs.filter { it.vehicleId == null }.mapNotNull { it.distanceKm }.sum()
    val totalMin = detail.routeLegs.filter { it.vehicleId == null }.mapNotNull { it.durationMinutes }.sum()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "Total Route Distance",
                    value = String.format(Locale.US, "%.1f km", totalCommonKm),
                    subtitle = if (totalMin > 0) "Est. time: ${DateUtils.formatDurationMinutes(totalMin)}" else "Sum of route segments",
                    icon = Icons.Rounded.Route,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Destinations",
                    value = "${detail.destinations.size}",
                    subtitle = "${trip.numberOfDays} days • ${trip.travellerCount} pax",
                    icon = Icons.Rounded.PinDrop,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Open in Google Maps Navigation CTA (Android Intent — no API key needed)
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        MapsNavigationHelper.openRouteInGoogleMaps(
                            context = context,
                            startingLocation = trip.startingLocationName,
                            destinations = detail.destinations,
                            returnLocation = if (trip.isRoundTrip) trip.returnLocationName else null,
                            isBikeTrip = trip.tripType == TripType.BIKE_TRIP
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("open_google_maps_nav_button")
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open in Google Maps")
                }
                if (detail.isCurrentUserCreator) {
                    OutlinedButton(
                        onClick = { showEditEndpointsDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.EditLocationAlt, contentDescription = "Edit start or return")
                    }
                }
            }
        }

        if (AppModeConfig.IS_MANUAL_MODE_ACTIVE) {
            item {
                ManualModeIndicatorBar(compact = false)
            }
        }

        // Add destination (Creator only)
        if (detail.isCurrentUserCreator) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newDestName,
                        onValueChange = { newDestName = it },
                        placeholder = { Text("Add another destination stop...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newDestName.isNotBlank()) {
                                viewModel.addDestinationToTrip(trip.id, newDestName)
                                newDestName = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) { Text("Add") }
                }
            }
        }

        item {
            SectionHeader(
                title = "Route Sequence",
                subtitle = "Tap Discover on any stop to search stays, attractions, food & fuel"
            )
        }

        if (trip.startingLocationName.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.TripOrigin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Starting Point", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(trip.startingLocationName, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }

        itemsIndexed(detail.destinations, key = { _, d -> d.id }) { idx, dest ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dest.name, style = MaterialTheme.typography.titleMedium)
                            if (dest.address.isNotBlank()) {
                                Text(dest.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (detail.isCurrentUserCreator) {
                            IconButton(
                                onClick = { viewModel.reorderTripDestinations(trip.id, idx, idx - 1) },
                                enabled = idx > 0
                            ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up") }
                            IconButton(
                                onClick = { viewModel.reorderTripDestinations(trip.id, idx, idx + 1) },
                                enabled = idx < detail.destinations.lastIndex
                            ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down") }
                            IconButton(onClick = { viewModel.removeDestinationFromTrip(trip.id, dest.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onDiscoverDestination(dest.id, dest.name, dest.latitude, dest.longitude) }
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Discover Nearby")
                        }
                        OutlinedButton(
                            onClick = { MapsNavigationHelper.openSinglePlaceInMaps(context, dest.name, dest.latitude, dest.longitude) }
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Map")
                        }
                    }
                }
            }
        }

        // Editable Road Legs
        if (detail.routeLegs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Route Legs (Actual Road Distance)",
                    subtitle = "Enter verified driving km per leg to power exact fuel calculation"
                )
            }
            items(detail.routeLegs, key = { it.id }) { leg ->
                var kmInput by remember(leg.id, leg.distanceKm) { mutableStateOf(leg.distanceKm?.toString() ?: "") }
                var minInput by remember(leg.id, leg.durationMinutes) { mutableStateOf(leg.durationMinutes?.toString() ?: "") }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${leg.fromName} → ${leg.toName}${if (leg.isReturnLeg) " (Return)" else ""}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = kmInput,
                                onValueChange = {
                                    kmInput = it
                                    if (detail.isCurrentUserCreator) {
                                        viewModel.updateRouteLegManualDistance(trip.id, leg.id, it.toDoubleOrNull(), minInput.toIntOrNull())
                                    }
                                },
                                enabled = detail.isCurrentUserCreator,
                                label = { Text("Road km") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minInput,
                                onValueChange = {
                                    minInput = it
                                    if (detail.isCurrentUserCreator) {
                                        viewModel.updateRouteLegManualDistance(trip.id, leg.id, kmInput.toDoubleOrNull(), it.toIntOrNull())
                                    }
                                },
                                enabled = detail.isCurrentUserCreator,
                                label = { Text("Duration (mins)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showEditEndpointsDialog) {
        var startInput by remember(trip.id) { mutableStateOf(trip.startingLocationName) }
        var roundTrip by remember(trip.id) { mutableStateOf(trip.isRoundTrip) }
        var returnInput by remember(trip.id) { mutableStateOf(trip.returnLocationName) }
        AlertDialog(
            onDismissRequest = { showEditEndpointsDialog = false },
            title = { Text("Edit Starting & Return Locations") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startInput,
                        onValueChange = { startInput = it },
                        label = { Text("Starting Location") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Round Trip / Return Stop", style = MaterialTheme.typography.titleSmall)
                        Switch(
                            checked = roundTrip,
                            onCheckedChange = {
                                roundTrip = it
                                if (it && returnInput.isBlank()) returnInput = startInput
                            }
                        )
                    }
                    if (roundTrip) {
                        OutlinedTextField(
                            value = returnInput,
                            onValueChange = { returnInput = it },
                            label = { Text("Return Destination") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateTripRouteEndpoints(trip, startInput, roundTrip, returnInput)
                    showEditEndpointsDialog = false
                }) { Text("Save Route") }
            },
            dismissButton = {
                TextButton(onClick = { showEditEndpointsDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun TripVehiclesAndFuelTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel
) {
    val trip = detail.trip ?: return
    val fuel = detail.budgetSummary?.fuelSummary
    val allocation = detail.passengerAllocation
    var showAddVehicle by remember { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var newPassengerName by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (fuel != null) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTile(
                        label = "Est. Group Fuel",
                        value = CurrencyFormatter.format(fuel.totalEstimatedFuelCostMinor, trip.currencyCode),
                        subtitle = "Actual: ${CurrencyFormatter.format(fuel.totalActualFuelCostMinor, trip.currencyCode)}",
                        icon = Icons.Rounded.LocalGasStation,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTile(
                        label = "Combined Distance",
                        value = String.format(Locale.US, "%.1f km", fuel.totalTripDistanceKm),
                        subtitle = fuel.averageCostPerKmMinor?.let {
                            "${CurrencyFormatter.format(it, trip.currencyCode)}/km"
                        } ?: "Cost/km pending",
                        icon = Icons.Rounded.Speed,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (fuel.warnings.isNotEmpty()) {
                item {
                    ApiConfigNoticeCard(
                        title = "Fuel Calculation Warnings",
                        message = fuel.warnings.joinToString("\n• ", prefix = "• ")
                    )
                }
            }
        }

        item {
            SectionHeader(
                title = "Fleet Vehicles (${detail.vehicles.size})",
                subtitle = "Independent mileage, fuel/EV price, start & return distance",
                actionLabel = if (detail.isCurrentUserCreator) "+ Add Vehicle" else null,
                onActionClick = if (detail.isCurrentUserCreator) ({ showAddVehicle = true }) else null
            )
        }

        items(detail.vehicles, key = { it.id }) { vehicle ->
            val calc = fuel?.vehicleCalculations?.firstOrNull { it.vehicleId == vehicle.id }
            val occ = allocation?.vehicleOccupancies?.firstOrNull { it.vehicleId == vehicle.id }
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
                            Text("${vehicle.displayName} (${vehicle.category.label})", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${vehicle.fuelType.label} • ${vehicle.efficiencyKmPerUnit} ${vehicle.fuelType.efficiencyUnit} @ " +
                                    "${CurrencyFormatter.format(vehicle.fuelPriceMinorPerUnit, trip.currencyCode)}/${vehicle.fuelType.unitLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (detail.isCurrentUserCreator) {
                            Row {
                                IconButton(onClick = { editingVehicle = vehicle }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit vehicle")
                                }
                                IconButton(onClick = { viewModel.deleteVehicle(vehicle.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete vehicle", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (vehicle.startingLocationName.isNotBlank()) {
                        Text(
                            "Start: ${vehicle.startingLocationName} → Meet: ${vehicle.meetingPointName.ifBlank { trip.meetingPointName.ifBlank { "Shared route" } }}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (calc != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Dist: %.1f km (Appr %.1f + Main %.1f + Ret %.1f)",
                                    calc.totalDistanceKm,
                                    calc.approachDistanceKm,
                                    calc.commonRouteDistanceKm,
                                    calc.returnDistanceKm
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = calc.fuelRequiredUnits?.let {
                                    String.format(Locale.US, "Required: %.2f %s", it, calc.fuelType.unitLabel)
                                } ?: "Required: Missing distance",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Text(
                                text = calc.estimatedFuelCostMinor?.let {
                                    "Est: ${CurrencyFormatter.format(it, trip.currencyCode)}"
                                } ?: "Est: —",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (occ != null) {
                        Text(
                            text = "Passengers: ${occ.assignedPassengers.size}/${occ.capacity} " +
                                "(Remaining: ${occ.remainingSeats})" +
                                if (occ.assignedPassengers.isNotEmpty()) " — ${occ.assignedPassengers.joinToString { it.name }}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (occ.isOverCapacity) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Passenger Allocation Board
        item {
            SectionHeader(
                title = "Passenger Allocation",
                subtitle = "Total: ${trip.travellerCount} • Assigned: ${detail.passengers.count { it.assignedVehicleId != null }} • Unassigned: ${allocation?.unassignedPassengers?.size ?: 0}"
            )
        }

        if (allocation != null && allocation.warnings.isNotEmpty()) {
            item {
                ApiConfigNoticeCard(
                    title = "Seat & Traveller Warnings",
                    message = allocation.warnings.joinToString("\n• ", prefix = "• ")
                )
            }
        }

        if (detail.isCurrentUserCreator) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPassengerName,
                        onValueChange = { newPassengerName = it },
                        placeholder = { Text("Add traveller name...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newPassengerName.isNotBlank()) {
                                viewModel.savePassenger(
                                    Passenger(
                                        tripId = trip.id,
                                        name = newPassengerName.trim(),
                                        assignedVehicleId = detail.vehicles.firstOrNull()?.id
                                    )
                                )
                                newPassengerName = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) { Text("Add") }
                }
            }
        }

        items(detail.passengers, key = { it.id }) { passenger ->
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
                        if (detail.isCurrentUserCreator) {
                            IconButton(onClick = { viewModel.deletePassenger(passenger.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove passenger")
                            }
                        }
                    }
                    if (detail.vehicles.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(detail.vehicles) { v ->
                                FilterChip(
                                    selected = passenger.assignedVehicleId == v.id,
                                    enabled = detail.isCurrentUserCreator,
                                    onClick = { viewModel.savePassenger(passenger.copy(assignedVehicleId = v.id)) },
                                    label = { Text(v.displayName) }
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showAddVehicle) {
        VehicleEditorDialog(
            currencyCode = trip.currencyCode,
            defaultStartLocation = trip.startingLocationName,
            defaultMeetingPoint = trip.meetingPointName,
            onDismiss = { showAddVehicle = false },
            onSave = { v ->
                viewModel.saveVehicle(v.copy(tripId = trip.id))
                showAddVehicle = false
            }
        )
    }

    if (editingVehicle != null) {
        VehicleEditorDialog(
            currencyCode = trip.currencyCode,
            defaultStartLocation = trip.startingLocationName,
            defaultMeetingPoint = trip.meetingPointName,
            existingVehicle = editingVehicle,
            onDismiss = { editingVehicle = null },
            onSave = { v ->
                viewModel.saveVehicle(v.copy(tripId = trip.id))
                editingVehicle = null
            }
        )
    }
}

@Composable
fun TripStaysTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel,
    onOpenDiscover: (destId: String, name: String, lat: Double?, lng: Double?) -> Unit
) {
    val trip = detail.trip ?: return
    var showManualStayDialog by remember { mutableStateOf(false) }
    var editingStay by remember { mutableStateOf<Accommodation?>(null) }

    val totalStayCost = detail.accommodations.sumOf { it.totalStayExpenseMinor }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            MetricTile(
                label = "Total Saved Accommodation",
                value = CurrencyFormatter.format(totalStayCost, trip.currencyCode),
                subtitle = "${detail.accommodations.size} stay(s) saved • Discovery & saving only (no booking)",
                icon = Icons.Rounded.Hotel,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (detail.destinations.isNotEmpty()) {
            item {
                Text("Add & Organize Spots by Destination", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(detail.destinations, key = { it.id }) { dest ->
                        AssistChip(
                            onClick = { onOpenDiscover(dest.id, dest.name, dest.latitude, dest.longitude) },
                            label = { Text("Spots: ${dest.name}") },
                            leadingIcon = { Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Saved Stays",
                actionLabel = if (detail.isCurrentUserCreator) "+ Add Stay" else null,
                onActionClick = if (detail.isCurrentUserCreator) ({ showManualStayDialog = true }) else null
            )
        }

        if (detail.accommodations.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No stays saved for this trip yet. Discover nearby hotels/homestays or add one manually with your estimated nightly rate.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(detail.accommodations, key = { it.id }) { stay ->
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
                                    "${stay.destinationName} • ${stay.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (detail.isCurrentUserCreator) {
                                Row {
                                    IconButton(onClick = { editingStay = stay }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit stay")
                                    }
                                    IconButton(onClick = { viewModel.deleteAccommodation(stay.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove stay", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        Text(
                            "${DateUtils.formatDateRange(stay.checkInEpochDay, stay.checkOutEpochDay)} • " +
                                "${stay.numberOfNights} night(s) × ${stay.numberOfRooms} room(s) • ${stay.numberOfGuests} guest(s)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stay.nightlyRateMinor?.let {
                                    "Rate: ${CurrencyFormatter.format(it, trip.currencyCode)}/night" +
                                        if (stay.isEstimatedRate) " (Est.)" else ""
                                } ?: "Price not available",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(stay.totalStayExpenseMinor, trip.currencyCode),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showManualStayDialog) {
        StayEditorDialog(
            tripId = trip.id,
            currencyCode = trip.currencyCode,
            defaultDestName = detail.destinations.firstOrNull()?.name ?: "",
            defaultCheckIn = trip.startDateEpochDay,
            defaultCheckOut = (trip.startDateEpochDay + 1L).coerceAtMost(trip.endDateEpochDay),
            defaultGuests = trip.travellerCount,
            onDismiss = { showManualStayDialog = false },
            onSave = {
                viewModel.saveAccommodation(it)
                showManualStayDialog = false
            }
        )
    }

    if (editingStay != null) {
        StayEditorDialog(
            tripId = trip.id,
            currencyCode = trip.currencyCode,
            defaultDestName = editingStay!!.destinationName,
            defaultCheckIn = editingStay!!.checkInEpochDay,
            defaultCheckOut = editingStay!!.checkOutEpochDay,
            defaultGuests = editingStay!!.numberOfGuests,
            existingStay = editingStay,
            onDismiss = { editingStay = null },
            onSave = {
                viewModel.saveAccommodation(it)
                editingStay = null
            }
        )
    }
}

@Composable
fun StayEditorDialog(
    tripId: String,
    currencyCode: String,
    defaultDestName: String,
    defaultCheckIn: Long,
    defaultCheckOut: Long,
    defaultGuests: Int,
    existingStay: Accommodation? = null,
    prefillName: String = "",
    prefillAddress: String = "",
    prefillPlaceId: String? = null,
    prefillRating: Double? = null,
    onDismiss: () -> Unit,
    onSave: (Accommodation) -> Unit
) {
    var propertyName by remember { mutableStateOf(existingStay?.propertyName ?: prefillName) }
    var destinationName by remember { mutableStateOf(existingStay?.destinationName ?: defaultDestName) }
    var category by remember { mutableStateOf(existingStay?.category ?: "Hotel") }
    var address by remember { mutableStateOf(existingStay?.address ?: prefillAddress) }
    var checkIn by remember { mutableLongStateOf(existingStay?.checkInEpochDay ?: defaultCheckIn) }
    var checkOut by remember { mutableLongStateOf(existingStay?.checkOutEpochDay ?: defaultCheckOut) }
    var roomsText by remember { mutableStateOf((existingStay?.numberOfRooms ?: 1).toString()) }
    var guestsText by remember { mutableStateOf((existingStay?.numberOfGuests ?: defaultGuests).toString()) }
    var nightlyRateText by remember {
        mutableStateOf(
            existingStay?.nightlyRateMinor?.let { (it / 100.0).toString() } ?: ""
        )
    }

    val nights = DateUtils.calculateNights(checkIn, checkOut).coerceAtLeast(1)
    val rooms = roomsText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val rateMinor = CurrencyFormatter.parseToMinorUnits(nightlyRateText)
    val totalMinor = (rateMinor ?: 0L) * nights * rooms
    val currSymbol = CurrencyOption.fromCode(currencyCode).symbol

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingStay == null) "Save Stay to Trip" else "Edit Saved Stay") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 440.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = propertyName,
                        onValueChange = { propertyName = it },
                        label = { Text("Property Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = destinationName,
                        onValueChange = { destinationName = it },
                        label = { Text("Destination") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    val stayTypes = listOf("Hotel", "Homestay", "Resort", "Guest House", "Hostel", "Camping")
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(stayTypes) { t ->
                            FilterChip(selected = category == t, onClick = { category = t }, label = { Text(t) })
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.example.ui.components.DatePickerField(
                            label = "Check-in",
                            epochDay = checkIn,
                            onDateSelected = {
                                checkIn = it
                                if (checkOut <= it) checkOut = it + 1L
                            },
                            modifier = Modifier.weight(1f)
                        )
                        com.example.ui.components.DatePickerField(
                            label = "Check-out",
                            epochDay = checkOut,
                            onDateSelected = { checkOut = it.coerceAtLeast(checkIn + 1L) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = roomsText,
                            onValueChange = { roomsText = it },
                            label = { Text("Rooms") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = guestsText,
                            onValueChange = { guestsText = it },
                            label = { Text("Guests") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = nightlyRateText,
                        onValueChange = { nightlyRateText = it },
                        label = { Text("Estimated Nightly Rate ($currSymbol)") },
                        placeholder = { Text("Leave blank if price not available") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (rateMinor == null) {
                                    "Price not available — enter an estimate anytime"
                                } else {
                                    "$nights night(s) × $rooms room(s) × ${CurrencyFormatter.format(rateMinor, currencyCode)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Total Stay Expense: ${CurrencyFormatter.format(totalMinor, currencyCode)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (propertyName.trim().isEmpty()) return@Button
                    onSave(
                        (existingStay ?: Accommodation(tripId = tripId)).copy(
                            tripId = tripId,
                            destinationName = destinationName.trim(),
                            placeId = existingStay?.placeId ?: prefillPlaceId,
                            propertyName = propertyName.trim(),
                            category = category,
                            address = address.trim(),
                            rating = existingStay?.rating ?: prefillRating,
                            checkInEpochDay = checkIn,
                            checkOutEpochDay = checkOut,
                            numberOfNights = nights,
                            numberOfRooms = rooms,
                            numberOfGuests = guestsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            nightlyRateMinor = rateMinor,
                            isEstimatedRate = true
                        )
                    )
                }
            ) { Text("Save Stay") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
