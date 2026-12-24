package io.github.toanhp123.finote.domain.transaction.repository

import io.github.toanhp123.finote.domain.account.model.DriftKey
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import kotlinx.coroutines.flow.Flow

/**
 * Every write keeps `currentBalance` and the monthly snapshots of each touched account in step,
 * all in one atomic unit. A failure leaves nothing behind. Business rules are not checked here: the use case runs
 * `TransactionRules` inside `tx.write` before it writes.
 */
interface TransactionRepository {
    suspend fun getTransaction(id: String): Transaction?

    /** The subset of [accountIds] that exist and are usable: not soft-deleted, archived or ignored. */
    suspend fun getUsableAccountIds(accountIds: Set<String>): Set<String>

    /** Null when the category does not exist. */
    suspend fun getCategoryType(categoryId: String): CategoryType?

    /** Account of the newest live manual entry, or null when the user has none yet. */
    suspend fun getLastManualAccountId(): String?

    /** Category of the newest live manual entry of [type] that has a category, or null. */
    suspend fun getLastManualCategoryId(type: TransactionType): String?

    /**
     * Live transactions, newest first. [accountId] null means every account;
     * otherwise the ones that leave it or arrive in it as a transfer.
     */
    fun observeTransactions(accountId: String?): Flow<List<Transaction>>

    /** Live transactions with `timestamp` in [[startInclusive], [endExclusive]) epoch ms, newest first. */
    fun observeTransactionsBetween(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<Transaction>>

    /** The newest [limit] live transactions with `timestamp` before [endExclusive] epoch ms, newest first. */
    fun observeRecent(
        limit: Int,
        endExclusive: Long,
    ): Flow<List<Transaction>>

    /** True while at least one live transaction exists. */
    fun observeHasTransactions(): Flow<Boolean>

    suspend fun add(transaction: Transaction)

    /**
     * Writes one ADJUSTMENT that brings the account's currentBalance to [actualBalance], all in one
     * atomic unit. The balance is recomputed first and goes through today: a row dated later does not count.
     * Returns null and adds no row when the balance already matches. Either way a provisional start
     * (`isInitialized = false`) is locked: the user just stated the real balance.
     */
    suspend fun reconcile(
        id: String,
        accountId: String,
        actualBalance: Long,
        now: Long,
    ): Transaction?

    /** The account's current drift identity (see `balanceDriftKey`), or null when it has no drift. */
    suspend fun getDriftKey(accountId: String): DriftKey?

    suspend fun update(transaction: Transaction)

    suspend fun softDelete(
        id: String,
        deletedAt: Long,
    )

    /** Live REFUND rows linked to [originalId], newest first. */
    suspend fun getLinkedRefunds(originalId: String): List<Transaction>

    /**
     * Live spends with `timestamp` in [[from], [to]] that have at least [amount] of room left, newest first.
     * The refund [refundId] is not counted against a spend's room and is never its own candidate.
     */
    suspend fun getRefundCandidates(
        refundId: String,
        amount: Long,
        from: Long,
        to: Long,
    ): List<Transaction>

    /**
     * Sets [categoryId] and [isExcludedFromAnalytics] on the live refunds linked to [originalId]. Call it inside
     * the caller's write transaction. No balance moves, so no rebuild.
     */
    suspend fun syncLinkedRefunds(
        originalId: String,
        categoryId: String?,
        isExcludedFromAnalytics: Boolean,
        now: Long,
    )

    /**
     * Drops the refund link of [ids] and clears `isExcludedFromAnalytics`, which came from the spend. Call it inside
     * the caller's write transaction. No balance moves.
     */
    suspend fun unlinkRefunds(
        ids: Set<String>,
        now: Long,
    )
}
