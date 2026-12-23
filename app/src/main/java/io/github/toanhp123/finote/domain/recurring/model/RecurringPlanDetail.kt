package io.github.toanhp123.finote.domain.recurring.model

/**
 * One plan and its last periods, newest first. [unlinkable] holds the ids of the paid periods whose row the user can
 * take away again: a row the app wrote is deleted instead.
 */
data class RecurringPlanDetail(
    val plan: RecurringPlan,
    val periods: List<RecurringPeriod>,
    val unlinkable: Set<String> = emptySet(),
)
