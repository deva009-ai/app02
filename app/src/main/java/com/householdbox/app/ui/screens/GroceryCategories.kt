package com.householdbox.app.ui.screens

import com.householdbox.app.data.GroceryItem

internal object GroceryCategories {
    const val ALL = "All"
    const val OTHER = "Other"

    val options = listOf(
        "Rice",
        "Wheat",
        "Oil",
        "Sugar",
        "Milk",
        "Vegetables",
        "Fruits",
        "Spices",
        "Snacks",
        "Cleaning products",
        OTHER,
    )
}

internal fun filterProductsByCategory(
    products: List<GroceryItem>,
    category: String,
): List<GroceryItem> =
    if (category == GroceryCategories.ALL) products else products.filter { it.category == category }
