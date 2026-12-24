package com.householdbox.app.ui.screens

import com.householdbox.app.data.GroceryItem
import org.junit.Assert.assertEquals
import org.junit.Test

class GroceryCategoryFilterTest {
    private val products = listOf(
        GroceryItem(id = "rice", name = "Basmati", quantity = "2", category = "Rice"),
        GroceryItem(id = "milk", name = "Whole milk", quantity = "1", category = "Milk"),
    )

    @Test
    fun allCategoryKeepsEveryProduct() {
        assertEquals(products, filterProductsByCategory(products, GroceryCategories.ALL))
    }

    @Test
    fun selectedCategoryOnlyShowsMatchingProducts() {
        assertEquals(listOf(products.first()), filterProductsByCategory(products, "Rice"))
        assertEquals(emptyList<GroceryItem>(), filterProductsByCategory(products, "Wheat"))
    }
}
