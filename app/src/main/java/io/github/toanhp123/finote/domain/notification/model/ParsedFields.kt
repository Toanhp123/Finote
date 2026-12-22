package io.github.toanhp123.finote.domain.notification.model

import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** What a rule read from a notification. [type] is INCOME or EXPENSE. Money is VND. */
data class ParsedFields(
    val amount: Long,
    val type: TransactionType,
    val accountMask: String?,
    val postBalance: Long?,
    val merchant: String?,
    val note: String?,
    /** What is left of a card limit, as the notification reports it. */
    val availableCredit: Long? = null,
) {
    // Amount, mask, balance, available credit and text stay out of logs and crash reports.
    override fun toString() =
        "ParsedFields(type=$type, hasMask=${accountMask != null}, hasPostBalance=${postBalance != null})"
}
