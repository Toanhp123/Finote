package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextLink
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.finance.BudgetCardBody
import io.github.toanhp123.finote.ui.common.format.headlineOf
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.NetWorthCardUi
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.OverviewState
import java.time.LocalDate

/**
 * The hero of [OverviewState.hero]: what is left of the month's total budget (the same word, color and figures as the
 * Budget tab), or what is spent when there is none. A null hero draws the second card at zero with its action; the
 * screen only draws that one invisibly, to size its skeleton.
 */
@Composable
fun OverviewHero(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = state.hero
    val isCurrentMonth = hero == null || hero.month == state.currentMonth
    val total = (hero?.budget as? BudgetUi.Loaded)?.total
    val netWorth = state.netWorth
    val footer: (@Composable () -> Unit)? =
        if (netWorth == NetWorthCardUi.Hidden) {
            null
        } else {
            { NetWorthFooter(netWorth, onClick = { onIntent(OverviewIntent.NetWorthClicked) }) }
        }
    if (hero != null && total != null) {
        BudgetHero(total, hero.report, state.today, isCurrentMonth, footer, modifier)
    } else {
        // A failed budget read offers nothing to act on: the editor would open on a budget we could not read.
        val canSetBudget = isCurrentMonth && hero?.budget !is BudgetUi.Failed
        SpentHero(hero?.report, canSetBudget, { onIntent(OverviewIntent.SetBudgetClicked) }, footer, modifier)
    }
}

// The same logic as the Budget tab's total card: the word keeps its color, and the figure follows it.
@Composable
private fun BudgetHero(
    total: BudgetStatus,
    report: MonthReport,
    today: LocalDate,
    isCurrentMonth: Boolean,
    footer: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val headline = headlineOf(total, if (isCurrentMonth) R.string.overview_can_spend else R.string.budget_left_label)
    BalanceHeroCard(
        label = stringResource(headline.label),
        amount = headline.amount,
        income = report.income,
        net = report.net,
        modifier = modifier,
        month = report.month,
        footer = footer,
        labelColor = headline.labelColor,
        amountColor = headline.amountColor,
        body = { BudgetCardBody(total, today, isCurrentMonth) },
    )
}

// A null [report] draws zeros: nothing recorded yet, so the card has no month and never slides a figure.
@Composable
private fun SpentHero(
    report: MonthReport?,
    canSetBudget: Boolean,
    onSetBudget: () -> Unit,
    footer: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // Refunds above spending read as their own words, never as a plain expense.
    val isRefund = report != null && report.expense < 0
    BalanceHeroCard(
        label = stringResource(if (isRefund) R.string.overview_spent_refund else R.string.overview_spent),
        amount =
            if (report == null) {
                0
            } else if (isRefund) {
                Math.negateExact(report.expense)
            } else {
                report.expense
            },
        income = report?.income ?: 0,
        net = report?.net ?: 0,
        modifier = modifier,
        month = report?.month,
        footer = footer,
        body =
            if (canSetBudget) {
                { FinoteTextLink(stringResource(R.string.overview_set_budget), onSetBudget) }
            } else {
                null
            },
    )
}
