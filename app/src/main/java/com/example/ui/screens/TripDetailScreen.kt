package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.models.TripStatus
import com.example.services.PdfReportGenerator
import com.example.services.TripReportData
import com.example.ui.components.TripStatusBadge
import com.example.viewmodel.TripDetailUiState
import com.example.viewmodel.TripMateViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel,
    onNavigateBack: () -> Unit,
    onEditInWizard: (String) -> Unit,
    onOpenDiscoverForDestination: (destId: String, name: String, lat: Double?, lng: Double?) -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val trip = detail.trip
    var selectedTab by remember { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }
    var includeMemberNamesInPdf by remember { mutableStateOf(true) }
    var showStatusMenu by remember { mutableStateOf(false) }

    val tabs = listOf("Route", "Vehicles", "Stays", "Itinerary", "Budget", "More")

    if (trip == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(trip.name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TripStatusBadge(status = trip.status)
                            Text(
                                text = if (detail.isCurrentUserCreator) "Creator" else "Member (View & Add Expenses)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showExportDialog = true },
                        modifier = Modifier.testTag("trip_export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF or Share")
                    }
                    if (detail.isCurrentUserCreator) {
                        Box {
                            IconButton(onClick = { showStatusMenu = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Trip options")
                            }
                            DropdownMenu(
                                expanded = showStatusMenu,
                                onDismissRequest = { showStatusMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit in Wizard") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        showStatusMenu = false
                                        onEditInWizard(trip.id)
                                    }
                                )
                                HorizontalDivider()
                                TripStatus.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text("Mark as ${st.label}") },
                                        onClick = {
                                            showStatusMenu = false
                                            viewModel.updateTripStatus(trip, st)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("trip_detail_screen")
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) },
                        modifier = Modifier.testTag("trip_tab_${title.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                0 -> TripRouteTab(
                    detail = detail,
                    viewModel = viewModel,
                    onDiscoverDestination = onOpenDiscoverForDestination
                )
                1 -> TripVehiclesAndFuelTab(detail = detail, viewModel = viewModel)
                2 -> TripStaysTab(
                    detail = detail,
                    viewModel = viewModel,
                    onOpenDiscover = onOpenDiscoverForDestination
                )
                3 -> TripItineraryTab(detail = detail, viewModel = viewModel)
                4 -> TripBudgetAndSplitTab(detail = detail, viewModel = viewModel)
                5 -> TripChecklistAndJournalTab(detail = detail, viewModel = viewModel)
            }
        }
    }

    if (showExportDialog && detail.budgetSummary != null && detail.groupExpenseSummary != null) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export & Share Trip Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Generate a print-friendly PDF report containing trip details, routes, vehicles & fuel calculations, stays, itinerary, and expense breakdown.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Include member names & splits", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Turn off before sharing publicly without members' permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = includeMemberNamesInPdf,
                            onCheckedChange = { includeMemberNamesInPdf = it }
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            PdfReportGenerator.shareItineraryText(context, trip, detail.itineraryItems)
                            showExportDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Text Itinerary Only")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val reportData = TripReportData(
                            trip = trip,
                            destinations = detail.destinations,
                            vehicles = detail.vehicles,
                            passengers = detail.passengers,
                            accommodations = detail.accommodations,
                            itineraryItems = detail.itineraryItems,
                            expenses = detail.expenses,
                            budgetSummary = detail.budgetSummary,
                            groupExpenseSummary = detail.groupExpenseSummary,
                            includeMemberNames = includeMemberNamesInPdf
                        )
                        PdfReportGenerator.generateTripSummaryPdf(context, reportData)
                            .onSuccess { file ->
                                PdfReportGenerator.sharePdfFile(context, file, trip.name)
                                viewModel.showMessage("PDF report generated: ${file.name}")
                            }
                            .onFailure { err ->
                                viewModel.showMessage("PDF export failed: ${err.localizedMessage}")
                            }
                        showExportDialog = false
                    }
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Export & Share PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close") }
            }
        )
    }
}
