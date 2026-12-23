package io.github.toanhp123.finote.domain.trash.error

/** Why a restore was refused. Nothing was written. */
sealed interface TrashError {
    /** The restore may give wrong money: ask again with every one of [reasons] confirmed. */
    data class NeedsConfirmation(
        val reasons: Set<RestoreWarning>,
    ) : TrashError

    data object AmountOverflow : TrashError
}

/**
 * What the user saw and accepted. A reason not in the confirmed set asks again. A `count` is the number of picked
 * transactions the reason is about, so a changed number asks again too.
 */
sealed interface RestoreWarning {
    /** An account of the rows was corrected after they were deleted. */
    data class CorrectedAfter(
        val count: Int,
    ) : RestoreWarning

    /** An account was merged into an account of the rows after they were deleted. */
    data class MergedAfter(
        val count: Int,
    ) : RestoreWarning

    /** The rows are balance corrections themselves. */
    data class IsCorrection(
        val count: Int,
    ) : RestoreWarning

    /** A recurring period these rows could pay is paid by another row. */
    data class PeriodAnswered(
        val count: Int,
    ) : RestoreWarning

    /** The account that comes back and another one may be one real bank account. */
    data class SameBankAccount(
        val returningId: String,
        val otherId: String,
    ) : RestoreWarning
}
