package io.github.toanhp123.finote.domain.trash.service

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

const val TRASH_DAYS = 30L

/**
 * Days from [today] to the local day the item is due: `max(deletedAt, startedAt) + 30 days`, never below 0. Without a
 * [startedAt] the start of today stands in, so an old item does not read as due.
 */
fun trashDaysLeft(
    deletedAt: Long,
    startedAt: Long?,
    today: LocalDate,
    zone: ZoneId,
): Int {
    val start = startedAt ?: today.atStartOfDay(zone).toInstant().toEpochMilli()
    val due = Instant.ofEpochMilli(maxOf(deletedAt, start)).plus(Duration.ofDays(TRASH_DAYS))
    return ChronoUnit.DAYS
        .between(today, due.atZone(zone).toLocalDate())
        .coerceAtLeast(0)
        .toInt()
}
