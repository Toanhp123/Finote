package io.github.toanhp123.finote.data.recurring.repository

import androidx.room3.withReadTransaction
import io.github.toanhp123.finote.data.account.mapper.toDomain
import io.github.toanhp123.finote.data.database.FinoteDatabase
import io.github.toanhp123.finote.data.database.mapStorageErrors
import io.github.toanhp123.finote.data.database.storage
import io.github.toanhp123.finote.data.database.storageWrite
import io.github.toanhp123.finote.data.recurring.mapper.toDomain
import io.github.toanhp123.finote.data.recurring.mapper.toEntity
import io.github.toanhp123.finote.data.transaction.mapper.toDomain
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.model.LedgerSnapshot
import io.github.toanhp123.finote.domain.recurring.model.LostPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.domain.recurring.repository.RecurringRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RecurringRepositoryImpl
    @Inject
    constructor(
        private val db: FinoteDatabase,
    ) : RecurringRepository {
        private val recurring = db.recurringDao()
        private val accounts = db.accountDao()

        override fun observePlans(): Flow<List<RecurringPlan>> =
            recurring.observePlans().map { list -> list.map { it.toDomain() } }.mapStorageErrors()

        override fun observePeriods(): Flow<List<RecurringPeriod>> =
            recurring.observePeriods().map { list -> list.map { it.toDomain() } }.mapStorageErrors()

        override fun observeLedger(from: Long): Flow<LedgerSnapshot> =
            db.invalidationTracker
                .createFlow("transactions", "accounts", "recurring_periods", "recurring_plans")
                .map {
                    db.withReadTransaction {
                        LedgerSnapshot(
                            rows = recurring.getLiveRows(from).map { it.toDomain() },
                            periods = recurring.getAllPeriods().map { it.toDomain() },
                            accounts = accounts.getAccounts().map { it.toDomain() },
                            plans = plansOrNull(),
                        )
                    }
                }.mapStorageErrors()

        // A failure of the plans alone leaves the rest of the same read usable. Nothing is logged.
        private suspend fun plansOrNull(): List<RecurringPlan>? =
            try {
                getPlans()
            } catch (_: StorageException) {
                null
            }

        override suspend fun getPlans(): List<RecurringPlan> = storage { recurring.getPlans().map { it.toDomain() } }

        override suspend fun getPlan(id: String): RecurringPlan? = storage { recurring.getPlan(id)?.toDomain() }

        override suspend fun insertPlan(plan: RecurringPlan) {
            db.storageWrite { recurring.insertPlan(plan.toEntity()) }
        }

        override suspend fun updatePlan(plan: RecurringPlan) {
            db.storageWrite { recurring.updatePlan(plan.toEntity()) }
        }

        override suspend fun deletePlan(id: String) {
            db.storageWrite { recurring.deletePlan(id) }
        }

        override suspend fun getPeriods(planId: String): List<RecurringPeriod> =
            storage { recurring.getPeriods(planId).map { it.toDomain() } }

        override suspend fun getPeriod(id: String): RecurringPeriod? = storage { recurring.getPeriod(id)?.toDomain() }

        override suspend fun getOpenPeriods(): List<RecurringPeriod> =
            storage { recurring.getOpenPeriods().map { it.toDomain() } }

        override suspend fun getPeriodOfTransaction(transactionId: String): RecurringPeriod? =
            storage { recurring.getPeriodOfTransaction(transactionId)?.toDomain() }

        override suspend fun getPeriodsPaidBy(transactionIds: Set<String>): List<RecurringPeriod> =
            storage { recurring.getPeriodsPaidBy(transactionIds).map { it.toDomain() } }

        override suspend fun insertPeriods(periods: List<RecurringPeriod>) {
            db.storageWrite { recurring.insertPeriods(periods.map { it.toEntity() }) }
        }

        override suspend fun updatePeriod(period: RecurringPeriod) {
            db.storageWrite { recurring.updatePeriod(period.toEntity()) }
        }

        override suspend fun deletePeriods(ids: Set<String>) {
            db.storageWrite { recurring.deletePeriods(ids) }
        }

        override suspend fun getLostPeriods(): List<LostPeriod> =
            storage { recurring.getLostPeriods().map { it.toDomain() } }

        override suspend fun getUnlinkedRows(
            accountIds: Set<String>,
            from: Long,
            until: Long,
        ): List<Transaction> = storage { recurring.getUnlinkedRows(accountIds, from, until).map { it.toDomain() } }

        override suspend fun getRows(
            accountIds: Set<String>,
            from: Long,
            until: Long,
        ): List<Transaction> = storage { recurring.getRows(accountIds, from, until).map { it.toDomain() } }

        override suspend fun hasAdjustmentAfter(
            accountIds: Set<String>,
            time: Long,
        ): Boolean = storage { recurring.hasAdjustmentAfter(accountIds, time) }

        override suspend fun hasPendingNotifications(): Boolean = storage { recurring.hasPendingNotifications() }
    }
