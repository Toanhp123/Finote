package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.ui.common.component.control.FinoteTextLink
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.display.progressColor
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.finance.BudgetCarryLine
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthFooter
import io.github.toanhp123.finote.ui.common.component.finance.SpentChangeChip
import io.github.toanhp123.finote.ui.common.component.finance.StressedAmountLine
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.finance.smallAmountStyle
import io.github.toanhp123.finote.ui.common.component.finance.stateColor
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.SpendCase
import io.github.toanhp123.finote.ui.common.format.daysLeftOf
import io.github.toanhp123.finote.ui.common.format.formatMonthName
import io.github.toanhp123.finote.ui.common.format.fractionOf
import io.github.toanhp123.finote.ui.common.format.perDayOf
import io.github.toanhp123.finote.ui.common.format.spendHeadlineOf
import io.github.toanhp123.finote.ui.common.format.spentChangeOf
import io.github.toanhp123.finote.ui.common.format.spentFigureOf
import io.github.toanhp123.finote.ui.common.format.todayMarkerOf
import io.github.toanhp123.finote.ui.common.format.toneOf
import io.github.toanhp123.finote.ui.common.format.wordOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import io.github.toanhp123.finote.ui.overview.OverviewIntent
import io.github.toanhp123.finote.ui.overview.OverviewState
import io.github.toanhp123.finote.ui.overview.logic.reservedShareOf
import java.time.LocalDate
import java.time.YearMonth

/** The box of the hero item on the screen, the skeleton or the card. */
internal const val HERO_ITEM_TAG = "overviewHero"

/**
 * The hero of [OverviewState.hero]: what can still be spent of the month's total budget after the bills still due, or
 * what is spent when there is none. Without a hero nothing is drawn: the screen shows [HeroSkeleton], which passes a
 * sample one to size itself.
 */
@Composable
fun OverviewHero(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hero = state.hero ?: return
    val total = (hero.budget as? BudgetUi.Loaded)?.total
    val netWorth = state.netWorth
    val footer: (@Composable () -> Unit)? =
        if (netWorth == NetWorthCardUi.Hidden) {
            null
        } else {
            { NetWorthFooter(netWorth, onClick = { onIntent(OverviewIntent.NetWorthClicked) }) }
        }
    if (total != null) {
        BudgetHero(total, hero.dues, state.today, { onIntent(OverviewIntent.DuesClicked) }, footer, modifier)
    } else {
        SpentHero(state.month, hero, onIntent, footer, modifier)
    }
}

@Composable
private fun BudgetHero(
    total: BudgetStatus,
    dues: MonthDues?,
    today: LocalDate,
    onBillsClick: () -> Unit,
    footer: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val headline = spendHeadlineOf(total, dues)
    // When the bills count as unknown, nothing on the card uses them.
    val known = dues.takeUnless { headline.case == SpendCase.UNKNOWN }
    BalanceHeroCard(
        label = spendLabel(headline.case, total.budget.month),
        amount = headline.amount,
        modifier = modifier,
        amountColor = if (headline.isAlert) FinoteTheme.scheme.error else FinoteTheme.scheme.onSurface,
        footer = footer,
        body = { BudgetLines(total, known, today, onBillsClick) },
    )
}

@Composable
private fun spendLabel(
    case: SpendCase,
    month: YearMonth,
): String =
    when (case) {
        SpendCase.UNKNOWN, SpendCase.NOTHING_AVAILABLE -> stringResource(R.string.budget_left_label)
        SpendCase.OVER -> stringResource(R.string.overview_over)
        SpendCase.BILLS_OVER -> stringResource(R.string.overview_bills_over)
        SpendCase.FREE -> stringResource(R.string.overview_can_spend_until, monthName(month))
    }

@Composable
private fun monthName(month: YearMonth) = formatMonthName(month, LocalConfiguration.current.locales[0])

