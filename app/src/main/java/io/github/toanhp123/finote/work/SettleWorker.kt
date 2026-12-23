package io.github.toanhp123.finote.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ReparseAfterRuleUpgradeUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SettlePendingLogsUseCase
import kotlinx.coroutines.CancellationException

/**
 * Settles the `PENDING` logs once. Retries (linear backoff) while logs remain, so a skipped log gets another run.
 * Before that it refreshes the balances, so a booking normally runs with the stored cutoff (a failed refresh is left
 * to the next run), and after a system rule upgrade it reads the failed logs again.
 */
@HiltWorker
class SettleWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val refreshBalances: RefreshBalancesUseCase,
        private val reparseAfterUpgrade: ReparseAfterRuleUpgradeUseCase,
        private val settle: SettlePendingLogsUseCase,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            beforeSettle { refreshBalances() }
            // Before settle: the run that the reparse asks for is dropped while this one works (KEEP).
            beforeSettle { reparseAfterUpgrade() }
            return try {
                if (settle()) Result.retry() else Result.success()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Result.retry()
            }
        }

        /** A step the settling must not wait for: a failed one is left to the next run. */
        private suspend fun beforeSettle(step: suspend () -> Unit) {
            try {
                step()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The next run does it again.
            }
        }
    }
