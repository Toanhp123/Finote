package io.github.toanhp123.finote.domain.recurring.model

import java.time.LocalDate

/**
 * One due date of a plan. [transactionId] is the row that paid it. A write-blocked period is never written
 * automatically, and a rejected row never matches it again. The time fields are epoch ms.
 */
data class RecurringPeriod(
    val id: String,
    val planId: String,
    val dueDate: LocalDate,
    val status: PeriodStatus,
    val transactionId: String?,
    val isWriteBlocked: Boolean,
    val rejectedTransactionIds: Set<String>,
    val remindedAt: Long?,
    val askedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
) {
    override fun toString() = "RecurringPeriod(id=$id, planId=$planId, dueDate=$dueDate, status=$status)"
}
