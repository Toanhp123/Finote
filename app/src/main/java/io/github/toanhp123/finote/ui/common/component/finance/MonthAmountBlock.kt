package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.ui.common.component.display.ChartColumn
import io.github.toanhp123.finote.ui.common.component.display.ColumnSelection
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviewSurface
import io.github.toanhp123.finote.ui.common.component.preview.FinotePreviews
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.earlierAverageOf
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.format.formatShortMonth
import io.github.toanhp123.finote.ui.common.format.isMonthsShown
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.spokenWhenHidden
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

/**
 * One amount per month, a column each, with the average of the months before [viewedMonth] and a reading line for one
 * month. That month is [selectedMonth] while [months] holds it, else [viewedMonth]. A tap on a column sends its month
 * to [onSelect]. With [isIncome] the amounts are income, else spending, where a negative one is a net refund.
 * A null [months] has not answered yet: the placeholder. It draws nothing unless [isMonthsShown].
 */
@Composable
fun MonthAmountBlock(
    title: String,
    chartDescription: String,
    months: List<MonthAmount>?,
    viewedMonth: YearMonth,
    selectedMonth: YearMonth?,
    isIncome: Boolean,
    onSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (months == null) {
        MonthChartSection(title, chartDescription, columns = null, selection = null, modifier = modifier)
        return
    }
    if (!isMonthsShown(months)) return
    val locale = LocalConfiguration.current.locales[0]
    val shown =
        months.firstOrNull { it.month == selectedMonth }
            ?: months.firstOrNull { it.month == viewedMonth }
            ?: months.last()
    val columns =
        remember(months, shown, locale) {
            months.map {
                ChartColumn(it.amount, formatShortMonth(it.month, locale), isCurrent = it.month == shown.month)
            }
        }
    val descriptions =
        months.map {
            val (amount, kind) = signedOf(it.amount, isIncome)
            val month = formatMonthYear(it.month, locale)
            stringResource(R.string.months_reading, month, spokenMoneyString(amount, kind))
        }
    MonthChartSection(
        title = title,
        chartDescription = chartDescription,
        columns = columns,
        selection = ColumnSelection(onSelect = { onSelect(months[it].month) }, description = { descriptions[it] }),
        modifier = modifier,
        sentence = {
            earlierAverageOf(months, viewedMonth)?.let { average ->
                AmountLine(signedOf(average, isIncome), FinoteTheme.typography.body) {
                    stringResource(R.string.months_average, it)
                }
            }
        },
        reading = {
            val month = formatMonthYear(shown.month, locale)
            AmountLine(signedOf(shown.amount, isIncome), FinoteTheme.typography.caption) {
                stringResource(R.string.months_reading, month, it)
            }
        },
    )
}

// The sign matches the page's own figures. A zero draws none under either kind.
private fun signedOf(
    amount: Long,
    isIncome: Boolean,
): Pair<Long, MoneyKind> = if (isIncome) amount to MoneyKind.Income else moneyOf(amount)

// A sentence around one amount, heard as hidden while amounts are.
@Composable
private fun AmountLine(
    figure: Pair<Long, MoneyKind>,
    style: TextStyle,
    sentence: @Composable (String) -> String,
) {
    val (amount, kind) = figure
    Text(
        text = sentence(moneyString(amount, kind)),
        modifier = Modifier.spokenWhenHidden(sentence(spokenMoneyString(amount, kind))),
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = style,
    )
}

private const val PREVIEW_MONTHS = 6
private const val PREVIEW_STEP = 1_000_000L

@FinotePreviews
@Composable
private fun MonthAmountBlockPreview() {
    val viewed = YearMonth.of(2026, PREVIEW_MONTHS)
    FinotePreviewSurface {
        MonthAmountBlock(
            title = "Six months",
            chartDescription = "Monthly chart",
            months =
                List(PREVIEW_MONTHS) {
                    MonthAmount(viewed.minusMonths(PREVIEW_MONTHS - 1L - it), (it + 1) * PREVIEW_STEP, true)
                },
            viewedMonth = viewed,
            selectedMonth = null,
            isIncome = false,
            onSelect = {},
        )
    }
}