// The per-day amount, the bar (spent, then bills) and the lines that say its parts in figures.
@Composable
private fun BudgetLines(
    total: BudgetStatus,
    dues: MonthDues?,
    today: LocalDate,
    onBillsClick: () -> Unit,
) {
    val tone = toneOf(total.state)
    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        perDayOf(total, dues, today)?.let { PerDayLine(it, daysLeftOf(today)) }
        FinoteProgressBar(
            fraction = fractionOf(total),
            tone = tone,
            modifier = Modifier.padding(top = FinoteTheme.spacing.sm),
            marker = todayMarkerOf(today, isCurrentMonth = true),
            reserved = reservedShareOf(total, dues),
        )
        HeroLine(stringResource(R.string.budget_spent), total.spent, swatch = progressColor(tone))
        if (dues != null && dues.count > 0) {
            BillsLine(dues, onBillsClick, swatch = FinoteTheme.scheme.onSurfaceVariant)
        }
        HeroLine(stringResource(R.string.overview_budget_month), total.available) {
            wordOf(total)?.let {
                Text(stringResource(it), color = stateColor(total.state), style = FinoteTheme.typography.caption)
            }
        }
        BudgetCarryLine(total)
    }
}

@Composable
private fun PerDayLine(
    perDay: Long,
    daysLeft: Int,
) {
    val amount = moneyString(perDay, MoneyKind.Neutral)
    StressedAmountLine(pluralStringResource(R.plurals.overview_per_day_days_left, daysLeft, daysLeft, amount), amount)
}

@Composable
private fun BillsLine(
    dues: MonthDues,
    onClick: () -> Unit,
    swatch: Color? = null,
) {
    HeroLine(
        label = pluralStringResource(R.plurals.overview_dues, dues.count, dues.count),
        amount = dues.total,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
        swatch = swatch,
        isLink = true,
    )
}

// A label and its amount, read as one stop. The amount drops under the label when one line cannot hold both.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroLine(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
    swatch: Color? = null,
    isLink: Boolean = false,
    word: @Composable () -> Unit = {},
) {
    val gap = Arrangement.spacedBy(FinoteTheme.spacing.xs)
    val style = FinoteTheme.typography.caption
    FlowRow(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = gap,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            modifier = Modifier.padding(end = FinoteTheme.spacing.sm),
            horizontalArrangement = gap,
            verticalArrangement = gap,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = gap, verticalAlignment = Alignment.CenterVertically) {
                // The color of the bar's part; the words beside it say the same.
                swatch?.let {
                    Box(Modifier.size(FinoteTheme.sizes.chartDot).clip(FinoteTheme.shapes.full).background(it))
                }
                // Weighted so a long label wraps and leaves the chevron its width.
                Text(
                    text = label,
                    modifier = Modifier.weight(1f, fill = false),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = style,
                )
                if (isLink) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        modifier = Modifier.size(with(LocalDensity.current) { style.lineHeight.toDp() }),
                        tint = FinoteTheme.scheme.onSurfaceVariant,
                    )
                }
            }
            word()
        }
        MoneyText(amount = amount, kind = MoneyKind.Neutral, style = smallAmountStyle())
    }
}

// Without a total budget: how spending moved, the bills, and the way to set a budget.
@Composable
private fun SpentHero(
    month: YearMonth,
    hero: HeroUi,
    onIntent: (OverviewIntent) -> Unit,
    footer: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val expense = hero.report.expense
    val (label, amount) = spentFigureOf(expense)
    val change = spentChangeOf(hero.report)
    val dues = hero.dues?.takeIf { it.count > 0 }
    // A failed budget read offers nothing to act on: the editor would open on a budget we could not read.
    val canSetBudget = hero.budget !is BudgetUi.Failed
    BalanceHeroCard(
        // Refunds above spending have their own words, which name no month.
        label =
            if (expense < 0) {
                stringResource(label)
            } else {
                stringResource(R.string.overview_spent_in, monthName(month))
            },
        amount = amount,
        modifier = modifier,
        footer = footer,
        body =
            if (change == null && dues == null && !canSetBudget) {
                null
            } else {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                        change?.let { SpentChangeChip(it) }
                        dues?.let { BillsLine(it, onClick = { onIntent(OverviewIntent.DuesClicked) }) }
                        if (canSetBudget) {
                            FinoteTextLink(
                                text = stringResource(R.string.overview_set_budget),
                                onClick = { onIntent(OverviewIntent.SetBudgetClicked) },
                            )
                        }
                    }
                }
            },
    )
}
