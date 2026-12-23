package io.github.toanhp123.finote.data.trash.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.tag.local.entity.TagEntity
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

/*
 * Left out: the originals folded into a transfer, and a dissolved transfer. The latter has no mark of its own: only
 * auto-pairing writes a notification row without a log, and a split takes its originals away. Restoring it beside
 * them would count the money twice. This needs `notification_logs` never to be purged (the purge would null the id).
 */
private const val TRASHED_TRANSACTIONS =
    "SELECT * FROM transactions AS t WHERE t.deletedAt IS NOT NULL AND t.pairedIntoId IS NULL " +
        "AND NOT (t.source = 'NOTIFICATION_PARSER' AND t.notificationLogId IS NULL " +
        "AND NOT EXISTS (SELECT 1 FROM transactions AS o WHERE o.pairedIntoId = t.id))"

private const val TRASHED_ACCOUNTS = "SELECT * FROM accounts WHERE deletedAt IS NOT NULL AND mergedIntoId IS NULL"

private const val TRASHED_TAGS = "SELECT * FROM tags WHERE deletedAt IS NOT NULL"

// NOT EXISTS, never NOT IN: toAccountId and categoryId hold NULL, and one NULL makes NOT IN match nothing.
private const val PURGEABLE_ACCOUNT =
    "accounts.deletedAt <= :deletedThrough AND NOT EXISTS (SELECT 1 FROM transactions AS t " +
        "WHERE t.accountId = accounts.id OR t.toAccountId = accounts.id) " +
        "AND NOT EXISTS (SELECT 1 FROM recurring_plans AS p " +
        "WHERE p.accountId = accounts.id OR p.toAccountId = accounts.id)"

/**
 * What the user can restore, what a restore checks, and the purge. No order: the repository sorts the three tables as
 * one list.
 *
 * The `purge` queries are the only hard delete of user records. A `deletedAt <= :deletedThrough` is false for a null
 * `deletedAt`, so none of them takes a live row. [clearDeadRefundLinks] is an update and does change live rows: it
 * unlinks a refund whose spend is gone. The repository holds the order of these calls.
 */
@Dao
interface TrashDao {
    @Query(TRASHED_TRANSACTIONS)
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query(TRASHED_TRANSACTIONS)
    suspend fun getTransactions(): List<TransactionEntity>

    @Query(TRASHED_ACCOUNTS)
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query(TRASHED_ACCOUNTS)
    suspend fun getAccounts(): List<AccountEntity>

    @Query(TRASHED_TAGS)
    fun observeTags(): Flow<List<TagEntity>>

    @Query(TRASHED_TAGS)
    suspend fun getTags(): List<TagEntity>

    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND type = 'ADJUSTMENT' AND accountId IN (:accountIds)",
    )
    suspend fun getLiveAdjustments(accountIds: Collection<String>): List<TransactionEntity>

    @Query("SELECT * FROM accounts WHERE mergedIntoId IN (:accountIds)")
    suspend fun getMergedInto(accountIds: Collection<String>): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE deletedAt IS NULL")
    suspend fun getLiveAccounts(): List<AccountEntity>

    @Query("DELETE FROM transactions WHERE deletedAt <= :deletedThrough AND pairedIntoId IS NULL")
    suspend fun purgeTransactions(deletedThrough: Long)

    /** The originals of a transfer that is gone. While the transfer is stored, deleted or not, they stay. */
    @Query(
        "DELETE FROM transactions WHERE deletedAt <= :deletedThrough AND pairedIntoId IS NOT NULL " +
            "AND NOT EXISTS (SELECT 1 FROM transactions AS t WHERE t.id = transactions.pairedIntoId)",
    )
    suspend fun purgeOrphanedOriginals(deletedThrough: Long)

    /** Live rows included: the refund stays as an unlinked one, `updatedAt` as it was. */
    @Query(
        "UPDATE transactions SET refundForTransactionId = NULL WHERE refundForTransactionId IS NOT NULL " +
            "AND NOT EXISTS (SELECT 1 FROM transactions AS s WHERE s.id = transactions.refundForTransactionId)",
    )
    suspend fun clearDeadRefundLinks()

    @Query(
        "DELETE FROM account_identifiers WHERE accountId IN (SELECT id FROM accounts WHERE $PURGEABLE_ACCOUNT)",
    )
    suspend fun purgeIdentifiers(deletedThrough: Long)

    @Query("DELETE FROM accounts WHERE $PURGEABLE_ACCOUNT")
    suspend fun purgeAccounts(deletedThrough: Long)

    /** One level of the tree: a parent goes only on a later call. Returns how many went. */
    @Query(
        "DELETE FROM categories WHERE deletedAt <= :deletedThrough " +
            "AND NOT EXISTS (SELECT 1 FROM transactions AS t WHERE t.categoryId = categories.id) " +
            "AND NOT EXISTS (SELECT 1 FROM category_keyword_rules AS r WHERE r.categoryId = categories.id) " +
            "AND NOT EXISTS (SELECT 1 FROM budgets AS b WHERE b.categoryId = categories.id) " +
            "AND NOT EXISTS (SELECT 1 FROM recurring_plans AS p WHERE p.categoryId = categories.id) " +
            "AND NOT EXISTS (SELECT 1 FROM categories AS c WHERE c.parentId = categories.id)",
    )
    suspend fun purgeCategories(deletedThrough: Long): Int

    @Query("DELETE FROM tags WHERE deletedAt <= :deletedThrough")
    suspend fun purgeTags(deletedThrough: Long)
}
