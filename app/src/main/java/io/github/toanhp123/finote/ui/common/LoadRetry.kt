package io.github.toanhp123.finote.ui.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update

/**
 * The same-key rule of a screen that reloads a source: a reload failure with data on screen keeps the data and asks
 * for a Retry ([sendLoadFailed]); the Retry, a return to the screen, or a move to another key restarts the chain.
 * The ViewModel owns its flows, state and catches; this class owns the bookkeeping only. Not thread-safe: main thread.
 */
class LoadRetry(
    private val sendLoadFailed: () -> Unit,
) {
    // Each bump restarts the whole chain, so a cold source that failed is subscribed again.
    private val runs = MutableStateFlow(0)

    // Set with a failure, so a chain that ended while the data stayed on screen can be restarted.
    private var needsRetry = false

    // One failure effect per attempt: an attempt starts with each run and each [startAttempt], so the catches of one
    // failure count once, and a later failure (a new day, a retry) can send again.
    private var attempt = 0
    private var failedAttempt = -1

    // The last result collected: a re-pair of the same result (a categories change) is not a fresh load.
    private var lastResult: Any? = null

    /** Runs [block] for every restart, cancelling the one before it. Each run is a new attempt. */
    suspend fun collectRuns(block: suspend () -> Unit) =
        runs.collectLatest {
            attempt++
            block()
        }

    /** A key subscription began (a month): a failure of it counts apart from the one before. */
    fun startAttempt() {
        attempt++
    }

    /** A reload failed with the key's data on screen. Sends the effect once per attempt. */
    fun loadFailed() {
        needsRetry = true
        if (failedAttempt == attempt) return
        failedAttempt = attempt
        sendLoadFailed()
    }

    /** A result reached the screen. Only a new result clears the failure. */
    fun resultCollected(result: Any) {
        if (result === lastResult) return
        lastResult = result
        needsRetry = false
    }

    /**
     * The Retry button or the snackbar action. Only an error screen shows the loading again ([showLoading], before the
     * restart so the new run's result is not overwritten by it). With data on screen the data stays, so a Retry that
     * fails again is a reload failure of the same key, not an error.
     */
    fun retryClicked(
        hasError: Boolean,
        showLoading: () -> Unit,
    ) {
        if (!hasError && !needsRetry) return
        if (hasError) showLoading()
        restart()
    }

    /**
     * Runs [move] to another key. A chain that ended (a failure with data kept, or an error screen) never loads the new
     * key, so it restarts. Decided before [move]: the new key's result can arrive inside it and clear the failure.
     */
    fun restartAfter(
        hasError: Boolean,
        move: () -> Unit,
    ) {
        val isChainEnded = needsRetry || hasError
        move()
        if (isChainEnded) restart()
    }

    /** The screen came back: a page over it cancelled the snackbar, so a chain that ended on a failure restarts. */
    fun restartIfFailed() {
        if (needsRetry) restart()
    }

    private fun restart() {
        needsRetry = false
        runs.update { it + 1 }
    }
}
