package io.github.toanhp123.finote.data.recurring.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.toanhp123.finote.data.transaction.local.entity.TransactionEntity
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus

/**
 * One due date (`yyyy-MM-dd`) of a plan. One row pays one period, and purging that row clears the link.
 * [rejectedTransactionIds] is comma-separated.
 */
@Entity(
    tableName = "recurring_periods",
    foreignKeys =
        [
            ForeignKey(
                entity = RecurringPlanEntity::class,
                parentColumns = ["id"],
                childColumns = ["planId"],
                onDelete = ForeignKey.CASCADE,
            ),
            ForeignKey(
                entity = TransactionEntity::class,
                parentColumns = ["id"],
                childColumns = ["transactionId"],
                onDelete = ForeignKey.SET_NULL,
            ),
        ],
    indices = [Index(value = ["planId", "dueDate"], unique = true), Index(value = ["transactionId"], unique = true)],
)
data class RecurringPeriodEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val dueDate: String,
    val status: PeriodStatus,
    val transactionId: String?,
    @ColumnInfo(defaultValue = "0") val isWriteBlocked: Boolean,
    @ColumnInfo(defaultValue = "''") val rejectedTransactionIds: String,
    val remindedAt: Long?,
    val askedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
) {
    override fun toString() = "RecurringPeriodEntity(id=$id, planId=$planId, dueDate=$dueDate, status=$status)"
}
