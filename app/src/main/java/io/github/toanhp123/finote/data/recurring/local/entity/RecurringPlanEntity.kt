package io.github.toanhp123.finote.data.recurring.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.category.local.entity.CategoryEntity
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** A repeating bill. Dates are `yyyy-MM-dd`. Plans, not money records: rows are hard-deleted. */
@Entity(
    tableName = "recurring_plans",
    foreignKeys =
        [
            ForeignKey(
                entity = AccountEntity::class,
                parentColumns = ["id"],
                childColumns = ["accountId"],
                onDelete = ForeignKey.RESTRICT,
            ),
            ForeignKey(
                entity = AccountEntity::class,
                parentColumns = ["id"],
                childColumns = ["toAccountId"],
                onDelete = ForeignKey.RESTRICT,
            ),
            ForeignKey(
                entity = CategoryEntity::class,
                parentColumns = ["id"],
                childColumns = ["categoryId"],
                onDelete = ForeignKey.RESTRICT,
            ),
        ],
    indices =
        [
            Index(value = ["accountId"]),
            Index(value = ["toAccountId"]),
            Index(value = ["categoryId"]),
        ],
)
data class RecurringPlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amount: Long,
    val type: TransactionType,
    val accountId: String,
    val toAccountId: String?,
    val categoryId: String?,
    val merchantName: String?,
    val frequency: RecurrenceFrequency,
    val intervalCount: Int,
    val startDate: String,
    val nextDueDate: String,
    // Column name follows the spec; the property carries the prefix the naming rule demands.
    @ColumnInfo(name = "autoCreate") val shouldAutoCreate: Boolean,
    val autoWriteFrom: String,
    val remindDaysBefore: Int,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    // Name, amount and merchant must never reach a log or crash report.
    override fun toString() =
        "RecurringPlanEntity(id=$id, type=$type, accountId=$accountId, startDate=$startDate, nextDueDate=$nextDueDate)"
}
