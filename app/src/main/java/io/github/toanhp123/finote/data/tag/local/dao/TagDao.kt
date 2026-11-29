package io.github.toanhp123.finote.data.tag.local.dao

import androidx.room3.Dao
import androidx.room3.Delete
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import io.github.toanhp123.finote.data.tag.local.entity.TagEntity
import io.github.toanhp123.finote.data.tag.local.entity.TransactionTagCrossRef
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Insert
    suspend fun insert(tag: TagEntity)

    @Update
    suspend fun update(tag: TagEntity)

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun getById(id: String): TagEntity?

    @Query("SELECT * FROM tags WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE ASC")
    suspend fun getLive(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE ASC")
    fun observeLive(): Flow<List<TagEntity>>

    @Insert
    suspend fun insertTagRef(ref: TransactionTagCrossRef)

    @Delete
    suspend fun deleteTagRef(ref: TransactionTagCrossRef)

    @Query("SELECT * FROM transaction_tag_cross_ref WHERE transactionId = :transactionId")
    suspend fun getTagRefs(transactionId: String): List<TransactionTagCrossRef>

    /** Ids of the live tags on the row, archived ones included. Refs of soft-deleted tags stay out. */
    @Query(
        "SELECT r.tagId FROM transaction_tag_cross_ref r JOIN tags t ON t.id = r.tagId " +
            "WHERE r.transactionId = :transactionId AND t.deletedAt IS NULL",
    )
    suspend fun getLiveTagIds(transactionId: String): List<String>

    @Query("DELETE FROM transaction_tag_cross_ref WHERE transactionId = :transactionId AND tagId IN (:tagIds)")
    suspend fun deleteTagRefs(
        transactionId: String,
        tagIds: List<String>,
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTagRefs(refs: List<TransactionTagCrossRef>)

    /** Gives [toId] every tag of [fromId]; a tag it has already stays as is. */
    @Query(
        "INSERT OR IGNORE INTO transaction_tag_cross_ref (transactionId, tagId) " +
            "SELECT :toId, tagId FROM transaction_tag_cross_ref WHERE transactionId = :fromId",
    )
    suspend fun copyRefs(
        fromId: String,
        toId: String,
    )
}
