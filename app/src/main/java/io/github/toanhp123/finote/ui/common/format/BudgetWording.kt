package io.github.toanhp123.finote.ui.common.format

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.display.ProgressTone
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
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

/**
 * The big figure of the Budget tab's total card: what is left, or the minus amount once over. [isAlert] is over or used
 * up (error color). The Overview hero falls back to it, see [spendHeadlineOf].
 */
data class BudgetHeadline(
    val amount: Long,
    val isAlert: Boolean,
) {
    val amountColor: Color
        @Composable get() = if (isAlert) FinoteTheme.scheme.error else FinoteTheme.scheme.onSurface
}

fun headlineOf(status: BudgetStatus): BudgetHeadline {
    val left = leftOf(status)
    return BudgetHeadline(left ?: Math.negateExact(overByOf(status) ?: 0L), isAlert = left == null)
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

// Dues of another month say nothing about this budget, so they count as unknown.
private fun MonthDues?.of(status: BudgetStatus): MonthDues? = this?.takeIf { it.month == status.budget.month }

/** What is left after the bills; null while the dues are unknown or nothing is available. */
fun freeOf(
    status: BudgetStatus,
    dues: MonthDues?,
): Long? =
    dues
        .of(status)
        ?.takeIf { status.available > 0 }
        ?.let { Math.subtractExact(status.remaining, it.total) }

/** The days of the month from [today] on, [today] included. */
fun daysLeftOf(today: LocalDate): Int = today.lengthOfMonth() - today.dayOfMonth + 1

/** [freeOf] over [daysLeftOf]; null when it is not above zero. */
fun perDayOf(
    status: BudgetStatus,
    dues: MonthDues?,
    today: LocalDate,
): Long? = freeOf(status, dues)?.takeIf { it > 0 }?.div(daysLeftOf(today))

enum class SpendCase { UNKNOWN, NOTHING_AVAILABLE, OVER, BILLS_OVER, FREE }

/** The figure of what can still be spent. [isAlert] is the error color. */
data class SpendHeadline(
    val case: SpendCase,
    val amount: Long,
    val isAlert: Boolean,
) {
    // Money must never reach a log or crash report.
    override fun toString() = "SpendHeadline(case=$case)"
}

/** The table of spec 5.2, first match wins. */
fun spendHeadlineOf(
    status: BudgetStatus,
    dues: MonthDues?,
): SpendHeadline {
    val asToday = headlineOf(status)
    val free = freeOf(status, dues)
    return when {
        dues.of(status) == null -> SpendHeadline(SpendCase.UNKNOWN, asToday.amount, asToday.isAlert)
        free == null -> SpendHeadline(SpendCase.NOTHING_AVAILABLE, asToday.amount, asToday.isAlert)
        status.remaining < 0 -> SpendHeadline(SpendCase.OVER, status.remaining, isAlert = true)
        free < 0 -> SpendHeadline(SpendCase.BILLS_OVER, free, isAlert = true)
        else -> SpendHeadline(SpendCase.FREE, free, isAlert = status.remaining == 0L)
    }
}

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
