package io.github.toanhp123.finote.domain.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CurrentDayTest {
    private val clock = MutableClock(Instant.parse("2026-11-15T23:59:00Z"))

    @Test
    fun `refresh moves to the new day`() {
        val day = CurrentDay(clock)
        clock.now = Instant.parse("2026-11-16T00:01:00Z")
        assertEquals(LocalDate.of(2026, 11, 15), day.date.value)

        day.refresh()

        assertEquals(LocalDate.of(2026, 11, 16), day.date.value)
    }

    @Test
    fun `refresh follows a clock set back`() {
        val day = CurrentDay(clock)

        clock.now = Instant.parse("2026-11-01T12:00:00Z")
        day.refresh()

        assertEquals(LocalDate.of(2026, 11, 1), day.date.value)
    }

    @Test
    fun `the day follows the clock zone`() {
        val day = CurrentDay(MutableClock(clock.now, ZoneId.of("Asia/Ho_Chi_Minh")))

        assertEquals(LocalDate.of(2026, 11, 16), day.date.value)
    }
}
