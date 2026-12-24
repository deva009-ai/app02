package com.householdbox.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GroceryProductValidationTest {
    @Test
    fun quantityMustBeFiniteAndGreaterThanZero() {
        assertTrue(isValidProductQuantity("2.5"))
        assertFalse(isValidProductQuantity("0"))
        assertFalse(isValidProductQuantity("-1"))
        assertFalse(isValidProductQuantity("NaN"))
        assertFalse(isValidProductQuantity("two"))
    }

    @Test
    fun expiryMustBeOnOrAfterPurchaseAndPurchaseCannotBeFutureDated() {
        assertTrue(isValidProductDates(10L, 10L, 10L))
        assertTrue(isValidProductDates(10L, 20L, 20L))
        assertFalse(isValidProductDates(10L, 9L, 20L))
        assertFalse(isValidProductDates(21L, 22L, 20L))
        assertFalse(isValidProductDates(null, 20L, 20L))
        assertFalse(isValidProductDates(10L, null, 20L))
    }
}
