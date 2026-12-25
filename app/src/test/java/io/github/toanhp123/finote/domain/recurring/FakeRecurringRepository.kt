package io.github.toanhp123.finote.domain.recurring

import io.github.toanhp123.finote.domain.account.repository.AccountRepository
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/**
 * Copies from the real repository: the sort orders, the cascade to periods, and one period per plan and date and per
 * row. [transactions] is the ledger the row queries read, for example `FakeTransactionRepository.stored.values`;
 * [observeLedger] reads [observedRows] and [accounts].
 */
class FakeRecurringRepository(
    private val observedRows: TransactionRepository = FakeTransactionRepository(),
    private val accounts: AccountRepository = FakeAccountRepository(),
    private val transactions: () -> Collection<Transaction> = { emptyList() },
) : RecurringRepository {
    private val plans = MutableStateFlow<List<RecurringPlan>>(emptyList())
    private val periods = MutableStateFlow<List<RecurringPeriod>>(emptyList())
    var isNotificationPending = false

    private fun storePlans(next: List<RecurringPlan>) {
        check(next.distinctBy { it.id }.size == next.size) { "UNIQUE constraint failed" }
        plans.value = next.sortedWith(compareBy<RecurringPlan> { it.createdAt }.thenBy { it.id })
    }

    private fun storePeriods(next: List<RecurringPeriod>) {
        val links = next.mapNotNull { it.transactionId }
        check(
            next.distinctBy { it.id }.size == next.size &&
                next.distinctBy { it.planId to it.dueDate }.size == next.size &&
                links.distinct().size == links.size,
        ) { "UNIQUE constraint failed" }
        periods.value = next.sortedWith(compareBy<RecurringPeriod> { it.dueDate }.thenBy { it.id })
    }

    override fun observePlans(): Flow<List<RecurringPlan>> = plans

    override fun observePeriods(): Flow<List<RecurringPeriod>> = periods

    // Separate flows, so a change to two is two emissions here; the one real read is in RecurringRepositoryImplTest.
    override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
        combine(
            observedRows.observeTransactionsBetween(from, Long.MAX_VALUE),
            periods,
            accounts.observeAccounts(),
            plans,
            ::LedgerSnapshot,
        )

    override suspend fun getPlans(): List<RecurringPlan> = plans.value

    override suspend fun getPlan(id: String): RecurringPlan? = plans.value.find { it.id == id }

    override suspend fun insertPlan(plan: RecurringPlan) = storePlans(plans.value + plan)

    override suspend fun updatePlan(plan: RecurringPlan) =
        storePlans(plans.value.map { if (it.id == plan.id) plan else it })

    override suspend fun deletePlan(id: String) {
        storePlans(plans.value.filterNot { it.id == id })
        storePeriods(periods.value.filterNot { it.planId == id })
    }

    override suspend fun getPeriods(planId: String): List<RecurringPeriod> =
        periods.value.filter { it.planId == planId }

    override suspend fun getPeriod(id: String): RecurringPeriod? = periods.value.find { it.id == id }

    override suspend fun getOpenPeriods(): List<RecurringPeriod> =
        periods.value.filter { it.status == PeriodStatus.OPEN }

    override suspend fun getPeriodOfTransaction(transactionId: String): RecurringPeriod? =
        periods.value.find { it.transactionId == transactionId }

    override suspend fun getPeriodsPaidBy(transactionIds: Set<String>): List<RecurringPeriod> =
        periods.value.filter { it.transactionId in transactionIds }

    override suspend fun insertPeriods(periods: List<RecurringPeriod>) = storePeriods(this.periods.value + periods)

    override suspend fun updatePeriod(period: RecurringPeriod) =
        storePeriods(periods.value.map { if (it.id == period.id) period else it })

    override suspend fun deletePeriods(ids: Set<String>) = storePeriods(periods.value.filterNot { it.id in ids })

    override suspend fun getLostPeriods(): List<LostPeriod> {
        val rows = transactions().associateBy { it.id }
        return periods.value.filter { it.status == PeriodStatus.PAID }.mapNotNull { period ->
            val row = period.transactionId?.let(rows::get)
            val isLost = period.transactionId == null || row?.deletedAt != null
            if (isLost) LostPeriod(period, isHiddenByPairing = row?.pairedIntoId != null) else null
        }
    }

    override suspend fun getUnlinkedRows(
        accountIds: Set<String>,
        from: Long,
        until: Long,
    ): List<Transaction> {
        val linked = periods.value.mapNotNullTo(HashSet()) { it.transactionId }
        return getRows(accountIds, from, until).filterNot { it.id in linked }
    }

    override suspend fun getRows(
        accountIds: Set<String>,
        from: Long,
        until: Long,
    ): List<Transaction> =
        transactions()
            .filter { row ->
                row.type != TransactionType.ADJUSTMENT && accountIds.any(row::touches) &&
                    row.timestamp >= from && row.timestamp < until
            }.sortedWith(compareBy<Transaction> { it.timestamp }.thenBy { it.createdAt }.thenBy { it.id })

    override suspend fun hasAdjustmentAfter(
        accountIds: Set<String>,
        time: Long,
    ): Boolean =
        transactions().any {
            it.type == TransactionType.ADJUSTMENT && it.deletedAt == null && it.accountId in accountIds &&
                it.timestamp > time
        }

    override suspend fun hasPendingNotifications(): Boolean = isNotificationPending
}
