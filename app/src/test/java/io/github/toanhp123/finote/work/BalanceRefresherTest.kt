package io.github.toanhp123.finote.work

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeBalanceCutoffRepository
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class BalanceRefresherTest {
    private val clock = MutableClock(Instant.parse("2026-11-15T23:59:30Z"))
    private val accounts = FakeAccountRepository()
    private val cutoffs = FakeBalanceCutoffRepository()
    private val day = CurrentDay(clock)

    private fun TestScope.start(repository: AccountRepository = accounts): Job {
        val refresh = RefreshBalancesUseCase(repository, cutoffs, clock)
        val refresher = BalanceRefresher(day, { refresh }, StandardTestDispatcher(testScheduler))
        return backgroundScope.launch { refresher.run() }
    }

    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    private fun passMidnight() {
        clock.now = Instant.parse("2026-11-16T00:00:30Z")
    }

    @Test
    fun `refreshes at once`() =
        runTest {
            start()
            runCurrent()

            assertEquals(millis(NOV_16), cutoffs.stored)
        }

    @Test
    fun `the day changes while the loop runs`() =
        runTest {
            start()
            runCurrent()

            passMidnight()
            advanceTimeBy(60_001)

            assertEquals(millis(NOV_17), cutoffs.stored)
        }

    @Test
    fun `a storage error does not end the loop`() =
        runTest {
            accounts.accountIdsWithRows = listOf("acc-1")
            var failures = 1
            val failing =
                object : AccountRepository by accounts {
                    override suspend fun rebuildBalance(id: String) {
                        if (failures-- > 0) throw StorageException(IllegalStateException("disk"))
                    }
                }

            start(failing)
            runCurrent()
            assertNull(cutoffs.stored)

            advanceTimeBy(60_001)

            assertEquals(millis(NOV_16), cutoffs.stored)
        }

    @Test
    fun `the day moves although the balance refresh fails`() =
        runTest {
            accounts.accountIdsWithRows = listOf("acc-1")
            val failing =
                object : AccountRepository by accounts {
                    override suspend fun rebuildBalance(id: String): Unit =
                        throw StorageException(IllegalStateException("disk"))
                }
            start(failing)
            runCurrent()

            passMidnight()
            advanceTimeBy(60_001)

            assertEquals(LocalDate.parse("2026-11-16"), day.date.value)
        }

    @Test
    fun `the database is not built on the caller's thread`() =
        runTest {
            var dayAtBuild: LocalDate? = null
            val refresher =
                BalanceRefresher(
                    day,
                    {
                        dayAtBuild = day.date.value
                        RefreshBalancesUseCase(accounts, cutoffs, clock)
                    },
                    StandardTestDispatcher(testScheduler),
                )
            passMidnight()

            // Unconfined: whatever runs before the switch to the refresher's dispatcher runs at once.
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { refresher.run() }
            assertNull(dayAtBuild)
            // The day does not wait for that switch: a screen built on this turn of the main thread reads it.
            assertEquals(LocalDate.parse("2026-11-16"), day.date.value)

            runCurrent()
            // The day has already moved when the database opens.
            assertEquals(LocalDate.parse("2026-11-16"), dayAtBuild)
        }

    @Test
    fun `no refresh after cancel`() =
        runTest {
            val job = start()
            runCurrent()

            job.cancel()
            passMidnight()
            advanceTimeBy(5 * 60_000L)

            assertEquals(millis(NOV_16), cutoffs.stored)
        }

    private companion object {
        const val NOV_16 = "2026-11-16T00:00:00Z"
        const val NOV_17 = "2026-11-17T00:00:00Z"
    }
}
