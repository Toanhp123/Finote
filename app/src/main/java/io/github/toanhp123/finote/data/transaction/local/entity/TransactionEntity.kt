package io.github.toanhp123.finote.data.transaction.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import io.github.toanhp123.finote.data.account.local.entity.AccountEntity
import io.github.toanhp123.finote.data.category.local.entity.CategoryEntity
import io.github.toanhp123.finote.data.notification.local.entity.NotificationLogEntity
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.TransactionSource
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

// No single-column accountId / toAccountId index: the composites below already lead with them.
@Entity(
    tableName = "transactions",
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
                entity = NotificationLogEntity::class,
                parentColumns = ["id"],
                childColumns = ["notificationLogId"],
                onDelete = ForeignKey.SET_NULL,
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
            Index(value = ["accountId", "timestamp"]),
            Index(value = ["toAccountId", "timestamp"]),
            Index(value = ["categoryId"]),
            Index(value = ["timestamp"]),
            Index(value = ["notificationLogId"]),
            Index(value = ["pairedIntoId"]),
            Index(value = ["refundForTransactionId"]),
        ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    /** Positive VND. Validated in the domain layer. */
    val amount: Long,
    /** Always charged to [accountId]. */
    @ColumnInfo(defaultValue = "0") val feeAmount: Long,
    val type: TransactionType,
    /** Only set when [type] is ADJUSTMENT. */
    val adjustmentDirection: AdjustmentDirection?,
    val accountId: String,
    /** Required when [type] is TRANSFER. */
    val toAccountId: String?,
    val categoryId: String?,
    val timestamp: Long,
    val merchantName: String?,
    val note: String,
    val source: TransactionSource,
    // Column name follows the spec; the property carries the `is` prefix the naming rule demands.
    @ColumnInfo(name = "excludeFromAnalytics") val isExcludedFromAnalytics: Boolean,
    @ColumnInfo(defaultValue = "NONE") val reimbursementStatus: ReimbursementStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    /** VND balance the bank printed after this transaction; null for a manual one. */
    val postBalance: Long?,
    /** The notification this transaction came from. Cleared when the log row is purged. */
    val notificationLogId: String?,
    /** Transfer only: VND balance the receiving bank printed. */
    val toPostBalance: Long? = null,
    /** Transfer only: the receiver's own notification time. */
    val toTimestamp: Long? = null,
    /** On a soft-deleted original: the TRANSFER that replaced it. */
    val pairedIntoId: String? = null,
    /** Refund only: the spend this refund belongs to. No foreign key: the trash purge hard-deletes spends. */
    val refundForTransactionId: String? = null,
) {
    // Amount, balances, merchant and note must never reach a log or crash report.
    override fun toString() = "TransactionEntity(id=$id, type=$type, source=$source)"
}
