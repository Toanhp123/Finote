package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

class MonthDuesTest {
    private val accounts =
        listOf(
            testAccount(id = "cash"),
            testAccount(id = "bank").copy(bankPackageName = "fake.bank"),
            testAccount(id = "ignored").copy(isIgnored = true),
            testAccount(id = "archived").copy(isArchived = true),
            testAccount(id = "deleted").copy(deletedAt = 1L),
        ).associateBy { it.id }

    private fun date(
        month: Int,
        day: Int,
        year: Int = 2026,
    ): LocalDate = LocalDate.of(year, month, day)

    private fun dues(
        plans: List<RecurringPlan>,
        periods: List<RecurringPeriod> = emptyList(),
        rows: List<Transaction> = emptyList(),
        today: LocalDate = date(11, 15),
    ): MonthDues = monthDues(plans, periods, rows, accounts, today, testZone)

    private fun MonthDues.dates(): List<LocalDate> = bills.flatMap { it.dates }

    private fun monthly(
        start: LocalDate,
        id: String = "plan",
        account: String = "cash",
    ) = testPlan(id = id, name = id, accountId = account, start = start)

    private fun weekly(start: LocalDate) = testPlan(frequency = RecurrenceFrequency.WEEKLY, start = start)

    @Test
    fun `the mock adds the late period and the two bills to come`() {
        val rent =
            testPlan(id = "rent", amount = 3_000_000, start = date(11, 13), nextDue = date(12, 13))
        val power = testPlan(id = "power", amount = 220_000, start = date(11, 18))
        val net = testPlan(id = "net", amount = 260_000, start = date(11, 20))

        val dues = dues(listOf(net, rent, power), listOf(testPeriod(date(11, 13), planId = "rent")))

        assertEquals(YearMonth.of(2026, 11), dues.month)
        assertEquals(3_480_000L, dues.total)
        assertEquals(3, dues.count)
        assertEquals(listOf("rent", "power", "net"), dues.bills.map { it.plan.id })
    }

    @Test
    fun `a weekly plan is one bill with three dates`() {
        val dues = dues(listOf(weekly(date(11, 16))))

        assertEquals(1, dues.count)
        assertEquals(listOf(date(11, 16), date(11, 23), date(11, 30)), dues.dates())
        assertEquals(3_000_000L, dues.total)
        assertEquals(3_000_000L, dues.bills.single().amount)
    }

    @Test
    fun `a bill due today and one due on the last day count`() {
        val plans = listOf(monthly(date(11, 30), id = "last"), monthly(date(11, 15), id = "today"))

        assertEquals(listOf(date(11, 15), date(11, 30)), dues(plans).dates())
    }

    @Test
    fun `a date with an open period that is also scheduled counts once`() {
        val dues = dues(listOf(monthly(date(11, 20))), listOf(testPeriod(date(11, 20))))

        assertEquals(listOf(date(11, 20)), dues.dates())
    }

    @Test
    fun `a paid or skipped date is not counted`() {
        // Too far from the plan's amount to clear anything by itself: only the period keeps the date out.
        val row = testRow(date(11, 20), amount = 1)
        val periods =
            listOf(
                testPeriod(date(11, 20), status = PeriodStatus.PAID, transactionId = row.id),
                testPeriod(date(11, 20), status = PeriodStatus.SKIPPED),
            )

        periods.forEach { period ->
            val dues = dues(listOf(monthly(date(11, 20))), listOf(period), listOf(row))

            assertEquals(period.status.name, emptyList<LocalDate>(), dues.dates())
        }
    }

    @Test
    fun `a paid date whose payment is deleted or gone counts until another row clears it`() {
        val day = date(11, 20)
        val paid = testPeriod(day, status = PeriodStatus.PAID, transactionId = "old")
        val deleted = testRow(day, id = "old", deletedAt = 1L)

        fun left(
            period: RecurringPeriod,
            vararg rows: Transaction,
        ) = dues(listOf(monthly(day)), listOf(period), rows.toList()).dates()

        assertEquals("deleted", listOf(day), left(paid, deleted))
        assertEquals("missing", listOf(day), left(paid))
        assertEquals("no link", listOf(day), left(paid.copy(transactionId = null)))
        assertEquals("live", emptyList<LocalDate>(), left(paid, testRow(day, id = "old", amount = 1)))
        assertEquals("another row", emptyList<LocalDate>(), left(paid, deleted, testRow(day, id = "new")))
    }

    @Test
    fun `a lost payment of an asked bill of last month does not count`() {
        val plan = testPlan(start = date(11, 30), nextDue = date(12, 30))
        val paid = testPeriod(date(11, 30), status = PeriodStatus.PAID, transactionId = "gone")

        assertEquals(listOf(date(12, 30)), dues(listOf(plan), listOf(paid), today = date(12, 2)).dates())
    }

