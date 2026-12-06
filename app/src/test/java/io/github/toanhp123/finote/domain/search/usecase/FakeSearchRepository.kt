package io.github.toanhp123.finote.domain.search.usecase

import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** Copies nothing from the real query: [rows] is returned whatever the criteria. Every call is kept in [criteria]. */
class FakeSearchRepository : SearchRepository {
    val rows = MutableStateFlow<List<Transaction>>(emptyList())
    val criteria = mutableListOf<SearchCriteria>()

    override fun observeSearch(criteria: SearchCriteria): Flow<List<Transaction>> {
        this.criteria += criteria
        return rows
    }
}
