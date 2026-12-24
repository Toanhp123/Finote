package io.github.toanhp123.finote.domain.trash.service

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning.CorrectedAfter
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning.IsCorrection
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning.MergedAfter
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning.PeriodAnswered
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning.SameBankAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RestoreQuestionsTest {
    private val day = LocalDate.of(2027, 3, 10)
    private val deletedAt = at(13)

    private fun at(
        hour: Int,
        date: LocalDate = day,
    ) = date
        .atTime(hour, 0)
        .atZone(testZone)
        .toInstant()
        .toEpochMilli()

    private fun row(
        id: String = "row",
        date: LocalDate = day,
        type: TransactionType = TransactionType.EXPENSE,
        toAccountId: String? = null,
    ) = testRow(date, id = id, type = type, toAccountId = toAccountId, deletedAt = deletedAt)

    private fun adjustment(
        createdAt: Long,
        accountId: String = "cash",
        deletedAt: Long? = null,
    ) = testRow(
        day,
        id = "adj",
        type = TransactionType.ADJUSTMENT,
        accountId = accountId,
        createdAt = createdAt,
        deletedAt = deletedAt,
    )

    private fun corrections(
        picked: List<Transaction>,
        adjustments: List<Transaction> = emptyList(),
        merged: List<Account> = emptyList(),
    ) = correctionWarnings(picked, adjustments, merged, testZone)

    @Test
    fun `an adjustment made after the delete asks`() {
        val rows = listOf(row("a"), row("b"))

        assertEquals(setOf(CorrectedAfter(2)), corrections(rows, listOf(adjustment(at(14)))))
    }

    @Test
    fun `an adjustment made before the delete does not ask`() {
        assertEquals(emptySet<Any>(), corrections(listOf(row()), listOf(adjustment(at(12)))))
    }

    @Test
    fun `an adjustment at the same millisecond asks`() {
        assertEquals(setOf(CorrectedAfter(1)), corrections(listOf(row()), listOf(adjustment(deletedAt))))
    }

    @Test
    fun `an adjustment picked together with the row asks`() {
        val picked = adjustment(at(14), deletedAt = at(15))

        assertEquals(setOf(CorrectedAfter(1), IsCorrection(1)), corrections(listOf(row(), picked), listOf(picked)))
    }

    @Test
    fun `an adjustment restored alone asks as a correction only`() {
        // Made and deleted in the same millisecond, so only "not about itself" keeps CorrectedAfter away.
        val picked = adjustment(deletedAt, deletedAt = deletedAt)

        assertEquals(setOf(IsCorrection(1)), corrections(listOf(picked), listOf(picked)))
    }

    @Test
    fun `a row dated later on the day of the correction asks`() {
        val later = row().copy(timestamp = at(23))

        assertEquals(setOf(CorrectedAfter(1)), corrections(listOf(later), listOf(adjustment(at(14)))))
    }

    @Test
    fun `a row dated on a later day does not ask`() {
        val nextDay = row().copy(timestamp = at(0, day.plusDays(1)))

        assertEquals(emptySet<Any>(), corrections(listOf(nextDay), listOf(adjustment(at(14)))))
    }

    @Test
    fun `an adjustment of the transfer's destination asks`() {
        val transfer = row(type = TransactionType.TRANSFER, toAccountId = "bank")

        assertEquals(
            setOf(CorrectedAfter(1)),
            corrections(listOf(transfer), listOf(adjustment(at(14), accountId = "bank"))),
        )
        assertEquals(emptySet<Any>(), corrections(listOf(transfer), listOf(adjustment(at(14), accountId = "other"))))
    }

    @Test
    fun `a merge after the delete asks`() {
        val merged = testAccount("old").copy(mergedIntoId = "cash", deletedAt = deletedAt)

        assertEquals(setOf(MergedAfter(1)), corrections(listOf(row()), merged = listOf(merged)))
        assertEquals(emptySet<Any>(), corrections(listOf(row()), merged = listOf(merged.copy(deletedAt = at(12)))))
        assertEquals(emptySet<Any>(), corrections(listOf(row()), merged = listOf(merged.copy(mergedIntoId = "bank"))))
    }

    private val plan = testPlan()
    private val otherPlan = testPlan(id = "other-plan")
    private val dueDate = LocalDate.of(2027, 3, 9)

    private fun paid(
        by: String,
        planId: String = "plan",
    ) = testPeriod(dueDate, status = PeriodStatus.PAID, planId = planId, transactionId = by)

    private fun period(
        picked: List<Transaction>,
        periods: List<RecurringPeriod>,
        live: Set<String> = emptySet(),
        plans: List<RecurringPlan> = listOf(plan, otherPlan),
    ) = periodWarning(
        picked,
        plans,
        periods,
        mapOf("cash" to testAccount("cash")),
        live + picked.map { it.id },
        testZone,
    )

    @Test
    fun `a period paid by a live row asks`() {
        val periods = listOf(paid(by = "payer"))

        assertEquals(PeriodAnswered(1), period(listOf(row()), periods, live = setOf("payer")))
        assertEquals(
            PeriodAnswered(1),
            period(listOf(row()), periods, live = setOf("payer"), plans = listOf(plan.copy(isActive = false))),
        )
        assertNull(period(listOf(row().copy(amount = 1)), periods, live = setOf("payer")))
        assertNull(period(listOf(row(date = day.plusDays(3))), periods, live = setOf("payer")))
    }

    @Test
    fun `a period paid by a trashed row does not ask`() {
        assertNull(period(listOf(row()), listOf(paid(by = "payer"))))
    }

    @Test
    fun `two rows for a period whose payer stays in the trash ask once`() {
        assertEquals(PeriodAnswered(1), period(listOf(row("a"), row("b")), listOf(paid(by = "payer"))))
    }

    @Test
    fun `a period paid by a row of the same restore asks`() {
        assertEquals(PeriodAnswered(1), period(listOf(row("a"), row("b")), listOf(paid(by = "b"))))
    }

    @Test
    fun `a second open period takes the row`() {
        val periods = listOf(paid(by = "payer"), testPeriod(dueDate, planId = "other-plan"))

        assertNull(period(listOf(row()), periods, live = setOf("payer")))
    }

    @Test
    fun `two picked rows that fit one open period ask once`() {
        assertEquals(PeriodAnswered(1), period(listOf(row("a"), row("b")), listOf(testPeriod(dueDate))))
    }

    @Test
    fun `a row that already pays its period does not ask`() {
        val periods = listOf(paid(by = "row"), paid(by = "payer", planId = "other-plan"))

        assertNull(period(listOf(row()), periods, live = setOf("payer")))
    }

    private fun isPaidInstead(
        period: RecurringPeriod = paid(by = "payer").copy(updatedAt = deletedAt),
        of: RecurringPlan = plan,
    ) = isPaidInsteadOf(row(), listOf(of), listOf(period), deletedAt, testZone)

    @Test
    fun `another row paid instead only when every condition holds`() {
        val period = paid(by = "payer").copy(updatedAt = deletedAt)

        assertTrue(isPaidInstead())
        assertFalse(isPaidInstead(period.copy(planId = "gone")))
        assertFalse(isPaidInstead(of = plan.copy(accountId = "bank")))
        assertFalse(isPaidInstead(of = plan.copy(amount = 1)))
        assertFalse(isPaidInstead(period.copy(dueDate = day.minusDays(4))))
        assertFalse(isPaidInstead(period.copy(status = PeriodStatus.SKIPPED)))
        assertFalse(isPaidInstead(period.copy(transactionId = "row")))
        assertFalse(isPaidInstead(period.copy(updatedAt = deletedAt - 1)))
        assertFalse(isPaidInstead(period.copy(rejectedTransactionIds = setOf("row"))))
    }

    private fun bank(
        id: String,
        type: AccountType = AccountType.BANK,
        packageName: String? = "com.example.bank",
    ) = testAccount(id, type = type).copy(bankPackageName = packageName)

    @Test
    fun `an account of the same bank and type asks`() {
        assertEquals(setOf(SameBankAccount("b", "a")), sameBankWarnings(listOf(bank("b")), listOf(bank("a"))))
    }

    @Test
    fun `another type or a null bank does not ask`() {
        val wallet = bank("a", type = AccountType.WALLET)

        assertEquals(emptySet<Any>(), sameBankWarnings(listOf(bank("b")), listOf(wallet)))
        assertEquals(
            emptySet<Any>(),
            sameBankWarnings(listOf(bank("b", packageName = null)), listOf(bank("a", packageName = null))),
        )
    }

    @Test
    fun `two returning accounts of one bank ask once`() {
        assertEquals(setOf(SameBankAccount("a", "b")), sameBankWarnings(listOf(bank("b"), bank("a")), emptyList()))
    }
}
