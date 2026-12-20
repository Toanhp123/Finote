package io.github.toanhp123.finote.domain.search.repository

import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow

/** Read-only search over the ledger. */
interface SearchRepository {
    /** Live transactions that match every part of [criteria], newest first. Refreshes when the ledger changes. */
    fun observeSearch(criteria: SearchCriteria): Flow<List<Transaction>>
}
