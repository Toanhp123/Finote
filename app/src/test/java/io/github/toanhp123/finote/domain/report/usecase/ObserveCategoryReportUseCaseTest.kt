package io.github.toanhp123.finote.domain.report.usecase

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class ObserveCategoryReportUseCaseTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val transactions = FakeTransactionRepository()
    private val categories = FakeCategoryRepository()
    private val useCase =
        ObserveCategoryReportUseCase(
            ObserveReportInputUseCase(transactions, FakeAccountRepository(), categories, clock),
            clock,
        )
    private val november = YearMonth.of(2026, 11)

    private fun row(
        category: String,
        amount: Long,
        at: String,
    ): Transaction =
        tx(TransactionType.EXPENSE, amount, at = Instant.parse(at).toEpochMilli())
            .copy(id = "$category-$at", categoryId = category)

    private suspend fun addCategories() {
        categories.add(testCategory(id = "food"))
        categories.add(testCategory(id = "coffee", parentId = "food"))
    }

    @Test
    fun `six months end at the month and leading empty ones are dropped`() =
        runTest {
            addCategories()
            val rows =
                listOf(
                    row("food", 1_000, "2026-05-03T05:00:00Z"),
                    row("food", 2_000, "2026-08-03T05:00:00Z"),
                    row("food", 3_000, "2026-12-03T05:00:00Z"),
                )
            transactions.transactionsFlow.value = rows

            assertEquals(
                (8..11).map { YearMonth.of(2026, it) },
                useCase(november, "food").first().months.map { it.month },
            )

            transactions.transactionsFlow.value = rows + row("food", 4_000, "2026-06-01T05:00:00Z")
            val months = useCase(november, "food").first().months
            assertEquals((6..11).map { YearMonth.of(2026, it) }, months.map { it.month })
            assertEquals(listOf(4_000L, 0L, 2_000L, 0L, 0L, 0L), months.map { it.amount })
        }

    @Test
    fun `a new row updates the rows, the months and the parts together`() =
        runTest {
            addCategories()
            val parentRow = row("food", 100_000, "2026-11-03T05:00:00Z")
            transactions.transactionsFlow.value = listOf(parentRow)

            useCase(november, "food").test {
                val before = awaitItem()
                assertEquals(100_000L, before.rows.total)
                assertEquals(100_000L, before.months.last().amount)
                assertEquals(emptyList<CategoryPart>(), before.parts)

                transactions.transactionsFlow.value = listOf(parentRow, row("coffee", 300_000, "2026-11-04T05:00:00Z"))

                val after = awaitItem()
                assertEquals(400_000L, after.rows.total)
                assertEquals(400_000L, after.months.last().amount)
                assertEquals(listOf(CategoryPart("coffee", 300_000), CategoryPart("food", 100_000)), after.parts)
            }
        }
}
