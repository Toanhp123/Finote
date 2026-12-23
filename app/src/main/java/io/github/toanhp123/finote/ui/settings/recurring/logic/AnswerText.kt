package io.github.toanhp123.finote.ui.settings.recurring.logic

import androidx.annotation.StringRes
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.transaction.model.TransactionType

@StringRes
fun AnswerMessage.textRes(): Int =
    when (this) {
        AnswerMessage.PERIOD_CHANGED -> R.string.recurring_message_changed
        AnswerMessage.NEXT_PERIOD_WRITTEN -> R.string.recurring_message_next_written
        AnswerMessage.LOAD_FAILED -> R.string.load_error
        AnswerMessage.FAILED -> R.string.recurring_error_failed
    }

@StringRes
fun AnswerError.textRes(): Int =
    when (this) {
        AnswerError.STILL_READING -> R.string.recurring_error_reading
        AnswerError.TOO_EARLY -> R.string.recurring_error_early
        AnswerError.ACCOUNT_UNUSABLE -> R.string.recurring_state_unusable
        AnswerError.FAILED -> R.string.recurring_error_failed
    }

/** The button that records a payment of a plan of this type. */
@StringRes
fun TransactionType.recordTextRes(): Int =
    when (this) {
        TransactionType.INCOME -> R.string.recurring_answer_record_income
        TransactionType.TRANSFER -> R.string.recurring_answer_record_transfer
        else -> R.string.recurring_answer_record_expense
    }
