package io.github.toanhp123.finote.domain.networth.usecase

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.model.MonthlyBalance
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ObserveNetWorthUseCaseTest {
    private val now = YearMonth.of(2026, 11)
    private val accounts = FakeAccountRepository()
    private val useCase = ObserveNetWorthUseCase(accounts)

    private fun row(
        accountId: String,
        month: String,
        closing: Long,
    ) = MonthlyBalance(
        accountId = accountId,
        monthYear = month,
        openingBalance = 0,
        closingBalance = closing,
        totalIncome = 0,
        totalExpense = 0,
        totalTransferIn = 0,
        totalTransferOut = 0,
    )

    @Test
    fun `emits the calculator series`() =
        runTest {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.stored["b"] = testAccount(id = "b", initialBalance = 0)
            accounts.setBalanceSnapshots(
                listOf(row("a", "2026-10", 100), row("b", "2026-10", 50), row("a", "2026-11", 120)),
            )
            useCase(now).test {
                val series = awaitItem()
                assertEquals(listOf(YearMonth.of(2026, 10), now), series.map { it.month })
                assertEquals(listOf(150L, 170L), series.map { it.total })
                assertEquals(listOf(null, 20L), series.map { it.change })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `excluding an account re-emits without it in every month`() =
        runTest {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.stored["b"] = testAccount(id = "b", initialBalance = 0)
            accounts.setBalanceSnapshots(
                listOf(row("a", "2026-10", 100), row("b", "2026-10", 50), row("a", "2026-11", 120)),
            )
            useCase(now).test {
                assertEquals(listOf(150L, 170L), awaitItem().map { it.total })
                accounts.stored["b"] = accounts.stored.getValue("b").copy(isExcludedFromNetWorth = true)
                accounts.notifyChanged()
                assertEquals(listOf(100L, 120L), awaitItem().map { it.total })
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `storage error reaches the collector as StorageException`() =
        runTest {
            accounts.observeFailure = StorageException(IllegalStateException("disk"))
            useCase(now).test {
                assertTrue(awaitError() is StorageException)
            }
        }

    @Test
    fun `change notice without a data change emits nothing`() =
        runTest {
            accounts.stored["a"] = testAccount(id = "a", initialBalance = 0)
            accounts.setBalanceSnapshots(listOf(row("a", "2026-10", 100)))
            useCase(now).test {
                awaitItem()
                accounts.notifyChanged()
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }
}
