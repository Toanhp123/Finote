package io.github.toanhp123.finote.ui.overview.logic

import java.math.BigInteger
import java.time.LocalDate

private const val ON_PACE_PERCENT = 100L

/**
 * What the budget allows by [day] of a [length]-day month: [available] spread evenly, floored. The multiply is exact
 * for any limit, and the result never passes [available], so it fits a Long.
 */
fun paceAt(
    available: Long,
    day: Int,
    length: Int,
): Long =
    BigInteger
        .valueOf(available)
        .multiply(BigInteger.valueOf(day.toLong()))
        .divide(BigInteger.valueOf(length.toLong()))
        .toLong()

/** [paceAt] for every day 1..[length]; index 0 is day 1. */
fun pacePoints(
    available: Long,
    length: Int,
): List<Long> = List(length) { paceAt(available, it + 1, length) }

/** How the spending so far compares with the budget pace. [by] is the gap in VND. */
sealed interface PaceVerdict {
    data object OnPace : PaceVerdict

    data class Faster(
        val by: Long,
    ) : PaceVerdict {
        // The gap must never reach a log or crash report.
        override fun toString() = "Faster"
    }

    data class Slower(
        val by: Long,
    ) : PaceVerdict {
        override fun toString() = "Slower"
    }
}

/**
 * [spentSoFar] against the budget pace of [today]. Null when [available] is not positive: there is no pace to keep.
 * A gap under 1% of [available] is on pace; a gap too large to compare in a Long is not.
 */
fun paceVerdictOf(
    spentSoFar: Long,
    available: Long,
    today: LocalDate,
): PaceVerdict? {
    if (available <= 0) return null
    val gap = Math.subtractExact(spentSoFar, paceAt(available, today.dayOfMonth, today.lengthOfMonth()))
    // An overflow means the gap is far over 1% of any limit that fits a Long.
    val isOnPace = runCatching { Math.multiplyExact(Math.abs(gap), ON_PACE_PERCENT) < available }.getOrDefault(false)
    return when {
        isOnPace -> PaceVerdict.OnPace
        gap > 0 -> PaceVerdict.Faster(gap)
        else -> PaceVerdict.Slower(Math.negateExact(gap))
    }
}
