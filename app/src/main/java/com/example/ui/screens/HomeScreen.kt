package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.HomeDashboardState

@Composable
fun HomeScreen(
    displayName: String,
    defaultCurrencyCode: String,
    homeState: HomeDashboardState,
    isOnline: Boolean,
    isAuthenticated: Boolean,
    onCreateTripClick: () -> Unit,
    onTripClick: (String) -> Unit,
    onOpenMyTrips: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenExpenses: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            OfflineSyncBanner(isOnline = isOnline, isAuthenticated = isAuthenticated)
        }

        // Hero Welcome Banner
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.height(210.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_roadtrip_1796771352381),
                        contentDescription = "Road trip mountain highway",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color(0xFF0A1420).copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            ) {
                                Text(
                                    text = "TripMate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFCCFBF1),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Plan. Explore. Calculate. Travel.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }

                        Column {
                            Text(
                                text = "Welcome back, ${displayName.substringBefore(" ")}",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (homeState.allTrips.isEmpty()) {
                                    "Ready to chart your next road trip or group expedition?"
                                } else {
                                    "${homeState.allTrips.size} trip(s) planned • ${homeState.savedDestinationsCount} destinations mapped"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = onCreateTripClick,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_create_trip_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Icon(Icons.Rounded.AddRoad, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Create New Trip")
                            }
                        }
                    }
                }
            }
        }

        // Key Financial & Travel Stats Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricTile(
                    label = "Total Spending",
                    value = CurrencyFormatter.format(homeState.totalTravelSpendingMinor, defaultCurrencyCode),
                    subtitle = "Est: ${CurrencyFormatter.format(homeState.totalEstimatedBudgetMinor, defaultCurrencyCode)}",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    onClick = onOpenExpenses,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Fleet Vehicles",
                    value = "${homeState.totalVehiclesCount}",
                    subtitle = "${homeState.savedDestinationsCount} stops saved",
                    icon = Icons.Rounded.TwoWheeler,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenMyTrips,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Empty State or Trip Lists
        if (homeState.allTrips.isEmpty()) {
            item {
                EmptyTripsStateCard(onCreateTrip = onCreateTripClick)
            }
        } else {
            if (homeState.activeTrips.isNotEmpty()) {
                item {
                    SectionHeader(title = "Active Trips", subtitle = "Currently on the road")
                }
                items(homeState.activeTrips, key = { it.trip.id }) { summary ->
                    TripSummaryCard(summary = summary, onClick = { onTripClick(summary.trip.id) })
                }
            }

            if (homeState.upcomingTrips.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Upcoming Trips",
                        actionLabel = "View All",
                        onActionClick = onOpenMyTrips
                    )
                }
                items(homeState.upcomingTrips.take(3), key = { it.trip.id }) { summary ->
                    TripSummaryCard(summary = summary, onClick = { onTripClick(summary.trip.id) })
                }
            }

            if (homeState.draftTrips.isNotEmpty()) {
                item {
                    SectionHeader(title = "Saved Drafts", subtitle = "Continue where you left off")
                }
                items(homeState.draftTrips.take(2), key = { it.trip.id }) { summary ->
                    TripSummaryCard(summary = summary, onClick = { onTripClick(summary.trip.id) })
                }
            }

            if (homeState.previousTrips.isNotEmpty()) {
                item {
                    SectionHeader(title = "Previous Trips")
                }
                items(homeState.previousTrips.take(2), key = { it.trip.id }) { summary ->
                    TripSummaryCard(summary = summary, onClick = { onTripClick(summary.trip.id) })
                }
            }
        }

        // Quick Access to Vehicles
        if (homeState.allVehicles.isNotEmpty()) {
            item {
                SectionHeader(title = "Quick Access — Vehicles", subtitle = "Configured bikes, cars & fleet")
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(homeState.allVehicles.take(8), key = { it.id }) { vehicle ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            onClick = { onTripClick(vehicle.tripId) },
                            modifier = Modifier.width(190.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (vehicle.category.name.contains("MOTOR") || vehicle.category.name.contains("SCOOT")) {
                                            Icons.Rounded.TwoWheeler
                                        } else {
                                            Icons.Rounded.DirectionsCar
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = vehicle.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${vehicle.fuelType.label} • ${vehicle.efficiencyKmPerUnit} ${vehicle.fuelType.efficiencyUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Capacity: ${vehicle.passengerCapacity} • ${vehicle.startingLocationName.ifBlank { "Shared start" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved Stays Quick Strip
        if (homeState.savedStays.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Saved Stays",
                    actionLabel = "Discover",
                    onActionClick = onOpenDiscover
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(homeState.savedStays.take(6), key = { it.id }) { stay ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            onClick = { onTripClick(stay.tripId) },
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = stay.propertyName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stay.destinationName.ifBlank { stay.category },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "${stay.numberOfNights}n × ${stay.numberOfRooms}rm • " +
                                        CurrencyFormatter.format(stay.totalStayExpenseMinor, defaultCurrencyCode),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Expenses
        if (homeState.recentExpenses.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Expenses",
                    actionLabel = "All Expenses",
                    onActionClick = onOpenExpenses
                )
            }
            items(homeState.recentExpenses.take(5), key = { it.id }) { expense ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    onClick = { onTripClick(expense.tripId) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = expense.description,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${expense.customCategoryName ?: expense.category.label} • Paid by ${expense.payerName.ifBlank { "Member" }} • ${DateUtils.formatEpochDay(expense.dateEpochDay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = CurrencyFormatter.format(expense.amountMinor, defaultCurrencyCode),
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

        item { Spacer(Modifier.height(24.dp)) }
    }
}
