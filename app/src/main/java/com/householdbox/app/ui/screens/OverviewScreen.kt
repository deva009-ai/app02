package com.householdbox.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun OverviewScreen(
    groceries: List<GroceryItem>,
    refills: List<GasRefill>,
    groceryExpenses: List<GroceryExpense>,
    groceryConsumptions: List<GroceryConsumption>,
    gasLevelPercent: Int?,
    gasLevelUpdatedAtMillis: Long?,
    onOpenGroceries: () -> Unit,
    onOpenGas: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenFamily: () -> Unit,
) {
    val lowStockProducts = groceries.filter { item ->
        item.stockQuantity?.let { it <= item.lowStockThreshold } == true
    }
    val untrackedStockCount = groceries.count { it.stockQuantity == null }
    val monthlyExpenses = monthlySpending(groceryExpenses, refills)
    val currentMonthSpend = monthlyExpenses.last()
    val householdPredictions = predictHouseholdNeeds(
        groceries = groceries,
        consumptions = groceryConsumptions,
        groceryExpenses = groceryExpenses,
        gasRefills = refills,
        gasLevelPercent = gasLevelPercent,
        gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
    )
    val gasUsageEstimate = householdPredictions.gasUsageEstimate
    val gasDaysRemaining = gasUsageEstimate?.daysRemaining
        ?: estimateGasDaysRemaining(refills, gasLevelPercent)
    val gasOverviewValue = gasUsageEstimate?.remainingKg?.formatWeight()?.let { "$it kg" }
        ?: gasLevelPercent?.let { "$it%" }
        ?: "—"
    val gasOverviewDetail = when {
        gasUsageEstimate != null ->
            "about ${gasUsageEstimate.daysRemaining} days · ${gasUsageEstimate.remainingPercent}%"
        gasLevelPercent != null && gasDaysRemaining != null ->
            "$gasLevelPercent% recorded · about $gasDaysRemaining days"
        gasLevelPercent != null -> "$gasLevelPercent% manual reading"
        else -> "add cylinder details for estimate"
    }
    val usageForecasts = householdPredictions.groceryPredictions

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxWidth < 640.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (compact) 18.dp else 28.dp,
                    vertical = if (compact) 18.dp else 26.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 18.dp else 22.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "HOUSEHOLD BOX",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Your home, at a glance.",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(30.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(if (compact) 20.dp else 26.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            "A little more in order.",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            if (lowStockProducts.isEmpty()) "Your household essentials are looking good."
                            else "${lowStockProducts.size} product${if (lowStockProducts.size == 1) "" else "s"} running low",
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.84f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            onClick = onOpenGroceries,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Text("View groceries")
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Default.ArrowForward, contentDescription = null)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        modifier = Modifier.size(if (compact) 54.dp else 68.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingBasket,
                            contentDescription = null,
                            modifier = Modifier.padding(if (compact) 15.dp else 19.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Household snapshot",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (compact) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OverviewMetric(
                            modifier = Modifier.weight(1f),
                            label = "Grocery items",
                            value = groceries.size.toString(),
                            detail = "products tracked",
                            icon = Icons.Default.ShoppingBasket,
                        )
                        OverviewMetric(
                            modifier = Modifier.weight(1f),
                            label = "Low stock",
                            value = lowStockProducts.size.toString(),
                            detail = if (untrackedStockCount == 0) "at or below threshold"
                            else "$untrackedStockCount stock levels not set",
                            icon = Icons.Default.ShoppingBasket,
                        )
                    }
                    OverviewMetric(
                        modifier = Modifier.fillMaxWidth(),
                        label = "Gas remaining",
                        value = gasOverviewValue,
                        detail = gasOverviewDetail,
                        icon = Icons.Default.LocalGasStation,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OverviewMetric(
                            modifier = Modifier.weight(1f),
                            label = "Grocery items",
                            value = groceries.size.toString(),
                            detail = "products tracked",
                            icon = Icons.Default.ShoppingBasket,
                        )
                        OverviewMetric(
                            modifier = Modifier.weight(1f),
                            label = "Low stock",
                            value = lowStockProducts.size.toString(),
                            detail = if (untrackedStockCount == 0) "at or below threshold"
                            else "$untrackedStockCount stock levels not set",
                            icon = Icons.Default.ShoppingBasket,
                        )
                        OverviewMetric(
                            modifier = Modifier.weight(1f),
                            label = "Gas remaining",
                            value = gasOverviewValue,
                            detail = gasOverviewDetail,
                            icon = Icons.Default.LocalGasStation,
                        )
                    }
                }
            }

            MonthlyExpenseCard(
                currentMonthSpend = currentMonthSpend,
                monthlyExpenses = monthlyExpenses,
                groceryExpenses = groceryExpenses,
                gasRefills = refills,
            )
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenHistory,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.History, contentDescription = null)
                Text("  Household history & reports")
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenFamily,
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Default.Group, contentDescription = null)
                Text("  Family sharing")
            }
            ConsumptionForecastCard(
                predictions = usageForecasts,
                shoppingFrequency = householdPredictions.shoppingFrequency,
            )
            UpcomingPurchasesCard(
                lowStockProducts = lowStockProducts,
                untrackedStockCount = untrackedStockCount,
                gasLevelPercent = gasLevelPercent,
                gasDaysRemaining = gasDaysRemaining,
                gasUsageEstimate = gasUsageEstimate,
                onOpenGroceries = onOpenGroceries,
                onOpenGas = onOpenGas,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OverviewMetric(
    modifier: Modifier,
    label: String,
    value: String,
    detail: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MonthlyExpenseCard(
    currentMonthSpend: MonthSpend,
    monthlyExpenses: List<MonthSpend>,
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
) {
    var selectedPeriod by rememberSaveable { mutableStateOf(ExpensePeriod.Monthly) }
    val nowMillis = System.currentTimeMillis()
    val dailyReport = expensePeriodReport(
        groceryExpenses,
        gasRefills,
        ExpensePeriod.Daily,
        nowMillis,
    )
    val weeklyReport = expensePeriodReport(
        groceryExpenses,
        gasRefills,
        ExpensePeriod.Weekly,
        nowMillis,
    )
    val monthlyReport = expensePeriodReport(
        groceryExpenses,
        gasRefills,
        ExpensePeriod.Monthly,
        nowMillis,
    )
    val reports = mapOf(
        ExpensePeriod.Daily to dailyReport,
        ExpensePeriod.Weekly to weeklyReport,
        ExpensePeriod.Monthly to monthlyReport,
    )
    val selectedReport = reports.getValue(selectedPeriod)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Household expenses",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "This month · groceries + gas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    currentMonthSpend.total.formatMoney(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    label = "Groceries ${currentMonthSpend.groceryAmount.formatMoney()}",
                )
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                    label = "Gas ${currentMonthSpend.gasAmount.formatMoney()}",
                )
            }
            Text(
                "Period totals",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ExpensePeriod.values().forEach { period ->
                    val report = reports.getValue(period)
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(period.label)
                                Text(
                                    report.total.formatMoney(),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                    )
                }
            }
            Text(
                "${selectedReport.period.description} · ${selectedReport.total.formatMoney()}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primary,
                    label = "Groceries ${selectedReport.groceryAmount.formatMoney()}",
                )
                ChartLegend(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                    label = "Gas ${selectedReport.gasAmount.formatMoney()}",
                )
            }
            if (selectedReport.total == 0.0) {
                Text(
                    "No expenses recorded for ${selectedReport.period.description.lowercase()}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpensePeriodChart(selectedReport)
            if (monthlyExpenses.all { it.total == 0.0 }) {
                Text(
                    "Record grocery expenses and gas refills to build your spending trend.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ExpenseTrendChart(monthlyExpenses)
            Text(
                "Monthly trend · last six months",
                modifier = Modifier.align(Alignment.CenterHorizontally),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExpenseTrendChart(monthlyExpenses: List<MonthSpend>) {
    val groceryColor = MaterialTheme.colorScheme.primary
    val gasColor = MaterialTheme.colorScheme.secondary
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val maxAmount = monthlyExpenses.maxOfOrNull { it.total }?.coerceAtLeast(1.0) ?: 1.0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
        ) {
            val baseline = size.height - 2.dp.toPx()
            drawLine(
                color = baselineColor,
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 1.dp.toPx(),
            )
            val slotWidth = size.width / monthlyExpenses.size
            val barWidth = slotWidth * 0.48f
            val maxBarHeight = size.height - 10.dp.toPx()
            monthlyExpenses.forEachIndexed { index, month ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val groceryHeight = (month.groceryAmount / maxAmount).toFloat() * maxBarHeight
                val gasHeight = (month.gasAmount / maxAmount).toFloat() * maxBarHeight
                if (groceryHeight > 0f) {
                    drawRoundRect(
                        color = groceryColor,
                        topLeft = Offset(x, baseline - groceryHeight),
                        size = Size(barWidth, groceryHeight),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                }
                if (gasHeight > 0f) {
                    drawRoundRect(
                        color = gasColor,
                        topLeft = Offset(x, baseline - groceryHeight - gasHeight),
                        size = Size(barWidth, gasHeight),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            monthlyExpenses.forEach { month ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        month.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsumptionForecastCard(
    predictions: List<ConsumptionPrediction>,
    shoppingFrequency: ShoppingFrequency?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Consumption & purchase predictions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Estimates use logged amounts from the last 30 days and align recommendations to your usual grocery rhythm when available. Consumption logs do not change stock counts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                shoppingFrequency?.let {
                    "Typical grocery shopping: about every ${it.intervalDays} days · " +
                        "next trip estimate ${formatProductDate(it.nextShoppingDateMillis)} " +
                        "(${it.purchaseDaysAnalyzed} purchase days analyzed)"
                } ?: "Purchase frequency unavailable; record grocery expenses on at least 2 separate days.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (predictions.isEmpty()) {
                Text(
                    "Add grocery products to see consumption forecasts.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                predictions.forEach { prediction ->
                    val weeklyUsage = prediction.weeklyUse?.let {
                        "~${it.formatProductAmount()}" +
                            (if (prediction.unit.isBlank()) "" else " ${prediction.unit}") +
                            "/week"
                    } ?: "Log consumption on 3 separate days for a usage estimate"
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            prediction.productName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            weeklyUsage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val runOutEstimate = when {
                            prediction.currentStock == null ->
                                "Set current stock to estimate remaining days"
                            prediction.daysUntilRunOut == 0 ->
                                "Out of stock"
                            prediction.averageDailyUse == null ->
                                "Log consumption on 3 separate days to estimate run-out"
                            prediction.daysUntilRunOut == null ->
                                "No use recorded; run-out timing is unavailable"
                            else ->
                                "Estimated run-out in ${prediction.daysUntilRunOut} days · " +
                                    formatProductDate(prediction.estimatedRunOutDateMillis)
                        }
                        val purchaseTiming = prediction.recommendedPurchaseDateMillis?.let {
                            "Recommended purchase: ${formatProductDate(it)}"
                        } ?: when {
                            prediction.currentStock == null ->
                                "Set current stock for a purchase date"
                            prediction.averageDailyUse == null ->
                                "Log consumption on 3 days for a purchase date"
                            else ->
                                "No recent use; purchase timing unavailable"
                        }
                        Text(
                            runOutEstimate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            purchaseTiming,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "${prediction.loggedDays} logged days",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpcomingPurchasesCard(
    lowStockProducts: List<GroceryItem>,
    untrackedStockCount: Int,
    gasLevelPercent: Int?,
    gasDaysRemaining: Int?,
    gasUsageEstimate: GasUsageEstimate?,
    onOpenGroceries: () -> Unit,
    onOpenGas: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Upcoming purchase predictions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Based on the stock and refill information you entered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (lowStockProducts.isEmpty() && untrackedStockCount > 0) {
                PredictionRow(
                    icon = Icons.Default.ShoppingBasket,
                    title = "Stock levels need setup",
                    detail = "Update $untrackedStockCount product${if (untrackedStockCount == 1) "" else "s"} to predict grocery purchases.",
                )
            } else if (lowStockProducts.isEmpty()) {
                PredictionRow(
                    icon = Icons.Default.ShoppingBasket,
                    title = "No products are running low",
                    detail = "Update stock levels as your pantry changes.",
                )
            } else {
                lowStockProducts.take(4).forEach { product ->
                    val stockDescription = product.stockQuantity?.let { "$it in stock" } ?: "Stock not set"
                    PredictionRow(
                        icon = Icons.Default.ShoppingBasket,
                        title = product.name,
                        detail = "$stockDescription · buy on your next shop",
                    )
                }
                if (lowStockProducts.size > 4) {
                    Text(
                        "+${lowStockProducts.size - 4} more products need attention",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (untrackedStockCount > 0) {
                    Text(
                        "Set stock for $untrackedStockCount more product${if (untrackedStockCount == 1) "" else "s"} to include them.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            PredictionRow(
                icon = Icons.Default.LocalGasStation,
                title = when {
                    gasUsageEstimate?.daysRemaining == 0 -> "Refill needed"
                    gasUsageEstimate != null -> "Gas refill estimate"
                    gasLevelPercent == null -> "Gas level not set"
                    gasLevelPercent == 0 -> "Refill needed"
                    gasLevelPercent <= 20 -> "Gas running low"
                    else -> "Next gas refill"
                },
                detail = when {
                    gasUsageEstimate != null ->
                        "Estimate: about ${gasUsageEstimate.daysRemaining} days · expected " +
                            formatProductDate(gasUsageEstimate.expectedRefillDateMillis)
                    gasLevelPercent == null -> "Set your current level to see a refill prediction."
                    gasLevelPercent == 0 -> "Your current level is empty."
                    gasDaysRemaining != null -> "Estimated in about $gasDaysRemaining days · $gasLevelPercent% remaining"
                    else -> "$gasLevelPercent% remaining · log another refill to estimate timing."
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenGroceries,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Text("Groceries", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    modifier = Modifier.weight(1f),
                    onClick = onOpenGas,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Text("Gas log", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PredictionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(10.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun formatDate(dateMillis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(dateMillis))

internal fun Double.formatWeight(): String =
    if (this % 1.0 == 0.0) toInt().toString() else "%.1f".format(this)

internal fun Double.formatMoney(): String =
    "₹${(this * 100).roundToInt() / 100.0}"
