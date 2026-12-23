package io.github.toanhp123.finote.domain.trash.usecase

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKind
import io.github.toanhp123.finote.domain.trash.repository.TrashRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * [items] is the trash: a restore takes its rows and accounts out of it. Does not copy balance writes, merges or the
 * live accounts. The purge only records each cutoff; [failure] makes it throw.
 */
class FakeTrashRepository(
    private val failure: Throwable? = null,
) : TrashRepository {
    val purged = mutableListOf<Long>()
    val items = MutableStateFlow<List<TrashItem>>(emptyList())

    /** When set, every emission of [observeItems] throws it, as a Room error in a running query would. */
    var observeFailure: StorageException? = null
    var restoreFailure: Throwable? = null

    /** What [getLiveAdjustments] returns, whatever the accounts. */
    var liveAdjustments = emptyList<Transaction>()

    /** How many times [getItems] was read: a restore reads it once. */
    var reads = 0
        private set

    override suspend fun purge(deletedThrough: Long) {
        failure?.let { throw it }
        purged += deletedThrough
    }

    override fun observeItems(): Flow<List<TrashItem>> =
        items.map { rows ->
            observeFailure?.let { throw it }
            rows
        }

    override suspend fun getItems(): List<TrashItem> {
        reads++
        return items.value
    }

    override suspend fun getLiveAdjustments(accountIds: Set<String>): List<Transaction> = liveAdjustments

    override suspend fun getMergedInto(accountIds: Set<String>): List<Account> = emptyList()

    override suspend fun getLiveAccounts(): List<Account> = emptyList()

    override suspend fun restoreLedger(
        accountIds: Set<String>,
        transactionIds: Set<String>,
        now: Long,
    ) {
        restoreFailure?.let { throw it }
        items.value =
            items.value.filterNot {
                val ids = if (it.key.kind == TrashKind.ACCOUNT) accountIds else transactionIds
                it.key.kind != TrashKind.TAG && it.key.id in ids
            }
    }
}
