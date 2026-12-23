package io.github.toanhp123.finote.data.recurring.local.dao

import androidx.room3.Embedded
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPeriodEntity

/** A paid period without a live row, and whether transfer pairing hid that row. */
data class LostPeriodRow(
    @Embedded val period: RecurringPeriodEntity,
    val isHiddenByPairing: Boolean,
)
