package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.material3.ExperimentalMaterial3Api
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DatePickerDatesTest {
    @Test
    fun `epoch day two is one day of millis`() {
        assertEquals(86_400_000L, LocalDate.of(1970, 1, 2).toUtcEpochMillis())
    }

    @Test
    fun `round trip keeps the date in any time zone`() {
        val date = LocalDate.of(2026, 11, 3)
        assertEquals(date, date.toUtcEpochMillis().utcEpochMillisToLocalDate())
    }

    @Test
    fun `millis late in a utc day stay on that day`() {
        val lastMillis = LocalDate.of(2026, 11, 4).toUtcEpochMillis() - 1
        assertEquals(LocalDate.of(2026, 11, 3), lastMillis.utcEpochMillisToLocalDate())
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `days and years after the latest day cannot be picked`() {
        val dates = selectableBetween(earliest = null, latest = LocalDate.of(2026, 11, 3))

        assertTrue(dates.isSelectableDate(LocalDate.of(2026, 11, 3).toUtcEpochMillis()))
        assertFalse(dates.isSelectableDate(LocalDate.of(2026, 11, 4).toUtcEpochMillis()))
        assertTrue(dates.isSelectableYear(2026))
        assertFalse(dates.isSelectableYear(2027))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `no earliest or latest day offers every day`() {
        val dates = selectableBetween(earliest = null, latest = null)

        assertTrue(dates.isSelectableDate(LocalDate.of(2100, 1, 1).toUtcEpochMillis()))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    fun `days and years before the earliest day cannot be picked`() {
        val dates = selectableBetween(earliest = LocalDate.of(2026, 11, 3), latest = null)

        assertTrue(dates.isSelectableDate(LocalDate.of(2026, 11, 3).toUtcEpochMillis()))
        assertFalse(dates.isSelectableDate(LocalDate.of(2026, 11, 2).toUtcEpochMillis()))
        assertTrue(dates.isSelectableYear(2026))
        assertFalse(dates.isSelectableYear(2025))
    }
}
