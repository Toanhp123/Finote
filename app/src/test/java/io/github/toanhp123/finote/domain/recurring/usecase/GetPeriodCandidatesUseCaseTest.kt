package io.github.toanhp123.finote.domain.recurring.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.CONVERT
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.LINK
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction.NOTE
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus.PAID
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class GetPeriodCandidatesUseCaseTest : RecurringAnswerTest() {
    private suspend fun listed(periodId: String) =
        GetPeriodCandidatesUseCase(repository, accounts, clock)
            .invoke(periodId)
            .map { it.transaction.id to it.action }

    @Test
    fun `rows of an open period, nearest amount first`() =
        runTest {
            insert(testPlan(start = today))
            val period = testPeriod(today)
            insert(period)
            ledger.add(testRow(dec(2), id = "far", amount = 2_000_000))
            ledger.add(testRow(dec(3), id = "near", amount = 1_100_000))

            assertEquals(listOf("near" to LINK, "far" to LINK), listed(period.id))

            repository.updatePeriod(period.copy(status = PAID))
            assertEquals(emptyList<Any>(), listed(period.id))
            assertEquals(emptyList<Any>(), listed("missing"))
        }

    @Test
    fun `an expense is only a note once the destination was corrected after it`() =
        runTest {
            insert(testPlan(type = TransactionType.TRANSFER, accountId = "bank", toAccountId = "cash", start = today))
            val period = testPeriod(today)
            insert(period)
            ledger.add(testRow(dec(9), accountId = "bank"))
            ledger.add(testRow(dec(8), id = "before", type = TransactionType.ADJUSTMENT, amount = 5))

            assertEquals(listOf("row" to CONVERT), listed(period.id))

            ledger.add(testRow(dec(10), id = "after", type = TransactionType.ADJUSTMENT, amount = 5))

            assertEquals(listOf("row" to NOTE), listed(period.id))
        }

    @Test
    fun `an expense into a tracked account is only a note`() =
        runTest {
            insert(testPlan(type = TransactionType.TRANSFER, toAccountId = "bank", start = today))
            val period = testPeriod(today)
            insert(period)
            ledger.add(testRow(dec(9)))

            assertEquals(listOf("row" to NOTE), listed(period.id))
        }

    @Test
    fun `a row of the period after next is not listed while the next one is open`() =
        runTest {
            insert(testPlan(frequency = RecurrenceFrequency.WEEKLY, start = dec(1)))
            ledger.add(testRow(dec(5)))
            val first = testPeriod(dec(1))
            insert(first, testPeriod(dec(8)), testPeriod(dec(15), status = PAID, transactionId = "row"))

            assertEquals(emptyList<Any>(), listed(first.id))
        }

    @Test
    fun `the other half counts from 34 days away on either side`() =
        runTest {
            val transfer = TransactionType.TRANSFER
            insert(testPlan(type = transfer, accountId = "bank", toAccountId = "cash", start = today))
            val period = testPeriod(today)
            insert(period)
            ledger.add(testRow(nov(9), accountId = "bank"))
            ledger.add(testRow(nov(6), id = "income", type = TransactionType.INCOME))

            assertEquals(listOf("row" to NOTE), listed(period.id))

            val late = LocalDate.of(2027, 1, 13)
            ledger.softDelete("income", clock.millis())
            ledger.add(testRow(late, id = "late", type = TransactionType.INCOME))

            assertEquals(listOf("row" to NOTE), listed(period.id))
        }
}
