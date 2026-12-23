package io.github.toanhp123.finote.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.toanhp123.finote.domain.account.usecase.RefreshBalancesUseCase
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase

/**
 * The daily pass of the recurring plans, the only one that sends "needs an answer". It refreshes the balances first,
 * so a background booking does not run with a later cutoff than the stored one; a failed refresh does not stop it.
 */
@HiltWorker
class RecurringWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val refreshBalances: RefreshBalancesUseCase,
        private val sync: SyncRecurringUseCase,
        private val scheduler: WorkRecurringScheduler,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            try {
                refreshBalances()
            } catch (_: StorageException) {
                // The cutoff is not stored: the next run tries again.
            }
            return try {
                sync(canAsk = true)
                scheduler.reanchor(id)
                Result.success()
            } catch (_: StorageException) {
                Result.retry()
            }
        }
    }
