package io.github.toanhp123.finote.domain.recurring.repository

import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Recurring plans and their periods. Rows are hard-deleted; deleting a plan drops its periods and keeps the ledger.
 * Plans come oldest first, periods by due date. A second period of a plan on one date, or a second period paid by one
 * row, fails as a storage error. The repository checks no business rule: use cases decide inside
 * `TransactionRunner.write` before they call it.
 */
interface RecurringRepository {
    fun observePlans(): Flow<List<RecurringPlan>>

    fun observePeriods(): Flow<List<RecurringPeriod>>

    /**
     * The live rows with `from <= timestamp`, the live accounts as `AccountRepository.observeAccounts` orders them, all
     * periods and all plans, from one read of the database: at start, then after each commit to any of the four tables.
     * Bursts may be conflated into one emission. A failed read of the rows, accounts or periods ends the flow; one of
     * the plans gives null [LedgerSnapshot.plans], and the next commit reads again.
     */
    fun observeLedger(from: Long): Flow<LedgerSnapshot>

    suspend fun getPlans(): List<RecurringPlan>

    suspend fun getPlan(id: String): RecurringPlan?

    suspend fun insertPlan(plan: RecurringPlan)

    suspend fun updatePlan(plan: RecurringPlan)

    suspend fun deletePlan(id: String)

    suspend fun getPeriods(planId: String): List<RecurringPeriod>

    suspend fun getPeriod(id: String): RecurringPeriod?

    suspend fun getOpenPeriods(): List<RecurringPeriod>

    suspend fun getPeriodOfTransaction(transactionId: String): RecurringPeriod?

    /** The periods, of any plan, that one of [transactionIds] pays. */
    suspend fun getPeriodsPaidBy(transactionIds: Set<String>): List<RecurringPeriod>

    suspend fun insertPeriods(periods: List<RecurringPeriod>)

    suspend fun updatePeriod(period: RecurringPeriod)

    suspend fun deletePeriods(ids: Set<String>)

    /** `PAID` periods whose row is missing or soft-deleted. */
    suspend fun getLostPeriods(): List<LostPeriod>

    /**
     * Live rows, adjustments left out, that no period links to: one of [accountIds] is the source or a transfer's
     * destination, and `from <= timestamp < until`. Oldest first.
     */
    suspend fun getUnlinkedRows(
        accountIds: Set<String>,
        from: Long,
        until: Long,
    ): List<Transaction>

    /** Like [getUnlinkedRows], rows that a period links to included. */
    suspend fun getRows(
        accountIds: Set<String>,
        from: Long,
        until: Long,
    ): List<Transaction>

    /** True when one of [accountIds] has a live adjustment strictly later than [time]. */
    suspend fun hasAdjustmentAfter(
        accountIds: Set<String>,
        time: Long,
    ): Boolean

    /** True while a captured notification is not yet booked. */
    suspend fun hasPendingNotifications(): Boolean
}
