package io.github.toanhp123.finote.domain.transaction.usecase

import io.github.toanhp123.finote.domain.account.model.DriftKey
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/**
 * Copies from the real repository: `observeTransactions` hides deleted rows, filters by `touches`, sorts newest first.
 * Does not copy: balance writes. Business rules live in the domain, not in the repository.
 * [failWrite] makes every write throw, for example an `ArithmeticException` from the balance math.
 * Accounts in [activeAccounts] count as existing and live.
 */
class FakeTransactionRepository(
    val activeAccounts: Set<String> = emptySet(),
    val categories: Map<String, CategoryType> = emptyMap(),
) : TransactionRepository {
    val stored = mutableMapOf<String, Transaction>()
    var lastAccountId: String? = null
    val lastCategoryIds: MutableMap<TransactionType, String?> = mutableMapOf()
    var writes = 0
        private set
    val reconcileCalls = mutableListOf<ReconcileCall>()
    var reconcileResult: Transaction? = null

    /** What [getDriftKey] returns, whatever the account. */
    var driftKey: DriftKey? = null

    /** Runs on every [getDriftKey] call, before it answers; a test can assert where it ran or make it throw. */
    var onGetDriftKey: () -> Unit = {}

    /** Source of [observeTransactions]; a non-null account id keeps rows with that source or transfer destination. */
    val transactionsFlow = MutableStateFlow<List<Transaction>>(emptyList())
    val observedAccountIds = mutableListOf<String?>()
    var failObserve: Throwable? = null
    var failHasTransactions: Throwable? = null
    var hasTransactionsSubscriptions = 0

    /** How many times a collector started on [observeRecent]. */
    var recentSubscriptions = 0
    var failLastChoice: Throwable? = null
    var failUpdate: Throwable? = null
    var failWrite: Throwable? = null

    data class ReconcileCall(
        val id: String,
        val accountId: String,
        val actualBalance: Long,
        val now: Long,
    )

    override suspend fun getTransaction(id: String): Transaction? = stored[id]

    override suspend fun getUsableAccountIds(accountIds: Set<String>): Set<String> =
        accountIds.intersect(activeAccounts)

    override suspend fun getCategoryType(categoryId: String): CategoryType? = categories[categoryId]

    override suspend fun getLastManualAccountId(): String? = failLastChoice?.let { throw it } ?: lastAccountId

    override suspend fun getLastManualCategoryId(type: TransactionType): String? = lastCategoryIds[type]

    override fun observeTransactions(accountId: String?): Flow<List<Transaction>> {
        observedAccountIds += accountId
        val failure = failObserve
        return if (failure != null) {
            flow { throw failure }
        } else {
            transactionsFlow.map { rows ->
                rows
                    .filter { it.deletedAt == null && (accountId == null || it.touches(accountId)) }
                    .sortedWith(
                        compareByDescending<Transaction> { it.timestamp }
                            .thenByDescending { it.createdAt }
                            .thenByDescending { it.id },
                    )
            }
        }
    }

    override fun observeTransactionsBetween(
        startInclusive: Long,
        endExclusive: Long,
    ): Flow<List<Transaction>> =
        observeTransactions(null).map { rows -> rows.filter { it.timestamp in startInclusive until endExclusive } }

    override fun observeRecent(
        limit: Int,
        endExclusive: Long,
    ): Flow<List<Transaction>> =
        observeTransactions(null)
            .map { rows -> rows.filter { it.timestamp < endExclusive }.take(limit) }
            .onStart { recentSubscriptions++ }

    override fun observeHasTransactions(): Flow<Boolean> =
        transactionsFlow
            .map { rows -> rows.any { it.deletedAt == null } }
            .onStart {
                hasTransactionsSubscriptions++
                failHasTransactions?.let { throw it }
            }

    override suspend fun add(transaction: Transaction) {
        failWrite?.let { throw it }
        writes++
        stored[transaction.id] = transaction
    }

    override suspend fun reconcile(
        id: String,
        accountId: String,
        actualBalance: Long,
        now: Long,
    ): Transaction? {
        failWrite?.let { throw it }
        reconcileCalls += ReconcileCall(id, accountId, actualBalance, now)
        return reconcileResult
    }

    override suspend fun getDriftKey(accountId: String): DriftKey? {
        onGetDriftKey()
        return driftKey
    }

    override suspend fun update(transaction: Transaction) {
        failUpdate?.let { throw it }
        failWrite?.let { throw it }
        writes++
        stored[transaction.id] = transaction
    }

    override suspend fun softDelete(
        id: String,
        deletedAt: Long,
    ) {
        failWrite?.let { throw it }
        writes++
        stored[id] = checkNotNull(stored[id]).copy(deletedAt = deletedAt, updatedAt = deletedAt)
    }

    override suspend fun getLinkedRefunds(originalId: String): List<Transaction> =
        stored.values
            .filter { it.liveRefundOf(originalId) }
            .sortedWith(compareByDescending<Transaction> { it.timestamp }.thenBy { it.id })

    override suspend fun getRefundCandidates(
        refundId: String,
        amount: Long,
        from: Long,
        to: Long,
    ): List<Transaction> =
        stored.values
            .filter { it.type == TransactionType.EXPENSE && it.deletedAt == null && it.id != refundId }
            .filter { it.timestamp in from..to }
            .filter { spend ->
                val refunded =
                    stored.values
                        .filter {
                            it.id != refundId &&
                                it.liveRefundOf(
                                    spend.id,
                                )
                        }.sumOf { it.amount }
                spend.amount - refunded >= amount
            }.sortedWith(compareByDescending<Transaction> { it.timestamp }.thenBy { it.id })

    override suspend fun syncLinkedRefunds(
        originalId: String,
        categoryId: String?,
        isExcludedFromAnalytics: Boolean,
        now: Long,
    ) {
        failWrite?.let { throw it }
        writes++
        stored.values.filter { it.liveRefundOf(originalId) }.forEach {
            stored[it.id] =
                it.copy(categoryId = categoryId, isExcludedFromAnalytics = isExcludedFromAnalytics, updatedAt = now)
        }
    }

    override suspend fun unlinkRefunds(
        ids: Set<String>,
        now: Long,
    ) {
        failWrite?.let { throw it }
        if (ids.isEmpty()) return
        writes++
        ids.mapNotNull { stored[it] }.forEach {
            stored[it.id] =
                it.copy(
                    refundForTransactionId = null,
                    isExcludedFromAnalytics = false,
                    updatedAt = now,
                )
        }
    }

    private fun Transaction.liveRefundOf(originalId: String) =
        type == TransactionType.REFUND && deletedAt == null && refundForTransactionId == originalId
}
