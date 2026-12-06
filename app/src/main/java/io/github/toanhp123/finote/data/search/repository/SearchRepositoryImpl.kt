package io.github.toanhp123.finote.data.search.repository

import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.mapStorageErrors
import io.github.toanhp123.finote.data.search.local.dao.searchSql
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.domain.search.model.SearchCriteria
import io.github.toanhp123.finote.domain.search.repository.SearchRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class SearchRepositoryImpl
    @Inject
    constructor(
        db: FinoteDatabase,
    ) : SearchRepository {
        private val search = db.searchDao()

        override fun observeSearch(criteria: SearchCriteria): Flow<List<Transaction>> =
            search.observeSearch(searchSql(criteria)).map { rows -> rows.map { it.toDomain() } }.mapStorageErrors()
    }
