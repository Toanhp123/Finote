package io.github.toanhp123.finote.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.trash.usecase.PurgeTrashUseCase

/** The daily purge of the trash. Another exception is not caught: the next day runs again. */
@HiltWorker
class TrashPurgeWorker
    @AssistedInject
    constructor(
        @Assisted context: Context,
        @Assisted params: WorkerParameters,
        private val purge: PurgeTrashUseCase,
    ) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result =
            try {
                purge()
                Result.success()
            } catch (_: StorageException) {
                Result.retry()
            }
    }
