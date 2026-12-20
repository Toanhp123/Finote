package io.github.toanhp123.finote.domain.tag.repository

import io.github.toanhp123.finote.domain.tag.model.Tag
import kotlinx.coroutines.flow.Flow

/**
 * Tag rows. Rows are soft-deleted through `deletedAt`. The repository checks no business rule: use cases decide
 * inside `TransactionRunner.write` before they call it.
 */
interface TagRepository {
    /**
     * Live tags (not soft-deleted), archived ones included. The DAO gives a stable `name COLLATE NOCASE` order;
     * display order is the use case's job.
     */
    fun observeTags(): Flow<List<Tag>>

    /** The row as stored, soft-deleted or not. */
    suspend fun getTag(id: String): Tag?

    suspend fun getLiveTags(): List<Tag>

    suspend fun insert(tag: Tag)

    suspend fun update(tag: Tag)

    /** Ids of the live tags on the row, archived ones included. */
    suspend fun getTransactionTagIds(transactionId: String): Set<String>

    /**
     * Makes the live tags of the row equal to [tagIds]: ids of missing or soft-deleted tags are ignored, and the
     * cross-refs of soft-deleted tags stay. Call it inside `TransactionRunner.write`, after the row exists.
     */
    suspend fun replaceTransactionTags(
        transactionId: String,
        tagIds: Set<String>,
    )
}
