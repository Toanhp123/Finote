package io.github.toanhp123.finote.ui.common.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.budget.model.Budget
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.ChartColumn
import io.github.toanhp123.finote.ui.common.component.display.ChartLine
import io.github.toanhp123.finote.ui.common.component.display.ChartSeries
import io.github.toanhp123.finote.ui.common.component.display.ColumnSelection
import io.github.toanhp123.finote.ui.common.component.display.DeltaTone
import io.github.toanhp123.finote.ui.common.component.display.DetailLine
import io.github.toanhp123.finote.ui.common.component.display.FieldSkeletons
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteColumnChart
import io.github.toanhp123.finote.ui.common.component.display.FinoteDeltaChip
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteLineChart
import io.github.toanhp123.finote.ui.common.component.display.FinoteListDivider
import io.github.toanhp123.finote.ui.common.component.display.FinoteListRow
import io.github.toanhp123.finote.ui.common.component.display.FinoteProgressBar
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.display.FinoteShareBar
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSparkline
import io.github.toanhp123.finote.ui.common.component.display.NotificationOffBanner
import io.github.toanhp123.finote.ui.common.component.display.ProgressTone
import io.github.toanhp123.finote.ui.common.component.display.SectionAction
import io.github.toanhp123.finote.ui.common.component.display.ShareSegment
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.finance.BudgetCardBody
import io.github.toanhp123.finote.ui.common.component.finance.BudgetPerDayLine
import io.github.toanhp123.finote.ui.common.component.finance.BudgetRow
import io.github.toanhp123.finote.ui.common.component.finance.BudgetSmallPrint
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.finance.DayHeader
import io.github.toanhp123.finote.ui.common.component.finance.FinoteStatPair
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthChangeLine
import io.github.toanhp123.finote.ui.common.component.finance.StatItem
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.component.preview.PreviewGreenArgb
import io.github.toanhp123.finote.ui.common.component.preview.PreviewRedArgb
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.color.CategoryPaletteArgb
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth

// 16 characters five times: an 80-character title.
private const val LONG_TITLE_REPEAT = 5
private const val LONG_AMOUNT_BOX = 7

private const val CHART_THIS_DAYS = 30
private const val CHART_LAST_DAYS = 18
private const val CHART_DAY_COUNT = 31
private const val CHART_STEP = 50_000L
private const val CHART_PROJECTED_STEP = 70_000L
private const val CHART_MID_DAY = 15

private const val SPARKLINE_POINTS = 6

private const val STAT_SPENT = 4_200_000L
private const val STAT_LAST = 3_100_000L
private const val STAT_RISE = 1_100_000L
private const val STAT_HUGE = 999_999_999_999_999L

private const val ICONS_PER_ROW = 8

private const val COLUMN_STEP = 1_000_000L
private const val COLUMN_MONTHS = 12
private const val COLUMN_LONG_MONTHS = 60
private const val COLUMN_NEGATIVE_MONTHS = 3
private const val COLUMN_FEW_MONTHS = 3
private const val COLUMN_SELECT_SIX = 6

@PreviewTest
@FinotePreviews
@Composable
private fun MoneyTextPreview() {
    FinotePreviewSurface {
        Column {
            MoneyText(amount = 45_000, kind = MoneyKind.Expense)
            MoneyText(amount = 15_000_000, kind = MoneyKind.Income)
            MoneyText(amount = 2_000_000, kind = MoneyKind.Transfer)
            MoneyText(amount = 12_450_000, kind = MoneyKind.Neutral)
        }
    }
}

@PreviewTest
@Preview(name = "English", locale = "en")
@Composable
private fun MoneyTextEnglishPreview() {
    FinotePreviewSurface { MoneyText(amount = 1_234_567, kind = MoneyKind.Neutral) }
}

@PreviewTest
@Preview(name = "Vietnamese", locale = "vi")
@Composable
private fun MoneyTextVietnamesePreview() {
    FinotePreviewSurface {
        Column {
            MoneyText(amount = 1_234_567, kind = MoneyKind.Neutral)
            MoneyText(amount = 45_000, kind = MoneyKind.Expense)
            MoneyText(amount = 15_000_000, kind = MoneyKind.Income)
        }
    }
}

