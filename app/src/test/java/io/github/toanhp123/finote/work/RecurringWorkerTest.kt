package io.github.toanhp123.finote.work

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeBalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringNotifier
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.ReminderKind
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.recurring.testPlan
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RecurringWorkerTest {
    private val clock = MutableClock(at("2026-12-10T12:00:00"), ZoneOffset.UTC)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var scheduler: WorkRecurringScheduler
    private lateinit var workManager: WorkManager
    private lateinit var newWorker: (Context, WorkerParameters) -> ListenableWorker
    private val accounts = FakeAccountRepository()
    private val recurring = FakeRecurringRepository()
    private val notifier = FakeRecurringNotifier()
    private val calls = mutableListOf<String>()

    @Before
    fun setUpWorkManager() {
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = newWorker(appContext, workerParameters)
            }
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(factory)
                .setClock { clock.millis() }
                .build(),
        )
        workManager = WorkManager.getInstance(context)
        scheduler = WorkRecurringScheduler(context, clock)
    }

    @Before
    fun dueToday() =
        runTest {
            accounts.add(testAccount(id = "cash"))
            recurring.insertPlan(testPlan(start = LocalDate.of(2026, 12, 10)))
        }

    private fun repository(onSync: () -> Unit = {}): RecurringRepository =
        object : RecurringRepository by recurring {
            override suspend fun getLostPeriods(): List<LostPeriod> {
                calls += "sync"
                onSync()
                return recurring.getLostPeriods()
            }
        }

    private fun cutoffs(onRead: () -> Unit = {}): BalanceCutoffRepository =
        object : BalanceCutoffRepository by FakeBalanceCutoffRepository() {
            override suspend fun getCutoff(): Long? {
                calls += "refresh"
                onRead()
                return null
            }
        }

    private fun useWorker(
        cutoffs: BalanceCutoffRepository = cutoffs(),
        repository: RecurringRepository = repository(),
    ) {
        val refresh = RefreshBalancesUseCase(accounts, cutoffs, clock)
        val sync = testSync(clock, repository, accounts, notifier, scheduler)
        newWorker = { appContext, params -> RecurringWorker(appContext, params, refresh, sync, scheduler) }
    }

    private suspend fun run(
        cutoffs: BalanceCutoffRepository = cutoffs(),
        repository: RecurringRepository = repository(),
    ): ListenableWorker.Result {
        useWorker(cutoffs, repository)
        return TestListenableWorkerBuilder<RecurringWorker>(context)
            .setWorkerFactory(workManager.configuration.workerFactory)
            .build()
            .doWork()
    }

    private fun dailyWork() = workManager.getWorkInfosForUniqueWork("recurring-daily").get()

    /** Schedules the daily work at 08:00 and lets WorkManager run it at 11:30, as after a night in Doze. */
    private fun runLateThroughWorkManager(): WorkInfo {
        clock.now = at("2026-12-10T08:00:00")
        scheduler.enable()
        val id = dailyWork().single().id
        clock.now = at("2026-12-10T11:30:00")
        checkNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setInitialDelayMet(id)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("the worker did not run: $calls", "sync" in calls)
        return dailyWork().single()
    }

    private fun failDisk(): Unit = throw StorageException(IllegalStateException("disk"))

    @Test
    fun `refreshes the balances, then syncs with canAsk`() =
        runTest {
            val result = run()

            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf("refresh", "sync"), calls)
            assertEquals(listOf(ReminderKind.NEEDS_ANSWER), notifier.sent.map { it.kind })
        }

    @Test
    fun `a storage error retries`() =
        runTest {
            assertEquals(ListenableWorker.Result.retry(), run(repository = repository(onSync = ::failDisk)))
        }

    @Test
    fun `a failed refresh still syncs`() =
        runTest {
            val result = run(cutoffs = cutoffs(onRead = ::failDisk))

            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf("refresh", "sync"), calls)
        }

    @Test
    fun `a cancelled refresh is rethrown and does not sync`() =
        runTest {
            val cancelled = cutoffs(onRead = { throw CancellationException("stopped") })

            val failure = runCatching { run(cutoffs = cancelled) }.exceptionOrNull()

            assertTrue("$failure", failure is CancellationException)
            assertEquals(listOf("refresh"), calls)
        }

    @Test
    fun `a late run sets the next one at nine again`() {
        useWorker()

        val info = runLateThroughWorkManager()

        assertEquals(WorkInfo.State.ENQUEUED, info.state)
        assertEquals(at("2026-12-11T09:00:00").toEpochMilli(), info.nextScheduleTimeMillis)
    }

    @Test
    fun `a run that disabled the work leaves it cancelled`() =
        runTest {
            recurring.deletePlan("plan")
            useWorker()

            assertEquals(WorkInfo.State.CANCELLED, runLateThroughWorkManager().state)
        }

    @Test
    fun `a failed run keeps the backoff`() {
        useWorker(repository = repository(onSync = ::failDisk))

        val info = runLateThroughWorkManager()

        val retryAt = at("2026-12-10T11:30:00").toEpochMilli() + WorkRequest.DEFAULT_BACKOFF_DELAY_MILLIS
        assertEquals(retryAt, info.nextScheduleTimeMillis)
    }

    private fun at(time: String): Instant = Instant.parse("${time}Z")
}
