package io.github.toanhp123.finote.data.database

import io.github.toanhp123.finote.data.account.mapper.toDomain
import io.github.toanhp123.finote.data.recurring.mapper.toEntity
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class MoneyToStringTest {
    private val accountRow =
        account(name = "N-SECRET", currentBalance = 987_654L, bankPackageName = "pkg")
    private val transactionRow = transaction(postBalance = 123_456L)

    @Test
    fun `accounts hide balances and name`() {
        assertEquals("AccountEntity(id=acc-1, type=BANK)", accountRow.toString())
        assertEquals("Account(id=acc-1, type=BANK)", accountRow.toDomain().toString())
        assertNoMoney(accountRow.toString(), accountRow.toDomain().toString())
    }

    @Test
    fun `transactions hide amount, fee, balance, merchant and note`() {
        assertEquals("TransactionEntity(id=tx-1, type=EXPENSE, source=MANUAL)", transactionRow.toString())
        assertEquals("Transaction(id=tx-1, type=EXPENSE, source=MANUAL)", transactionRow.toDomain().toString())
        assertNoMoney(transactionRow.toString(), transactionRow.toDomain().toString())
    }

    @Test
    fun `balance records hide amounts`() {
        val monthly = MonthlyBalance("acc-1", "2026-11", 1_000_000L, 1_150_000L, 500_000L, 300_000L, 100_000L, 150_000L)

        assertEquals("AccountBalanceSnapshotEntity(accountId=acc-1, monthYear=2026-11)", snapshot().toString())
        assertEquals("MonthlyBalance(accountId=acc-1, monthYear=2026-11)", monthly.toString())
    }

    @Test
    fun `recurring plans hide name, amount and merchant`() {
        val plan = testPlan(name = "N-SECRET", amount = 987_654L, merchantName = "Test merchant")
        val tail = "type=EXPENSE, accountId=cash, startDate=2027-01-01, nextDueDate=2027-01-01)"

        assertEquals("RecurringPlanEntity(id=plan, $tail", plan.toEntity().toString())
        assertEquals("RecurringPlan(id=plan, $tail", plan.toString())
        assertNoMoney(plan.toEntity().toString(), plan.toString())
    }

    @Test
    fun `recurring periods name only ids, date and status`() {
        val period = testPeriod(dueDate = LocalDate.of(2027, 1, 1))
        val fields = "(id=plan-2027-01-01, planId=plan, dueDate=2027-01-01, status=OPEN)"

        assertEquals("RecurringPeriodEntity$fields", period.toEntity().toString())
        assertEquals("RecurringPeriod$fields", period.toString())
    }

    private fun assertNoMoney(vararg texts: String) {
        val secrets = listOf("SECRET", "987654", "123456", "150000", "1100", "Test merchant", "Test note")
        texts.forEach { text -> secrets.forEach { assertFalse("leaks $it: $text", text.contains(it)) } }
    }
}
