package io.github.toanhp123.finote.domain.transaction.error

/** Why a transaction change was refused. Decided in the domain, before anything is written. */
sealed interface TransactionError {
    /** Missing or soft-deleted. */
    data object NotFound : TransactionError

    /** Before 2000-01-01 or more than 366 days ahead. */
    data object InvalidTimestamp : TransactionError

    /** Missing, deleted, archived, or ignored. */
    data object AccountUnusable : TransactionError

    data object CategoryNotFound : TransactionError

    /** An expense needs an expense category, an income needs an income category. */
    data object CategoryTypeMismatch : TransactionError

    /**
     * The transfer fields do not fit the type: a transfer without a destination, to its own source, or with a
     * category; or a destination or fee on another type; or a negative fee.
     */
    data object InvalidTransfer : TransactionError

    /** The amount is zero or negative. */
    data object InvalidAmount : TransactionError

    /** A type the form cannot write, such as an adjustment. */
    data object UnsupportedType : TransactionError

    /** The balance math left the `Long` range. Nothing was written. */
    data object AmountOverflow : TransactionError

    /** A refund link on a row that is not a refund, or a link target that is not a live expense. */
    data object InvalidRefundLink : TransactionError

    /** The refund is bigger than what is left of its original; [room] is that rest, in VND. */
    data class RefundExceedsOriginal(
        val room: Long,
    ) : TransactionError {
        // The amount must not reach a log or crash report.
        override fun toString() = "RefundExceedsOriginal"
    }

    /** A spend was lowered below the sum of its live refunds. */
    data object RefundsExceedAmount : TransactionError

    /** A spend that has live refunds cannot change type. */
    data object SpendHasRefunds : TransactionError
}
