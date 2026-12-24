package com.householdbox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.MeasurementSystem
import com.householdbox.app.data.suggestedShoppingProducts
import com.householdbox.app.ui.components.ScreenHeader

@Composable
fun GroceriesScreen(
    groceries: List<GroceryItem>,
    groceryExpenses: List<GroceryExpense>,
    groceryConsumptions: List<GroceryConsumption>,
    onSaveProduct: (GroceryItem) -> Unit,
    onToggle: (id: String) -> Unit,
    onAddToShoppingList: (id: String) -> Unit,
    onRemoveFromShoppingList: (id: String) -> Unit,
    onDelete: (id: String) -> Unit,
    onRecordExpense: (amount: Double, note: String) -> Unit,
    onSaveDailyConsumption: (List<GroceryConsumption>) -> Unit,
    measurementSystem: MeasurementSystem = MeasurementSystem.Metric,
) {
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<GroceryItem?>(null) }
    var showExpenseDialog by remember { mutableStateOf(false) }
    var showConsumptionDialog by remember { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf(GroceryCategories.ALL) }
    val categories = remember(groceries) {
        (
            listOf(GroceryCategories.ALL) + GroceryCategories.options +
                groceries.map { it.category }
                    .filterNot { it in GroceryCategories.options }
                    .distinct()
                    .sorted()
            ).distinct()
    }
    LaunchedEffect(categories) {
        if (selectedCategory !in categories) selectedCategory = GroceryCategories.ALL
    }
    val filteredGroceries = filterProductsByCategory(groceries, selectedCategory)
    val pending = filteredGroceries.filterNot { it.isChecked }
    val completed = filteredGroceries.filter { it.isChecked }
    val untrackedStockCount = groceries.count { it.stockQuantity == null }
    val shoppingSuggestions = suggestedShoppingProducts(groceries)
    val shoppingList = groceries
        .filter { it.isOnShoppingList }
        .sortedBy { it.isChecked }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProduct = null
                    showProductDialog = true
                },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add grocery product")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                start = 20.dp,
                top = 22.dp,
                end = 20.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ScreenHeader(
                    title = "Groceries",
                    subtitle = "${filteredGroceries.size} of ${groceries.size} products · $untrackedStockCount stock levels not set",
                    icon = Icons.Default.ShoppingBasket,
                )
            }
            item {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showExpenseDialog = true },
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Record grocery expense")
                }
            }
            item {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showConsumptionDialog = true },
                    enabled = groceries.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Log today's consumption")
                }
            }
            item { SectionTitle("SMART SHOPPING SUGGESTIONS") }
            if (shoppingSuggestions.isEmpty()) {
                item {
                    Text(
                        "No low-stock suggestions right now. Set stock levels to get automatic suggestions.",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(shoppingSuggestions, key = { "suggestion_${it.id}" }) { product ->
                    ShoppingSuggestionRow(
                        product = product,
                        onAdd = { onAddToShoppingList(product.id) },
                    )
                }
            }
            item { SectionTitle("SHOPPING LIST") }
            if (shoppingList.isEmpty()) {
                item {
                    Text(
                        "Your shopping list is empty. Add a low-stock suggestion or choose an item from inventory.",
                        modifier = Modifier.padding(horizontal = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(shoppingList, key = { "shopping_${it.id}" }) { product ->
                    ShoppingListRow(
                        item = product,
                        onToggle = onToggle,
                        onEdit = {
                            editingProduct = product
                            showProductDialog = true
                        },
                        onRemove = { onRemoveFromShoppingList(product.id) },
                    )
                }
            }
            item { SectionTitle("INVENTORY") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "FILTER BY CATEGORY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories, key = { it }) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                            )
                        }
                    }
                }
            }
            if (groceries.isEmpty()) {
                item {
                    EmptyListMessage(
                        title = "No products yet",
                        detail = "Tap + to add products with quantities, categories, and dates.",
                    )
                }
            } else if (filteredGroceries.isEmpty()) {
                item {
                    EmptyListMessage(
                        title = "No $selectedCategory products",
                        detail = "Choose another category or add a product.",
                    )
                }
            } else {
                if (pending.isNotEmpty()) {
                    item { SectionTitle("TO PICK UP") }
                    items(pending, key = { "inventory_pending_${it.id}" }) { item ->
                        GroceryRow(
                            item = item,
                            onToggle = onToggle,
                            onAddToShoppingList = onAddToShoppingList,
                            onEdit = {
                                editingProduct = item
                                showProductDialog = true
                            },
                            onDelete = onDelete,
                        )
                    }
                }
                if (completed.isNotEmpty()) {
                    item { SectionTitle("CHECKED OFF") }
                    items(completed, key = { "inventory_checked_${it.id}" }) { item ->
                        GroceryRow(
                            item = item,
                            onToggle = onToggle,
                            onAddToShoppingList = onAddToShoppingList,
                            onEdit = {
                                editingProduct = item
                                showProductDialog = true
                            },
                            onDelete = onDelete,
                        )
                    }
                }
            }
            if (groceryExpenses.isNotEmpty()) {
                item { SectionTitle("RECENT GROCERY SPENDING") }
                items(groceryExpenses.take(4), key = { it.id }) { expense ->
                    GroceryExpenseRow(expense)
                }
            }
            if (groceryConsumptions.isNotEmpty()) {
                item { SectionTitle("RECENT DAILY CONSUMPTION") }
                items(groceryConsumptions.take(12), key = { it.id }) { consumption ->
                    GroceryConsumptionRow(consumption)
                }
            }
        }
    }

    if (showProductDialog) {
        GroceryProductDialog(
            product = editingProduct,
            measurementSystem = measurementSystem,
            onDismiss = {
                showProductDialog = false
                editingProduct = null
            },
            onSave = { product ->
                onSaveProduct(product)
                showProductDialog = false
                editingProduct = null
            },
        )
    }
    if (showExpenseDialog) {
        RecordGroceryExpenseDialog(
            onDismiss = { showExpenseDialog = false },
            onSave = { amount, note ->
                onRecordExpense(amount, note)
                showExpenseDialog = false
            },
        )
    }
    if (showConsumptionDialog) {
        DailyConsumptionDialog(
            products = groceries,
            existingRecords = groceryConsumptions,
            onDismiss = { showConsumptionDialog = false },
            onSave = { records ->
                onSaveDailyConsumption(records)
                showConsumptionDialog = false
            },
        )
    }
}

