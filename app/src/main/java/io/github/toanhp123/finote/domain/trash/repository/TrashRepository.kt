package io.github.toanhp123.finote.domain.trash.repository

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import kotlinx.coroutines.flow.Flow

/**
 * The soft-deleted rows the user may restore. Rows the app deleted on its own are never listed: the originals folded
 * into a transfer, a transfer dissolved by "Not a transfer", a merged account. Newest deletion first, then kind, then
 * id.
 */
interface TrashRepository {
    fun observeItems(): Flow<List<TrashItem>>

    suspend fun getItems(): List<TrashItem>

    /** Live `ADJUSTMENT` rows of [accountIds]. */
    suspend fun getLiveAdjustments(accountIds: Set<String>): List<Transaction>

    /** The accounts that were merged into one of [accountIds]. */
    suspend fun getMergedInto(accountIds: Set<String>): List<Account>

    /** Every account that is not deleted, archived and ignored ones included. */
    suspend fun getLiveAccounts(): List<Account>

    /**
     * Makes deleted accounts and transactions live again and brings balances and snapshots in step, all or nothing.
     * A restored account is not the primary one. Throws `ArithmeticException` when a balance overflows.
     */
    suspend fun restoreLedger(
        accountIds: Set<String>,
        transactionIds: Set<String>,
        now: Long,
    )

    /**
     * Hard-deletes what was soft-deleted at or before [deletedThrough] and nothing else refers to, all or nothing.
     * A live row is never deleted; a refund whose spend is gone loses its link. An account or category that is still
     * referred to stays for a later call.
     */
    suspend fun purge(deletedThrough: Long)
}
