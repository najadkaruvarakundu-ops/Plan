package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.models.TripStatus
import com.example.ui.components.EmptyTripsStateCard
import com.example.ui.components.TripSummaryCard
import com.example.viewmodel.HomeDashboardState

@Composable
fun MyTripsScreen(
    homeState: HomeDashboardState,
    onCreateTripClick: () -> Unit,
    onTripClick: (String) -> Unit,
    onDeleteTrip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<TripStatus?>(null) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(homeState.allTrips, searchQuery, selectedStatus) {
        homeState.allTrips.filter { card ->
            val matchesStatus = selectedStatus == null || card.trip.status == selectedStatus
            val q = searchQuery.trim().lowercase()
            val matchesQuery = q.isEmpty() ||
                card.trip.name.lowercase().contains(q) ||
                card.trip.startingLocationName.lowercase().contains(q) ||
                card.destinations.any { it.name.lowercase().contains(q) }
            matchesStatus && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateTripClick,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New Trip") },
                modifier = Modifier.testTag("my_trips_fab")
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("my_trips_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "My Trips",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search trips or destinations...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trips_search_input")
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStatus == null,
                            onClick = { selectedStatus = null },
                            label = { Text("All (${homeState.allTrips.size})") }
                        )
                    }
                    items(TripStatus.entries) { status ->
                        val count = homeState.allTrips.count { it.trip.status == status }
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = { selectedStatus = if (selectedStatus == status) null else status },
                            label = { Text("${status.label} ($count)") }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    if (homeState.allTrips.isEmpty()) {
                        EmptyTripsStateCard(onCreateTrip = onCreateTripClick)
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("No trips match your filter", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            } else {
                items(filtered, key = { it.trip.id }) { summary ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        TripSummaryCard(
                            summary = summary,
                            onClick = { onTripClick(summary.trip.id) }
                        )
                        IconButton(
                            onClick = { pendingDeleteId = summary.trip.id },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 42.dp, end = 6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete trip",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (pendingDeleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Trip?") },
            text = { Text("This permanently deletes the trip, routes, vehicles, stays, itinerary, and expenses from local storage and Cloud Firestore if synced.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTrip(pendingDeleteId!!)
                        pendingDeleteId = null
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }
}
