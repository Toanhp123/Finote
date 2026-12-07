package io.github.toanhp123.finote.ui.networth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.component.display.ChartColumn
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteColumnChart
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.NetWorthChangeLine
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.format.formatShortMonth
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.networth.component.NetWorthMonthRow

private const val SKELETON_ROWS = 3

// Test hooks, repeated in NetWorthScreenTest: the card of the summary and the card of the month rows.
private const val SUMMARY_CARD_TAG = "net_worth_summary_card"
private const val MONTHS_CARD_TAG = "net_worth_months_card"

@Composable
fun NetWorthRoute(
    viewModel: NetWorthViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            NetWorthEffect.Close -> onClose()
        }
    }
    // The month can change while the app is away; the ViewModel reads its clock again on each resume.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(NetWorthIntent.Resumed)
        onPauseOrDispose {}
    }
    NetWorthScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier, contentPadding = contentPadding)
}

@Composable
fun NetWorthScreen(
    state: NetWorthState,
    onIntent: (NetWorthIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Column(modifier = modifier.fillMaxSize()) {
        FinoteTopBar(title = stringResource(R.string.net_worth_title), onBack = { onIntent(NetWorthIntent.Back) })
        when {
            state.isLoading -> {
                LoadingBlocks()
            }

            state.hasError -> {
                FinoteEmptyState(
                    iconRes = R.drawable.ic_account_balance,
                    title = stringResource(R.string.net_worth_error),
                    action = {
                        FinoteButton(
                            text = stringResource(R.string.action_retry),
                            onClick = { onIntent(NetWorthIntent.RetryClicked) },
                        )
                    },
                )
            }

            state.months.isEmpty() -> {
                FinoteEmptyState(R.drawable.ic_account_balance, stringResource(R.string.net_worth_empty))
            }

            else -> {
                NetWorthBlocks(state, onIntent, contentPadding)
            }
        }
    }
}

@Composable
private fun NetWorthBlocks(
    state: NetWorthState,
    onIntent: (NetWorthIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val cardPadding = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    val shown = state.shownMonths
    LazyColumn(
        contentPadding =
            PaddingValues(
                top = FinoteTheme.spacing.sm,
                bottom = FinoteTheme.spacing.sm + contentPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        item(key = "summary") {
            FinoteCard(cardPadding.testTag(SUMMARY_CARD_TAG)) {
                Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md)) {
                    state.latest?.let { Total(it) }
                    if (state.isRangeToggleVisible) RangeToggle(state.range, onIntent)
                    Chart(shown)
                }
            }
        }
        item(key = "months") {
            FinoteCard(cardPadding.testTag(MONTHS_CARD_TAG), contentPadding = FinoteTheme.spacing.none) {
                // Newest first; the list is oldest first.
                FinoteRowList(shown.asReversed(), hasLeading = false) { NetWorthMonthRow(it) }
            }
        }
    }
}

@Composable
private fun Total(
    latest: NetWorthMonth,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs)) {
        MoneyText(
            amount = latest.total,
            kind = MoneyKind.Neutral,
            style = FinoteTheme.typography.amountLarge,
            shrinkToFit = true,
        )
        // The first month has no month before it to compare with.
        latest.change?.let { NetWorthChangeLine(change = it) }
    }
}

@Composable
private fun RangeToggle(
    range: NetWorthRange,
    onIntent: (NetWorthIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels =
        mapOf(
            NetWorthRange.LAST_12 to stringResource(R.string.net_worth_range_12),
            NetWorthRange.ALL to stringResource(R.string.net_worth_range_all),
        )
    FinoteSegmented(
        options = NetWorthRange.entries,
        selected = range,
        onSelect = { onIntent(NetWorthIntent.RangeSelected(it)) },
        label = { labels.getValue(it) },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun Chart(
    months: List<NetWorthMonth>,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    // The months end at the current month, so the last column is the current one.
    val columns =
        remember(months, locale) {
            months.mapIndexed { i, m ->
                ChartColumn(
                    m.total,
                    formatShortMonth(m.month, locale),
                    isCurrent =
                        i == months.lastIndex,
                )
            }
        }
    FinoteColumnChart(
        columns = columns,
        contentDescription =
            stringResource(
                R.string.net_worth_chart_cd,
                formatMonthYear(months.first().month, locale),
                formatMonthYear(months.last().month, locale),
            ),
        modifier = modifier,
    )
}

@Composable
private fun LoadingBlocks() {
    Column(
        modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget))
        FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.chartHeight))
        repeat(SKELETON_ROWS) { FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget)) }
    }
}
