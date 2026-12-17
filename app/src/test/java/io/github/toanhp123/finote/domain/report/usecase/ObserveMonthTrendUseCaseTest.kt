package io.github.toanhp123.finote.domain.report.usecase

import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class ObserveMonthTrendUseCaseTest {
    private val vn = ZoneId.of("Asia/Ho_Chi_Minh")
    private val clock = Clock.fixed(Instant.parse("2026-11-15T05:00:00Z"), vn)
    private val transactions = FakeTransactionRepository()
    private val input =
        ObserveReportInputUseCase(transactions, FakeAccountRepository(), FakeCategoryRepository(), clock)
    private val useCase = ObserveMonthTrendUseCase(input, clock)
    private val november = YearMonth.of(2026, 11)

    private fun row(
        id: String,
        type: TransactionType,
        amount: Long,
        at: String,
    ): Transaction = tx(type, amount, at = Instant.parse(at).toEpochMilli()).copy(id = id)

    @Test
    fun `the viewed month equals the month report`() =
        runTest {
            transactions.transactionsFlow.value =
                listOf(
                    row("oct", TransactionType.EXPENSE, 40_000, "2026-10-03T05:00:00Z"),
                    row("nov-out", TransactionType.EXPENSE, 10_000, "2026-11-03T05:00:00Z"),
                    row("nov-in", TransactionType.INCOME, 70_000, "2026-11-04T05:00:00Z"),
                )
            val report = ObserveMonthReportUseCase(input, clock)(november).first()
            val last = useCase(november).first().last()
            assertEquals(november, last.month)
            assertEquals(report.income, last.income)
            assertEquals(report.expense, last.expense)
            assertEquals(report.net, last.net)
            assertEquals(70_000L, last.income)
            assertEquals(10_000L, last.expense)
        }

    @Test
    fun `leading empty months dropped, inner ones kept`() =
        runTest {
            transactions.transactionsFlow.value =
                listOf(
                    row("aug", TransactionType.EXPENSE, 1_000, "2026-08-03T05:00:00Z"),
                    row("nov", TransactionType.EXPENSE, 2_000, "2026-11-03T05:00:00Z"),
                )
            val columns = useCase(november).first()
            assertEquals(
                listOf(8, 9, 10, 11).map { YearMonth.of(2026, it) },
                columns.map { it.month },
            )
            assertEquals(listOf(true, false, false, true), columns.map { it.hasRows })
        }

    @Test
    fun `no rows gives an empty list`() =
        runTest {
            assertTrue(useCase(november).first().isEmpty())
        }

    @Test
    fun `toString hides amounts`() {
        val text = TrendColumn(november, income = 123_456, expense = 654_321, hasRows = true).toString()
        assertEquals("TrendColumn(month=2026-11)", text)
        assertFalse(text.contains("123456"))
    }
}
