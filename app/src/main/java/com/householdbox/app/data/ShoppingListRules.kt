package com.householdbox.app.data

internal fun suggestedShoppingProducts(products: List<GroceryItem>): List<GroceryItem> =
    products
        .filter { product ->
            !product.isOnShoppingList &&
                !product.isShoppingSuggestionDismissed &&
                product.stockQuantity?.let { it <= product.lowStockThreshold } == true
        }
        .sortedBy { it.name.lowercase() }

internal fun GroceryItem.addToShoppingList(): GroceryItem =
    copy(
        isOnShoppingList = true,
        isChecked = false,
        isShoppingSuggestionDismissed = false,
    )

internal fun GroceryItem.removeFromShoppingList(): GroceryItem =
    copy(
        isOnShoppingList = false,
        isChecked = false,
        isShoppingSuggestionDismissed =
            stockQuantity?.let { it <= lowStockThreshold } == true,
    )

internal fun GroceryItem.markAsPurchased(purchased: Boolean): GroceryItem =
    copy(
        isChecked = purchased,
        isOnShoppingList = isOnShoppingList || purchased,
    )

internal fun GroceryItem.clearDismissedSuggestionWhenRestocked(): GroceryItem =
    if (stockQuantity?.let { it <= lowStockThreshold } == true) {
        this
    } else {
        copy(isShoppingSuggestionDismissed = false)
    }
