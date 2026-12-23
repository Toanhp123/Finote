package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// The M3 DatePicker reads and returns UTC midnight millis, so the device time zone must not shift the day.
internal fun LocalDate.toUtcEpochMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun Long.utcEpochMillisToLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** The days and years from [earliest] up to [latest]; a null end is open. */
@OptIn(ExperimentalMaterial3Api::class)
internal fun selectableBetween(
    earliest: LocalDate?,
    latest: LocalDate?,
): SelectableDates {
    if (earliest == null && latest == null) return DatePickerDefaults.AllDates
    val days = (earliest ?: LocalDate.MIN)..(latest ?: LocalDate.MAX)
    return object : SelectableDates {
        override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.utcEpochMillisToLocalDate() in days

        override fun isSelectableYear(year: Int) = year in days.start.year..days.endInclusive.year
    }
}
