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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.local.AppPreferences
import com.example.data.remote.PlacesDiscoveryService
import com.example.data.remote.RoutesApiRepository
import com.example.domain.calculations.CategoryExpenseSummary
import com.example.domain.models.*
import com.example.ui.components.CategoryBarChart
import com.example.ui.components.MetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.viewmodel.GoogleAuthHelper
import com.example.viewmodel.HomeDashboardState
import com.example.viewmodel.TripMateViewModel

@Composable
fun ExpensesScreen(
    homeState: HomeDashboardState,
    allExpenses: List<Expense>,
    defaultCurrencyCode: String,
    onOpenTripBudget: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    val filtered = remember(allExpenses, selectedCategory) {
        allExpenses.filter { selectedCategory == null || it.category == selectedCategory }
    }
    val breakdown = remember(allExpenses) {
        ExpenseCategory.entries.map { cat ->
            val sum = allExpenses.filter { it.category == cat }.sumOf { it.amountMinor }
            CategoryExpenseSummary(cat, estimatedMinor = sum, actualMinor = sum)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("expenses_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Travel Expenses", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Consolidated spending across all your trips",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MetricTile(
                    label = "Total Actual Spent",
                    value = CurrencyFormatter.format(homeState.totalTravelSpendingMinor, defaultCurrencyCode),
                    subtitle = "${allExpenses.size} expense record(s)",
                    icon = Icons.Rounded.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Total Est. Budgets",
                    value = CurrencyFormatter.format(homeState.totalEstimatedBudgetMinor, defaultCurrencyCode),
                    subtitle = "${homeState.allTrips.size} trip(s)",
                    icon = Icons.Rounded.PieChart,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spending by Category", style = MaterialTheme.typography.titleMedium)
                    CategoryBarChart(breakdown = breakdown, currencyCode = defaultCurrencyCode)
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${allExpenses.size})") }
                    )
                }
                items(ExpenseCategory.entries) { cat ->
                    val count = allExpenses.count { it.category == cat }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No expenses logged yet. Open any trip and go to the Budget tab to log fuel, food, tolls, stays, and split expenses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { exp ->
                val tripName = homeState.allTrips.firstOrNull { it.trip.id == exp.tripId }?.trip?.name ?: "Trip"
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    onClick = { onOpenTripBudget(exp.tripId) },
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
                            Text(exp.description, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$tripName • ${exp.customCategoryName ?: exp.category.label} • ${DateUtils.formatEpochDay(exp.dateEpochDay)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            CurrencyFormatter.format(exp.amountMinor, defaultCurrencyCode),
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

@Composable
fun ProfileScreen(
    displayName: String,
    email: String,
    isAuthenticated: Boolean,
    isOnline: Boolean,
    preferences: AppPreferences,
    viewModel: TripMateViewModel,
    onSignedOutOrSwitchToAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mapsConfigured = remember { PlacesDiscoveryService.isMapsApiKeyConfigured() }
    val routesConfigured = remember { RoutesApiRepository.isRoutesProxyConfigured() }
    val templates by viewModel.checklistTemplates.collectAsState()
    var newTemplateItem by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("profile_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Account & Sync Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isAuthenticated) Icons.Rounded.VerifiedUser else Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isAuthenticated) email.ifBlank { "Google Account Signed In" } else "Local Guest / Draft Mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (isOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = if (isOnline) "Online" else "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isAuthenticated) {
                            FilledTonalButton(
                                onClick = { viewModel.syncNow() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Cloud")
                            }
                            OutlinedButton(
                                onClick = {
                                    GoogleAuthHelper.signOut(credentialManager, scope) {
                                        onSignedOutOrSwitchToAuth()
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sign_out_button")
                            ) {
                                Text("Sign Out")
                            }
                        } else {
                            Button(
                                onClick = onSignedOutOrSwitchToAuth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_sign_in_button")
                            ) {
                                Icon(Icons.Rounded.Login, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Sign in with Google for Cloud Sync")
                            }
                        }
                    }
                }
            }
        }

        // Appearance & Default Currency
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text("Deep navy & charcoal travel surfaces", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = preferences.darkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) },
                            modifier = Modifier.testTag("dark_theme_switch")
                        )
                    }
                    HorizontalDivider()
                    Text("Default Currency (No silent currency conversion)", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CurrencyOption.entries) { curr ->
                            FilterChip(
                                selected = preferences.defaultCurrencyCode == curr.code,
                                onClick = { viewModel.setDefaultCurrency(curr.code) },
                                label = { Text("${curr.symbol} ${curr.code}") }
                            )
                        }
                    }
                }
            }
        }

        // App Mode & Integration Status
        item {
            SectionHeader(
                title = "Mode & Integration Status",
                subtitle = "Zero AI services • Complete API-independent manual travel planning"
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusRow(
                        "Manual Mode (API-Independent)",
                        com.example.data.remote.AppModeConfig.IS_MANUAL_MODE_ACTIVE,
                        "Active — full routes, fuel, stays, spots, itinerary & splitting with no API keys"
                    )
                    StatusRow(
                        "Offline Local Room Storage",
                        true,
                        "Active — all trips, vehicles, stays, spots & expenses saved locally"
                    )
                    StatusRow(
                        "Firebase Auth & Cloud Firestore",
                        isAuthenticated,
                        if (isAuthenticated) "Signed in & syncing cloud trips" else "Ready — currently in Local Guest Mode"
                    )
                    StatusRow(
                        "Optional Google Maps / Places / Routes APIs",
                        mapsConfigured && routesConfigured,
                        "Temporarily disabled (Modular) — Google Maps Intent navigation available"
                    )
                }
            }
        }

        // Reusable Checklist Templates
        item {
            SectionHeader(title = "Reusable Checklist Templates", subtitle = "Apply to any trip from the More tab")
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newTemplateItem,
                    onValueChange = { newTemplateItem = it },
                    placeholder = { Text("Add custom reusable checklist item...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newTemplateItem.isNotBlank()) {
                            viewModel.addChecklistItem(null, newTemplateItem, category = "Custom", templateName = "My Custom Template")
                            newTemplateItem = ""
                        }
                    },
                    modifier = Modifier.heightIn(min = 52.dp)
                ) { Text("Add") }
            }
        }

        items(templates.take(12), key = { it.id }) { tpl ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tpl.title, style = MaterialTheme.typography.bodyMedium)
                        Text(tpl.templateName ?: "General", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { viewModel.deleteChecklistItem(tpl.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete template item")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatusRow(label: String, isActive: Boolean, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = if (isActive) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = if (isActive) "Configured" else "Needs setup",
            tint = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary
        )
    }
}
