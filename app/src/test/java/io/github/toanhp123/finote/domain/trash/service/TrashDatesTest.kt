package io.github.toanhp123.finote.domain.trash.service

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TrashDatesTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val today = LocalDate.of(2026, 12, 23)

    // 02:00 in Vietnam is the day before in UTC, so a wrong zone moves the result by one day.
    private fun daysAgo(days: Long) =
        today
            .minusDays(days)
            .atTime(2, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `an item deleted today has 30 days`() {
        assertEquals(30, trashDaysLeft(daysAgo(0), daysAgo(5), today, zone))
    }

    @Test
    fun `an item deleted before the start counts from the start`() {
        assertEquals(20, trashDaysLeft(daysAgo(60), daysAgo(10), today, zone))
    }

    @Test
    fun `without a start today stands in`() {
        assertEquals(30, trashDaysLeft(daysAgo(90), null, today, zone))
    }

    @Test
    fun `an overdue item has zero`() {
        assertEquals(0, trashDaysLeft(daysAgo(60), daysAgo(60), today, zone))
    }
}
