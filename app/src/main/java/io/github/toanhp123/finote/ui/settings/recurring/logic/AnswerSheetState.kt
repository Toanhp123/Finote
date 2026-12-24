package io.github.toanhp123.finote.ui.settings.recurring.logic

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.recurring.error.ConfirmReason
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.RecurringPeriod
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlan
import io.github.toanhp123.finote.ui.cashentry.logic.AmountExpression
import java.time.LocalDate

/** A row that may be the payment, with its day in the user's zone. */
data class DatedCandidate(
    val candidate: PeriodCandidate,
    val date: LocalDate,
)

/** A refusal shown in the sheet: the sheet covers the snackbar. */
enum class AnswerError { STILL_READING, TOO_EARLY, ACCOUNT_UNUSABLE, FAILED }

/** What is said after the sheet, in a snackbar. */
enum class AnswerMessage { PERIOD_CHANGED, NEXT_PERIOD_WRITTEN, LOAD_FAILED, FAILED }

/**
 * The answer sheet of one open period. [candidates] is null while loading, and nothing can be answered until then.
 * [amountText] holds digits only. [confirm] holds what the dialog shows. [isSaving] blocks a second write.
 */
data class AnswerSheetState(
    val plan: RecurringPlan,
    val period: RecurringPeriod,
    val today: LocalDate,
    val candidates: List<DatedCandidate>? = null,
    val accounts: Map<String, Account> = emptyMap(),
    val isExpanded: Boolean = false,
    val amountText: String = plan.amount.toString(),
    val date: LocalDate = if (period.dueDate < today) period.dueDate else today,
    val isRecordable: Boolean = false,
    val isSaving: Boolean = false,
    val confirm: Set<ConfirmReason>? = null,
    val error: AnswerError? = null,
) {
    val amount: Long get() = amountText.toLongOrNull() ?: 0

    // Amounts, names and merchants must never reach a log or crash report.
    override fun toString() = "AnswerSheetState(periodId=${period.id}, isSaving=$isSaving, error=$error)"
}

sealed interface AnswerIntent {
    data object Dismissed : AnswerIntent

    /** Changes only what the sheet shows. */
    sealed interface Edit : AnswerIntent

    /** Writes the answer. */
    sealed interface Save : AnswerIntent

    data object MoreToggled : Edit

    data class AmountChanged(
        val text: String,
    ) : Edit {
        override fun toString() = "AmountChanged"
    }

    data class DatePicked(
        val date: LocalDate,
    ) : Edit

    data object ConfirmDismissed : Edit

    data class RowPicked(
        val transactionId: String,
    ) : Save

    data object RecordClicked : Save

    data object ConfirmAccepted : Save

    data object SkipClicked : Save
}

fun AnswerSheetState.edited(intent: AnswerIntent.Edit): AnswerSheetState =
    when (intent) {
        AnswerIntent.MoreToggled -> {
            copy(isExpanded = !isExpanded)
        }

        is AnswerIntent.AmountChanged -> {
            val digits = intent.text.filter(Char::isDigit).take(AmountExpression.MAX_DIGITS)
            copy(amountText = digits, error = null)
        }

        is AnswerIntent.DatePicked -> {
            // A payment is never in the future. The picker disables those days; this holds it for any caller.
            copy(date = if (intent.date > today) today else intent.date, error = null)
        }

        AnswerIntent.ConfirmDismissed -> {
            copy(confirm = null)
        }
    }
