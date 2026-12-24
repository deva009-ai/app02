package com.householdbox.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun ChartLegend(modifier: Modifier, color: Color, label: String) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(modifier = Modifier.size(9.dp), shape = CircleShape, color = color) {}
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ExpensePeriodChart(report: ExpensePeriodReport) {
    val groceryColor = MaterialTheme.colorScheme.primary
    val gasColor = MaterialTheme.colorScheme.secondary
    val baselineColor = MaterialTheme.colorScheme.outlineVariant
    val maxAmount = report.buckets.maxOfOrNull { it.total }?.coerceAtLeast(1.0) ?: 1.0

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp),
        ) {
            val baseline = size.height - 2.dp.toPx()
            drawLine(
                color = baselineColor,
                start = Offset(0f, baseline),
                end = Offset(size.width, baseline),
                strokeWidth = 1.dp.toPx(),
            )
            if (report.buckets.isEmpty()) return@Canvas
            val slotWidth = size.width / report.buckets.size
            val barWidth = slotWidth * 0.48f
            val maxBarHeight = size.height - 10.dp.toPx()
            report.buckets.forEachIndexed { index, bucket ->
                val x = index * slotWidth + (slotWidth - barWidth) / 2f
                val groceryHeight = (bucket.groceryAmount / maxAmount).toFloat() * maxBarHeight
                val gasHeight = (bucket.gasAmount / maxAmount).toFloat() * maxBarHeight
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
            report.buckets.forEach { bucket ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
