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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.models.*
import com.example.ui.components.CategoryBarChart
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.TripDetailUiState
import com.example.viewmodel.TripMateViewModel

@Composable
fun TripBudgetAndSplitTab(
    detail: TripDetailUiState,
    viewModel: TripMateViewModel
) {
    val trip = detail.trip ?: return
    val budget = detail.budgetSummary ?: return
    val group = detail.groupExpenseSummary ?: return

    var selectedCategoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
    var selectedVehicleFilter by remember { mutableStateOf<String?>(null) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showFoodBudgetDialog by remember { mutableStateOf(false) }

    val filteredExpenses = remember(detail.expenses, selectedCategoryFilter, selectedVehicleFilter) {
        detail.expenses.filter { e ->
            (selectedCategoryFilter == null || e.category == selectedCategoryFilter) &&
                (selectedVehicleFilter == null || e.vehicleId == selectedVehicleFilter)
        }
    }

    val allParticipantPairs = remember(detail.members, detail.passengers, viewModel.currentUserId, viewModel.currentUserDisplayName) {
        buildList {
            detail.members.forEach { add(it.id to it.displayName) }
            detail.passengers.forEach { p ->
                if (none { it.second.equals(p.name, ignoreCase = true) }) {
                    add(p.id to p.name)
                }
            }
            if (isEmpty()) {
                add((viewModel.currentUserId ?: "local_guest") to viewModel.currentUserDisplayName)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("trip_budget_tab")
    ) {
        // Core Financial Summary Cards
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "Estimated Total",
                    value = CurrencyFormatter.format(budget.totalEstimatedCostMinor, trip.currencyCode),
                    subtitle = "Per person: ${CurrencyFormatter.format(budget.costPerPersonEstimatedMinor, trip.currencyCode)}",
                    icon = Icons.Rounded.Calculate,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Actual Spent",
                    value = CurrencyFormatter.format(budget.totalActualExpenseMinor, trip.currencyCode),
                    subtitle = "Per person: ${CurrencyFormatter.format(budget.costPerPersonActualMinor, trip.currencyCode)}",
                    icon = Icons.Rounded.ReceiptLong,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "Remaining Budget",
                    value = CurrencyFormatter.format(budget.remainingBudgetMinor, trip.currencyCode),
                    subtitle = if (budget.remainingBudgetMinor < 0L) "Over estimated budget" else "Within estimate",
                    icon = Icons.Rounded.Savings,
                    accentColor = if (budget.remainingBudgetMinor < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Cost per km",
                    value = budget.costPerKmEstimatedMinor?.let {
                        CurrencyFormatter.format(it, trip.currencyCode)
                    } ?: "—",
                    subtitle = budget.costPerKmActualMinor?.let {
                        "Act: ${CurrencyFormatter.format(it, trip.currencyCode)}/km"
                    } ?: "Add route km",
                    icon = Icons.Rounded.Speed,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Core Category Summary Strip (Fuel, Stays, Food, Other)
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
                        Text("Estimated vs Actual Breakdown", style = MaterialTheme.typography.titleMedium)
                        if (detail.isCurrentUserCreator) {
                            TextButton(onClick = { showFoodBudgetDialog = true }) {
                                Text("Edit Food/Day")
                            }
                        }
                    }
                    CategoryBarChart(breakdown = budget.categoryBreakdown, currencyCode = trip.currencyCode)
                }
            }
        }

        // Log Expense Primary Action (Allowed for both Creator AND Group Members!)
        item {
            Button(
                onClick = { showAddExpenseDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("add_expense_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Log New Expense (12 Categories + Split)")
            }
        }

        // Filters by Category & Vehicle
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null },
                        label = { Text("All (${detail.expenses.size})") }
                    )
                }
                items(ExpenseCategory.entries) { cat ->
                    val count = detail.expenses.count { it.category == cat }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedCategoryFilter == cat,
                            onClick = { selectedCategoryFilter = if (selectedCategoryFilter == cat) null else cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
            if (detail.vehicles.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedVehicleFilter == null,
                            onClick = { selectedVehicleFilter = null },
                            label = { Text("All Vehicles") }
                        )
                    }
                    items(detail.vehicles) { v ->
                        FilterChip(
                            selected = selectedVehicleFilter == v.id,
                            onClick = { selectedVehicleFilter = if (selectedVehicleFilter == v.id) null else v.id },
                            label = { Text(v.displayName) }
                        )
                    }
                }
            }
        }

        // Expense Ledger
        item {
            SectionHeader(title = "Logged Expenses (${filteredExpenses.size})")
        }

        if (filteredExpenses.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No expenses logged for this filter yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filteredExpenses, key = { it.id }) { expense ->
                val canDelete = detail.isCurrentUserCreator || expense.createdByUid == (viewModel.currentUserId ?: "local_guest")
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(expense.description, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${expense.customCategoryName ?: expense.category.label} • ${expense.splitMethod.label} • " +
                                    "Paid by ${expense.payerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                DateUtils.formatEpochDay(expense.dateEpochDay),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                CurrencyFormatter.format(expense.amountMinor, trip.currencyCode),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (canDelete) {
                                IconButton(onClick = { viewModel.deleteExpense(trip.id, expense.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete expense", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Group Members & Balances & Minimum-Transfer Settlements
        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            SectionHeader(
                title = "Group Split & Settlements",
                subtitle = "Shared: ${CurrencyFormatter.format(group.totalGroupExpenseMinor, trip.currencyCode)} • Personal: ${CurrencyFormatter.format(group.totalPersonalExpenseMinor, trip.currencyCode)}",
                actionLabel = if (detail.isCurrentUserCreator) "+ Member" else null,
                onActionClick = if (detail.isCurrentUserCreator) ({ showAddMemberDialog = true }) else null
            )
        }

        items(group.memberBalances, key = { it.participantId }) { mb ->
            val balanceColor = when {
                mb.netBalanceMinor > 0L -> MaterialTheme.colorScheme.secondary
                mb.netBalanceMinor < 0L -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusText = when {
                mb.netBalanceMinor > 0L -> "Gets ${CurrencyFormatter.format(mb.netBalanceMinor, trip.currencyCode)}"
                mb.netBalanceMinor < 0L -> "Owes ${CurrencyFormatter.format(-mb.netBalanceMinor, trip.currencyCode)}"
                else -> "Settled"
            }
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
                    Column {
                        Text(mb.participantName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Paid ${CurrencyFormatter.format(mb.totalPaidMinor, trip.currencyCode)} • Share ${CurrencyFormatter.format(mb.totalShareMinor, trip.currencyCode)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        statusText,
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = balanceColor
                    )
                }
            }
        }

        if (group.suggestedTransfers.isNotEmpty()) {
            item {
                Text("Suggested Minimum-Transfer Settlements", style = MaterialTheme.typography.titleSmall)
            }
            items(group.suggestedTransfers) { transfer ->
                val confirmed = detail.settlements.any {
                    it.fromParticipantId == transfer.fromParticipantId &&
                        it.toParticipantId == transfer.toParticipantId &&
                        it.amountMinor == transfer.amountMinor &&
                        it.isSettled
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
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
                            Text("${transfer.fromName} → ${transfer.toName}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                CurrencyFormatter.format(transfer.amountMinor, trip.currencyCode),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (confirmed) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Settled") },
                                leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            )
                        } else if (detail.isCurrentUserCreator) {
                            FilledTonalButton(onClick = { viewModel.confirmSettlement(transfer, trip.id) }) {
                                Text("Confirm Settled")
                            }
                        } else {
                            Text("Pending Creator", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(32.dp)) }
    }

    if (showAddExpenseDialog) {
        AddExpenseDialog(
            trip = trip,
            participants = allParticipantPairs,
            vehicles = detail.vehicles,
            onDismiss = { showAddExpenseDialog = false },
            onSave = { expense, selectedParts, customShares ->
                val res = viewModel.saveExpenseWithSplit(expense, selectedParts, customShares)
                if (res.isSuccess) showAddExpenseDialog = false
                res
            }
        )
    }

    if (showAddMemberDialog) {
        var memberName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Group Member") },
            text = {
                OutlinedTextField(
                    value = memberName,
                    onValueChange = { memberName = it },
                    label = { Text("Member Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (memberName.isNotBlank()) {
                        viewModel.addTripMember(trip.id, memberName, GroupRole.MEMBER)
                        showAddMemberDialog = false
                    }
                }) { Text("Add Member") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFoodBudgetDialog) {
        var foodInput by remember { mutableStateOf((trip.dailyFoodBudgetPerPersonMinor / 100.0).toString()) }
        AlertDialog(
            onDismissRequest = { showFoodBudgetDialog = false },
            title = { Text("Daily Food Budget per Person") },
            text = {
                OutlinedTextField(
                    value = foodInput,
                    onValueChange = { foodInput = it },
                    label = { Text("Amount per day (${CurrencyOption.fromCode(trip.currencyCode).symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val minor = CurrencyFormatter.parseToMinorUnits(foodInput) ?: 0L
                    viewModel.updateTripFoodBudget(trip, minor)
                    showFoodBudgetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showFoodBudgetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddExpenseDialog(
    trip: Trip,
    participants: List<Pair<String, String>>,
    vehicles: List<Vehicle>,
    onDismiss: () -> Unit,
    onSave: (Expense, List<Pair<String, String>>, Map<String, Long>) -> Result<Unit>
) {
    var description by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ExpenseCategory.FUEL) }
    var customCategoryName by remember { mutableStateOf("") }
    var splitMethod by remember { mutableStateOf(SplitMethod.EQUAL) }
    var payerIndex by remember { mutableIntStateOf(0) }
    var selectedVehicleId by remember { mutableStateOf<String?>(vehicles.firstOrNull()?.id) }
    var selectedIds by remember { mutableStateOf(participants.map { it.first }.toSet()) }
    val customInputs = remember { mutableStateMapOf<String, String>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val currSymbol = CurrencyOption.fromCode(trip.currencyCode).symbol

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Expense") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 460.dp)
            ) {
                if (errorMsg != null) {
                    item {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description *") },
                        placeholder = { Text("e.g., Petrol refill / Highway toll / Dinner") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount ($currSymbol) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Text("Category", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExpenseCategory.entries) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
                if (category == ExpenseCategory.OTHER) {
                    item {
                        OutlinedTextField(
                            value = customCategoryName,
                            onValueChange = { customCategoryName = it },
                            label = { Text("Custom Category Name (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (category == ExpenseCategory.FUEL && vehicles.isNotEmpty()) {
                    item {
                        Text("Vehicle", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(vehicles) { v ->
                                FilterChip(
                                    selected = selectedVehicleId == v.id,
                                    onClick = { selectedVehicleId = v.id },
                                    label = { Text(v.displayName) }
                                )
                            }
                        }
                    }
                }
                if (participants.isNotEmpty()) {
                    item {
                        Text("Paid By", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(participants.indices.toList()) { idx ->
                                FilterChip(
                                    selected = payerIndex == idx,
                                    onClick = { payerIndex = idx },
                                    label = { Text(participants[idx].second) }
                                )
                            }
                        }
                    }
                }
                item {
                    Text("Split Method", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SplitMethod.entries) { m ->
                            FilterChip(
                                selected = splitMethod == m,
                                onClick = { splitMethod = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                }
                if (splitMethod == SplitMethod.SELECTED_MEMBERS || splitMethod == SplitMethod.CUSTOM) {
                    items(participants) { (pid, pname) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = pid in selectedIds,
                                    onCheckedChange = { checked ->
                                        selectedIds = if (checked) selectedIds + pid else selectedIds - pid
                                    }
                                )
                                Text(pname, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (splitMethod == SplitMethod.CUSTOM && pid in selectedIds) {
                                OutlinedTextField(
                                    value = customInputs[pid] ?: "",
                                    onValueChange = { customInputs[pid] = it },
                                    label = { Text(currSymbol) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.width(100.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amtMinor = CurrencyFormatter.parseToMinorUnits(amountText)
                    if (amtMinor == null || amtMinor <= 0L) {
                        errorMsg = "Enter a valid positive amount."
                        return@Button
                    }
                    val payer = participants.getOrNull(payerIndex) ?: ("local_guest" to "Traveller")
                    val activeParticipants = when (splitMethod) {
                        SplitMethod.EQUAL -> participants
                        SplitMethod.PERSONAL -> listOf(payer)
                        else -> participants.filter { it.first in selectedIds }
                    }
                    val customMap = activeParticipants.associate { (pid, _) ->
                        pid to (CurrencyFormatter.parseToMinorUnits(customInputs[pid] ?: "") ?: 0L)
                    }
                    val exp = Expense(
                        tripId = trip.id,
                        description = description.trim(),
                        category = category,
                        customCategoryName = customCategoryName.trim().takeIf { it.isNotEmpty() },
                        amountMinor = amtMinor,
                        dateEpochDay = DateUtils.todayEpochDay(),
                        payerId = payer.first,
                        payerName = payer.second,
                        splitMethod = splitMethod,
                        isShared = splitMethod != SplitMethod.PERSONAL,
                        vehicleId = if (category == ExpenseCategory.FUEL) selectedVehicleId else null
                    )
                    val res = onSave(exp, activeParticipants, customMap)
                    if (res.isFailure) {
                        errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Validation error"
                    }
                }
            ) { Text("Save Expense") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
