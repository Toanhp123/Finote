package io.github.toanhp123.finote.data.transaction.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(transaction: TransactionEntity)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: String): TransactionEntity?

    /**
     * Live rows that move this account's balance: it is the source, or the destination of a transfer.
     * Same rule as `Transaction.touches`.
     */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND " +
            "(accountId = :accountId OR (type = 'TRANSFER' AND toAccountId = :accountId))",
    )
    suspend fun getActiveByAccount(accountId: String): List<TransactionEntity>

    /**
     * Rows that carry a bank balance of this account: `postBalance` of its own rows, `toPostBalance` of transfers into
     * it. Deleted rows are included: an unpair or a restore brings them back.
     */
    @Query(
        "SELECT * FROM transactions WHERE (accountId = :accountId AND postBalance IS NOT NULL) " +
            "OR (type = 'TRANSFER' AND toAccountId = :accountId AND toPostBalance IS NOT NULL)",
    )
    suspend fun getReadingRowsOfAccount(accountId: String): List<TransactionEntity>

    /**
     * Live rows that touch this account, as source or as a transfer destination.
     * Same rule as `Transaction.touches`.
     */
    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE deletedAt IS NULL AND (accountId = :accountId OR (type = 'TRANSFER' AND toAccountId = :accountId))",
    )
    suspend fun countActiveByAccount(accountId: String): Int

    /** Soft-deletes the live non-transfer rows whose source is [accountId]; returns how many. */
    @Query(
        "UPDATE transactions SET deletedAt = :now, updatedAt = :now " +
            "WHERE accountId = :accountId AND type != 'TRANSFER' AND deletedAt IS NULL",
    )
    suspend fun trashNonTransfers(
        accountId: String,
        now: Long,
    ): Int

    /** Live non-transfer rows whose source is [accountId]: what [trashNonTransfers] would delete. */
    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE accountId = :accountId AND type != 'TRANSFER' AND deletedAt IS NULL",
    )
    suspend fun countNonTransfers(accountId: String): Int

    /**
     * Live rows, newest first. A null [accountId] means every account; else rows as source or transfer destination.
     * Same rule as `Transaction.touches`.
     */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL " +
            "AND (:accountId IS NULL OR accountId = :accountId " +
            "OR (type = 'TRANSFER' AND toAccountId = :accountId)) " +
            "ORDER BY timestamp DESC, createdAt DESC, id DESC",
    )
    fun observeTransactions(accountId: String?): Flow<List<TransactionEntity>>

    /** Live rows with `timestamp` in [[startInclusive], [endExclusive]), ordered like [observeTransactions]. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp >= :startInclusive " +
            "AND timestamp < :endExclusive ORDER BY timestamp DESC, createdAt DESC, id DESC",
    )
    fun observeBetween(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<TransactionEntity>>

    /** The newest [limit] live rows with `timestamp` before [endExclusive], ordered like [observeTransactions]. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp < :endExclusive " +
            "ORDER BY timestamp DESC, createdAt DESC, id DESC LIMIT :limit",
    )
    fun observeRecent(
        limit: Int,
        endExclusive: Long,
    ): Flow<List<TransactionEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE deletedAt IS NULL)")
    fun observeHasLive(): Flow<Boolean>

    /**
     * Live income, expense and unlinked refund rows booked from a notification that have no category yet. A linked
     * refund is left out: it follows its original's category.
     */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND categoryId IS NULL " +
            "AND notificationLogId IS NOT NULL AND type IN ('EXPENSE', 'INCOME', 'REFUND') " +
            "AND (type != 'REFUND' OR refundForTransactionId IS NULL)",
    )
    suspend fun getUncategorizedFromNotifications(): List<TransactionEntity>

    /** Sets the category and keeps the stored merchant name when [merchantName] is null. `updatedAt` stays. */
    @Query(
        "UPDATE transactions SET categoryId = :categoryId, merchantName = COALESCE(:merchantName, merchantName) " +
            "WHERE id = :id",
    )
    suspend fun setCategory(
        id: String,
        categoryId: String,
        merchantName: String?,
    )

    /** Account of the newest live manual entry; null when there is none. */
    @Query(
        "SELECT accountId FROM transactions " +
            "WHERE deletedAt IS NULL AND source = 'MANUAL' ORDER BY createdAt DESC, id DESC LIMIT 1",
    )
    suspend fun getLastManualAccountId(): String?

    /** Category of the newest live manual entry of this [type] that has one. */
    @Query(
        "SELECT categoryId FROM transactions WHERE deletedAt IS NULL AND source = 'MANUAL' " +
            "AND type = :type AND categoryId IS NOT NULL ORDER BY createdAt DESC, id DESC LIMIT 1",
    )
    suspend fun getLastManualCategoryId(type: TransactionType): String?

    /** Live REFUND rows linked to [originalId], newest first. */
    @Query(
        "SELECT * FROM transactions WHERE refundForTransactionId = :originalId AND type = 'REFUND' " +
            "AND deletedAt IS NULL ORDER BY timestamp DESC, id",
    )
    suspend fun getLinkedRefunds(originalId: String): List<TransactionEntity>

    /**
     * Live spends in [[from], [to]] that still have [amount] of room: their amount minus the live refunds
     * linked to them, ignoring the row [refundId] (the refund being edited counts as free room).
     */
    @Query(
        "SELECT t.* FROM transactions t WHERE t.type = 'EXPENSE' AND t.deletedAt IS NULL AND t.id != :refundId " +
            "AND t.timestamp BETWEEN :from AND :to " +
            "AND t.amount - COALESCE((SELECT SUM(r.amount) FROM transactions r " +
            "WHERE r.refundForTransactionId = t.id AND r.type = 'REFUND' AND r.deletedAt IS NULL " +
            "AND r.id != :refundId), 0) >= :amount ORDER BY t.timestamp DESC, t.id",
    )
    suspend fun getRefundCandidates(
        refundId: String,
        amount: Long,
        from: Long,
        to: Long,
    ): List<TransactionEntity>

    /** Sets category and analytics flag on the live refunds linked to [originalId]. No money moves. */
    @Query(
        "UPDATE transactions SET categoryId = :categoryId, excludeFromAnalytics = :isExcludedFromAnalytics, " +
            "updatedAt = :now WHERE refundForTransactionId = :originalId AND type = 'REFUND' AND deletedAt IS NULL",
    )
    suspend fun syncLinkedRefunds(
        originalId: String,
        categoryId: String?,
        isExcludedFromAnalytics: Boolean,
        now: Long,
    )

    /** Drops the refund link of [ids] and the analytics flag that came with it. No money moves. */
    @Query(
        "UPDATE transactions SET refundForTransactionId = NULL, excludeFromAnalytics = 0, " +
            "updatedAt = :now WHERE id IN (:ids)",
    )
    suspend fun unlinkRefunds(
        ids: Set<String>,
        now: Long,
    )

    /** Bulk keyword apply: sets the category of live linked refunds, keeps `updatedAt` (a guess, not an edit). */
    @Query(
        "UPDATE transactions SET categoryId = :categoryId " +
            "WHERE refundForTransactionId = :originalId AND type = 'REFUND' AND deletedAt IS NULL",
    )
    suspend fun setLinkedRefundCategory(
        originalId: String,
        categoryId: String,
    )
}
