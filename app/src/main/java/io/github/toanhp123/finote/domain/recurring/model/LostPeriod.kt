package io.github.toanhp123.finote.domain.recurring.model

/**
 * A paid period whose row is gone or soft-deleted. [isHiddenByPairing] is true when transfer pairing hid the row,
 * false when the user deleted or purged it.
 */
data class LostPeriod(
    val period: RecurringPeriod,
    val isHiddenByPairing: Boolean,
)