    @Test
    fun `a lost payment of a bank bill of last month counts until it is asked about`() {
        val plan = testPlan(accountId = "bank", start = date(11, 30), nextDue = date(12, 30))
        val paid = testPeriod(date(11, 30), status = PeriodStatus.PAID, transactionId = "gone")

        val dues = dues(listOf(plan), listOf(paid), today = date(12, 2))

        assertEquals(listOf(date(11, 30), date(12, 30)), dues.dates())
    }

    @Test
    fun `a stale next date gives only the dates of this month`() {
        val dues = dues(listOf(weekly(date(9, 10))))

        assertEquals(listOf(date(11, 5), date(11, 12), date(11, 19), date(11, 26)), dues.dates())
    }

    @Test
    fun `income, transfers, paused plans and unusable accounts are not bills`() {
        val start = date(11, 20)
        val plans =
            listOf(
                testPlan(id = "income", type = TransactionType.INCOME, start = start),
                testPlan(id = "transfer", type = TransactionType.TRANSFER, toAccountId = "bank", start = start),
                testPlan(id = "paused", isActive = false, start = start),
                monthly(start, id = "onIgnored", account = "ignored"),
                monthly(start, id = "onArchived", account = "archived"),
                monthly(start, id = "onDeleted", account = "deleted"),
            )

        val dues = dues(plans, plans.map { testPeriod(start, planId = it.id) })

        assertEquals(0, dues.count)
        assertEquals(0L, dues.total)
    }

    @Test
    fun `a bill of the first day of next month is not counted`() {
        assertEquals(emptyList<LocalDate>(), dues(listOf(monthly(date(12, 1)))).dates())
    }

    @Test
    fun `a bank bill of last month counts until it is asked about`() {
        val plan = testPlan(accountId = "bank", start = date(11, 30), nextDue = date(12, 30))
        val periods = listOf(testPeriod(date(11, 30)))

        assertEquals(listOf(date(11, 30), date(12, 30)), dues(listOf(plan), periods, today = date(12, 2)).dates())
        assertEquals(listOf(date(12, 30)), dues(listOf(plan), periods, today = date(12, 4)).dates())
    }

    @Test
    fun `a bill of last month that the app writes itself is not counted`() {
        val plan = testPlan(start = date(11, 30), nextDue = date(12, 30), shouldAutoCreate = true)

        val dues = dues(listOf(plan), listOf(testPeriod(date(11, 30))), today = date(12, 1))

        assertEquals(listOf(date(12, 30)), dues.dates())
    }

    @Test
    fun `a payment made early clears the bill`() {
        val dues = dues(listOf(monthly(date(11, 20))), rows = listOf(testRow(date(11, 10))))

        assertEquals(emptyList<LocalDate>(), dues.dates())
    }

    @Test
    fun `a payment late last month clears a bill of this month`() {
        val dues = dues(listOf(monthly(date(12, 5))), rows = listOf(testRow(date(11, 28))), today = date(12, 1))

        assertEquals(emptyList<LocalDate>(), dues.dates())
    }

    @Test
    fun `a payment clears an open bank bill of last month`() {
        val plan = testPlan(accountId = "bank", start = date(11, 30), nextDue = date(12, 30))
        val row = testRow(date(11, 20), accountId = "bank")

        val dues = dues(listOf(plan), listOf(testPeriod(date(11, 30))), listOf(row), today = date(12, 2))

        assertEquals(listOf(date(12, 30)), dues.dates())
    }

    @Test
    fun `a payment from before the window does not clear the first date of a new plan`() {
        val created =
            date(11, 10)
                .atStartOfDay(testZone)
                .toInstant()
                .toEpochMilli()
        val plan = testPlan(start = date(11, 28), createdAt = created)

        assertEquals(listOf(date(11, 28)), dues(listOf(plan), rows = listOf(testRow(date(11, 2)))).dates())
    }

    @Test
    fun `a payment entered with a later date clears the bill`() {
        val dues = dues(listOf(monthly(date(11, 20))), rows = listOf(testRow(date(11, 25))))

        assertEquals(emptyList<LocalDate>(), dues.dates())
    }

    @Test
    fun `one payment clears the earliest date of a weekly plan only`() {
        val dues = dues(listOf(weekly(date(11, 16))), rows = listOf(testRow(date(11, 21))))

        assertEquals(listOf(date(11, 23), date(11, 30)), dues.dates())
    }

