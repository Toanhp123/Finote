package io.github.toanhp123.finote.data.search.local.dao

import androidx.room3.Dao
import androidx.room3.RawQuery
import androidx.room3.RoomRawQuery
import io.github.toanhp123.finote.data.search.local.entity.TransactionFtsEntity
import io.github.toanhp123.finote.data.tag.local.entity.TransactionTagCrossRef
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchDao {
    /** Runs the query from `searchSql`; it re-runs when a transaction, its search index or its tags change. */
    @RawQuery(observedEntities = [TransactionEntity::class, TransactionFtsEntity::class, TransactionTagCrossRef::class])
    fun observeSearch(query: RoomRawQuery): Flow<List<TransactionEntity>>
}
