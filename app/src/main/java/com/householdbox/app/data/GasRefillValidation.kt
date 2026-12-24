package com.householdbox.app.data

internal fun isValidGasRefillEntry(
    purchaseDateMillis: Long,
    capacityKg: Double,
    dailyUsageKg: Double,
    cost: Double,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean =
    isValidGasRefillFields(
        purchaseDateMillis = purchaseDateMillis,
        capacityKg = capacityKg,
        dailyUsageKg = dailyUsageKg,
        cost = cost,
        nowMillis = nowMillis,
    ) && dailyUsageKg > 0.0

internal fun isValidGasRefillRecord(
    refill: GasRefill,
    nowMillis: Long = System.currentTimeMillis(),
): Boolean =
    refill.id.isNotBlank() &&
        isValidGasRefillFields(
            purchaseDateMillis = refill.dateMillis,
            capacityKg = refill.cylinderKg,
            dailyUsageKg = refill.estimatedDailyUsageKg,
            cost = refill.cost,
            nowMillis = nowMillis,
        )

private fun isValidGasRefillFields(
    purchaseDateMillis: Long,
    capacityKg: Double,
    dailyUsageKg: Double?,
    cost: Double,
    nowMillis: Long,
): Boolean =
    purchaseDateMillis in 0..nowMillis &&
        capacityKg.isFinite() &&
        capacityKg > 0.0 &&
        cost.isFinite() &&
        cost >= 0.0 &&
        (
            dailyUsageKg == null ||
                dailyUsageKg.isFinite() &&
                dailyUsageKg > 0.0 &&
                dailyUsageKg <= capacityKg
            )