    @Test
    fun `one payment clears one of two plans alike`() {
        val plans = listOf(monthly(date(11, 20), id = "b"), monthly(date(11, 20), id = "a"))

        val dues = dues(plans, rows = listOf(testRow(date(11, 20))))

        assertEquals(listOf("b"), dues.bills.map { it.plan.id })
    }

    @Test
    fun `a row that is linked, rejected, deleted or of another amount clears nothing`() {
        val day = date(11, 20)
        val row = testRow(day)
        val paidElsewhere =
            testPeriod(date(10, 1), planId = "other", status = PeriodStatus.PAID, transactionId = row.id)
        val rejected = testPeriod(day, rejectedTransactionIds = setOf(row.id))

        fun left(
            rows: List<Transaction>,
            vararg periods: RecurringPeriod,
        ) = dues(listOf(monthly(day)), periods.toList(), rows).dates()

        assertEquals("linked", listOf(day), left(listOf(row), paidElsewhere))
        assertEquals("rejected", listOf(day), left(listOf(row), rejected))
        assertEquals("deleted", listOf(day), left(listOf(testRow(day, deletedAt = 1L))))
        assertEquals("less", listOf(day), left(listOf(testRow(day, amount = 999_999))))
        assertEquals("more", listOf(day), left(listOf(testRow(day, amount = 1_000_001))))
    }

    @Test
    fun `the window starts half an interval before the due date`() {
        val plan = monthly(date(11, 20))

        assertEquals(emptyList<LocalDate>(), dues(listOf(plan), rows = listOf(testRow(date(11, 5)))).dates())
        assertEquals(listOf(date(11, 20)), dues(listOf(plan), rows = listOf(testRow(date(11, 4)))).dates())
    }

    @Test
    fun `the window ends the day before the next due date`() {
        val plan = monthly(date(11, 20))

        assertEquals(emptyList<LocalDate>(), dues(listOf(plan), rows = listOf(testRow(date(12, 19)))).dates())
        assertEquals(listOf(date(11, 20)), dues(listOf(plan), rows = listOf(testRow(date(12, 20)))).dates())
    }

    @Test
    fun `a row is dated in the time zone of the user`() {
        // 00:30 on 05-11 in Ho Chi Minh City, still 04-11 in UTC.
        val row = testRow(date(11, 5), at = Instant.parse("2026-11-04T17:30:00Z").toEpochMilli())

        assertEquals(emptyList<LocalDate>(), dues(listOf(monthly(date(11, 20))), rows = listOf(row)).dates())
    }

    @Test
    fun `a payment of a daily plan clears its own day only`() {
        val plan = testPlan(frequency = RecurrenceFrequency.DAILY, start = date(11, 15))

        val dues = dues(listOf(plan), rows = listOf(testRow(date(11, 15))))

        assertEquals((16..30).map { date(11, it) }, dues.dates())
    }

    @Test
    fun `two payments clear the two earliest dates of a weekly plan`() {
        val rows = listOf(testRow(date(11, 21), id = "second"), testRow(date(11, 14), id = "first"))

        assertEquals(listOf(date(11, 30)), dues(listOf(weekly(date(11, 16))), rows = rows).dates())
    }

    @Test
    fun `the window of a yearly bill starts 31 days before at most`() {
        val plan =
            testPlan(
                accountId = "bank",
                frequency = RecurrenceFrequency.YEARLY,
                start = date(11, 28),
                nextDue = date(11, 28, year = 2027),
            )
        val periods = listOf(testPeriod(date(11, 28)))

        fun left(paidOn: LocalDate) =
            dues(listOf(plan), periods, listOf(testRow(paidOn, accountId = "bank")), today = date(12, 1)).dates()

        assertEquals(emptyList<LocalDate>(), left(date(10, 28)))
        assertEquals(listOf(date(11, 28)), left(date(10, 27)))
    }

    @Test
    fun `bills of one first date are ordered by name`() {
        val plans =
            listOf(
                testPlan(id = "1", name = "Water", start = date(11, 20)),
                testPlan(id = "2", name = "Gym", start = date(11, 20)),
            )

        assertEquals(listOf("Gym", "Water"), dues(plans).bills.map { it.plan.name })
    }

    @Test
    fun `an amount too large throws and never wraps`() {
        val max = Long.MAX_VALUE
        val twoDates = testPlan(amount = max, frequency = RecurrenceFrequency.WEEKLY, start = date(11, 16))
        val twoBills =
            listOf(
                testPlan(id = "a", amount = max, start = date(11, 20)),
                testPlan(id = "b", amount = 1, start = date(11, 20)),
            )

        assertThrows(ArithmeticException::class.java) { dues(listOf(twoDates)) }
        assertThrows(ArithmeticException::class.java) { dues(twoBills) }
    }
}
