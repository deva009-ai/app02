package com.householdbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ShoppingListRulesTest {
    @Test
    fun suggestsLowStockProductsNotAlreadyOnTheList() {
        val low = GroceryItem("low", "Rice", "1", stockQuantity = 1, lowStockThreshold = 2)
        val alreadyAdded = GroceryItem(
            "added",
            "Oil",
            "1",
            stockQuantity = 0,
            lowStockThreshold = 1,
            isOnShoppingList = true,
        )
        val untracked = GroceryItem("unknown", "Sugar", "1")
        val healthy = GroceryItem("healthy", "Wheat", "1", stockQuantity = 5)
        val dismissed = low.copy(id = "dismissed", isShoppingSuggestionDismissed = true)

        assertEquals(
            listOf(low),
            suggestedShoppingProducts(listOf(healthy, untracked, alreadyAdded, dismissed, low)),
        )
    }

    @Test
    fun markingPurchasedAddsToListAndRemovingClearsPurchasedState() {
        val product = GroceryItem("rice", "Rice", "1")

        val purchased = product.markAsPurchased(true)
        assertEquals(true, purchased.isChecked)
        assertEquals(true, purchased.isOnShoppingList)

        val removed = purchased.removeFromShoppingList()
        assertEquals(false, removed.isChecked)
        assertEquals(false, removed.isOnShoppingList)
    }

    @Test
    fun addingSuggestionMovesProductToShoppingList() {
        val lowStock = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 1,
            lowStockThreshold = 2,
        )

        val added = lowStock.addToShoppingList()

        assertEquals(true, added.isOnShoppingList)
        assertEquals(emptyList<GroceryItem>(), suggestedShoppingProducts(listOf(added)))
    }

    @Test
    fun removingLowStockItemDismissesSuggestionUntilItIsRestocked() {
        val lowStock = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 1,
            lowStockThreshold = 2,
            isOnShoppingList = true,
        )

        val removed = lowStock.removeFromShoppingList()
        assertEquals(true, removed.isShoppingSuggestionDismissed)
        assertEquals(emptyList<GroceryItem>(), suggestedShoppingProducts(listOf(removed)))

        val restocked = removed.copy(stockQuantity = 4).clearDismissedSuggestionWhenRestocked()
        val lowAgain = restocked.copy(stockQuantity = 1)

        assertEquals(false, restocked.isShoppingSuggestionDismissed)
        assertEquals(listOf(lowAgain), suggestedShoppingProducts(listOf(lowAgain)))
    }
}