@Composable
private fun GroceryRow(
    item: GroceryItem,
    onToggle: (String) -> Unit,
    onAddToShoppingList: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: (String) -> Unit,
) {
    val stock = item.stockQuantity
    val lowStock = stock != null && stock <= item.lowStockThreshold
    val purchaseDate = formatProductDate(item.purchaseDateMillis, "Not recorded")
    val expiryDate = formatProductDate(item.expiryDateMillis, "Not recorded")
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.isChecked, onCheckedChange = { onToggle(item.id) })
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                )
                Text(
                    "${item.quantity} ${item.unit}".trim(),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    item.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "Bought $purchaseDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Expires $expiryDate",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.expiryDateMillis != null && item.expiryDateMillis < currentUtcDateMillis()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        stock == null -> MaterialTheme.colorScheme.surfaceVariant
                        lowStock -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                ) {
                    Text(
                        when {
                            stock == null -> "Stock not set"
                            lowStock -> "Low stock · $stock in stock"
                            else -> "$stock in stock"
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (lowStock) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            Column {
                if (!item.isOnShoppingList) {
                    IconButton(onClick = { onAddToShoppingList(item.id) }) {
                        Icon(
                            Icons.Default.AddShoppingCart,
                            contentDescription = "Add ${item.name} to shopping list",
                        )
                    }
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit ${item.name}")
                }
                IconButton(onClick = { onDelete(item.id) }) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${item.name}")
                }
            }
        }
    }
}

