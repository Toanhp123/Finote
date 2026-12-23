package io.github.toanhp123.finote.domain.recurring.model

import io.github.toanhp123.finote.domain.account.model.Account
import java.time.LocalDate

/** An open period the user has to answer. [daysLate] counts from the due date. */
data class PeriodItem(
    val plan: RecurringPlan,
    val period: RecurringPeriod,
    val daysLate: Int,
)

/** What happens next with a plan. */
enum class PlanItemState { WILL_WRITE, WILL_ASK, WAITING_FOR_BANK, ACCOUNT_UNUSABLE, PAUSED }

/**
 * The line of one plan; a paused plan has no [dueDate]. [bankAccount] is the account whose notification the line waits
 * for. The plan and the account keep names and amounts out of their toString.
 */
data class PlanItem(
    val plan: RecurringPlan,
    val dueDate: LocalDate?,
    val state: PlanItemState,
    val bankAccount: Account? = null,
)

/** The recurring list: [questions] and [upcoming] by due date then name, [paused] by name. */
data class RecurringOverview(
    val questions: List<PeriodItem> = emptyList(),
    val upcoming: List<PlanItem> = emptyList(),
    val paused: List<PlanItem> = emptyList(),
) {
    val isEmpty: Boolean get() = questions.isEmpty() && upcoming.isEmpty() && paused.isEmpty()
}
