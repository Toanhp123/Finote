package io.github.toanhp123.finote.ui.overview.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.ui.common.component.display.ChartColumn
import io.github.toanhp123.finote.ui.common.component.display.ColumnSelection
import io.github.toanhp123.finote.ui.common.component.display.FinoteCardInset
import io.github.toanhp123.finote.ui.common.component.display.FinoteColumnChart
import io.github.toanhp123.finote.ui.common.component.display.FinoteSection
import io.github.toanhp123.finote.ui.common.component.finance.moneyString
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.format.formatShortMonth
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.logic.isTrendShown
import java.time.YearMonth
import java.util.Locale

/**
 * Income minus spending over [trend], one column each, with a sentence on the months that spent more than they earned
 * and a reading line for one month. That month is [selectedMonth] while the trend holds it, else [viewedMonth]. A tap
 * on a column sends its month to [onSelect]. It draws nothing unless [isTrendShown].
 */
@Composable
fun TrendBlock(
    trend: List<TrendColumn>,
    viewedMonth: YearMonth,
    selectedMonth: YearMonth?,
    onSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!isTrendShown(trend)) return
    val locale = LocalConfiguration.current.locales[0]
    val shown =
        trend.firstOrNull { it.month == selectedMonth } ?: trend.firstOrNull { it.month == viewedMonth } ?: trend.last()
    val columns =
        remember(trend, shown, locale) {
            trend.map { ChartColumn(it.net, formatShortMonth(it.month, locale), isCurrent = it.month == shown.month) }
        }
    val descriptions = trend.map { columnDescription(it, locale) }
    FinoteSection(title = stringResource(R.string.overview_trend_title), modifier = modifier) {
        FinoteCardInset {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                OverSentence(trend)
                FinoteColumnChart(
                    columns = columns,
                    contentDescription = stringResource(R.string.overview_trend_chart_cd),
                    selection =
                        ColumnSelection(onSelect = { onSelect(trend[it].month) }, description = { descriptions[it] }),
                )
                Text(
                    text =
                        stringResource(
                            R.string.overview_trend_reading,
                            formatMonthYear(shown.month, locale),
                            moneyString(shown.net, MoneyKind.Neutral),
                            moneyString(shown.income, MoneyKind.Neutral),
                            moneyString(shown.expense, MoneyKind.Neutral),
                        ),
                    color = FinoteTheme.scheme.onSurfaceVariant,
                    style = FinoteTheme.typography.caption,
                )
            }
        }
    }
}

// K of the N shown months spent more than they earned; a month that netted zero is not one of them.
@Composable
private fun OverSentence(trend: List<TrendColumn>) {
    val over = trend.count { it.net < 0 }
    Text(
        text =
            if (over > 0) {
                pluralStringResource(R.plurals.overview_trend_over, trend.size, over, trend.size)
            } else {
                stringResource(R.string.overview_trend_none)
            },
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.body,
    )
}

// A negative net is read by its absolute value under its own key, so TalkBack never says a bare minus sign.
@Composable
private fun columnDescription(
    column: TrendColumn,
    locale: Locale,
): String {
    val month = formatMonthYear(column.month, locale)
    val isNegative = column.net < 0
    val net = moneyString(if (isNegative) Math.negateExact(column.net) else column.net, MoneyKind.Neutral)
    return if (isNegative) {
        stringResource(R.string.overview_trend_column_negative_cd, month, net)
    } else {
        stringResource(R.string.overview_trend_column_cd, month, net)
    }
}
