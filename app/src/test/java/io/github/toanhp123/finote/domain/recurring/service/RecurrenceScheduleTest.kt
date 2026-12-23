package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.DAILY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.MONTHLY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.WEEKLY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.YEARLY
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class RecurrenceScheduleTest {
    private val today = date("2026-12-03")

    private fun date(text: String) = LocalDate.parse(text)

    private fun monthly(start: String) = testPlan(start = date(start))

    @Test
    fun `the 31st falls back and returns`() {
        val plan = monthly("2027-01-31")

        assertEquals(
            listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30").map(::date),
            (0..3).map(plan::dueDateAt),
        )
    }

    @Test
    fun `a leap February keeps the 29th`() {
        assertEquals(date("2028-02-29"), monthly("2028-01-31").dueDateAt(1))
    }

    @Test
    fun `yearly on Feb 29`() {
        val plan = testPlan(frequency = YEARLY, start = date("2028-02-29"))

        assertEquals(date("2029-02-28"), plan.dueDateAt(1))
        assertEquals(date("2032-02-29"), plan.dueDateAt(4))
    }

    @Test
    fun `every three months`() {
        val plan = testPlan(interval = 3, start = date("2026-11-30"))

        assertEquals(date("2027-02-28"), plan.dueDateAt(1))
        assertEquals(date("2027-05-30"), plan.dueDateAt(2))
    }

    @Test
    fun `no drift over 24 months`() {
        assertEquals(date("2028-12-31"), monthly("2026-12-31").dueDateAt(24))
    }

    @Test
    fun `first due from a date`() {
        val plan = monthly("2026-12-31")

        assertEquals(date("2027-02-28"), plan.firstDueFrom(date("2027-02-28")))
        assertEquals(date("2027-03-31"), plan.firstDueFrom(date("2027-03-01")))
        assertEquals(date("2026-12-31"), plan.firstDueFrom(date("2020-01-01")))
    }

    @Test
    fun `dates between include both ends`() {
        val plan = testPlan(frequency = WEEKLY, interval = 2, start = date("2027-01-01"))

        assertEquals(
            listOf("2027-01-15", "2027-01-29").map(::date),
            plan.dueDatesBetween(date("2027-01-15"), date("2027-01-29")),
        )
        assertEquals(emptyList<LocalDate>(), plan.dueDatesBetween(date("2027-01-16"), date("2027-01-28")))
    }

    @Test
    fun `window by frequency`() {
        fun window(
            frequency: RecurrenceFrequency,
            interval: Int,
        ) = testPlan(frequency = frequency, interval = interval).matchWindow

        assertEquals(listOf(0, 0, 1, 3), listOf(1, 2, 3, 7).map { window(DAILY, it) })
        assertEquals(listOf(3, 3, 3), listOf(WEEKLY, MONTHLY, YEARLY).map { window(it, 1) })
    }

    @Test
    fun `restart includes today`() {
        assertEquals(today, testPlan(start = today).restartDate(today, emptyList()))
    }

    @Test
    fun `restart skips a date that has a period`() {
        val next = testPlan(start = today).restartDate(today, listOf(testPeriod(today)))

        assertEquals(date("2027-01-03"), next)
    }

    @Test
    fun `restart keeps away from a paid early period`() {
        val paid = testPeriod(date("2026-12-05"), PeriodStatus.PAID)

        assertEquals(date("2027-01-06"), monthly("2026-12-06").restartDate(today, listOf(paid)))
    }

    @Test
    fun `restart of a daily plan`() {
        val plan = testPlan(frequency = DAILY, start = today)

        assertEquals(date("2026-12-04"), plan.restartDate(today, listOf(testPeriod(today, PeriodStatus.PAID))))
    }

    @Test
    fun `a write-blocked period counts like a paid one`() {
        val blocked = testPeriod(date("2026-12-05"), isWriteBlocked = true)

        assertEquals(date("2027-01-06"), monthly("2026-12-06").restartDate(today, listOf(blocked)))
    }
}
