package io.github.toanhp123.finote.ui.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoadRetryTest {
    private var sent = 0
    private val retry = LoadRetry { sent++ }

    /** Starts the run collector; [runs] counts how many runs began, and each run waits to be replaced. */
    private fun TestScope.startRuns(runs: IntArray) {
        backgroundScope.launch {
            retry.collectRuns {
                runs[0]++
                awaitCancellation()
            }
        }
        runCurrent()
    }

    @Test
    fun `one failure per attempt sends one effect`() {
        retry.startAttempt()
        retry.loadFailed()
        retry.loadFailed()
        assertEquals(1, sent)

        retry.startAttempt()
        retry.loadFailed()
        assertEquals(2, sent)
    }

    @Test
    fun `a restart begins a new attempt, so its failure sends again`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            retry.loadFailed()
            retry.loadFailed()
            assertEquals(1, sent)

            retry.restartIfFailed()
            runCurrent()
            retry.loadFailed()

            assertEquals(2, runs[0])
            assertEquals(2, sent)
        }

    @Test
    fun `a new result clears the failure, the same result does not`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            val first = Any()
            retry.resultCollected(first)
            retry.loadFailed()

            // A categories change re-pairs the same month result: not a fresh load.
            retry.resultCollected(first)
            retry.restartIfFailed()
            runCurrent()
            assertEquals(2, runs[0])

            retry.loadFailed()
            retry.resultCollected(Any())
            retry.restartIfFailed()
            runCurrent()
            assertEquals(2, runs[0])
        }

    @Test
    fun `retry with no error and no failure does nothing`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            var loadings = 0

            retry.retryClicked(hasError = false) { loadings++ }
            runCurrent()

            assertEquals(1, runs[0])
            assertEquals(0, loadings)
        }

    @Test
    fun `retry on an error screen shows loading before the restart runs`() =
        runTest {
            val order = mutableListOf<String>()
            // Unconfined, so a restart reaches its run inside the call that asked for it: the list is the call order.
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                retry.collectRuns {
                    order += "run"
                    awaitCancellation()
                }
            }
            runCurrent()

            retry.retryClicked(hasError = true) { order += "loading" }
            runCurrent()

            // Loading is set before the new run begins, so a result of that run is never overwritten by it.
            assertEquals(listOf("run", "loading", "run"), order)
        }

    @Test
    fun `retry after a kept-data failure restarts once and shows no loading`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            var loadings = 0
            retry.loadFailed()

            retry.retryClicked(hasError = false) { loadings++ }
            runCurrent()
            assertEquals(2, runs[0])

            retry.retryClicked(hasError = false) { loadings++ }
            runCurrent()
            assertEquals(2, runs[0])
            assertEquals(0, loadings)
        }

    @Test
    fun `a move restarts a chain that ended on an error or a kept-data failure`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            var moves = 0

            retry.restartAfter(hasError = false) { moves++ }
            runCurrent()
            assertEquals(1, runs[0])

            retry.restartAfter(hasError = true) { moves++ }
            runCurrent()
            assertEquals(2, runs[0])

            retry.loadFailed()
            retry.restartAfter(hasError = false) { moves++ }
            runCurrent()
            assertEquals(3, runs[0])
            assertEquals(3, moves)
        }

    @Test
    fun `a move decides before it moves, even when the move clears the failure`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            retry.loadFailed()

            // The new month's result can arrive inside the move and clear the failure; the old chain still ended.
            retry.restartAfter(hasError = false) { retry.resultCollected(Any()) }
            runCurrent()

            assertEquals(2, runs[0])
        }

    @Test
    fun `resume restarts only after a kept-data failure`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)

            retry.restartIfFailed()
            runCurrent()
            assertEquals(1, runs[0])

            retry.loadFailed()
            retry.restartIfFailed()
            runCurrent()
            assertEquals(2, runs[0])

            retry.restartIfFailed()
            runCurrent()
            assertEquals(2, runs[0])
        }

    @Test
    fun `a failure stands until a restart or a fresh result`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            assertFalse(retry.isFailureStanding.value)

            retry.loadFailed()
            assertTrue(retry.isFailureStanding.value)
            retry.resultCollected(Any())
            assertFalse(retry.isFailureStanding.value)

            retry.loadFailed()
            retry.restartIfFailed()
            assertFalse(retry.isFailureStanding.value)
        }

    @Test
    fun `a silent failure restarts on resume and sends nothing`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)

            retry.failedSilently()
            assertFalse(retry.isFailureStanding.value)
            retry.restartIfFailed()
            runCurrent()

            assertEquals(2, runs[0])
            assertEquals(0, sent)
        }

    @Test
    fun `a fresh result does not clear a silent failure`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            retry.failedSilently()

            retry.resultCollected(Any())
            retry.restartIfFailed()
            runCurrent()

            assertEquals(2, runs[0])
        }

    @Test
    fun `a silent failure restarts once per resume`() =
        runTest {
            val runs = intArrayOf(0)
            startRuns(runs)
            retry.failedSilently()

            retry.restartIfFailed()
            runCurrent()
            retry.restartIfFailed()
            runCurrent()
            assertEquals(2, runs[0])

            retry.failedSilently()
            retry.restartIfFailed()
            runCurrent()
            assertEquals(3, runs[0])
        }
}
