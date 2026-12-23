package io.github.toanhp123.finote.domain.recurring.model

import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate

/**
 * A repeating bill. [amount] is VND. [startDate] is the first due date and anchors the schedule; [nextDueDate] is the
 * first one with no period yet. Automatic writing never goes before [autoWriteFrom].
 */
data class RecurringPlan(
    val id: String,
    val name: String,
    val amount: Long,
    val type: TransactionType,
    val accountId: String,
    val toAccountId: String?,
    val categoryId: String?,
    val merchantName: String?,
    val frequency: RecurrenceFrequency,
    val intervalCount: Int,
    val startDate: LocalDate,
    val nextDueDate: LocalDate,
    val shouldAutoCreate: Boolean,
    val autoWriteFrom: LocalDate,
    val remindDaysBefore: Int,
    val isActive: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val accountIds: Set<String> get() = setOfNotNull(accountId, toAccountId)

    // Name, amount and merchant must never reach a log or crash report.
    override fun toString() =
        "RecurringPlan(id=$id, type=$type, accountId=$accountId, startDate=$startDate, nextDueDate=$nextDueDate)"
}