@Composable
private fun ShoppingSuggestionRow(
    product: GroceryItem,
    onAdd: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${product.stockQuantity} in stock · threshold ${product.lowStockThreshold}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onAdd) {
                Icon(Icons.Default.AddShoppingCart, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Add")
            }
        }
    }
}

@Composable
private fun ShoppingListRow(
    item: GroceryItem,
    onToggle: (String) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggle(item.id) },
            )
            Column(
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null,
                )
                Text(
                    "${item.quantity} ${item.unit}".trim(),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    if (item.isChecked) "Purchased" else "To buy",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Column {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit ${item.name}")
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Remove ${item.name} from shopping list",
                    )
                }
            }
        }
    }
}

@Composable
private fun GroceryExpenseRow(expense: GroceryExpense) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    expense.note.ifBlank { "Grocery purchase" },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    formatDate(expense.dateMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(expense.amount.formatMoney(), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun GroceryConsumptionRow(consumption: GroceryConsumption) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(consumption.productName, style = MaterialTheme.typography.bodyMedium)
                Text(
                    formatProductDate(consumption.dateMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${consumption.amount.formatProductAmount()} ${consumption.unit}".trim(),
                style = MaterialTheme.typography.titleSmall,
            )
        }
    }
}

@Composable
private fun DailyConsumptionDialog(
    products: List<GroceryItem>,
    existingRecords: List<GroceryConsumption>,
    onDismiss: () -> Unit,
    onSave: (List<GroceryConsumption>) -> Unit,
) {
    val today = currentUtcDateMillis()
    val existingToday = remember(existingRecords, today) {
        existingRecords.filter { it.dateMillis == today }.associateBy { it.productId }
    }
    var amounts by remember(products, existingToday) {
        mutableStateOf(
            products.associate { product ->
                product.id to (existingToday[product.id]?.amount?.toString().orEmpty())
            },
        )
    }
    var submitted by remember { mutableStateOf(false) }
    val parsedAmounts = products.map { product -> amounts[product.id]?.toDoubleOrNull() }
    val amountsAreValid = products.isNotEmpty() &&
        parsedAmounts.all { it != null && it.isFinite() && it >= 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log today's consumption") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Enter the amount used for each product in its listed unit. Enter 0 if none was used. Saving again replaces today's log. This does not change stock counts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                products.forEach { product ->
                    val amount = amounts[product.id].orEmpty()
                    val parsedAmount = amount.toDoubleOrNull()
                    val validAmount = parsedAmount != null && parsedAmount.isFinite() && parsedAmount >= 0
                    OutlinedTextField(
                        modifier = Modifier.fillMaxWidth(),
                        value = amount,
                        onValueChange = { amounts = amounts + (product.id to it) },
                        label = {
                            Text(
                                if (product.unit.isBlank()) product.name
                                else "${product.name} (${product.unit})",
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = submitted && !validAmount,
                        supportingText = {
                            if (submitted && !validAmount) Text("Enter zero or a positive amount.")
                        },
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    submitted = true
                    if (amountsAreValid) {
                        onSave(
                            products.mapIndexed { index, product ->
                                GroceryConsumption(
                                    id = "${product.id}_$today",
                                    productId = product.id,
                                    productName = product.name,
                                    unit = product.unit,
                                    dateMillis = today,
                                    amount = parsedAmounts[index]!!,
                                )
                            },
                        )
                    }
                },
            ) { Text("Save today's usage") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun RecordGroceryExpenseDialog(
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit,
) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val parsedAmount = amount.toDoubleOrNull()
    val validAmount = parsedAmount != null && parsedAmount.isFinite() && parsedAmount > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record grocery expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Amount paid (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amount.isNotBlank() && !validAmount,
                    supportingText = {
                        if (amount.isNotBlank() && !validAmount) Text("Enter an amount greater than zero.")
                    },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(parsedAmount!!, note.trim()) },
                enabled = validAmount,
            ) { Text("Save expense") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun EmptyListMessage(title: String, detail: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Default.ShoppingBasket,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

