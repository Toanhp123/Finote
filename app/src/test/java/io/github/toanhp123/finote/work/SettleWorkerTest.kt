package io.github.toanhp123.finote.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettleWorkerTest {
    private val clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneOffset.UTC)

    private suspend fun run(
        repo: NotificationSettlementRepository,
        capture: NotificationCaptureRepository = FakeNotificationCaptureRepository(),
        upgrades: RuleUpgradeRepository = FakeRuleUpgradeRepository(),
        cutoffs: BalanceCutoffRepository = FakeBalanceCutoffRepository(),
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
                ): ListenableWorker = SettleWorker(appContext, workerParameters, refresh, reparseAfterUpgrade, useCase)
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

            assertEquals(listOf("refresh", "settle"), calls)
        }

    @Test
    fun `a refresh failure still settles`() =
        runTest {
            val calls = mutableListOf<String>()
            val failing = cutoffsThat { throw StorageException(IllegalStateException("disk")) }

            val result = run(recordingSettlement(calls), cutoffs = failing)

            assertEquals(ListenableWorker.Result.success(), result)
            assertEquals(listOf("settle"), calls)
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

            assertEquals(listOf("reparse", "settle"), calls)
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
            assertEquals(listOf("settle"), calls)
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
}
