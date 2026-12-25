package io.github.toanhp123.finote.data.recurring.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPeriodEntity
import io.github.toanhp123.finote.data.recurring.local.entity.RecurringPlanEntity
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_plans ORDER BY createdAt ASC, id ASC")
    fun observePlans(): Flow<List<RecurringPlanEntity>>

    @Query("SELECT * FROM recurring_plans ORDER BY createdAt ASC, id ASC")
    suspend fun getPlans(): List<RecurringPlanEntity>

    @Query("SELECT * FROM recurring_plans WHERE id = :id")
    suspend fun getPlan(id: String): RecurringPlanEntity?

    @Insert
    suspend fun insertPlan(plan: RecurringPlanEntity)

    @Update
    suspend fun updatePlan(plan: RecurringPlanEntity)

    @Query("DELETE FROM recurring_plans WHERE id = :id")
    suspend fun deletePlan(id: String)

    @Query("SELECT * FROM recurring_periods ORDER BY dueDate ASC, id ASC")
    fun observePeriods(): Flow<List<RecurringPeriodEntity>>

    @Query("SELECT * FROM recurring_periods ORDER BY dueDate ASC, id ASC")
    suspend fun getAllPeriods(): List<RecurringPeriodEntity>

    /** Live rows with `timestamp >= from`, ordered like `TransactionDao.observeBetween`. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp >= :from " +
            "ORDER BY timestamp DESC, createdAt DESC, id DESC",
    )
    suspend fun getLiveRows(from: Long): List<TransactionEntity>

    @Query("SELECT * FROM recurring_periods WHERE planId = :planId ORDER BY dueDate ASC")
    suspend fun getPeriods(planId: String): List<RecurringPeriodEntity>

    @Query("SELECT * FROM recurring_periods WHERE id = :id")
    suspend fun getPeriod(id: String): RecurringPeriodEntity?

    @Query("SELECT * FROM recurring_periods WHERE status = 'OPEN' ORDER BY dueDate ASC, id ASC")
    suspend fun getOpenPeriods(): List<RecurringPeriodEntity>

    @Query("SELECT * FROM recurring_periods WHERE transactionId = :transactionId")
    suspend fun getPeriodOfTransaction(transactionId: String): RecurringPeriodEntity?

    @Query("SELECT * FROM recurring_periods WHERE transactionId IN (:transactionIds) ORDER BY dueDate ASC, id ASC")
    suspend fun getPeriodsPaidBy(transactionIds: Collection<String>): List<RecurringPeriodEntity>

    @Insert
    suspend fun insertPeriods(periods: List<RecurringPeriodEntity>)

    @Update
    suspend fun updatePeriod(period: RecurringPeriodEntity)

    @Query("DELETE FROM recurring_periods WHERE id IN (:ids)")
    suspend fun deletePeriods(ids: Collection<String>)

    /** A purged row left `transactionId` null, so the join finds nothing and the flag is false. */
    @Query(
        "SELECT p.*, t.pairedIntoId IS NOT NULL AS isHiddenByPairing FROM recurring_periods p " +
            "LEFT JOIN transactions t ON t.id = p.transactionId " +
            "WHERE p.status = 'PAID' AND (p.transactionId IS NULL OR t.deletedAt IS NOT NULL) " +
            "ORDER BY p.dueDate ASC, p.id ASC",
    )
    suspend fun getLostPeriods(): List<LostPeriodRow>

    /** "Touches the account" is the rule of `Transaction.touches`. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND type != 'ADJUSTMENT' " +
            "AND (accountId IN (:accountIds) OR (type = 'TRANSFER' AND toAccountId IN (:accountIds))) " +
            "AND timestamp >= :from AND timestamp < :until " +
            "AND id NOT IN (SELECT transactionId FROM recurring_periods WHERE transactionId IS NOT NULL) " +
            "ORDER BY timestamp ASC, createdAt ASC, id ASC",
    )
    suspend fun getUnlinkedRows(
        accountIds: Collection<String>,
        from: Long,
        until: Long,
    ): List<TransactionEntity>

    /** [getUnlinkedRows] with the linked rows. */
    @Query(
        "SELECT * FROM transactions WHERE deletedAt IS NULL AND type != 'ADJUSTMENT' " +
            "AND (accountId IN (:accountIds) OR (type = 'TRANSFER' AND toAccountId IN (:accountIds))) " +
            "AND timestamp >= :from AND timestamp < :until " +
            "ORDER BY timestamp ASC, createdAt ASC, id ASC",
    )
    suspend fun getRows(
        accountIds: Collection<String>,
        from: Long,
        until: Long,
    ): List<TransactionEntity>

    @Query(
        "SELECT EXISTS(SELECT 1 FROM transactions WHERE deletedAt IS NULL AND type = 'ADJUSTMENT' " +
            "AND accountId IN (:accountIds) AND timestamp > :time)",
    )
    suspend fun hasAdjustmentAfter(
        accountIds: Collection<String>,
        time: Long,
    ): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM notification_logs WHERE status = 'PENDING')")
    suspend fun hasPendingNotifications(): Boolean
}
