package com.householdbox.app.data

internal fun upsertGroceryConsumptions(
    existing: List<GroceryConsumption>,
    updates: List<GroceryConsumption>,
): List<GroceryConsumption> {
    if (updates.isEmpty()) return existing
    val updatedKeys = updates.map { it.productId to it.dateMillis }.toSet()
    return (
        existing.filterNot { (it.productId to it.dateMillis) in updatedKeys } + updates
        ).sortedByDescending { it.dateMillis }
}
