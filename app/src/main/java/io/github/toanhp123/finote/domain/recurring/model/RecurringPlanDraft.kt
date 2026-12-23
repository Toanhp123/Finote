package io.github.toanhp123.finote.domain.recurring.model

import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import java.time.LocalDate

/** What the plan form submits. [id] is null for a new plan; [amount] is VND; [startDate] is the first due date. */
data class RecurringPlanDraft(
    val id: String?,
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
    val remindDaysBefore: Int,
    val shouldAutoCreate: Boolean,
) {
    // Name, amount and merchant must never reach a log or crash report.
    override fun toString() = "RecurringPlanDraft(id=$id, type=$type, accountId=$accountId, startDate=$startDate)"
}
