package io.github.toanhp123.finote.domain.recurring.usecase

import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.common.TransactionRunner
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testZone
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UpdateTransactionUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import java.time.Instant
import java.time.LocalDate

/** The database, clock and helpers the answer use cases share: today is 2026-12-10, 15:00. */
open class RecurringAnswerTest {
    protected companion object {
        const val START_BALANCE = 10_000_000L
    }

    protected val today = dec(10)
    protected val clock = MutableClock(afternoon(today), testZone)

    @get:Rule
    val dbRule = InMemoryDatabaseRule(clock = clock)

    protected val repository by lazy { RecurringRepositoryImpl(dbRule.db) }
    protected val accounts by lazy { AccountRepositoryImpl(dbRule.db, clock) }
    protected val ledger by lazy { TransactionRepositoryImpl(dbRule.db, clock) }
    protected val tags by lazy { TagRepositoryImpl(dbRule.db) }
    protected val tx by lazy { RoomTransactionRunner(dbRule.db) }
    protected val addTransaction by lazy { AddTransactionUseCase(ledger, tags, tx, clock) }
    protected val updateTransaction by lazy { UpdateTransactionUseCase(ledger, tags, tx, clock) }
    protected val notifier = FakeRecurringNotifier()
    protected val scheduler = FakeRecurringScheduler()

    protected fun sync(repo: RecurringRepository = repository) =
        SyncRecurringUseCase(
            repo,
            accounts,
            WriteDuePeriodUseCase(repo, accounts, addTransaction, tx, clock),
            notifier,
            scheduler,
            tx,
            clock,
        )

    /** A repository for a sync that fails at its first read. */
    protected fun failingWith(failure: Throwable): RecurringRepository =
        object : RecurringRepository by repository {
            override suspend fun getPlans(): List<RecurringPlan> = throw failure
        }

    /** A runner whose write starts only after [other] has committed, as when two answers race. */
    protected fun after(other: suspend () -> Unit): TransactionRunner =
        object : TransactionRunner {
            override suspend fun <T, E> write(block: suspend () -> Outcome<T, E>): Outcome<T, E> {
                other()
                return tx.write(block)
            }
        }

    @Before
    fun insertAccounts() =
        runTest {
            dbRule.db.accountDao().insert(account(id = "cash", currentBalance = START_BALANCE))
            dbRule.db.accountDao().insert(
                account(id = "bank", currentBalance = START_BALANCE, bankPackageName = "fake.bank"),
            )
            dbRule.db.accountDao().insert(account(id = "old").copy(isArchived = true))
        }

    protected fun dec(day: Int): LocalDate = LocalDate.of(2026, 12, day)

    protected fun nov(day: Int): LocalDate = LocalDate.of(2026, 11, day)

    // 15:00 local, so that noon of the same day is already past.
    protected fun afternoon(date: LocalDate): Instant = date.atTime(15, 0).atZone(testZone).toInstant()

    protected fun noon(date: LocalDate): Long =
        date
            .atTime(12, 0)
            .atZone(testZone)
            .toInstant()
            .toEpochMilli()

    /** The test adds the periods by hand, so the plan is moved past them: the sync opens none of its own. */
    protected suspend fun insert(plan: RecurringPlan) =
        repository.insertPlan(plan.copy(nextDueDate = LocalDate.of(2027, 6, 1)))

    protected suspend fun insert(vararg periods: RecurringPeriod) = repository.insertPeriods(periods.toList())

    protected suspend fun reload(period: RecurringPeriod): RecurringPeriod? = repository.getPeriod(period.id)

    protected suspend fun rows(accountId: String = "cash"): List<Transaction> =
        dbRule.db
            .transactionDao()
            .getActiveByAccount(accountId)
            .map { it.toDomain() }
            .sortedBy { it.timestamp }

    protected suspend fun balance(accountId: String = "cash") = accounts.getAccount(accountId)?.currentBalance

    protected suspend fun insertPendingLog() =
        dbRule.execSql(
            "INSERT INTO notification_logs (id, packageName, title, content, contentHash, postTime, " +
                "receivedAt, status) VALUES ('log', 'fake.bank', 'Fake', 'fake', 'hash', 1, 1, 'PENDING')",
        )

    protected fun ok(): Outcome<Unit, RecurringError> = Outcome.Ok(Unit)

    protected fun err(error: RecurringError): Outcome<Unit, RecurringError> = Outcome.Err(error)
}
