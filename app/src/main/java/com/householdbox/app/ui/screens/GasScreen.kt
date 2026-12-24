package com.householdbox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.isValidGasRefillEntry
import com.householdbox.app.ui.components.ScreenHeader
import kotlin.math.roundToInt

@Composable
fun GasScreen(
    refills: List<GasRefill>,
    gasLevelPercent: Int?,
    gasLevelUpdatedAtMillis: Long?,
    onGasLevelChanged: (Int) -> Unit,
    onAdd: (purchaseDateMillis: Long, cylinderKg: Double, dailyUsageKg: Double, cost: Double) -> Unit,
    onDelete: (id: String) -> Unit,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var gasLevelInput by remember(gasLevelPercent) {
        mutableStateOf(gasLevelPercent?.toString().orEmpty())
    }
    val parsedGasLevel = gasLevelInput.toIntOrNull()
    val latest = refills.maxByOrNull { it.dateMillis }
    val averageDays = averageRefillInterval(refills)
    val remainingEstimate = estimateGasRemaining(
        gasRefills = refills,
        gasLevelPercent = gasLevelPercent,
        gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Log cylinder purchase")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp,
                top = 22.dp,
                end = 20.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ScreenHeader(
                    title = "Cooking gas",
                    subtitle = "Track cylinder purchases, daily usage, and remaining gas.",
                    icon = Icons.Default.LocalGasStation,
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Recorded cylinder level", style = MaterialTheme.typography.titleMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                modifier = Modifier.weight(1f),
                                value = gasLevelInput,
                                onValueChange = { gasLevelInput = it },
                                label = { Text("Level (0–100%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                            )
                            Button(
                                onClick = { onGasLevelChanged(parsedGasLevel!!) },
                                enabled = parsedGasLevel != null && parsedGasLevel in 0..100,
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text("Save")
                            }
                        }
                        Text(
                            if (gasLevelPercent == null) {
                                "Not set. A new cylinder purchase starts from 100%."
                            } else {
                                "Recorded: $gasLevelPercent%. Estimates count usage since this level reading or purchase."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (
                            gasLevelInput.isNotBlank() &&
                            (parsedGasLevel == null || parsedGasLevel !in 0..100)
                        ) {
                            Text(
                                "Enter a whole number from 0 to 100.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            Icons.Default.LocalGasStation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Remaining gas estimate",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                when {
                                    latest == null -> "Log a cylinder purchase to start tracking."
                                    gasLevelPercent == 0 ->
                                        "Recorded gas level is empty; refill is needed now."
                                    remainingEstimate != null ->
                                        "About ${remainingEstimate.remainingKg.formatWeight()} kg " +
                                            "(${remainingEstimate.remainingPercent}%) remaining"
                                    else ->
                                        "Add daily usage or record another purchase to build an estimate."
                                },
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                            )
                            if (remainingEstimate != null) {
                                Text(
                                    "Estimate: about ${remainingEstimate.daysRemaining} days remaining",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                )
                                Text(
                                    "Expected refill date (estimate): " +
                                        formatProductDate(remainingEstimate.expectedRefillDateMillis),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                )
                                Text(
                                    "Average use: ${remainingEstimate.averageDailyUsageKg.formatProductAmount()} " +
                                        "kg/day · ${remainingEstimate.usageRecordCount} cylinder record" +
                                        (if (remainingEstimate.usageRecordCount == 1) "" else "s"),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            if (averageDays != null) {
                                Text(
                                    "Previous average refill interval: $averageDays days",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            } else if (latest != null) {
                                Text(
                                    "Latest cylinder purchased ${formatProductDate(latest.dateMillis)}",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "CYLINDER & USAGE HISTORY",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (refills.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("No cylinder purchases recorded yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Record each purchase to compare cylinder capacity and estimated daily usage.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(refills.sortedByDescending { it.dateMillis }, key = { it.id }) { refill ->
                    RefillRow(refill, onDelete)
                }
            }
        }
    }

    if (showAddDialog) {
        AddRefillDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { purchaseDateMillis, capacityKg, dailyUsageKg, cost ->
                onAdd(purchaseDateMillis, capacityKg, dailyUsageKg, cost)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun RefillRow(refill: GasRefill, onDelete: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Default.LocalGasStation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(formatProductDate(refill.dateMillis), style = MaterialTheme.typography.bodyLarge)
                Text(
                    buildString {
                        append("${refill.cylinderKg.formatWeight()} kg cylinder")
                        refill.estimatedDailyUsageKg?.let {
                            append(" · ${it.formatProductAmount()} kg/day")
                        } ?: append(" · daily usage not recorded")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(refill.cost.formatMoney(), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { onDelete(refill.id) }) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove refill")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddRefillDialog(
    onDismiss: () -> Unit,
    onAdd: (purchaseDateMillis: Long, capacityKg: Double, dailyUsageKg: Double, cost: Double) -> Unit,
) {
    var purchaseDateMillis by remember { mutableStateOf(currentUtcDateMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var weight by remember { mutableStateOf("") }
    var dailyUsage by remember { mutableStateOf("") }
    var cost by remember { mutableStateOf("") }
    val parsedWeight = weight.toDoubleOrNull()
    val parsedDailyUsage = dailyUsage.toDoubleOrNull()
    val parsedCost = cost.toDoubleOrNull()
    val canAdd = parsedWeight != null && parsedDailyUsage != null && parsedCost != null &&
        isValidGasRefillEntry(
            purchaseDateMillis = purchaseDateMillis,
            capacityKg = parsedWeight,
            dailyUsageKg = parsedDailyUsage,
            cost = parsedCost,
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log a cylinder purchase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Purchase date · ${formatProductDate(purchaseDateMillis)}")
                }
                if (purchaseDateMillis > currentUtcDateMillis()) {
                    Text(
                        "Purchase date cannot be in the future.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("Cylinder capacity (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = weight.isNotBlank() &&
                        (parsedWeight == null || !parsedWeight.isFinite() || parsedWeight <= 0),
                    supportingText = {
                        if (weight.isNotBlank() &&
                            (parsedWeight == null || !parsedWeight.isFinite() || parsedWeight <= 0)
                        ) {
                            Text("Enter a capacity greater than zero.")
                        }
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = dailyUsage,
                    onValueChange = { dailyUsage = it },
                    label = { Text("Estimated daily usage (kg/day)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = dailyUsage.isNotBlank() &&
                        (
                            parsedDailyUsage == null ||
                                !parsedDailyUsage.isFinite() ||
                                parsedDailyUsage <= 0 ||
                                (parsedWeight != null && parsedDailyUsage > parsedWeight)
                            ),
                    supportingText = {
                        if (parsedDailyUsage != null && parsedWeight != null &&
                            parsedDailyUsage > parsedWeight
                        ) {
                            Text("Daily usage cannot exceed the cylinder capacity.")
                        } else if (dailyUsage.isNotBlank() &&
                            (parsedDailyUsage == null || !parsedDailyUsage.isFinite() || parsedDailyUsage <= 0)
                        ) {
                            Text("Enter estimated usage greater than zero.")
                        }
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = cost,
                    onValueChange = { cost = it },
                    label = { Text("Amount paid (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = cost.isNotBlank() &&
                        (parsedCost == null || !parsedCost.isFinite() || parsedCost < 0),
                    supportingText = {
                        if (cost.isNotBlank() &&
                            (parsedCost == null || !parsedCost.isFinite() || parsedCost < 0)
                        ) {
                            Text("Enter zero or a positive amount.")
                        }
                    },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd(
                        purchaseDateMillis,
                        parsedWeight!!,
                        parsedDailyUsage!!,
                        parsedCost!!,
                    )
                },
                enabled = canAdd,
            ) { Text("Save purchase") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = purchaseDateMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { purchaseDateMillis = it }
                        showDatePicker = false
                    },
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private fun averageRefillInterval(refills: List<GasRefill>): Int? {
    val dates = refills.map { it.dateMillis }.sorted()
    if (dates.size < 2) return null
    val intervals = dates.zipWithNext { earlier, later -> later - earlier }
    val averageMillis = intervals.average()
    return (averageMillis / MILLIS_PER_DAY).roundToInt().coerceAtLeast(1)
}

private const val MILLIS_PER_DAY = 86_400_000.0
