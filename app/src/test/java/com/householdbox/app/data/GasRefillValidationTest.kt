package com.householdbox.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GasRefillValidationTest {
    @Test
    fun acceptsValidRefillInputAndHistoricalRecordsWithoutUsage() {
        assertTrue(isValidGasRefillEntry(100L, 14.2, 0.5, 900.0, nowMillis = 100L))
        assertTrue(isValidGasRefillEntry(100L, 14.2, 14.2, 0.0, nowMillis = 100L))
        assertTrue(
            isValidGasRefillRecord(
                GasRefill("old", 50L, 14.2, 900.0),
                nowMillis = 100L,
            ),
        )
    }

    @Test
    fun rejectsInvalidDatesWeightsUsageAndCosts() {
        assertFalse(isValidGasRefillEntry(-1L, 14.2, 0.5, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(101L, 14.2, 0.5, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, Double.NaN, 0.5, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, 0.0, 0.5, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, 14.2, 0.0, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, 14.2, 14.3, 900.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, 14.2, 0.5, -1.0, nowMillis = 100L))
        assertFalse(isValidGasRefillEntry(100L, 14.2, 0.5, Double.POSITIVE_INFINITY, nowMillis = 100L))
        assertFalse(
            isValidGasRefillRecord(
                GasRefill("invalid", 100L, 14.2, 900.0, estimatedDailyUsageKg = 15.0),
                nowMillis = 100L,
            ),
        )
        assertFalse(
            isValidGasRefillRecord(
                GasRefill("", 100L, 14.2, 900.0),
                nowMillis = 100L,
            ),
        )
    }
}
