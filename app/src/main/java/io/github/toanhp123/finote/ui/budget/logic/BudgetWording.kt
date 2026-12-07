package io.github.toanhp123.finote.ui.budget.logic

import androidx.annotation.StringRes
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.display.ProgressTone
import java.time.LocalDate
import java.time.YearMonth

/** The word a state always carries next to its color, so color is never the only signal. */
@StringRes
fun wordOf(status: BudgetStatus): Int? =
    when {
        status.available <= 0 || status.spent == status.available -> R.string.budget_word_used_up
        status.spent > status.available -> R.string.budget_word_over
        status.state == BudgetState.WARNING -> R.string.budget_word_near
        else -> null
    }

/** How far past the available amount; null when nothing is available, because then there is no figure to be over. */
fun overByOf(status: BudgetStatus): Long? =
    if (status.available > 0 && status.spent > status.available) {
        Math.subtractExact(status.spent, status.available)
    } else {
        null
    }

/** What is left; null when nothing is available or nothing is left. */
fun leftOf(status: BudgetStatus): Long? = status.remaining.takeIf { status.available > 0 && it > 0 }

/** [leftOf] over the days left in the month including [today]. [today] must fall in the budget's month. */
fun perDayOf(
    status: BudgetStatus,
    today: LocalDate,
): Long? = leftOf(status)?.div(status.budget.month.lengthOfMonth() - today.dayOfMonth + 1)

private const val HALF_DAY = 0.5f
private const val PERCENT_BASE = 100f

/** Where today sits on a month's bar, 0..1, at the middle of today's day; null outside the current month. */
fun todayMarkerOf(
    today: LocalDate,
    isCurrentMonth: Boolean,
): Float? = if (isCurrentMonth) (today.dayOfMonth - 1 + HALF_DAY) / YearMonth.from(today).lengthOfMonth() else null

/** How full the bar is, 0..1. Nothing available means nothing to measure: the bar is full, never empty. */
fun fractionOf(status: BudgetStatus): Float =
    status.percent?.let { (it / PERCENT_BASE).coerceIn(0f, 1f) } ?: if (status.available <= 0) 1f else 0f

fun toneOf(state: BudgetState): ProgressTone =
    when (state) {
        BudgetState.NORMAL -> ProgressTone.Normal
        BudgetState.WARNING -> ProgressTone.Warning
        BudgetState.OVER -> ProgressTone.Over
    }
