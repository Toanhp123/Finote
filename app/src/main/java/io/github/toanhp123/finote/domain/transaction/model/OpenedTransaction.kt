package io.github.toanhp123.finote.domain.transaction.model

/**
 * [original] is the live spend a refund names; [refundedTotal] the sum of a spend's live refunds.
 * [isPaired]: auto-pairing made the row from two others.
 */
data class OpenedTransaction(
    val transaction: Transaction,
    val actions: List<TransactionAction>,
    val refundedTotal: Long,
    val original: Transaction?,
    val isPaired: Boolean = false,
) {
    // Amounts must never reach a log or crash report.
    override fun toString() = "OpenedTransaction"
}

/** What a row allows, declared in the order the menu lists them. */
enum class TransactionAction {
    EDIT,
    CHANGE_CATEGORY,
    RECORD_REFUND,
    UNPAIR,
    DELETE,
}