/** A long balance at `amountLarge` in a narrow box: it shrinks to fit, and the dong sign stays small. */
@PreviewTest
@FinotePreviews
@Composable
private fun MoneyTextLongAmountPreview() {
    FinotePreviewSurface {
        Box(Modifier.width(FinoteTheme.sizes.touchTarget * LONG_AMOUNT_BOX)) {
            MoneyText(
                amount = 123_456_789_012,
                kind = MoneyKind.Neutral,
                modifier = Modifier.fillMaxWidth(),
                style = FinoteTheme.typography.amountLarge,
                shrinkToFit = true,
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun CategoryIconPreview() {
    FinotePreviewSurface {
        Column {
            CategoryIcon(iconRes = R.drawable.ic_restaurant, colorArgb = PreviewRedArgb, contentDescription = null)
            CategoryIcon(iconRes = R.drawable.ic_work, colorArgb = PreviewGreenArgb, contentDescription = null)
            CategoryIcon(
                iconRes = R.drawable.ic_local_gas_station,
                colorArgb = PreviewRedArgb,
                contentDescription = null,
            )
        }
    }
}

// Both values a detail line takes: plain text, and an amount.
@PreviewTest
@FinotePreviews
@Composable
private fun DetailLineScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            DetailLine(label = "Account", value = "Wallet")
            DetailLine(label = "Amount") {
                MoneyText(amount = 45_000, kind = MoneyKind.Expense, style = FinoteTheme.typography.amountMedium)
            }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteCardPreview() {
    FinotePreviewSurface {
        Column {
            FinoteCard { Text(text = "Card") }
            FinoteCard(onClick = {}) { Text(text = "Clickable card") }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteListDividerScreenshot() {
    FinotePreviewSurface {
        Column {
            Text(text = "With leading")
            FinoteListDivider(hasLeading = true)
            Text(text = "Without leading")
            FinoteListDivider(hasLeading = false)
        }
    }
}

// A list card (full-bleed rows, dividers inset) next to a clickable card, spaced by md.
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteListCardNextToClickableCardScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteCard(contentPadding = FinoteTheme.spacing.none) {
                FinoteRowList(items = listOf("Food", "Salary", "Fuel")) { name ->
                    FinoteListRow(
                        title = name,
                        subtitle = "Subtitle",
                        leading = {
                            CategoryIcon(
                                iconRes = R.drawable.ic_restaurant,
                                colorArgb = PreviewRedArgb,
                                contentDescription = null,
                            )
                        },
                        trailing = { MoneyText(amount = 45_000, kind = MoneyKind.Expense) },
                        onClick = {},
                    )
                }
            }
            FinoteCard(onClick = {}) { Text(text = "Clickable card") }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteListRowPreview() {
    FinotePreviewSurface {
        Column {
            FinoteListRow(title = "Title only")
            FinoteListRow(
                title = "Title, subtitle and trailing",
                subtitle = "Subtitle",
                leading = {
                    CategoryIcon(
                        iconRes = R.drawable.ic_restaurant,
                        colorArgb = PreviewRedArgb,
                        contentDescription = null,
                    )
                },
                trailing = { MoneyText(amount = 45_000, kind = MoneyKind.Expense) },
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun DayHeaderPreview() {
    val today = LocalDate.of(2026, 11, 5)
    FinotePreviewSurface {
        Column {
            DayHeader(today, today, net = 250_000)
            DayHeader(today.minusDays(1), today, net = -85_000)
            DayHeader(today.minusDays(9), today, net = 0)
            DayHeader(today.minusYears(1), today, net = null)
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun TransactionRowPreview() {
    FinotePreviewSurface {
        Column {
            TransactionRow(
                title = "Food",
                subtitle = "Cash",
                amount = 45_000,
                kind = MoneyKind.Expense,
                iconRes = R.drawable.ic_restaurant,
                colorArgb = PreviewRedArgb,
            )
            TransactionRow(
                title = "Salary",
                subtitle = "Bank",
                amount = 15_000_000,
                kind = MoneyKind.Income,
                iconRes = R.drawable.ic_work,
                colorArgb = PreviewGreenArgb,
                onClick = {},
            )
            TransactionRow(
                title = "Fuel",
                subtitle = "Card",
                amount = 120_000,
                kind = MoneyKind.Transfer,
                iconRes = R.drawable.ic_local_gas_station,
                colorArgb = PreviewRedArgb,
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun TransactionRowFeeAndMutedPreview() {
    FinotePreviewSurface {
        Column {
            TransactionRow(
                title = "Transfer",
                subtitle = "Bank → MoMo",
                amount = 2_000_000,
                kind = MoneyKind.Transfer,
                iconRes = R.drawable.ic_swap_horiz,
                colorArgb = PreviewRedArgb,
                fee = 1_000,
            )
            TransactionRow(
                title = "Food",
                subtitle = "Cash",
                note = "Pending",
                isNoteTag = true,
                amount = 45_000,
                kind = MoneyKind.Expense,
                iconRes = R.drawable.ic_restaurant,
                colorArgb = PreviewRedArgb,
                isMuted = true,
            )
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun TransactionRowLongPreview() {
    FinotePreviewSurface {
        TransactionRow(
            title = "Very long title ".repeat(LONG_TITLE_REPEAT),
            subtitle = "Cash",
            amount = Long.MAX_VALUE,
            kind = MoneyKind.Expense,
            iconRes = R.drawable.ic_restaurant,
            colorArgb = PreviewRedArgb,
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BalanceHeroCardPreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.overview_spent),
            amount = 2_100_000,
            income = 15_000_000,
            net = 12_900_000,
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BalanceHeroCardNegativePreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.overview_spent),
            amount = 3_500_000,
            income = 1_000_000,
            net = -2_500_000,
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BalanceHeroCardHugePreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.overview_spent),
            amount = 999_999_999_999,
            income = 1_000_000,
            net = -998_999_999_999,
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BalanceHeroCardBodyPreview() {
    FinotePreviewSurface {
        BalanceHeroCard(
            label = stringResource(R.string.budget_word_over),
            amount = 3_500_000,
            income = 1_000_000,
            net = -2_500_000,
            labelColor = FinoteTheme.scheme.error,
            amountColor = FinoteTheme.scheme.error,
            body = { BudgetPerDayLine(perDay = BUDGET_PER_DAY) },
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BudgetRowPreview() {
    FinotePreviewSurface {
        BudgetRow(status = budgetStatus(), title = "Food", onClick = {}, marker = BUDGET_MARKER, onEdit = {})
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BudgetSmallPrintPreview() {
    FinotePreviewSurface { BudgetSmallPrint(budgetStatus()) }
}

@PreviewTest
@FinotePreviews
@Composable
private fun BudgetPerDayLinePreview() {
    FinotePreviewSurface { BudgetPerDayLine(perDay = BUDGET_PER_DAY) }
}

/** The shared body of a total-budget card: per-day line, bar with today's tick, small print. */
@PreviewTest
@FinotePreviews
@Composable
private fun BudgetCardBodyPreview() {
    FinotePreviewSurface {
        BudgetCardBody(budgetStatus(), LocalDate.of(BUDGET_YEAR, Month.NOVEMBER, BUDGET_TODAY), isCurrentMonth = true)
    }
}

private const val BUDGET_TODAY = 15
private const val BUDGET_PER_DAY = 85_000L
private const val BUDGET_MARKER = 0.5f
private const val BUDGET_YEAR = 2026
private const val BUDGET_LIMIT = 2_000_000L
private const val BUDGET_SPENT = 1_700_000L
private const val BUDGET_ALERT = 80
private const val BUDGET_PERCENT = 85

private fun budgetStatus() =
    BudgetStatus(
        budget =
            Budget(
                "b",
                null,
                BUDGET_LIMIT,
                YearMonth.of(BUDGET_YEAR, Month.NOVEMBER),
                false,
                BUDGET_ALERT,
                null,
                0,
                0,
            ),
        spent = BUDGET_SPENT,
        carry = 0,
        available = BUDGET_LIMIT,
        state = BudgetState.WARNING,
        percent = BUDGET_PERCENT,
    )

@PreviewTest
@FinotePreviews
@Composable
private fun NetWorthChangeLineScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            NetWorthChangeLine(change = 4_200_000)
            NetWorthChangeLine(change = -4_200_000)
            NetWorthChangeLine(change = 0)
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun NetWorthChangeLineCompactScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            NetWorthChangeLine(change = 4_200_000, isCompact = true)
            NetWorthChangeLine(change = -4_200_000, isCompact = true)
            NetWorthChangeLine(change = 0, isCompact = true)
        }
    }
}

/** The tones, a zero, a percent alone, and a huge amount that wraps at font scale 2. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteDeltaChipScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            FinoteDeltaChip(amount = 120_000, percent = null, tone = DeltaTone.Good)
            FinoteDeltaChip(amount = -45_000, percent = -12, tone = DeltaTone.Bad)
            FinoteDeltaChip(amount = 0, percent = 0, tone = DeltaTone.Neutral)
            FinoteDeltaChip(amount = null, percent = 12, tone = DeltaTone.Good)
            FinoteDeltaChip(amount = 1_000_000_000_000L, percent = 250, tone = DeltaTone.Bad)
        }
    }
}

/** Four parts, one part, no parts. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteShareBarScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteShareBar(
                segments =
                    listOf(
                        ShareSegment(value = 6_000_000, colorArgb = PreviewRedArgb),
                        ShareSegment(value = 2_500_000, colorArgb = PreviewGreenArgb),
                        ShareSegment(value = 1_000_000, colorArgb = CategoryPaletteArgb.first()),
                        ShareSegment(value = 500_000, colorArgb = CategoryPaletteArgb.last()),
                    ),
                contentDescription = "Four parts",
            )
            FinoteShareBar(
                segments = listOf(ShareSegment(value = 1_000_000, colorArgb = PreviewRedArgb)),
                contentDescription = "One part",
            )
            FinoteShareBar(segments = emptyList(), contentDescription = "No parts")
        }
    }
}

/** Rising, falling, flat, and one point (which draws nothing). */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSparklineScreenshot() {
    val rising = List(SPARKLINE_POINTS) { it * CHART_STEP }
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteSparkline(points = rising, tone = DeltaTone.Good, contentDescription = "Rising")
            FinoteSparkline(points = rising.reversed(), tone = DeltaTone.Bad, contentDescription = "Falling")
            FinoteSparkline(
                points = List(SPARKLINE_POINTS) { CHART_STEP },
                tone = DeltaTone.Neutral,
                contentDescription = "Flat",
            )
            FinoteSparkline(points = listOf(CHART_STEP), tone = DeltaTone.Good, contentDescription = "One point")
        }
    }
}

/** Two amounts with a badge, an amount with no data, and a huge amount that shrinks to fit its column. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteStatPairScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteStatPair(
                first =
                    StatItem(
                        label = "This month",
                        amount = STAT_SPENT,
                        badge = { FinoteDeltaChip(amount = STAT_RISE, percent = null, tone = DeltaTone.Bad) },
                    ),
                second = StatItem(label = "Last month", amount = STAT_LAST),
            )
            FinoteStatPair(
                first = StatItem(label = "This month", amount = STAT_SPENT),
                second = StatItem(label = "Last month", amount = null),
            )
            FinoteStatPair(
                first = StatItem(label = "This month", amount = STAT_HUGE),
                second = StatItem(label = "Last month", amount = STAT_LAST),
            )
        }
    }
}

/** A section with no action, one with an action, and one whose long title shares the row with the action. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSectionActionScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteSection(title = "Accounts") { Text("Body") }
            FinoteSection(title = "Budget", action = SectionAction("See all") {}) { Text("Body") }
            FinoteSection(
                title = "A long section title that runs into the action ".repeat(2),
                action = SectionAction("See all") {},
            ) { Text("Body") }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteLineChartScreenshot() {
    FinotePreviewSurface {
        FinoteLineChart(
            series =
                listOf(
                    ChartSeries(points = List(CHART_THIS_DAYS) { (it + 1) * CHART_STEP }, line = ChartLine.Primary),
                    ChartSeries(points = List(CHART_LAST_DAYS) { (it + 1) * CHART_STEP / 2 }, line = ChartLine.Muted),
                    ChartSeries(
                        points = List(CHART_DAY_COUNT) { (it + 1) * CHART_PROJECTED_STEP },
                        line = ChartLine.Dotted,
                    ),
                ),
            dayCount = CHART_DAY_COUNT,
            contentDescription = "Spending chart",
            today = CHART_THIS_DAYS,
            xLabels = listOf(1, CHART_MID_DAY, CHART_DAY_COUNT),
        )
    }
}

/**
 * The today dot and label at the edges, one chart each: day 1, a flat line on the last day, a peak on the last day,
 * and a refund dip below zero on the last day. The label must stay inside the chart and off the line.
 */
@PreviewTest
@FinotePreviews
@Preview(name = "English", locale = "en")
@Preview(name = "Vietnamese", locale = "vi")
@Composable
private fun FinoteLineChartTodayEdgesScreenshot() {
    val rising = List(CHART_DAY_COUNT) { (it + 1) * CHART_STEP }
    val dip = rising.take(CHART_DAY_COUNT - 1) + (-CHART_STEP * 4)
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            listOf(
                listOf(CHART_STEP) to 1,
                List(CHART_DAY_COUNT) { CHART_STEP * 10 } to CHART_DAY_COUNT,
                rising to CHART_DAY_COUNT,
                dip to CHART_DAY_COUNT,
            ).forEach { (points, today) ->
                FinoteLineChart(
                    series = listOf(ChartSeries(points = points, line = ChartLine.Primary)),
                    dayCount = CHART_DAY_COUNT,
                    contentDescription = "Today at day $today",
                    today = today,
                )
            }
        }
    }
}

private fun columns(
    count: Int,
    valueOf: (Int) -> Long,
) = List(count) {
    ChartColumn(value = valueOf(it), label = "T${it % COLUMN_MONTHS + 1}", isCurrent = it == count - 1)
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartRisingScreenshot() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = columns(COLUMN_MONTHS) { (it + 1) * COLUMN_STEP },
            contentDescription = "Rising columns",
        )
    }
}

/** Six and two columns with the last one selected: the two-column chart must center its columns in their slots. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartSelectionScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            listOf(COLUMN_SELECT_SIX, 2).forEach { count ->
                FinoteColumnChart(
                    columns = columns(count) { (it + 1) * COLUMN_STEP },
                    contentDescription = "$count columns",
                    selection = ColumnSelection(onSelect = {}, description = { "Month $it" }),
                )
            }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartMixedScreenshot() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = columns(COLUMN_MONTHS) { (it - COLUMN_NEGATIVE_MONTHS) * COLUMN_STEP },
            contentDescription = "Columns above and below zero",
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartZeroScreenshot() {
    FinotePreviewSurface {
        FinoteColumnChart(columns = columns(COLUMN_MONTHS) { 0L }, contentDescription = "All zero")
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartFewScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteColumnChart(
                columns = columns(COLUMN_FEW_MONTHS) { (it + 1) * COLUMN_STEP },
                contentDescription = "Three columns",
            )
            FinoteColumnChart(columns = columns(1) { COLUMN_STEP }, contentDescription = "One column")
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteColumnChartLongScreenshot() {
    FinotePreviewSurface {
        FinoteColumnChart(
            columns = columns(COLUMN_LONG_MONTHS) { (it + 1) * COLUMN_STEP },
            contentDescription = "Sixty months",
        )
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteProgressBarScreenshot() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.lg)) {
            FinoteProgressBar(fraction = 0.4f, tone = ProgressTone.Normal)
            FinoteProgressBar(fraction = 0.85f, tone = ProgressTone.Warning)
            FinoteProgressBar(fraction = 1f, tone = ProgressTone.Over)
            FinoteProgressBar(fraction = 0f, tone = ProgressTone.Normal)
            FinoteProgressBar(fraction = 0.4f, tone = ProgressTone.Normal, marker = 0.6f)
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun MonthSwitcherScreenshot() {
    FinotePreviewSurface {
        Column {
            MonthSwitcher(month = YearMonth.of(2026, 10), isNextEnabled = true, onPrevious = {}, onNext = {})
            MonthSwitcher(month = YearMonth.of(2026, 11), isNextEnabled = false, onPrevious = {}, onNext = {})
        }
    }
}

// Every drawable named ic_*, found by reflection on R.drawable, except the launcher pair.
private val allIcons: List<Int> =
    R.drawable::class.java.fields
        .filter { it.name.startsWith("ic_") && !it.name.startsWith("ic_launcher") }
        .sortedBy { it.name }
        .map { it.getInt(null) }

/** All icons in rows of eight, to compare their style at a glance. */
@PreviewTest
@FinotePreviews
@Composable
private fun IconSheet() {
    FinotePreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
            allIcons.chunked(ICONS_PER_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
                    row.forEach { icon ->
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = null,
                            modifier = Modifier.size(FinoteTheme.sizes.iconMd),
                            tint = FinoteTheme.scheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

private const val SKELETON_LIST_ROWS = 3

/** The loading state of a form: three field blocks, `lg` apart. */
@PreviewTest
@FinotePreviews
@Composable
private fun FieldSkeletonsPreview() {
    FinotePreviewSurface { FieldSkeletons(count = 3) }
}

/** The loading list: three row-high blocks, then two card-high blocks of the same list. */
@PreviewTest
@FinotePreviews
@Composable
private fun FinoteSkeletonListPreview() {
    // Not FinotePreviewSurface: the lists take the lg side margin through their own contentPadding, as a screen's would.
    val sides = PaddingValues(horizontal = FinoteTheme.spacing.lg)
    FinoteTheme {
        Box(Modifier.background(FinoteTheme.colors.background).padding(vertical = FinoteTheme.spacing.lg)) {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
                FinoteSkeletonList(sides, rows = SKELETON_LIST_ROWS)
                FinoteSkeletonList(sides, rows = 2, itemHeight = FinoteTheme.sizes.chartHeight)
            }
        }
    }
}

@PreviewTest
@FinotePreviews
@Composable
private fun FinoteErrorStatePreview() {
    // The state fills the space it is given, so the preview gives it a height.
    FinotePreviewSurface { FinoteErrorState(onRetry = {}, modifier = Modifier.height(300.dp)) }
}

@PreviewTest
@FinotePreviews
@Composable
private fun NotificationOffBannerPreview() {
    FinotePreviewSurface { NotificationOffBanner(text = "Thông báo định kỳ đang tắt", onEnable = {}) }
}
