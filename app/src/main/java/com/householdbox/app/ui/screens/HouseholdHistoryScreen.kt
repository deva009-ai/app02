package com.householdbox.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.ui.components.ScreenHeader

private enum class HistorySection(val label: String) {
    Purchases("Purchases"),
    Consumption("Consumption"),
    Gas("Gas"),
    Expenses("Expenses"),
}

private data class PurchaseHistoryEntry(
    val id: String,
    val dateMillis: Long,
    val title: String,
    val detail: String,
    val amount: Double?,
)

private data class ExpenseHistoryEntry(
    val id: String,
    val dateMillis: Long,
    val title: String,
    val detail: String,
    val amount: Double,
)

@Composable
fun HouseholdHistoryScreen(
    groceries: List<GroceryItem>,
    consumptions: List<GroceryConsumption>,
    gasRefills: List<GasRefill>,
    groceryExpenses: List<GroceryExpense>,
) {
    var selectedPeriod by rememberSaveable { mutableStateOf(ExpensePeriod.Weekly) }
    var selectedSection by rememberSaveable { mutableStateOf(HistorySection.Purchases) }
    val nowMillis = System.currentTimeMillis()
    val report = expensePeriodReport(
        groceryExpenses = groceryExpenses,
        gasRefills = gasRefills,
        period = selectedPeriod,
        nowMillis = nowMillis,
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = 20.dp,
            vertical = 22.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "Household history",
                subtitle = "Review purchases, usage, refills, and spending.",
                icon = Icons.Default.History,
            )
        }
        item {
            ExpenseSummaryCard(
                selectedPeriod = selectedPeriod,
                report = report,
                onSelectPeriod = { selectedPeriod = it },
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "All recorded history",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HistorySection.values().forEach { section ->
                        FilterChip(
                            selected = selectedSection == section,
                            onClick = { selectedSection = section },
                            label = { Text(section.label) },
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            HistorySection.Purchases -> {
                val entries = buildList {
                    groceries.forEach { product ->
                        product.purchaseDateMillis?.let { dateMillis ->
                            add(
                                PurchaseHistoryEntry(
                                    id = "product:${product.id}",
                                    dateMillis = dateMillis,
                                    title = product.name,
                                    detail = "${product.category} · ${product.quantity} ${product.unit}".trim(),
                                    amount = null,
                                ),
                            )
                        }
                    }
                    groceryExpenses.forEach { expense ->
                        add(
                            PurchaseHistoryEntry(
                                id = "expense:${expense.id}",
                                dateMillis = expense.dateMillis,
                                title = expense.note.ifBlank { "Grocery purchase" },
                                detail = "Grocery purchase expense",
                                amount = expense.amount,
                            ),
                        )
                    }
                }.sortedByDescending { it.dateMillis }

                item {
                    HistorySectionHeading(
                        title = "Grocery purchases",
                        detail = "Product dates show the latest date saved in current inventory; expense entries retain shopping transaction history.",
                    )
                }
                if (entries.isEmpty()) {
                    item { HistoryEmptyState("No grocery purchase dates or expenses recorded yet.") }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        HistoryRecordCard(
                            title = entry.title,
                            detail = entry.detail,
                            dateMillis = entry.dateMillis,
                            amount = entry.amount,
                        )
                    }
                }
            }

            HistorySection.Consumption -> {
                val records = consumptions.sortedByDescending { it.dateMillis }
                item {
                    HistorySectionHeading(
                        title = "Grocery consumption",
                        detail = "${records.size} saved consumption records",
                    )
                }
                if (records.isEmpty()) {
                    item { HistoryEmptyState("Daily consumption records will appear here.") }
                } else {
                    items(records, key = { it.id }) { record ->
                        HistoryRecordCard(
                            title = record.productName,
                            detail = "${record.amount.formatProductAmount()} ${record.unit}".trim(),
                            dateMillis = record.dateMillis,
                        )
                    }
                }
            }

            HistorySection.Gas -> {
                val records = gasRefills.sortedByDescending { it.dateMillis }
                item {
                    HistorySectionHeading(
                        title = "Gas refills and usage",
                        detail = "${records.size} saved cylinder records",
                    )
                }
                if (records.isEmpty()) {
                    item { HistoryEmptyState("Cylinder purchases and usage estimates will appear here.") }
                } else {
                    items(records, key = { it.id }) { refill ->
                        HistoryRecordCard(
                            title = "Cylinder refill",
                            detail = buildString {
                                append("${refill.cylinderKg.formatProductAmount()} kg cylinder")
                                refill.estimatedDailyUsageKg?.let {
                                    append(" · estimated use ${it.formatProductAmount()} kg/day")
                                } ?: append(" · usage estimate not recorded")
                            },
                            dateMillis = refill.dateMillis,
                            amount = refill.cost,
                        )
                    }
                }
            }

            HistorySection.Expenses -> {
                val entries = buildList {
                    groceryExpenses.forEach { expense ->
                        add(
                            ExpenseHistoryEntry(
                                id = "grocery:${expense.id}",
                                dateMillis = expense.dateMillis,
                                title = expense.note.ifBlank { "Grocery expense" },
                                detail = "Groceries",
                                amount = expense.amount,
                            ),
                        )
                    }
                    gasRefills.forEach { refill ->
                        add(
                            ExpenseHistoryEntry(
                                id = "gas:${refill.id}",
                                dateMillis = refill.dateMillis,
                                title = "Gas refill",
                                detail = "${refill.cylinderKg.formatProductAmount()} kg cylinder",
                                amount = refill.cost,
                            ),
                        )
                    }
                }.sortedByDescending { it.dateMillis }
                item {
                    HistorySectionHeading(
                        title = "Household expenses",
                        detail = "${entries.size} grocery and gas expense records",
                    )
                }
                if (entries.isEmpty()) {
                    item { HistoryEmptyState("Grocery purchases and gas refill costs will appear here.") }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        HistoryRecordCard(
                            title = entry.title,
                            detail = entry.detail,
                            dateMillis = entry.dateMillis,
                            amount = entry.amount,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseSummaryCard(
    selectedPeriod: ExpensePeriod,
    report: ExpensePeriodReport,
    onSelectPeriod: (ExpensePeriod) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Spending summary",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ExpensePeriod.Weekly, ExpensePeriod.Monthly).forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(period.label) },
                    )
                }
            }
            Text(
                "${report.period.description} · ${report.total.formatMoney()} total",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    label = "Groceries ${report.groceryAmount.formatMoney()}",
                )
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                    label = "Gas ${report.gasAmount.formatMoney()}",
                )
            }
            if (report.total == 0.0) {
                Text(
                    "No expenses recorded for ${report.period.description.lowercase()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpensePeriodChart(report)
        }
    }
}

@Composable
private fun HistorySectionHeading(title: String, detail: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HistoryRecordCard(
    title: String,
    detail: String,
    dateMillis: Long,
    amount: Double? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(
                    "$detail · ${formatProductDate(dateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            amount?.let {
                Text(it.formatMoney(), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun HistoryEmptyState(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Text(
            message,
            modifier = Modifier.padding(18.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
