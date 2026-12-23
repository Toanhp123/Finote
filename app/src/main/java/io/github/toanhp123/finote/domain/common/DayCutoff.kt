package io.github.toanhp123.finote.domain.common

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

/** Start of the day after [day] in [zone], epoch ms: a row before it is dated [day] or earlier. */
fun endOfDayExclusive(
    day: LocalDate,
    zone: ZoneId,
): Long =
    day
        .plusDays(1)
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

/** A row counts in a balance when its timestamp is before this: the end of today. */
fun Clock.balanceCutoff(): Long {
    // Read once: the clock follows a zone change at any moment.
    val zone = zone
    return endOfDayExclusive(instant().atZone(zone).toLocalDate(), zone)
}
