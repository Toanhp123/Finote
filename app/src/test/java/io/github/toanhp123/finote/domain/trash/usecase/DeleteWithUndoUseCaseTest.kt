package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.trash.model.AccountStart
import io.github.toanhp123.finote.domain.trash.model.DeleteReceipt
import io.github.toanhp123.finote.domain.trash.model.UndoableDelete
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class DeleteWithUndoUseCaseTest {
    private val now = Instant.parse("2026-12-23T08:00:00Z")
    private val day = LocalDate.of(2026, 12, 20)
    private val transactions = FakeTransactionRepository()
    private val accounts = FakeAccountRepository()
    private val categories = FakeCategoryRepository()
    private val recurring = FakeRecurringRepository { transactions.stored.values }
    private val move = testRow(day, id = "move", type = TransactionType.TRANSFER, toAccountId = "bank")
    private val spend = testRow(day, id = "spend").copy(categoryId = "food")

    init {
        accounts.stored["cash"] = testAccount("cash", initialBalance = 500_000).copy(isInitialized = true)
        accounts.stored["bank"] = testAccount("bank", initialBalance = 700_000)
        categories.stored["food"] = testCategory("food")
        transactions.stored["move"] = move
        transactions.stored["spend"] = spend
    }

    private fun useCase(categories: CategoryRepository = this.categories): DeleteWithUndoUseCase {
        val runner = FakeTransactionRunner()
        val delete = DeleteTransactionUseCase(transactions, runner, Clock.fixed(now, ZoneOffset.UTC))
        return DeleteWithUndoUseCase(delete, transactions, accounts, categories, recurring, runner)
    }

    private suspend fun receiptOf(id: String) = checkNotNull((useCase()(id) as Outcome.Ok).value)

    @Test
    fun `the receipt holds the row, its starts and its periods`() =
        runTest {
            val paid = testPeriod(day, status = PeriodStatus.PAID, transactionId = "move")
            recurring.insertPeriods(listOf(paid, testPeriod(day.plusMonths(1))))
            val starts = mapOf("cash" to AccountStart(500_000, true), "bank" to AccountStart(700_000, false))

            val result = useCase()("move")

            val receipt = DeleteReceipt(move, now.toEpochMilli(), starts, listOf(paid))
            assertEquals(Outcome.Ok(UndoableDelete(receipt, category = null)), result)
            assertEquals(now.toEpochMilli(), transactions.stored.getValue("move").deletedAt)
        }

    @Test
    fun `a missing row is NotFound`() =
        runTest {
            assertEquals(Outcome.Err(TransactionError.NotFound), useCase()("ghost"))
            assertEquals(0, transactions.writes)
        }

    @Test
    fun `a row already deleted gives null`() =
        runTest {
            transactions.stored["spend"] = spend.copy(deletedAt = 1L)

            assertEquals(Outcome.Ok(null), useCase()("spend"))
            assertEquals(0, transactions.writes)
        }

    @Test
    fun `a failed category read deletes nothing`() =
        runTest {
            val broken =
                object : CategoryRepository by categories {
                    override suspend fun getCategory(id: String) = throw StorageException(IllegalStateException())
                }

            val result = runCatching { useCase(broken)("spend") }

            assertTrue(result.exceptionOrNull() is StorageException)
            assertNull(transactions.stored.getValue("spend").deletedAt)
        }

    @Test
    fun `a deleted category is left out`() =
        runTest {
            assertEquals(categories.stored["food"], receiptOf("spend").category)

            transactions.stored["spend"] = spend
            categories.stored["food"] = testCategory("food").copy(deletedAt = 1L)

            assertNull(receiptOf("spend").category)
        }

    @Test
    fun `the texts hold no data`() =
        runTest {
            val undoable = receiptOf("spend")

            assertEquals("UndoableDelete", undoable.toString())
            assertEquals("DeleteReceipt", undoable.receipt.toString())
            assertEquals(
                "AccountStart",
                undoable.receipt.starts
                    .getValue("cash")
                    .toString(),
            )
        }
}
