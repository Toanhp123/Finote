package io.github.toanhp123.finote.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

private const val WORK_NAME = "trash-purge"
private const val PERIOD_HOURS = 24L

class WorkTrashPurgeScheduler
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) {
        private val workManager by lazy { WorkManager.getInstance(context) }

        fun enable() {
            val request = PeriodicWorkRequestBuilder<TrashPurgeWorker>(PERIOD_HOURS, TimeUnit.HOURS).build()
            workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
