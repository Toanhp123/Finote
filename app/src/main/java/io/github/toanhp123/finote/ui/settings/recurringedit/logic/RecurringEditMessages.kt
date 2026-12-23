package io.github.toanhp123.finote.ui.settings.recurringedit.logic

import androidx.annotation.StringRes
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.recurring.error.RecurringError
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurrenceFrequency
import java.time.LocalDate

private val INTERVALS = 1..99

/** A refusal of the form: [NAME], [AMOUNT] and [INTERVAL] show on their field, the others above Save. */
enum class RecurringEditError { NAME, AMOUNT, INTERVAL, START_DATE, ACCOUNT, TRANSFER, CATEGORY, FAILED }

/** What the host says after the screen has closed. */
sealed interface RecurringEditMessage {
    data class Saved(
        val nextDueDate: LocalDate,
    ) : RecurringEditMessage

    /** The plan was deleted elsewhere. */
    data object Gone : RecurringEditMessage
}

/** A schedule is refused for its interval, or else for a first date before today. */
fun RecurringError.toEditError(draft: RecurringEditDraft): RecurringEditError =
    when (this) {
        RecurringError.InvalidName -> {
            RecurringEditError.NAME
        }

        RecurringError.InvalidAmount -> {
            RecurringEditError.AMOUNT
        }

        RecurringError.InvalidSchedule -> {
            if (draft.interval in INTERVALS) RecurringEditError.START_DATE else RecurringEditError.INTERVAL
        }

        RecurringError.AccountUnusable -> {
            RecurringEditError.ACCOUNT
        }

        RecurringError.InvalidTransfer -> {
            RecurringEditError.TRANSFER
        }

        RecurringError.InvalidCategory -> {
            RecurringEditError.CATEGORY
        }

        RecurringError.NotFound,
        RecurringError.PeriodChanged,
        RecurringError.StillReading,
        RecurringError.TooEarly,
        RecurringError.InvalidDate,
        is RecurringError.NeedsConfirmation,
        is RecurringError.Ledger,
        -> {
            RecurringEditError.FAILED
        }
    }

@StringRes
fun RecurringEditError.textRes(): Int =
    when (this) {
        RecurringEditError.NAME -> R.string.recurring_edit_error_name
        RecurringEditError.AMOUNT -> R.string.recurring_edit_error_amount
        RecurringEditError.INTERVAL -> R.string.recurring_edit_error_interval
        RecurringEditError.START_DATE -> R.string.recurring_edit_error_start
        RecurringEditError.ACCOUNT -> R.string.recurring_edit_error_account
        RecurringEditError.TRANSFER -> R.string.recurring_edit_error_transfer
        RecurringEditError.CATEGORY -> R.string.recurring_edit_error_category
        RecurringEditError.FAILED -> R.string.recurring_edit_error_failed
    }

@StringRes
fun PeriodStatus.textRes(): Int =
    when (this) {
        PeriodStatus.OPEN -> R.string.recurring_period_open
        PeriodStatus.PAID -> R.string.recurring_period_paid
        PeriodStatus.SKIPPED -> R.string.recurring_period_skipped
    }

@StringRes
fun RecurrenceFrequency.textRes(): Int =
    when (this) {
        RecurrenceFrequency.DAILY -> R.string.recurring_edit_daily
        RecurrenceFrequency.WEEKLY -> R.string.recurring_edit_weekly
        RecurrenceFrequency.MONTHLY -> R.string.recurring_edit_monthly
        RecurrenceFrequency.YEARLY -> R.string.recurring_edit_yearly
    }

/** The label of the interval field, which counts in the unit of the frequency. */
@StringRes
fun RecurrenceFrequency.intervalLabelRes(): Int =
    when (this) {
        RecurrenceFrequency.DAILY -> R.string.recurring_edit_every_days
        RecurrenceFrequency.WEEKLY -> R.string.recurring_edit_every_weeks
        RecurrenceFrequency.MONTHLY -> R.string.recurring_edit_every_months
        RecurrenceFrequency.YEARLY -> R.string.recurring_edit_every_years
    }
