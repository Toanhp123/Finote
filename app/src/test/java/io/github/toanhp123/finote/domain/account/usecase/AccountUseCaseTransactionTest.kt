package io.github.toanhp123.finote.domain.account.usecase

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.data.account.repository.AccountMergeRepositoryImpl
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.database.transaction
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.error.MergeRejection
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The account use cases on the real Room runner: the check and the write share one transaction. */
@RunWith(AndroidJUnit4::class)
class AccountUseCaseTransactionTest {
    @get:Rule
    val dbRule = InMemoryDatabaseRule()

    private val clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)
    private val accounts get() = dbRule.db.accountDao()
    private val transactions get() = dbRule.db.transactionDao()
    private val repo by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    private val mergeRepo by lazy { AccountMergeRepositoryImpl(dbRule.db, clock) }
    private val runner by lazy { RoomTransactionRunner(dbRule.db) }
    private val plans by lazy { RecurringRepositoryImpl(dbRule.db) }

    @Test
    fun `merge across banks returns MergeRejected(DIFFERENT_BANK) and moves nothing`() =
        runTest {
            accounts.insert(account(id = "src", bankPackageName = "bank.one"))
            accounts.insert(account(id = "dst", bankPackageName = "bank.two"))
            transactions.insert(transaction(id = "tx-1", accountId = "src"))
            val before = checkNotNull(accounts.getById("src"))

            val result = MergeAccountsUseCase(repo, mergeRepo, runner, clock)("src", "dst")

            assertEquals(Outcome.Err(AccountError.MergeRejected(MergeRejection.DIFFERENT_BANK)), result)
            assertEquals(before, accounts.getById("src"))
            assertEquals("src", transactions.getById("tx-1")?.accountId)
        }

    @Test
    fun `merge that overflows the balance returns AmountOverflow and changes nothing`() =
        runTest {
            accounts.insert(account(id = "src", bankPackageName = "bank.one"))
            accounts.insert(account(id = "dst", currentBalance = Long.MAX_VALUE - 10L, bankPackageName = "bank.one"))
            // The rebuild of the merged account overflows, after the row has moved.
            val income = transaction(id = "tx-1", accountId = "src", type = TransactionType.INCOME)
            transactions.insert(income)
            val plan = testPlan(accountId = "src")
            plans.insertPlan(plan)
            val source = accounts.getById("src")
            val target = accounts.getById("dst")

            val result = MergeAccountsUseCase(repo, mergeRepo, runner, clock)("src", "dst")

            assertEquals(Outcome.Err(AccountError.AmountOverflow), result)
            assertEquals(source, accounts.getById("src"))
            assertEquals(target, accounts.getById("dst"))
            assertEquals(income, transactions.getById("tx-1"))
            assertEquals(plan, plans.getPlan("plan"))
        }

    @Test
    fun `delete with a live transaction returns HasTransactions`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            transactions.insert(transaction(id = "tx-1", accountId = "acc-1"))

            val result = DeleteAccountUseCase(repo, runner, clock)("acc-1")

            assertEquals(Outcome.Err(AccountError.HasTransactions), result)
            assertNull(accounts.getById("acc-1")?.deletedAt)
        }

    @Test
    fun `deleting an account with a plan is refused`() =
        runTest {
            accounts.insert(account(id = "from"))
            accounts.insert(account(id = "to"))
            // Paused plans count too.
            plans.insertPlan(
                testPlan(type = TransactionType.TRANSFER, accountId = "from", toAccountId = "to", isActive = false),
            )
            val delete = DeleteAccountUseCase(repo, runner, clock)

            assertEquals(Outcome.Err(AccountError.HasRecurringPlans), delete("from"))
            assertEquals(Outcome.Err(AccountError.HasRecurringPlans), delete("to"))
            assertNull(accounts.getById("from")?.deletedAt)
            assertNull(accounts.getById("to")?.deletedAt)
        }

    @Test
    fun `a merge with a transfer plan between the two is refused and moves nothing`() =
        runTest {
            accounts.insert(account(id = "src", bankPackageName = "bank.one"))
            accounts.insert(account(id = "dst", bankPackageName = "bank.one"))
            transactions.insert(transaction(id = "tx-1", accountId = "src"))
            val plan = testPlan(type = TransactionType.TRANSFER, accountId = "dst", toAccountId = "src")
            plans.insertPlan(plan)

            val result = MergeAccountsUseCase(repo, mergeRepo, runner, clock)("src", "dst")

            assertEquals(Outcome.Err(AccountError.MergeRejected(MergeRejection.HAS_RECURRING_PLAN)), result)
            assertEquals("src", transactions.getById("tx-1")?.accountId)
            assertEquals(plan, plans.getPlan("plan"))
        }

    @Test
    fun `archive reads the account list inside the transaction`() =
        runTest {
            accounts.insert(account(id = "acc-1"))
            accounts.insert(account(id = "acc-2"))

            val first = ArchiveAccountUseCase(repo, runner, clock)("acc-1", archived = true)
            val last = ArchiveAccountUseCase(repo, runner, clock)("acc-2", archived = true)

            assertEquals(Outcome.Ok(Unit), first)
            assertEquals(Outcome.Err(AccountError.LastUsableAccount), last)
            assertEquals(true, accounts.getById("acc-1")?.isArchived)
            assertEquals(false, accounts.getById("acc-2")?.isArchived)
        }
}
