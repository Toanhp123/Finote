package io.github.toanhp123.finote.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.toanhp123.finote.data.account.repository.AccountRepositoryImpl
import io.github.toanhp123.finote.data.database.InMemoryDatabaseRule
import io.github.toanhp123.finote.data.database.RoomTransactionRunner
import io.github.toanhp123.finote.data.database.account
import io.github.toanhp123.finote.data.notification.notificationLogEntity
import io.github.toanhp123.finote.data.notification.parserRuleEntity
import io.github.toanhp123.finote.data.notification.repository.NotificationSettlementRepositoryImpl
import io.github.toanhp123.finote.data.recurring.repository.RecurringRepositoryImpl
import io.github.toanhp123.finote.data.tag.repository.TagRepositoryImpl
import io.github.toanhp123.finote.data.transaction.repository.TransactionRepositoryImpl
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeBalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.repository.NotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.repository.NotificationSettlementRepository
import io.github.toanhp123.finote.domain.notification.repository.RuleUpgradeRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationCaptureRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeNotificationSettlementRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeRuleUpgradeRepository
import io.github.toanhp123.finote.domain.notification.usecase.FakeSettleScheduler
import io.github.toanhp123.finote.domain.notification.usecase.ReparseAfterRuleUpgradeUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseFailedLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SettlePendingLogsUseCase
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.FakeRecurringScheduler
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.WriteDuePeriodUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.AddTransactionUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettleWorkerTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)

    @get:Rule
    val dbRule = InMemoryDatabaseRule(clock = clock)

    private suspend fun run(
        repo: NotificationSettlementRepository,
        capture: NotificationCaptureRepository = FakeNotificationCaptureRepository(),
        upgrades: RuleUpgradeRepository = FakeRuleUpgradeRepository(),
        cutoffs: BalanceCutoffRepository = FakeBalanceCutoffRepository(),
        sync: SyncRecurringUseCase = testSync(clock),
    ): ListenableWorker.Result {
        val refresh = RefreshBalancesUseCase(FakeAccountRepository(), cutoffs, clock)
        val useCase = SettlePendingLogsUseCase(repo, FakeTransactionRunner(), clock)
        val reparse = ReparseFailedLogsUseCase(capture, UnconfinedTestDispatcher(), FakeSettleScheduler())
        val reparseAfterUpgrade = ReparseAfterRuleUpgradeUseCase(upgrades, reparse)
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker =
                    SettleWorker(appContext, workerParameters, refresh, reparseAfterUpgrade, useCase, sync)
            }
        return TestListenableWorkerBuilder<SettleWorker>(ApplicationProvider.getApplicationContext())
            .setWorkerFactory(factory)
            .build()
            .doWork()
    }

    private fun pendingLog() =
        NotificationLog(
            id = "a",
            packageName = "com.bank.app",
            channelId = null,
            title = "",
            content = "",
            contentHash = "hash-a",
            postTime = clock.millis(),
            receivedAt = 2_000L,
            status = NotificationStatus.PENDING,
            failureReason = null,
        )

    @Test
    fun `retries while logs wait`() =
        runTest {
            // Posted just now, so it is not due yet and stays PENDING.
            val repo = FakeNotificationSettlementRepository(mutableListOf(pendingLog()))

            assertEquals(ListenableWorker.Result.retry(), run(repo))
        }

    @Test
    fun `retries when settle throws`() =
        runTest {
            val failing =
                object : NotificationSettlementRepository by FakeNotificationSettlementRepository() {
                    override suspend fun getPendingLogs(): List<NotificationLog> = error("boom")
                }

            assertEquals(ListenableWorker.Result.retry(), run(failing))
        }

    private fun recordingSettlement(calls: MutableList<String>) =
        object : NotificationSettlementRepository by FakeNotificationSettlementRepository() {
            override suspend fun getPendingLogs(): List<NotificationLog> {
                calls += "settle"
                return emptyList()
            }
        }

    private fun cutoffsThat(read: () -> Unit) =
        object : BalanceCutoffRepository by FakeBalanceCutoffRepository() {
            override suspend fun getCutoff(): Long? {
                read()
                return null
            }
        }

    @Test
    fun `refreshes balances before it settles`() =
        runTest {
            val calls = mutableListOf<String>()

            run(recordingSettlement(calls), cutoffs = cutoffsThat { calls += "refresh" })

            assertEquals(listOf("refresh", "settle", "settle"), calls)
        }

    @Test
    fun `a refresh failure still settles`() =
        runTest {
            val calls = mutableListOf<String>()
            val failing = cutoffsThat { throw StorageException(IllegalStateException("disk")) }

            val result = run(recordingSettlement(calls), cutoffs = failing)

            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf("settle", "settle"), calls)
        }

    @Test
    fun `a cancelled refresh is rethrown and does not settle`() =
        runTest {
            val calls = mutableListOf<String>()
            val cancelled = cutoffsThat { throw CancellationException("stopped") }

            val failure = runCatching { run(recordingSettlement(calls), cutoffs = cancelled) }.exceptionOrNull()

            assertTrue("$failure", failure is CancellationException)
            assertEquals(emptyList<String>(), calls)
        }

    @Test
    fun `settle worker reparses before it settles`() =
        runTest {
            val calls = mutableListOf<String>()
            val capture =
                object : NotificationCaptureRepository by FakeNotificationCaptureRepository() {
                    override suspend fun getReparseLogs(packages: Set<String>): List<NotificationLog> {
                        calls += "reparse"
                        return emptyList()
                    }
                }

            run(recordingSettlement(calls), capture, FakeRuleUpgradeRepository(setOf("com.bank.app")))

            assertEquals(listOf("reparse", "settle", "settle"), calls)
        }

    @Test
    fun `reparse failure still settles`() =
        runTest {
            val calls = mutableListOf<String>()
            val failing =
                object : NotificationCaptureRepository by FakeNotificationCaptureRepository() {
                    override suspend fun getReparseLogs(packages: Set<String>): List<NotificationLog> = error("boom")
                }

            val result = run(recordingSettlement(calls), failing, FakeRuleUpgradeRepository(setOf("com.bank.app")))

            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf("settle", "settle"), calls)
        }

    @Test
    fun `a cancelled reparse stops the worker before it settles`() =
        runTest {
            val calls = mutableListOf<String>()
            val cancelled =
                object : NotificationCaptureRepository by FakeNotificationCaptureRepository() {
                    override suspend fun getReparseLogs(packages: Set<String>): List<NotificationLog> =
                        throw CancellationException("stopped")
                }

            val failure =
                runCatching {
                    run(recordingSettlement(calls), cancelled, FakeRuleUpgradeRepository(setOf("com.bank.app")))
                }.exceptionOrNull()

            assertTrue("$failure", failure is CancellationException)
            assertEquals(emptyList<String>(), calls)
        }

    @Test
    fun `succeeds when none wait`() =
        runTest {
            assertEquals(ListenableWorker.Result.success(), run(FakeNotificationSettlementRepository()))
        }

    @Test
    fun `a settled notification pays its period`() =
        runTest {
            val db = dbRule.db
            val tx = RoomTransactionRunner(db)
            val accounts = AccountRepositoryImpl(db, clock)
            val recurring = RecurringRepositoryImpl(db)
            val add = AddTransactionUseCase(TransactionRepositoryImpl(db, clock), TagRepositoryImpl(db), tx, clock)
            val sync =
                SyncRecurringUseCase(
                    recurring,
                    accounts,
                    WriteDuePeriodUseCase(recurring, accounts, add, tx, clock),
                    FakeRecurringNotifier(),
                    FakeRecurringScheduler(),
                    tx,
                    clock,
                )
            db.accountDao().insert(account(id = "bank", bankPackageName = "com.test.bank"))
            db.parserRuleDao().insert(parserRuleEntity(id = "rule"))
            val log =
                notificationLogEntity().copy(
                    matchedRuleId = "rule",
                    parsedAmount = 1_000_000L,
                    parsedType = TransactionType.EXPENSE.name,
                    postTime = clock.millis() - 60_000,
                )
            db.notificationLogDao().insert(log)
            recurring.insertPlan(testPlan(accountId = "bank", start = LocalDate.of(2026, 11, 3)))

            val result = run(NotificationSettlementRepositoryImpl(db, clock), sync = sync)

            assertEquals(ListenableWorker.Result.success(), result)
            val row = db.transactionDao().getActiveByAccount("bank").single()
            val period = recurring.getPeriods("plan").single()
            assertEquals(PeriodStatus.PAID, period.status)
            assertEquals(row.id, period.transactionId)
        }

    private fun syncThatThrows(error: Throwable) =
        testSync(
            clock,
            object : RecurringRepository by FakeRecurringRepository() {
                override suspend fun getLostPeriods(): List<LostPeriod> = throw error
            },
        )

    private fun syncThat(onRun: () -> Unit) =
        testSync(
            clock,
            object : RecurringRepository by FakeRecurringRepository() {
                override suspend fun getLostPeriods(): List<LostPeriod> {
                    onRun()
                    return emptyList()
                }
            },
        )

    @Test
    fun `a log captured during the sync is not left behind`() =
        runTest {
            val logs = mutableListOf<NotificationLog>()
            val captured = syncThat { logs += pendingLog() }

            val result = run(FakeNotificationSettlementRepository(logs), sync = captured)

            assertEquals(ListenableWorker.Result.retry(), result)
        }

    @Test
    fun `retries when the settle after the sync throws`() =
        runTest {
            var isSynced = false
            val failing =
                object : NotificationSettlementRepository by FakeNotificationSettlementRepository() {
                    override suspend fun getPendingLogs(): List<NotificationLog> {
                        check(!isSynced) { "boom" }
                        return emptyList()
                    }
                }

            assertEquals(ListenableWorker.Result.retry(), run(failing, sync = syncThat { isSynced = true }))
        }

    @Test
    fun `a failing sync does not change the result`() =
        runTest {
            val failing = syncThatThrows(IllegalStateException("boom"))
            val waiting = FakeNotificationSettlementRepository(mutableListOf(pendingLog()))

            assertEquals(ListenableWorker.Result.success(), run(FakeNotificationSettlementRepository(), sync = failing))
            assertEquals(ListenableWorker.Result.retry(), run(waiting, sync = failing))
        }

    @Test
    fun `a cancelled sync is rethrown`() =
        runTest {
            val cancelled = syncThatThrows(CancellationException("stopped"))

            val failure =
                runCatching { run(FakeNotificationSettlementRepository(), sync = cancelled) }.exceptionOrNull()

            assertTrue("$failure", failure is CancellationException)
        }

    @Test
    fun `the settle pass never asks`() =
        runTest {
            val accounts = FakeAccountRepository().apply { add(testAccount(id = "cash")) }
            val recurring = FakeRecurringRepository()
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 11, 3)))
            val notifier = FakeRecurringNotifier()

            run(FakeNotificationSettlementRepository(), sync = testSync(clock, recurring, accounts, notifier))

            // Due today on an untracked account: the daily pass would send the question instead.
            assertEquals(listOf(ReminderKind.UPCOMING), notifier.sent.map { it.kind })
        }
}
