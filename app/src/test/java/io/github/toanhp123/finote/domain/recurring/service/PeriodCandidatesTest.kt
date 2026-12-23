package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.CONVERT
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.LINK
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.NOTE
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency.WEEKLY
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType.INCOME
import io.github.toanhp123.finote.domain.transaction.model.TransactionType.TRANSFER
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PeriodCandidatesTest {
    private val due = date("2026-12-10")
    private val plan = testPlan(start = due)
    private val period = testPeriod(due)
    private val transfer = plan.copy(type = TRANSFER, toAccountId = "savings")
    private val accounts = listOf("cash", "savings").associateWith { testAccount(id = it) }
    private val tracked =
        accounts + ("savings" to testAccount(id = "savings").copy(bankPackageName = "com.example.bank"))

    private val expenseHalf = testRow(due, id = "out")
    private val incomeHalf = testRow(due, id = "in", type = INCOME, accountId = "savings")

    private fun date(text: String) = LocalDate.parse(text)

    private fun candidates(
        rows: List<Transaction>,
        of: RecurringPlan = plan,
        periods: List<RecurringPeriod> = listOf(period),
        current: RecurringPeriod = period,
        known: Map<String, Account> = accounts,
    ) = periodCandidates(of, current, periods, rows, known, testZone).map { it.transaction.id to it.action }

    @Test
    fun `nearest amount first`() {
        val rows =
            listOf(
                testRow(due, id = "far", amount = 500_000),
                testRow(due, id = "above", amount = 1_100_000),
                testRow(due, id = "exact"),
                testRow(due, id = "below", amount = 950_000),
            )

        assertEquals(listOf("exact", "below", "above", "far").map { it to LINK }, candidates(rows))
    }

    @Test
    fun `31 days in, 32 out`() {
        val rows =
            listOf("2026-11-08", "2026-11-09", "2027-01-10", "2027-01-11")
                .map { testRow(date(it), id = it) }

        assertEquals(listOf("2026-11-09" to LINK, "2027-01-10" to LINK), candidates(rows))
    }

    @Test
    fun `deleted rows, other accounts and other types are not listed`() {
        val rows =
            listOf(
                testRow(due, id = "gone", deletedAt = 2L),
                testRow(due, id = "bank", accountId = "bank"),
                testRow(due, id = "income", type = INCOME),
            )

        assertEquals(emptyList<Any>(), candidates(rows))
    }

    @Test
    fun `a rejected row is still listed`() {
        val rejected = period.copy(rejectedTransactionIds = setOf("row"))

        assertEquals(
            listOf("row" to LINK),
            candidates(listOf(testRow(due)), periods = listOf(rejected), current = rejected),
        )
    }

    @Test
    fun `last month's paid row is not listed`() {
        val paid = testPeriod(date("2026-11-10"), status = PAID, transactionId = "row")

        assertEquals(
            emptyList<Any>(),
            candidates(listOf(testRow(date("2026-11-12"))), periods = listOf(paid, period)),
        )
    }

    @Test
    fun `a row matched to the next period is listed when dated between the two`() {
        val weekly = plan.copy(frequency = WEEKLY, startDate = date("2026-12-01"))
        val current = testPeriod(date("2026-12-01"))

        fun listed(
            day: String,
            linkedTo: String,
        ): List<String> {
            val periods =
                listOf("2026-12-15", "2026-12-08").map {
                    val paid = testPeriod(date(it), status = PAID, transactionId = "row")
                    if (it == linkedTo) paid else testPeriod(date(it))
                }
            val rows = listOf(testRow(date(day)))
            return candidates(rows, weekly, periods + current, current).map { it.first }
        }

        assertEquals(listOf("row"), listed("2026-12-05", linkedTo = "2026-12-08"))
        assertEquals(emptyList<String>(), listed("2026-12-01", linkedTo = "2026-12-08"))
        assertEquals(emptyList<String>(), listed("2026-12-08", linkedTo = "2026-12-08"))
        assertEquals(emptyList<String>(), listed("2026-12-05", linkedTo = "2026-12-15"))
    }

    @Test
    fun `a transfer between the plan's accounts is listed`() {
        val paid = testRow(due, id = "paid", type = TRANSFER, toAccountId = "savings")
        val elsewhere = testRow(due, id = "elsewhere", type = TRANSFER, toAccountId = "bank")

        assertEquals(listOf("paid" to LINK), candidates(listOf(paid, elsewhere), transfer))
    }

    @Test
    fun `an expense half converts when the destination is untracked`() {
        val otherAmount = incomeHalf.copy(amount = 900_000)
        val tooOld = testRow(due.minusDays(35), id = "old", type = INCOME, accountId = "savings")

        assertEquals(listOf("out" to CONVERT), candidates(listOf(expenseHalf, tooOld), transfer))
        assertEquals(
            listOf("out" to CONVERT, "in" to NOTE),
            candidates(listOf(expenseHalf, otherAmount), transfer),
        )
    }

    @Test
    fun `no conversion when the destination is tracked`() {
        assertEquals(listOf("out" to NOTE), candidates(listOf(expenseHalf), transfer, known = tracked))
    }

    @Test
    fun `no conversion when the income is already there`() {
        assertEquals(listOf("out" to NOTE, "in" to NOTE), candidates(listOf(expenseHalf, incomeHalf), transfer))
    }

    @Test
    fun `an income linked by another plan still blocks the conversion`() {
        val other = testPeriod(due.plusDays(1)).copy(id = "other", planId = "other-plan", transactionId = "in")

        assertEquals(
            listOf("out" to NOTE),
            candidates(listOf(expenseHalf, incomeHalf), transfer, periods = listOf(period, other)),
        )
    }

    @Test
    fun `a row linked to another plan's later period is not listed`() {
        val row = testRow(due.plusDays(2), id = "taken")
        val other = testPeriod(due.plusDays(5)).copy(id = "other", planId = "other-plan", transactionId = "taken")

        assertEquals(emptyList<Any>(), candidates(listOf(row), periods = listOf(period, other)))
    }

    @Test
    fun `an income just past the 31 days still blocks the conversion`() {
        val out = testRow(due.plusDays(31), id = "out")
        val income = testRow(due.plusDays(32), id = "in", type = INCOME, accountId = "savings")

        assertEquals(listOf("out" to NOTE), candidates(listOf(out, income), transfer))
    }

    @Test
    fun `equal amounts go by date`() {
        val rows = listOf(-7L, 7L, 1L).map { testRow(due.plusDays(it), id = "$it") }

        assertEquals("1" to LINK, candidates(rows).first())
    }

    @Test
    fun `an income half is a note`() {
        val onSource = incomeHalf.copy(id = "source-in", accountId = "cash")
        val spentThere = expenseHalf.copy(id = "savings-out", accountId = "savings")

        assertEquals(listOf("in" to NOTE), candidates(listOf(incomeHalf, onSource, spentThere), transfer))
    }

    // Auto-pairing may turn a bank payment into a transfer.
    private val outTransfer = testRow(due, id = "out-t", type = TRANSFER, toAccountId = "savings")
    private val inTransfer =
        testRow(due, id = "in-t", type = TRANSFER, accountId = "savings", toAccountId = "cash")

    @Test
    fun `an expense plan notes a transfer of its amount out of its account only`() {
        val otherAmount = outTransfer.copy(id = "other", amount = 900_000)

        assertEquals(listOf("out-t" to NOTE), candidates(listOf(outTransfer, inTransfer, otherAmount)))
    }

    @Test
    fun `an income plan notes a transfer of its amount into its account only`() {
        val otherAmount = inTransfer.copy(id = "other", amount = 900_000)

        assertEquals(
            listOf("in-t" to NOTE),
            candidates(listOf(outTransfer, inTransfer, otherAmount), plan.copy(type = INCOME)),
        )
    }

    @Test
    fun `a tracked destination notes an expense half of the plan's amount only`() {
        val otherAmount = expenseHalf.copy(id = "other", amount = 900_000)

        assertEquals(
            listOf("out" to NOTE),
            candidates(listOf(expenseHalf, otherAmount), transfer, known = tracked),
        )
    }

    @Test
    fun `only a transfer plan lists a half`() {
        assertEquals(emptyList<Any>(), candidates(listOf(expenseHalf), plan.copy(type = INCOME)))
    }
}
