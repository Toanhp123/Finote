package io.github.toanhp123.finote.domain.transaction.service

import java.time.Clock
import java.time.LocalDate

private const val NOON = 12

/** Today keeps the current time of day; another day is noon in the clock's zone. */
fun manualTimestamp(
    date: LocalDate,
    clock: Clock,
): Long =
    if (date == LocalDate.now(clock)) {
        clock.millis()
    } else {
        date
            .atTime(NOON, 0)
            .atZone(clock.zone)
            .toInstant()
            .toEpochMilli()
    }
