package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.domain.budget.model.BudgetMonth
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import java.time.YearMonth

/** The report of [month]; a null [report] is a failed month. */
internal data class Shown(
    val month: YearMonth,
    val report: MonthReport?,
)

/**
 * The budget and bills of [month] as the hero shows them. [isStale]: a later read failed, so [ui] may be outdated. A
 * null [dues] is a failed bills read.
 */
internal data class PlanShown(
    val month: YearMonth,
    val ui: BudgetUi,
    val dues: MonthDues?,
    val isStale: Boolean = false,
)

/**
 * The answer of one budget and bills read. A failed budget keeps the one [previous] has for the month, marked stale.
 * Failed bills are never kept: old bills would be subtracted from a remaining amount that goes on moving.
 */
internal fun planShownOf(
    month: YearMonth,
    budget: BudgetMonth?,
    dues: MonthDues?,
    previous: PlanShown?,
): PlanShown {
    if (budget != null) return PlanShown(month, budgetUiOf(budget), dues)
    val kept = previous?.takeIf { it.month == month && it.ui is BudgetUi.Loaded }
    return PlanShown(month, kept?.ui ?: BudgetUi.Failed, dues, isStale = kept != null)
}

/**
 * The hero of the report's own month, or null while the budget and bills of that month have not answered or its report
 * failed: the last good hero of the month stays. A stale total budget must not be set against live bills: the total
 * hero [onScreen] stays as it is, and without one the budget counts as failed.
 */
internal fun pairedHero(
    shown: Shown,
    plan: PlanShown?,
    onScreen: HeroUi?,
): HeroUi? {
    val report = shown.report
    val answered = plan?.takeIf { it.month == shown.month }
    if (report == null || answered == null) return null
    // Without a total budget the hero shows spending from the live report, so nothing is held back.
    val isOutdated = answered.isStale && answered.ui.hasTotal()
    val frozen = onScreen?.takeIf { isOutdated && it.month == shown.month && it.budget.hasTotal() }
    val ui = if (isOutdated) BudgetUi.Failed else answered.ui
    return frozen ?: HeroUi(shown.month, report, ui, answered.dues)
}

private fun BudgetUi.hasTotal() = this is BudgetUi.Loaded && total != null

private fun budgetUiOf(month: BudgetMonth) =
    BudgetUi.Loaded(month.total, month.categories.filter { it.state != BudgetState.NORMAL })
