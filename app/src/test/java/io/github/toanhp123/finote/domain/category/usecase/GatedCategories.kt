package io.github.toanhp123.finote.domain.category.usecase

import androidx.sqlite.SQLiteException
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.repository.CategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

/**
 * Wraps a [FakeCategoryRepository]. Each list it hands out fails when its own [failures] entry completes, so a test
 * picks which reader of the same storage fails first.
 */
class GatedCategories(
    private val inner: FakeCategoryRepository,
) : CategoryRepository by inner {
    val failures = mutableListOf<CompletableDeferred<Unit>>()

    override fun observeCategories(): Flow<List<Category>> {
        val failure = CompletableDeferred<Unit>().also { failures += it }
        return channelFlow {
            launch {
                failure.await()
                throw StorageException(SQLiteException("disk"))
            }
            inner.observeCategories().collect { send(it) }
        }
    }
}
