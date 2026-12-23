package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.DAILY
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.WEEKLY
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class RecurringMatcherTest {
    private val due = date("2026-12-10")
    private val plan = testPlan(amount = 260_000, start = due)
    private val period = testPeriod(due)

    private fun date(text: String) = LocalDate.parse(text)

    private fun row(
        day: String = "2026-12-10",
        id: String = "row",
        createdAt: Long = 1L,
    ) = testRow(date(day), id = id, amount = 260_000, createdAt = createdAt)

    private fun match(
        rows: List<Transaction>,
        plans: List<RecurringPlan> = listOf(plan),
        open: List<RecurringPeriod> = listOf(period),
    ) = matchPeriods(plans, open, rows, testZone)

    private fun matches(row: Transaction) = match(listOf(row)) == mapOf(period.id to row.id)

    @Test
    fun `three days away matches, four does not`() {
        val days = listOf("2026-12-06", "2026-12-07", "2026-12-13", "2026-12-14")

        assertEquals(listOf(false, true, true, false), days.map { matches(row(it)) })
    }

    @Test
    fun `the local date decides`() {
        fun at(instant: String) = row().copy(timestamp = Instant.parse(instant).toEpochMilli())

        assertEquals(true, matches(at("2026-12-13T16:59:00Z")))
        assertEquals(false, matches(at("2026-12-13T17:00:00Z")))
    }

    @Test
    fun `a daily plan matches the same day only`() {
        val daily = listOf(plan.copy(frequency = DAILY))

        assertEquals(mapOf(period.id to "row"), match(listOf(row("2026-12-10")), daily))
        assertEquals(emptyMap<String, String>(), match(listOf(row("2026-12-09")), daily))
        assertEquals(emptyMap<String, String>(), match(listOf(row("2026-12-11")), daily))
    }

    @Test
    fun `amount, type, account and destination must be equal`() {
        assertEquals(false, matches(row().copy(amount = 260_001)))
        assertEquals(false, matches(row().copy(type = TransactionType.INCOME)))
        assertEquals(false, matches(row().copy(accountId = "bank")))

        val transfer = listOf(plan.copy(type = TransactionType.TRANSFER, toAccountId = "savings"))
        val paid = row().copy(type = TransactionType.TRANSFER, toAccountId = "savings")

        assertEquals(mapOf(period.id to "row"), match(listOf(paid), transfer))
        assertEquals(emptyMap<String, String>(), match(listOf(paid.copy(toAccountId = "bank")), transfer))
    }

    @Test
    fun `adjustment and rejected rows never match`() {
        val adjustment = testRow(due, amount = 260_000, type = TransactionType.ADJUSTMENT)
        val rejected = listOf(period.copy(rejectedTransactionIds = setOf("row")))

        assertEquals(false, matches(adjustment))
        assertEquals(emptyMap<String, String>(), match(listOf(row()), open = rejected))
    }

    @Test
    fun `a deleted row never matches`() {
        assertEquals(false, matches(row().copy(deletedAt = 2L)))
    }

    @Test
    fun `a RECURRING row matches`() {
        assertEquals(true, matches(row().copy(source = TransactionSource.RECURRING)))
    }

    @Test
    fun `one row goes to the nearer plan, then the older`() {
        val older = plan.copy(id = "z", createdAt = 1L)
        val newer = plan.copy(id = "a", createdAt = 2L)
        val olderPeriod = testPeriod(due, planId = "z")

        // Nearer beats the earlier due date and the older plan.
        val nearPeriod = testPeriod(date("2026-12-12"), planId = "a")
        assertEquals(
            mapOf(nearPeriod.id to "row"),
            match(listOf(row("2026-12-12")), listOf(older, newer), listOf(olderPeriod, nearPeriod)),
        )
        // The same distance: the earlier due date, also for a newer plan.
        val lateOlder = testPeriod(date("2026-12-12"), planId = "z")
        val earlyNewer = testPeriod(date("2026-12-08"), planId = "a")
        assertEquals(
            mapOf(earlyNewer.id to "row"),
            match(listOf(row()), listOf(older, newer), listOf(lateOlder, earlyNewer)),
        )
        // The same distance and due date: the older plan.
        val newerPeriod = testPeriod(due, planId = "a")
        assertEquals(
            mapOf(olderPeriod.id to "row"),
            match(listOf(row()), listOf(newer, older), listOf(newerPeriod, olderPeriod)),
        )
        // Created together: the lower plan id.
        assertEquals(
            mapOf(newerPeriod.id to "row"),
            match(listOf(row()), listOf(older, newer.copy(createdAt = 1L)), listOf(olderPeriod, newerPeriod)),
        )
    }

    @Test
    fun `one row pays one period`() {
        // Six days apart, as after a schedule edit: the row is three days from both. The earlier due date wins.
        val weekly = listOf(plan.copy(frequency = WEEKLY))
        val earlier = testPeriod(date("2026-12-04"))

        assertEquals(mapOf(earlier.id to "row"), match(listOf(row("2026-12-07")), weekly, listOf(period, earlier)))
    }

    @Test
    fun `two equal plans with two rows are both paid`() {
        val plans = listOf(plan.copy(id = "z", createdAt = 1L), plan.copy(id = "a", createdAt = 2L))
        val open = plans.map { testPeriod(due, planId = it.id) }

        val matched = match(listOf(row(id = "r1"), row(id = "r2")), plans, open)

        assertEquals(mapOf(open[0].id to "r1", open[1].id to "r2"), matched)
    }

    @Test
    fun `one period takes one row, the nearest, then the older`() {
        val far = row("2026-12-12", id = "a")
        val near = row("2026-12-11", id = "b")
        assertEquals(mapOf(period.id to "b"), match(listOf(far, near)))

        val newer = row(id = "a", createdAt = 2L)
        val older = row(id = "b", createdAt = 1L)
        assertEquals(mapOf(period.id to "b"), match(listOf(newer, older)))
        assertEquals(mapOf(period.id to "a"), match(listOf(row(id = "b"), row(id = "a"))))
    }
}
