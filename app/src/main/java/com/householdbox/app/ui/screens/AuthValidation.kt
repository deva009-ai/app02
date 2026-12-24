package com.householdbox.app.ui.screens

private val PHONE_PATTERN = Regex("""^\+?[0-9][0-9 .()-]{5,18}$""")

internal fun isValidPhone(phone: String): Boolean {
    val trimmed = phone.trim()
    val digits = trimmed.count { it.isDigit() }
    return trimmed.matches(PHONE_PATTERN) && digits in 7..15
}

internal fun isValidPassword(password: String): Boolean =
    password.length >= 8 && password.any { it.isLetter() } && password.any { it.isDigit() }
