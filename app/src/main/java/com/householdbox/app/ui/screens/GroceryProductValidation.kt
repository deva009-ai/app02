package com.householdbox.app.ui.screens

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

internal fun isValidProductQuantity(quantity: String): Boolean {
    val value = quantity.toDoubleOrNull() ?: return false
    return value.isFinite() && value > 0
}

internal fun isValidProductDates(
    purchaseDateMillis: Long?,
    expiryDateMillis: Long?,
    todayMillis: Long,
): Boolean =
    purchaseDateMillis != null &&
        expiryDateMillis != null &&
        purchaseDateMillis <= todayMillis &&
        expiryDateMillis >= purchaseDateMillis

internal fun currentUtcDateMillis(): Long =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

internal fun Double.formatProductAmount(): String {
    if (this > 0 && this < 0.005) return "<0.01"
    return String.format(Locale.getDefault(), "%.2f", this)
        .trimEnd('0')
        .trimEnd('.', ',')
}
