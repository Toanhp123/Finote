package io.github.toanhp123.finote.domain.transaction.service

import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

/** Pure refund rules. Money math is exact: an overflow throws `ArithmeticException`. `null` means allowed. */
object RefundRules {
    /** [target] when it is the live expense that [refund] names, else null (the refund reads as unlinked). */
    fun originalOf(
        refund: Transaction,
        target: Transaction?,
    ): Transaction? =
        target?.takeIf {
            it.id == refund.refundForTransactionId && it.deletedAt == null && it.type == TransactionType.EXPENSE
        }

    /** [original]'s amount minus the live refunds in [linkedRefunds], skipping [excludingId]. */
    fun roomLeft(
        original: Transaction,
        linkedRefunds: List<Transaction>,
        excludingId: String?,
    ): Long = Math.subtractExact(original.amount, liveSum(linkedRefunds, excludingId))

    fun checkLink(
        amount: Long,
        target: Transaction?,
        linkedRefunds: List<Transaction>,
        excludingId: String?,
    ): TransactionError? {
        if (target == null || target.deletedAt != null || target.type != TransactionType.EXPENSE) {
            return TransactionError.InvalidRefundLink
        }
        val room = roomLeft(target, linkedRefunds, excludingId)
        return TransactionError.RefundExceedsOriginal(room).takeIf { amount > room }
    }

    /** A spend with live refunds cannot change type or drop below their sum. */
    fun checkSpendEdit(
        newAmount: Long,
        newType: TransactionType,
        linkedRefunds: List<Transaction>,
    ): TransactionError? =
        when {
            linkedRefunds.none { it.isLiveRefund() } -> null
            newType != TransactionType.EXPENSE -> TransactionError.SpendHasRefunds
            newAmount < liveSum(linkedRefunds, null) -> TransactionError.RefundsExceedAmount
            else -> null
        }

    /**
     * Ids of the refunds that lose the link to [target]; [linkedRefunds] are its live refunds. All of them when
     * [target] is not an expense. Otherwise the ones not in [comingBack] claim the amount first, then the rest, each
     * group oldest first; one that does not fit what is left is unlinked and the next is still tried.
     */
    fun refundsToUnlink(
        target: Transaction,
        linkedRefunds: List<Transaction>,
        comingBack: Set<String>,
    ): Set<String> {
        if (target.type != TransactionType.EXPENSE) return linkedRefunds.mapTo(mutableSetOf()) { it.id }
        var room = target.amount
        val unlinked = mutableSetOf<String>()
        linkedRefunds
            .sortedWith(compareBy<Transaction> { it.id in comingBack }.thenBy { it.createdAt }.thenBy { it.id })
            .forEach { if (it.amount <= room) room -= it.amount else unlinked += it.id }
        return unlinked
    }

    /** Stable: rows of [merchantName] (trimmed, ignoring case, both non-blank) first, the rest in input order. */
    fun orderCandidates(
        candidates: List<Transaction>,
        merchantName: String?,
    ): List<Transaction> {
        val wanted = merchantName?.trim().orEmpty()
        if (wanted.isEmpty()) return candidates
        val (same, rest) =
            candidates.partition {
                it.merchantName
                    ?.trim()
                    .orEmpty()
                    .equals(wanted, ignoreCase = true)
            }
        return same + rest
    }

    private fun Transaction.isLiveRefund() = deletedAt == null && type == TransactionType.REFUND

    private fun liveSum(
        refunds: List<Transaction>,
        excludingId: String?,
    ): Long =
        refunds
            .filter { it.isLiveRefund() && it.id != excludingId }
            .fold(0L) { sum, row -> Math.addExact(sum, row.amount) }
}
