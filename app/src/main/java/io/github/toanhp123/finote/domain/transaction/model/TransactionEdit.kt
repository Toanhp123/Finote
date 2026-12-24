package io.github.toanhp123.finote.domain.transaction.model

import java.time.LocalDate

/**
 * What the edit form submits for an existing transaction. The time of day stays with the stored row.
 * A null [date] keeps the stored time: a day read earlier may be another day in the time zone of the save.
 * [tagIds] replaces the row's tags; null leaves them as they are.
 */
data class TransactionEdit(
    val fields: TransactionFields,
    val date: LocalDate?,
    val note: String,
    val isExcludedFromAnalytics: Boolean,
    val reimbursementStatus: ReimbursementStatus,
    val tagIds: Set<String>? = null,
)
