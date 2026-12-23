package io.github.toanhp123.finote.work

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.trash.usecase.FakeTrashRepository
import io.github.toanhp123.finote.domain.trash.usecase.FakeTrashStartRepository
import io.github.toanhp123.finote.domain.trash.usecase.PurgeTrashUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class TrashPurgeWorkerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = MutableClock(Instant.parse("2026-12-23T08:00:00Z"))

    private suspend fun run(trash: FakeTrashRepository): ListenableWorker.Result {
        // Started long ago, so this run purges.
        val purge = PurgeTrashUseCase(trash, FakeTrashStartRepository(stored = 0L), clock)
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker = TrashPurgeWorker(appContext, workerParameters, purge)
            }
        return TestListenableWorkerBuilder<TrashPurgeWorker>(context)
            .setWorkerFactory(factory)
            .build()
            .doWork()
    }

    @Test
    fun `a run purges and succeeds`() =
        runTest {
            val trash = FakeTrashRepository()

            assertEquals(ListenableWorker.Result.success(), run(trash))
            assertEquals(1, trash.purged.size)
        }

    @Test
    fun `a storage error retries`() =
        runTest {
            val trash = FakeTrashRepository(failure = StorageException(IllegalStateException("disk")))

            assertEquals(ListenableWorker.Result.retry(), run(trash))
        }
}
