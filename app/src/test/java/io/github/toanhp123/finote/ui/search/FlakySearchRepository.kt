package io.github.toanhp123.finote.ui.search

import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Emits [rows] on every [notifyChanged], or throws [failure] while it is set. [subscriptions] counts the queries. */
class FlakySearchRepository : SearchRepository {
    private val version = MutableStateFlow(0)
    var rows: List<Transaction> = emptyList()
    var failure: StorageException? = null
    var subscriptions = 0
        private set

    fun notifyChanged() {
        version.value++
    }

    override fun observeSearch(criteria: SearchCriteria): Flow<List<Transaction>> {
        subscriptions++
        return version.map { failure?.let { error -> throw error } ?: rows }
    }
}
