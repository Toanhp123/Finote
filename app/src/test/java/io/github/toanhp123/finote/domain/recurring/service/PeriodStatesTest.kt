package io.github.toanhp123.finote.domain.recurring.service

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PeriodStatesTest {
    private val due = LocalDate.parse("2027-01-01")
    private val cash = testAccount(id = "cash")
    private val wallet = testAccount(id = "wallet")
    private val bank = testAccount(id = "bank").copy(bankPackageName = "com.example.bank")
    private val accounts = listOf(cash, wallet, bank).associateBy { it.id }
    private val automatic = testPlan(start = due, shouldAutoCreate = true)
    private val period = testPeriod(due)

    private fun transfer(
        from: String,
        to: String,
    ) = automatic.copy(type = TransactionType.TRANSFER, accountId = from, toAccountId = to)

    @Test
    fun `tracked by source, by destination, and neither`() {
        assertEquals(true, transfer("bank", "cash").isTracked(accounts))
        assertEquals(true, transfer("cash", "bank").isTracked(accounts))
        assertEquals(false, transfer("cash", "wallet").isTracked(accounts))
    }

    @Test
    fun `an archived, ignored, deleted or missing account makes a plan unusable`() {
        val broken =
            listOf(
                wallet.copy(isArchived = true),
                wallet.copy(isIgnored = true),
                wallet.copy(deletedAt = 2L),
                null,
            )

        assertEquals(true, transfer("cash", "wallet").isUsable(accounts))
        broken.forEach { account ->
            val changed = if (account == null) accounts - "wallet" else accounts + ("wallet" to account)

            assertEquals(false, transfer("cash", "wallet").isUsable(changed))
            assertEquals(false, willWrite(transfer("cash", "wallet"), period, changed))
        }
    }

    @Test
    fun `an unusable account asks nothing`() {
        val ignored = accounts + ("cash" to cash.copy(isIgnored = true))

        assertNull(questionDate(automatic.copy(shouldAutoCreate = false), period, ignored))
    }

    @Test
    fun `an automatic plan on an untracked account is written, not asked`() {
        assertEquals(true, willWrite(automatic, period, accounts))
        assertNull(questionDate(automatic, period, accounts))
    }

    @Test
    fun `an automatic plan on a linked account is a question`() {
        val plan = automatic.copy(accountId = "bank")

        assertEquals(false, willWrite(plan, period, accounts))
        assertEquals(due.plusDays(4), questionDate(plan, period, accounts))
    }

    @Test
    fun `an untracked ask-first plan asks on the due date`() {
        val plan = automatic.copy(shouldAutoCreate = false)

        assertEquals(false, willWrite(plan, period, accounts))
        assertEquals(due, questionDate(plan, period, accounts))
    }

    @Test
    fun `a period before autoWriteFrom is a question`() {
        val plan = automatic.copy(autoWriteFrom = due.plusDays(1))

        assertEquals(due, questionDate(plan, period, accounts))
        assertNull(questionDate(plan, testPeriod(due.plusDays(1)), accounts))
    }

    @Test
    fun `a write-blocked period is a question`() {
        assertEquals(due, questionDate(automatic, period.copy(isWriteBlocked = true), accounts))
    }

    @Test
    fun `a paused plan asks`() {
        assertEquals(due, questionDate(automatic.copy(isActive = false), period, accounts))
    }

    @Test
    fun `record waits on a tracked account`() {
        val plan = automatic.copy(accountId = "bank")

        assertEquals(false, canRecord(plan, period, accounts, due.plusDays(3)))
        assertEquals(true, canRecord(plan, period, accounts, due.plusDays(4)))
        assertEquals(true, canRecord(automatic, period, accounts, due.minusDays(1)))
    }

    @Test
    fun `a daily plan on a tracked account asks the next day`() {
        val daily = testPlan(accountId = "bank", frequency = RecurrenceFrequency.DAILY, start = due)

        assertEquals(due.plusDays(1), questionDate(daily, period, accounts))
        assertEquals(false, canRecord(daily, period, accounts, due))
        assertEquals(true, canRecord(daily, period, accounts, due.plusDays(1)))
    }
}
