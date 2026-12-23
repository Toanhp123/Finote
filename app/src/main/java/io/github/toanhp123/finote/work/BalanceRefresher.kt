package io.github.toanhp123.finote.work

import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.DefaultDispatcher
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Provider
import kotlin.time.Duration.Companion.minutes

/**
 * Keeps [CurrentDay] and the balances on today's date for as long as the caller runs it: the activity, while it is on
 * screen. The day moves first, on the caller's thread: the activity runs this from ON_START on the main thread, so a
 * screen composed or resumed after it never reads the day the process last ran on.
 */
class BalanceRefresher
    @Inject
    constructor(
        private val day: CurrentDay,
        private val refresh: Provider<RefreshBalancesUseCase>,
        @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        /** Refreshes at once, then every minute, until cancelled. */
        suspend fun run() {
            // Resolved on first use, inside [dispatcher]: building it opens the database, not on the main thread.
            val refreshBalances by lazy { refresh.get() }
            while (true) {
                // Before the dispatcher switch: after it, the day would race the first composition and ON_RESUME.
                day.refresh()
                withContext(dispatcher) {
                    try {
                        refreshBalances()
                    } catch (_: StorageException) {
                        // The cutoff is not stored: the next round tries again.
                    }
                }
                delay(1.minutes)
            }
        }
    }
