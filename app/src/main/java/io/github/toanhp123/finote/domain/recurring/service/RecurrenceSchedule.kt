package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val MAX_MATCH_WINDOW = 3

/** Due date number [n], from 0. Counted from the start date, never from the previous one, so it cannot drift. */
fun RecurringPlan.dueDateAt(n: Int): LocalDate = startDate.plus(n.toLong() * intervalCount, frequency.unit)

/** The first due date on or after [from]. */
fun RecurringPlan.firstDueFrom(from: LocalDate): LocalDate = dueDateAt(indexFrom(from))

/** Every due date from [from] to [until], both inclusive. */
fun RecurringPlan.dueDatesBetween(
    from: LocalDate,
    until: LocalDate,
): List<LocalDate> =
    generateSequence(indexFrom(from)) { it + 1 }
        .map(::dueDateAt)
        .takeWhile { it <= until }
        .toList()

/** Days a payment may be from its due date. The windows of two neighbouring due dates never overlap. */
val RecurringPlan.matchWindow: Int
    get() = minOf(MAX_MATCH_WINDOW, (intervalCount * frequency.shortestDays - 1) / 2)

/**
 * The next due date after a schedule edit or a resume: from [today] on, not one of [periods] (those of this plan), and
 * clear of the window of the last settled or write-blocked one, so an early payment is not asked for again.
 */
fun RecurringPlan.restartDate(
    today: LocalDate,
    periods: List<RecurringPeriod>,
): LocalDate {
    val lastClosed = periods.filter { it.status != PeriodStatus.OPEN || it.isWriteBlocked }.maxOfOrNull { it.dueDate }
    val from = lastClosed?.let { maxOf(today, it.plusDays(matchWindow + 1L)) } ?: today
    val taken = periods.mapTo(HashSet()) { it.dueDate }
    return generateSequence(indexFrom(from)) { it + 1 }.map(::dueDateAt).first { it !in taken }
}

// Starts at the whole intervals that fit before [from], which is never past the answer, then steps to it.
private fun RecurringPlan.indexFrom(from: LocalDate): Int {
    var n = Math.toIntExact(maxOf(0L, frequency.unit.between(startDate, from) / intervalCount))
    while (dueDateAt(n) < from) n++
    return n
}

private val RecurrenceFrequency.unit: ChronoUnit
    get() =
        when (this) {
            RecurrenceFrequency.DAILY -> ChronoUnit.DAYS
            RecurrenceFrequency.WEEKLY -> ChronoUnit.WEEKS
            RecurrenceFrequency.MONTHLY -> ChronoUnit.MONTHS
            RecurrenceFrequency.YEARLY -> ChronoUnit.YEARS
        }

// The shortest possible distance between two due dates one interval apart.
private val RecurrenceFrequency.shortestDays: Int
    get() =
        when (this) {
            RecurrenceFrequency.DAILY -> 1
            RecurrenceFrequency.WEEKLY -> 7
            RecurrenceFrequency.MONTHLY -> 28
            RecurrenceFrequency.YEARLY -> 365
        }
