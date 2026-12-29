package io.github.toanhp123.finote.ui.analysis.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.ui.analysis.logic.PaceVerdict
import io.github.toanhp123.finote.ui.analysis.logic.pacePoints
import io.github.toanhp123.finote.ui.analysis.logic.paceVerdictOf
import io.github.toanhp123.finote.ui.common.component.display.ChartLine
import io.github.toanhp123.finote.ui.common.component.display.ChartSeries
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteLineChart
import io.github.toanhp123.finote.ui.common.component.finance.FinoteStatPair
import io.github.toanhp123.finote.ui.common.component.finance.SpentChangeChip
import io.github.toanhp123.finote.ui.common.component.finance.StatItem
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.component.finance.spokenMoneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.PeriodChange
import io.github.toanhp123.finote.ui.common.spokenWhenHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.LocalDate
import kotlin.math.abs

private const val MID_MONTH_DAY = 15

/** How a legend swatch is drawn: the same line style as the chart line it names. */
private enum class LegendStyle { Solid, Dashed, Dotted }

/**
 * The pace against the same days of last month: a sentence, this month's and last month's amounts side by side, a
 * cumulative line chart with day labels, and a legend that names each line, so the lines differ by more than color.
 * With a total budget ([budgetAvailable], null without one or when it is not positive) the chart gains a dotted line,
 * the pace the budget allows, and in the current month the sentence compares today's spending with it. Otherwise the
 * sentence is the percentage against last month; a null percentage has no basis, so it shows neither the sentence nor
 * last month's line (nor its legend entry). [change] is the chip next to this month's amount, null for none. [today]
 * only places the budget pace on the calendar.
 */
@Composable
fun PaceCard(
    pace: Pace,
    change: PeriodChange?,
    dayCount: Int,
    hasFutureRows: Boolean,
    isCurrentMonth: Boolean,
    today: LocalDate,
    budgetAvailable: Long?,
    modifier: Modifier = Modifier,
) {
    val isLastDrawn = pace.percent != null && pace.lastMonth.isNotEmpty()
    val budget = budgetAvailable?.takeIf { it > 0 }
    val spent = pace.thisMonth.lastOrNull() ?: 0L
    val verdict = if (isCurrentMonth && budget != null) paceVerdictOf(spent, budget, today) else null
    val budgetSeries =
        remember(budget, dayCount) { budget?.let { ChartSeries(pacePoints(it, dayCount), ChartLine.Dotted) } }
    FinoteCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
            when {
                verdict != null -> VerdictText(verdict)
                pace.percent != null -> PaceText(pace.percent)
            }
            PaceStats(pace, spent, change)
            FinoteLineChart(
                series =
                    listOfNotNull(
                        ChartSeries(pace.thisMonth, ChartLine.Primary),
                        ChartSeries(pace.lastMonth, ChartLine.Muted).takeIf { isLastDrawn },
                        budgetSeries,
                    ),
                dayCount = dayCount,
                contentDescription = stringResource(R.string.overview_pace_chart_cd),
                // The curve of the current month stops at today, so its size is today's day of month.
                today = pace.thisMonth.size.takeIf { isCurrentMonth },
                xLabels = listOf(1, MID_MONTH_DAY, dayCount),
            )
            // The same colors and line styles as the chart lines, see FinoteLineChart.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
            ) {
                LegendEntry(LegendStyle.Solid, stringResource(R.string.overview_pace_legend_this))
                if (isLastDrawn) LegendEntry(LegendStyle.Dashed, stringResource(R.string.overview_pace_legend_last))
                if (budget != null) {
                    LegendEntry(LegendStyle.Dotted, stringResource(R.string.overview_pace_legend_budget))
                }
            }
            if (hasFutureRows) {
                Text(
                    text = stringResource(R.string.overview_pace_future_note),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
    }
}

// This month's amount with its change against last month; without last month the second amount is a dash.
@Composable
private fun PaceStats(
    pace: Pace,
    spent: Long,
    change: PeriodChange?,
) {
    val lastSoFar = pace.lastMonth.lastOrNull()
    val badge: (@Composable () -> Unit)? = change?.let { { SpentChangeChip(it) } }
    FinoteStatPair(
        first = StatItem(stringResource(R.string.overview_pace_legend_this), spent, badge),
        second = StatItem(stringResource(R.string.overview_same_period_last_month), lastSoFar),
    )
}

@Composable
private fun LegendEntry(
    style: LegendStyle,
    label: String,
) {
    val sizes = FinoteTheme.sizes
    val spacing = FinoteTheme.spacing
    val swatch =
        when (style) {
            LegendStyle.Solid -> FinoteTheme.scheme.primary
            LegendStyle.Dashed -> FinoteTheme.scheme.onSurfaceVariant
            LegendStyle.Dotted -> FinoteTheme.colors.warning.color
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A stroke sample in the line's own style, so the line style is not the only signal.
        Canvas(Modifier.width(sizes.legendSwatch).height(sizes.chartStroke)) {
            val stroke = sizes.chartStroke.toPx()
            val isDotted = style == LegendStyle.Dotted
            // A round cap reaches half a stroke past each end, so the dotted sample starts that far in.
            val inset = if (isDotted) stroke / 2 else 0f
            val intervals =
                when (style) {
                    LegendStyle.Solid -> null
                    LegendStyle.Dashed -> floatArrayOf(spacing.sm.toPx(), spacing.xs.toPx())
                    LegendStyle.Dotted -> floatArrayOf(sizes.chartDotLength.toPx(), sizes.chartDotGap.toPx())
                }
            drawLine(
                color = swatch,
                start = Offset(inset, center.y),
                end = Offset(size.width - inset, center.y),
                strokeWidth = stroke,
                cap = if (isDotted) StrokeCap.Round else StrokeCap.Butt,
                pathEffect = intervals?.let { PathEffect.dashPathEffect(it) },
            )
        }
        Text(
            text = label,
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.caption,
        )
    }
}

// More spending is the expense color, less is the income color; the words say the same.
@Composable
private fun VerdictText(verdict: PaceVerdict) {
    val colors = FinoteTheme.colors
    val (sentence, by, color) =
        when (verdict) {
            PaceVerdict.OnPace -> {
                Triple(R.string.overview_pace_on, null, FinoteTheme.scheme.onSurfaceVariant)
            }

            is PaceVerdict.Faster -> {
                Triple(R.string.overview_pace_faster, verdict.by, colors.expense.color)
            }

            is PaceVerdict.Slower -> {
                Triple(R.string.overview_pace_slower, verdict.by, colors.income.color)
            }
        }
    val text = by?.let { stringResource(sentence, moneyString(it, MoneyKind.Neutral)) } ?: stringResource(sentence)
    val spoken = by?.let { stringResource(sentence, spokenMoneyString(it, MoneyKind.Neutral)) } ?: text
    Text(
        text = text,
        modifier = Modifier.spokenWhenHidden(spoken),
        color = color,
        style = FinoteTheme.typography.body,
    )
}

// More spending is the expense color, less is the income color; the sign in the words says the same.
@Composable
private fun PaceText(percent: Int) {
    val colors = FinoteTheme.colors
    val (text, color) =
        when {
            percent > 0 -> stringResource(R.string.overview_pace_up, percent) to colors.expense.color
            percent < 0 -> stringResource(R.string.overview_pace_down, abs(percent)) to colors.income.color
            else -> stringResource(R.string.overview_pace_flat) to FinoteTheme.scheme.onSurfaceVariant
        }
    Text(text = text, color = color, style = FinoteTheme.typography.body)
}
