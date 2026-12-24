package com.householdbox.app.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidationTest {
    @Test
    fun phoneValidationAcceptsFormattedNumbersAndRejectsInvalidLengths() {
        assertTrue(isValidPhone("+1 (415) 555-2671"))
        assertFalse(isValidPhone("12345"))
        assertFalse(isValidPhone("+1234567890123456"))
    }

    @Test
    fun registrationPasswordRequiresEightCharactersWithLettersAndDigits() {
        assertTrue(isValidPassword("household8"))
        assertFalse(isValidPassword("home123"))
        assertFalse(isValidPassword("household"))
    }
}
