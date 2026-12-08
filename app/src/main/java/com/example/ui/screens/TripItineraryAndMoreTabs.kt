package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.models.*
import com.example.services.PdfReportGenerator
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.TripDetailUiState
import com.example.viewmodel.TripMateViewModel

@Composable
fun TripItineraryTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel
) {
    val context = LocalContext.current
    val trip = detail.trip ?: return
    val totalDays = trip.numberOfDays.coerceAtLeast(1)
    var selectedDay by remember { mutableIntStateOf(1) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ItineraryItem?>(null) }

    val dayItems = remember(detail.itineraryItems, selectedDay) {
        detail.itineraryItems.filter { it.dayNumber == selectedDay }.sortedBy { it.orderIndex }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            SectionHeader(
                title = "Manual Day-Wise Itinerary",
                subtitle = "Full manual control — add stops, rest breaks, stays & meals",
                actionLabel = "Share",
                onActionClick = { PdfReportGenerator.shareItineraryText(context, trip, detail.itineraryItems) }
            )
        }

        // Day Selector Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items((1..totalDays).toList()) { day ->
                    val dateLabel = if (trip.startDateEpochDay > 0L) {
                        DateUtils.formatEpochDay(trip.startDateEpochDay + day - 1L).substringBeforeLast(" ")
                    } else ""
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text("Day $day${if (dateLabel.isNotBlank()) " • $dateLabel" else ""}") }
                    )
                }
            }
        }

        if (detail.isCurrentUserCreator) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Activity / Stop")
                    }
                    OutlinedButton(
                        onClick = {
                            val date = if (trip.startDateEpochDay > 0L) trip.startDateEpochDay + selectedDay - 1L else 0L
                            viewModel.saveItineraryItem(
                                ItineraryItem(
                                    tripId = trip.id,
                                    dayNumber = selectedDay,
                                    dateEpochDay = date,
                                    destinationName = detail.destinations.firstOrNull()?.name ?: trip.name,
                                    visitLocation = "Rest & Refreshment Break",
                                    expectedDurationMinutes = 45,
                                    isRestPeriod = true,
                                    orderIndex = dayItems.size
                                )
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.LocalCafe, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("+ Rest")
                    }
                }
            }
        }

        if (dayItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No items planned for Day $selectedDay yet. Add stops, meals, rest breaks, or link saved stays and attractions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            itemsIndexed(dayItems, key = { _, item -> item.id }) { idx, item ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.isRestPeriod) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                val timeStr = listOf(item.arrivalTime, item.departureTime)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" – ")
                                if (timeStr.isNotBlank()) {
                                    Text(
                                        "$timeStr (${DateUtils.formatDurationMinutes(item.expectedDurationMinutes)})",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(item.visitLocation, style = MaterialTheme.typography.titleMedium)
                                if (item.destinationName.isNotBlank()) {
                                    Text(item.destinationName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (detail.isCurrentUserCreator) {
                                Row {
                                    IconButton(
                                        onClick = { viewModel.moveItineraryItem(item, -1) },
                                        enabled = idx > 0
                                    ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up") }
                                    IconButton(
                                        onClick = { viewModel.moveItineraryItem(item, 1) },
                                        enabled = idx < dayItems.lastIndex
                                    ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down") }
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { viewModel.deleteItineraryItem(item.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                        if (item.mealInfo.isNotBlank()) {
                            Text("Meal: ${item.mealInfo}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (item.activityFeeMinor > 0L) {
                            Text(
                                "Activity Fee: ${CurrencyFormatter.format(item.activityFeeMinor, trip.currencyCode)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (item.notes.isNotBlank()) {
                            Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (detail.isCurrentUserCreator && totalDays > 1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (selectedDay > 1) {
                                    TextButton(onClick = { viewModel.moveItineraryItemToDay(item, selectedDay - 1) }) {
                                        Text("Move to Day ${selectedDay - 1}")
                                    }
                                }
                                if (selectedDay < totalDays) {
                                    TextButton(onClick = { viewModel.moveItineraryItemToDay(item, selectedDay + 1) }) {
                                        Text("Move to Day ${selectedDay + 1}")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showAddDialog || editingItem != null) {
        ItineraryItemEditorDialog(
            trip = trip,
            dayNumber = editingItem?.dayNumber ?: selectedDay,
            nextOrderIndex = dayItems.size,
            destinations = detail.destinations,
            stays = detail.accommodations,
            existingItem = editingItem,
            onDismiss = {
                showAddDialog = false
                editingItem = null
            },
            onSave = {
                viewModel.saveItineraryItem(it)
                showAddDialog = false
                editingItem = null
            }
        )
    }
}

@Composable
private fun ItineraryItemEditorDialog(
    trip: Trip,
    dayNumber: Int,
    nextOrderIndex: Int,
    destinations: List<Destination>,
    stays: List<Accommodation>,
    existingItem: ItineraryItem?,
    onDismiss: () -> Unit,
    onSave: (ItineraryItem) -> Unit
) {
    var visitLocation by remember { mutableStateOf(existingItem?.visitLocation ?: "") }
    var destinationName by remember { mutableStateOf(existingItem?.destinationName ?: destinations.firstOrNull()?.name ?: "") }
    var arrivalTime by remember { mutableStateOf(existingItem?.arrivalTime ?: "09:00") }
    var departureTime by remember { mutableStateOf(existingItem?.departureTime ?: "11:00") }
    var durationText by remember { mutableStateOf((existingItem?.expectedDurationMinutes ?: 120).toString()) }
    var feeText by remember { mutableStateOf(if ((existingItem?.activityFeeMinor ?: 0L) > 0L) ((existingItem!!.activityFeeMinor) / 100.0).toString() else "") }
    var mealInfo by remember { mutableStateOf(existingItem?.mealInfo ?: "") }
    var notes by remember { mutableStateOf(existingItem?.notes ?: "") }
    var isRest by remember { mutableStateOf(existingItem?.isRestPeriod ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingItem == null) "Add Day $dayNumber Item" else "Edit Itinerary Item") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 440.dp)
            ) {
                if (stays.isNotEmpty() && existingItem == null) {
                    item {
                        Text("Quick-link Saved Stay:", style = MaterialTheme.typography.labelSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(stays) { stay ->
                                AssistChip(
                                    onClick = {
                                        visitLocation = "Check-in: ${stay.propertyName}"
                                        destinationName = stay.destinationName
                                    },
                                    label = { Text(stay.propertyName) }
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = visitLocation,
                        onValueChange = { visitLocation = it },
                        label = { Text("Visit Location / Activity *") },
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = arrivalTime,
                            onValueChange = { arrivalTime = it },
                            label = { Text("Arrival") },
                            placeholder = { Text("09:00") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = departureTime,
                            onValueChange = { departureTime = it },
                            label = { Text("Departure") },
                            placeholder = { Text("11:00") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("Duration (min)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = feeText,
                            onValueChange = { feeText = it },
                            label = { Text("Activity Fee") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = mealInfo,
                        onValueChange = { mealInfo = it },
                        label = { Text("Meal Info (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mark as Rest Period", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isRest, onCheckedChange = { isRest = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (visitLocation.trim().isEmpty()) return@Button
                    val date = if (trip.startDateEpochDay > 0L) trip.startDateEpochDay + dayNumber - 1L else 0L
                    onSave(
                        (existingItem ?: ItineraryItem(tripId = trip.id, orderIndex = nextOrderIndex)).copy(
                            tripId = trip.id,
                            dayNumber = dayNumber,
                            dateEpochDay = date,
                            destinationName = destinationName.trim(),
                            visitLocation = visitLocation.trim(),
                            arrivalTime = arrivalTime.trim(),
                            departureTime = departureTime.trim(),
                            expectedDurationMinutes = durationText.toIntOrNull()?.coerceAtLeast(5) ?: 60,
                            activityFeeMinor = CurrencyFormatter.parseToMinorUnits(feeText) ?: 0L,
                            mealInfo = mealInfo.trim(),
                            notes = notes.trim(),
                            isRestPeriod = isRest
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

@Composable
fun TripChecklistAndJournalTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel
) {
    val trip = detail.trip ?: return
    val templates by viewModel.checklistTemplates.collectAsState()
    val templateNames = remember(templates) { templates.mapNotNull { it.templateName }.distinct() }

    var newChecklistText by remember { mutableStateOf("") }
    var showJournalDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Travel Checklist Section
        item {
            SectionHeader(
                title = "Travel Checklist",
                subtitle = "${detail.checklistItems.count { it.isCompleted }}/${detail.checklistItems.size} completed"
            )
        }

        if (templateNames.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templateNames) { tpl ->
                        AssistChip(
                            onClick = { viewModel.applyChecklistTemplateToTrip(trip.id, tpl) },
                            label = { Text("+ Apply: $tpl") },
                            leadingIcon = { Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newChecklistText,
                    onValueChange = { newChecklistText = it },
                    placeholder = { Text("Add checklist item...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newChecklistText.isNotBlank()) {
                            viewModel.addChecklistItem(trip.id, newChecklistText)
                            newChecklistText = ""
                        }
                    },
                    modifier = Modifier.heightIn(min = 52.dp)
                ) { Text("Add") }
            }
        }

        items(detail.checklistItems, key = { it.id }) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.isCompleted,
                        onCheckedChange = { viewModel.toggleChecklistItem(item) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium)
                        Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { viewModel.deleteChecklistItem(item.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove checklist item")
                    }
                }
            }
        }

        // Travel Journal Section (with zero-permission Android Photo Picker)
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader(
                title = "Travel Journal",
                subtitle = "Save notes & attach locally selected photos",
                actionLabel = "+ New Entry",
                onActionClick = { showJournalDialog = true }
            )
        }

        if (detail.journalEntries.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Capture trip notes, route observations, and travel photos here. Saved offline for viewing anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(detail.journalEntries, key = { it.id }) { entry ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${DateUtils.formatEpochDay(entry.dateEpochDay)}${if (entry.locationName.isNotBlank()) " • ${entry.locationName}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteJournalEntry(entry.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete memory", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (entry.content.isNotBlank()) {
                            Text(entry.content, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (entry.photoUris.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(entry.photoUris) { uri ->
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Travel journal photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(110.dp)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showJournalDialog) {
        JournalEntryDialog(
            tripId = trip.id,
            defaultLocation = detail.destinations.firstOrNull()?.name ?: trip.name,
            onDismiss = { showJournalDialog = false },
            onSave = {
                viewModel.saveJournalEntry(it)
                showJournalDialog = false
            }
        )
    }
}

@Composable
private fun JournalEntryDialog(
    tripId: String,
    defaultLocation: String,
    onDismiss: () -> Unit,
    onSave: (TravelJournalEntry) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf(defaultLocation) }
    var content by remember { mutableStateOf("") }
    var dateEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var selectedPhotos by remember { mutableStateOf<List<String>>(emptyList()) }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        selectedPhotos = uris.map { it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Journal Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Memory Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Notes / Memories") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (selectedPhotos.isEmpty()) "Attach Photos (Photo Picker)"
                        else "${selectedPhotos.size} Photo(s) Attached"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) return@Button
                    onSave(
                        TravelJournalEntry(
                            tripId = tripId,
                            title = title.trim(),
                            content = content.trim(),
                            dateEpochDay = dateEpochDay,
                            locationName = location.trim(),
                            photoUris = selectedPhotos
                        )
                    )
                }
            ) { Text("Save Memory") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
