package io.github.toanhp123.finote.ui.settings.recurringedit

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerMessage
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditMessage
import java.time.LocalDate

/** What a picker sheet of the form picks. */
enum class RecurringPicker { ACCOUNT, TO_ACCOUNT, CATEGORY, START_DATE }

/**
 * [id] is the edited plan, null when creating. [draft] is null while loading. [accounts] and [categories] are all
 * the live ones; the pickers offer what a plan accepts. [detail] is the stored plan with its periods. [isBusy] is
 * set while a write runs; a save or a delete that worked leaves it set, as the screen is closing.
 */
data class RecurringEditState(
    val id: String? = null,
    val today: LocalDate,
    val draft: RecurringEditDraft? = null,
    val hasError: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val detail: RecurringPlanDetail? = null,
    val error: RecurringEditError? = null,
    val isBusy: Boolean = false,
    val picker: RecurringPicker? = null,
    val isDeleteAsked: Boolean = false,
    val sheet: AnswerSheetState? = null,
) {
    // Names, amounts and merchants must never reach a log or crash report.
    override fun toString() = "RecurringEditState(id=$id, isBusy=$isBusy, error=$error)"
}

sealed interface RecurringEditIntent {
    data class DraftChanged(
        val draft: RecurringEditDraft,
    ) : RecurringEditIntent

    data class PickerOpened(
        val picker: RecurringPicker,
    ) : RecurringEditIntent

    data object PickerDismissed : RecurringEditIntent

    data object SaveClicked : RecurringEditIntent

    /** Pause or resume, by the stored plan. */
    data object ActiveToggled : RecurringEditIntent

    data object DeleteClicked : RecurringEditIntent

    data object DeleteDismissed : RecurringEditIntent

    data object DeleteConfirmed : RecurringEditIntent

    data object PermissionAnswered : RecurringEditIntent

    data object RetryClicked : RecurringEditIntent

    /** A tap on an open period. */
    data class PeriodClicked(
        val periodId: String,
    ) : RecurringEditIntent

    /** "Not this one" on a paid period, "Reopen" on a skipped one. */
    data class ReopenClicked(
        val periodId: String,
    ) : RecurringEditIntent

    data class Answer(
        val intent: AnswerIntent,
    ) : RecurringEditIntent
}

sealed interface RecurringEditEffect {
    data object AskNotificationPermission : RecurringEditEffect

    /** The host shows [message], as it outlives this screen. */
    data class Close(
        val message: RecurringEditMessage?,
    ) : RecurringEditEffect

    data class Answered(
        val message: AnswerMessage,
    ) : RecurringEditEffect
}
