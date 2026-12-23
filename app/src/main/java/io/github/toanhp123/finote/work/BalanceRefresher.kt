package io.github.toanhp123.finote.work

import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.DefaultDispatcher
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Provider
import kotlin.time.Duration.Companion.minutes

/**
 * Keeps [CurrentDay] and the balances on today's date for as long as the caller runs it: the activity, while it is on
 * screen. The day moves first, on the caller's thread: the activity runs this from ON_START on the main thread, so a
 * screen composed or resumed after it never reads the day the process last ran on. The recurring plans are synced after
 * the balances, once per run and again on a new day.
 */
class BalanceRefresher
    @Inject
    constructor(
        private val day: CurrentDay,
        private val refresh: Provider<RefreshBalancesUseCase>,
        private val sync: Provider<SyncRecurringUseCase>,
        @DefaultDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        /** Refreshes at once, then every minute, until cancelled. */
        suspend fun run() {
            // Resolved on first use, inside [dispatcher]: building it opens the database, not on the main thread.
            val refreshBalances by lazy { refresh.get() }
            val syncRecurring by lazy { sync.get() }
            var syncedDay: LocalDate? = null
            while (true) {
                // Before the dispatcher switch: after it, the day would race the first composition and ON_RESUME.
                day.refresh()
                val today = day.date.value
                withContext(dispatcher) {
                    try {
                        refreshBalances()
                    } catch (_: StorageException) {
                        // The cutoff is not stored: the next round tries again.
                    }
                    if (today != syncedDay) {
                        try {
                            syncRecurring()
                            syncedDay = today
                        } catch (_: StorageException) {
                            // The day does not count as synced: the next round tries again.
                        }
                    }
                }
                delay(1.minutes)
            }
        }
    }
