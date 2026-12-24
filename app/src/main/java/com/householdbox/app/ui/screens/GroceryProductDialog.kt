package com.householdbox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.MeasurementSystem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

private enum class ProductDateField {
    Purchase,
    Expiry,
}

@Composable
fun GroceryProductDialog(
    product: GroceryItem?,
    measurementSystem: MeasurementSystem,
    onDismiss: () -> Unit,
    onSave: (GroceryItem) -> Unit,
) {
    var name by remember(product?.id) { mutableStateOf(product?.name.orEmpty()) }
    var category by remember(product?.id) {
        mutableStateOf(product?.category ?: GroceryCategories.OTHER)
    }
    var quantity by remember(product?.id) { mutableStateOf(product?.quantity ?: "1") }
    var unit by remember(product?.id, measurementSystem) {
        mutableStateOf(
            product?.unit ?: if (measurementSystem == MeasurementSystem.Metric) "kg" else "lb",
        )
    }
    var stock by remember(product?.id) {
        mutableStateOf(if (product == null) "0" else product.stockQuantity?.toString().orEmpty())
    }
    var threshold by remember(product?.id) {
        mutableStateOf(product?.lowStockThreshold?.toString() ?: "1")
    }
    var purchaseDateMillis by remember(product?.id) {
        mutableStateOf(product?.purchaseDateMillis ?: if (product == null) currentUtcDateMillis() else null)
    }
    var expiryDateMillis by remember(product?.id) { mutableStateOf(product?.expiryDateMillis) }
    var datePickerField by remember { mutableStateOf<ProductDateField?>(null) }
    var submitted by remember { mutableStateOf(false) }

    val stockValue = stock.toIntOrNull()
    val thresholdValue = threshold.toIntOrNull()
    val stockIsValid = stock.isBlank() || (stockValue != null && stockValue >= 0)
    val quantityIsValid = isValidProductQuantity(quantity)
    val expiryIsValid = isValidProductDates(
        purchaseDateMillis = purchaseDateMillis,
        expiryDateMillis = expiryDateMillis,
        todayMillis = currentUtcDateMillis(),
    )
    val isValid = name.isNotBlank() &&
        category.isNotBlank() &&
        quantityIsValid &&
        unit.isNotBlank() &&
        stockIsValid &&
        thresholdValue != null && thresholdValue >= 0 &&
        expiryIsValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (product == null) "Add grocery product" else "Edit grocery product") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product name") },
                    isError = submitted && name.isBlank(),
                    supportingText = {
                        if (submitted && name.isBlank()) Text("Enter a product name.")
                    },
                    singleLine = true,
                )
                CategoryDropdown(
                    category = category,
                    options = (GroceryCategories.options + listOfNotNull(product?.category)).distinct(),
                    onCategorySelected = { category = it },
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = submitted && !quantityIsValid,
                    supportingText = {
                        if (submitted && !quantityIsValid) {
                            Text("Enter a quantity greater than zero.")
                        }
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Unit") },
                    isError = submitted && unit.isBlank(),
                    supportingText = {
                        if (submitted && unit.isBlank()) Text("Enter a unit, such as pcs, kg, or L.")
                        else Text("Default for new items follows your unit preference; change as needed.")
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = stock,
                    onValueChange = { stock = it },
                    label = { Text("Currently in stock (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && !stockIsValid,
                    supportingText = {
                        if (submitted && !stockIsValid) Text("Enter a whole number zero or greater.")
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = threshold,
                    onValueChange = { threshold = it },
                    label = { Text("Low-stock threshold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && (thresholdValue == null || thresholdValue < 0),
                    supportingText = {
                        if (submitted && (thresholdValue == null || thresholdValue < 0)) {
                            Text("Enter a whole number zero or greater.")
                        }
                    },
                    singleLine = true,
                )
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { datePickerField = ProductDateField.Purchase },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Purchase date · ${formatProductDate(purchaseDateMillis)}")
                }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { datePickerField = ProductDateField.Expiry },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Expiry date · ${formatProductDate(expiryDateMillis)}")
                }
                if (
                    submitted &&
                    purchaseDateMillis != null &&
                    purchaseDateMillis > currentUtcDateMillis()
                ) {
                    Text(
                        "Purchase date cannot be in the future.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (
                    submitted &&
                    purchaseDateMillis != null &&
                    expiryDateMillis != null &&
                    expiryDateMillis < purchaseDateMillis
                ) {
                    Text(
                        "Expiry date must be on or after the purchase date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (submitted && purchaseDateMillis == null) {
                    Text(
                        "Choose a purchase date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (submitted && expiryDateMillis == null) {
                    Text(
                        "Choose an expiry date.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    if (isValid) {
                        onSave(
                            GroceryItem(
                                id = product?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                quantity = quantity.trim(),
                                isChecked = product?.isChecked ?: false,
                                isOnShoppingList = product?.isOnShoppingList ?: false,
                                isShoppingSuggestionDismissed =
                                    product?.isShoppingSuggestionDismissed ?: false,
                                stockQuantity = if (stock.isBlank()) null else stockValue,
                                lowStockThreshold = thresholdValue!!,
                                category = category.trim(),
                                unit = unit.trim(),
                                purchaseDateMillis = purchaseDateMillis,
                                expiryDateMillis = expiryDateMillis,
                            ),
                        )
                    }
                },
            ) { Text(if (product == null) "Add product" else "Save changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    datePickerField?.let { field ->
        key(field) {
            ProductDatePickerDialog(
                initialDateMillis = when (field) {
                    ProductDateField.Purchase -> purchaseDateMillis
                    ProductDateField.Expiry -> expiryDateMillis
                },
                onDismiss = { datePickerField = null },
                onConfirm = { selectedDate ->
                    when (field) {
                        ProductDateField.Purchase -> purchaseDateMillis = selectedDate
                        ProductDateField.Expiry -> expiryDateMillis = selectedDate
                    }
                    datePickerField = null
                },
            )
        }
    }
}

@Composable
private fun CategoryDropdown(
    category: String,
    options: List<String>,
    onCategorySelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = category,
            onValueChange = {},
            label = { Text("Category") },
            readOnly = true,
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose category")
                }
            },
            supportingText = { Text("Choose the closest product category.") },
            singleLine = true,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onCategorySelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductDatePickerDialog(
    initialDateMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialDateMillis ?: currentUtcDateMillis(),
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let(onConfirm) },
                enabled = pickerState.selectedDateMillis != null,
            ) {
                Text("Select")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = pickerState)
    }
}

internal fun formatProductDate(dateMillis: Long?, emptyLabel: String = "Choose date"): String {
    if (dateMillis == null) return emptyLabel
    return SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(dateMillis))
}

