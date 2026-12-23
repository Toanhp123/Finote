package io.github.toanhp123.finote.domain.recurring.error

import io.github.toanhp123.finote.domain.transaction.error.TransactionError

/** Why a change to a plan or a period was refused. Nothing was written. */
sealed interface RecurringError {
    data object NotFound : RecurringError

    /** The period, or the row picked for it, is no longer in the state the answer was given for. */
    data object PeriodChanged : RecurringError

    /** A captured notification is not booked yet, and it may be this payment. */
    data object StillReading : RecurringError

    /** The bank's notification may still come. */
    data object TooEarly : RecurringError

    data object InvalidAmount : RecurringError

    data object InvalidDate : RecurringError

    data object InvalidName : RecurringError

    data object InvalidSchedule : RecurringError

    data object AccountUnusable : RecurringError

    data object InvalidCategory : RecurringError

    data object InvalidTransfer : RecurringError

    /** The ledger may hold this payment already: ask again with every one of [reasons] confirmed. */
    data class NeedsConfirmation(
        val reasons: Set<ConfirmReason>,
    ) : RecurringError

    /** The ledger refused the row. */
    data class Ledger(
        val error: TransactionError,
    ) : RecurringError
}

/** What the user saw and accepted. A reason not in the confirmed set asks again. */
sealed interface ConfirmReason {
    /** This listed row has the typed amount. */
    data class SameAmount(
        val transactionId: String,
    ) : ConfirmReason

    /** An account of the plan was corrected after the recorded time. */
    data object AdjustedAfter : ConfirmReason
}
