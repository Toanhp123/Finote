package io.github.toanhp123.finote.ui.settings.recurring

import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerMessage
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState

/** [sheet] is the open answer sheet, or null. Plans and the sheet keep names and amounts out of their toString. */
data class RecurringState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val overview: RecurringOverview = RecurringOverview(),
    val sheet: AnswerSheetState? = null,
)

sealed interface RecurringIntent {
    data object AddClicked : RecurringIntent

    data class PlanClicked(
        val planId: String,
    ) : RecurringIntent

    data class QuestionClicked(
        val periodId: String,
    ) : RecurringIntent

    data object RetryClicked : RecurringIntent

    data object Resumed : RecurringIntent

    data class Answer(
        val intent: AnswerIntent,
    ) : RecurringIntent
}

sealed interface RecurringEffect {
    /** [planId] is null for a new plan. */
    data class OpenPlan(
        val planId: String?,
    ) : RecurringEffect

    data class Answered(
        val message: AnswerMessage,
    ) : RecurringEffect

    data object LoadFailed : RecurringEffect
}
