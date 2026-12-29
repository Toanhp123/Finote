package io.github.toanhp123.finote.ui.analysis

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.analysis.component.BucketList
import io.github.toanhp123.finote.ui.analysis.component.CashFlowSummaryCard
import io.github.toanhp123.finote.ui.analysis.component.IncomeSummaryCard
import io.github.toanhp123.finote.ui.analysis.component.MerchantList
import io.github.toanhp123.finote.ui.analysis.component.NetWorthFooter
import io.github.toanhp123.finote.ui.analysis.component.PaceCard
import io.github.toanhp123.finote.ui.analysis.component.SpendingSummaryCard
import io.github.toanhp123.finote.ui.analysis.component.TrendBlock
import io.github.toanhp123.finote.ui.analysis.logic.isTrendShown
import io.github.toanhp123.finote.ui.analysis.logic.positiveTotal
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteSegmented
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.MonthAmountBlock
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.isMonthsShown
import io.github.toanhp123.finote.ui.common.format.spentChangeOf
import io.github.toanhp123.finote.ui.common.rememberLoadFailedSnackbar
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.STALE_ALPHA
import java.time.YearMonth

private const val SKELETON_ROWS = 3

@Composable
fun AnalysisRoute(
    viewModel: AnalysisViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenReport: (YearMonth, ReportFilter) -> Unit,
    onOpenNetWorth: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showLoadFailed =
        rememberLoadFailedSnackbar(snackbarState, viewModel.isFailureStanding) {
            viewModel.onIntent(AnalysisIntent.RetryClicked)
        }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is AnalysisEffect.OpenReport -> {
                onOpenReport(effect.month, effect.filter)
            }

            AnalysisEffect.OpenNetWorth -> {
                onOpenNetWorth()
            }

            AnalysisEffect.LoadFailed -> {
                showLoadFailed()
            }
        }
    }
    // Resume retries a load that failed; the day and the month come from CurrentDay.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(AnalysisIntent.Resumed)
        onPauseOrDispose {}
    }
    AnalysisScreen(state, viewModel::onIntent, modifier, contentPadding)
}

/** The Reports tab. [contentPadding] keeps the last block clear of the nav bar. */
@Composable
fun AnalysisScreen(
    state: AnalysisState,
    onIntent: (AnalysisIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val collapse = rememberFinoteTitleCollapse()
    val listState = rememberLazyListState()
    Column(modifier.fillMaxSize().nestedScroll(collapse.connection)) {
        FinoteLargeTopBar(
            title = stringResource(R.string.tab_analysis),
            collapse = collapse,
            isDividerShown = listState.canScrollBackward,
            // Pinned, so it stays while loading and on an error: the month is known, and another month retries.
            pinned = {
                MonthSwitcher(
                    month = state.month,
                    isNextEnabled = state.month < state.currentMonth,
                    onPrevious = { onIntent(AnalysisIntent.PreviousMonth) },
                    onNext = { onIntent(AnalysisIntent.NextMonth) },
                )
            },
        )
        AnalysisList(state, onIntent, contentPadding, collapse, listState)
    }
}

@Composable
private fun AnalysisList(
    state: AnalysisState,
    onIntent: (AnalysisIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    listState: LazyListState,
) {
    TrackBodyScroll(collapse, listState)
    // While the next month loads, the old figures stay, dimmed, instead of a skeleton that would drop them.
    val staleAlpha =
        animateFloatAsState(
            targetValue = if (state.isLoading) STALE_ALPHA else 1f,
            animationSpec = FinoteTheme.motion.standard,
            label = "stale",
        )
    val side = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    val stale = side.graphicsLayer { alpha = staleAlpha.value }
    LazyColumn(
        state = listState,
        // The switcher keeps `sm` of the `xl` under it inside the top bar, above its divider.
        contentPadding =
            PaddingValues(
                top = FinoteTheme.spacing.xl - FinoteTheme.spacing.sm,
                bottom = contentPadding.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        item(key = "section") { SectionControl(state.section, onIntent, side) }
        val report = state.report
        when {
            state.hasError && !state.isLoading -> {
                item(key = "error") { FinoteErrorState(onRetry = { onIntent(AnalysisIntent.RetryClicked) }) }
            }

            report == null -> {
                skeletonItem()
            }

            else -> {
                reportItems(state, report, onIntent, side, stale)
            }
        }
    }
}

@Composable
private fun SectionControl(
    selected: AnalysisSection,
    onIntent: (AnalysisIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spending = stringResource(R.string.analysis_section_spending)
    val income = stringResource(R.string.analysis_section_income)
    val cashFlow = stringResource(R.string.analysis_section_cash_flow)
    FinoteSegmented(
        options = AnalysisSection.entries,
        selected = selected,
        onSelect = { onIntent(AnalysisIntent.SectionSelected(it)) },
        label = {
            when (it) {
                AnalysisSection.SPENDING -> spending
                AnalysisSection.INCOME -> income
                AnalysisSection.CASH_FLOW -> cashFlow
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

private fun LazyListScope.skeletonItem() {
    item(key = "loading") {
        val lg = FinoteTheme.spacing.lg
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = lg), rows = SKELETON_ROWS)
    }
}

// A month with no row says so; the months of income and cash flow, and net worth, reach past the month, so they stay.
// While the next month loads, that text would stand under the new title, so skeleton rows take its place.
private fun LazyListScope.reportItems(
    state: AnalysisState,
    report: MonthReport,
    onIntent: (AnalysisIntent) -> Unit,
    side: Modifier,
    stale: Modifier,
) {
    if (!report.hasRows) {
        if (state.isLoading) {
            skeletonItem()
        } else {
            item(key = "empty") {
                FinoteEmptyState(iconRes = null, title = stringResource(R.string.analysis_empty))
            }
        }
    }
    when (state.section) {
        AnalysisSection.SPENDING -> if (report.hasRows) spendingItems(state, report, onIntent, stale)
        AnalysisSection.INCOME -> incomeItems(state, report, onIntent, stale)
        AnalysisSection.CASH_FLOW -> cashFlowItems(state, report, onIntent, side, stale)
    }
}

private fun LazyListScope.spendingItems(
    state: AnalysisState,
    report: MonthReport,
    onIntent: (AnalysisIntent) -> Unit,
    stale: Modifier,
) {
    item(key = "spendingSummary") { SpendingSummaryCard(report, state.categoriesById, onIntent, stale) }
    if (positiveTotal(report.buckets) > 0) {
        item(key = "buckets") {
            BucketList(
                title = stringResource(R.string.overview_section_buckets),
                shareBarDescription = stringResource(R.string.overview_share_bar_cd),
                buckets = report.buckets,
                categoriesById = state.categoriesById,
                isExpanded = state.isBucketListExpanded,
                onToggle = { onIntent(AnalysisIntent.ToggleBuckets) },
                onBucketClick = { onIntent(AnalysisIntent.BucketClicked(it)) },
                modifier = stale,
                // With future rows the two periods are unequal, so no row compares.
                samePeriodLastMonth =
                    if (report.hasFutureRows) emptyMap() else report.bucketsSamePeriodLastMonth,
            )
        }
    }
    item(key = "pace") {
        PaceCard(
            pace = report.pace,
            change = spentChangeOf(report),
            dayCount = report.month.lengthOfMonth(),
            hasFutureRows = report.hasFutureRows,
            isCurrentMonth = report.month == state.currentMonth,
            today = state.today,
            // The budget answers apart from the report: only the one of the report's month draws its line.
            budgetAvailable =
                state.budget
                    ?.takeIf { it.month == report.month }
                    ?.total
                    ?.available,
            modifier = stale,
        )
    }
    if (report.merchants.isNotEmpty()) {
        item(key = "merchants") {
            MerchantList(report.merchants, state.isMerchantListExpanded, onIntent, stale)
        }
    }
}

private fun LazyListScope.incomeItems(
    state: AnalysisState,
    report: MonthReport,
    onIntent: (AnalysisIntent) -> Unit,
    stale: Modifier,
) {
    val sources = report.incomeReport.sources
    if (report.hasRows) {
        item(key = "incomeSummary") { IncomeSummaryCard(report, stale) }
    }
    if (positiveTotal(sources) > 0) {
        item(key = "sources") {
            BucketList(
                title = stringResource(R.string.analysis_sources),
                shareBarDescription = stringResource(R.string.analysis_sources_bar_cd),
                buckets = sources,
                categoriesById = state.categoriesById,
                isExpanded = state.isSourceListExpanded,
                onToggle = { onIntent(AnalysisIntent.ToggleSources) },
                onBucketClick = { onIntent(AnalysisIntent.BucketClicked(it)) },
                modifier = stale,
            )
        }
    }
    val months = state.trend?.map { MonthAmount(it.month, it.income, it.hasRows) }
    // An unanswered trend keeps its place; a failed one is empty and draws nothing.
    if (months == null || isMonthsShown(months)) {
        item(key = "incomeMonths") {
            MonthAmountBlock(
                title = stringResource(R.string.analysis_income_months),
                chartDescription = stringResource(R.string.analysis_income_months_cd),
                months = months,
                viewedMonth = state.month,
                selectedMonth = state.selectedMonth,
                isIncome = true,
                onSelect = { onIntent(AnalysisIntent.ColumnSelected(it)) },
                modifier = stale,
            )
        }
    }
}

// Net worth is of today whatever the month, so it never dims; its title says so.
private fun LazyListScope.cashFlowItems(
    state: AnalysisState,
    report: MonthReport,
    onIntent: (AnalysisIntent) -> Unit,
    side: Modifier,
    stale: Modifier,
) {
    if (report.hasRows) {
        item(key = "cashFlowSummary") { CashFlowSummaryCard(report, state.currentMonth, stale) }
    }
    val trend = state.trend
    // An unanswered trend keeps its place, so net worth does not slide up and drop back.
    if (trend == null || isTrendShown(trend)) {
        item(key = "trend") {
            val select = { month: YearMonth -> onIntent(AnalysisIntent.ColumnSelected(month)) }
            TrendBlock(trend, state.month, state.selectedMonth, select, stale)
        }
    }
    if (state.netWorth != NetWorthCardUi.Hidden) {
        item(key = "netWorth") {
            FinoteCard(modifier = side.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
                NetWorthFooter(state.netWorth, onClick = { onIntent(AnalysisIntent.NetWorthClicked) })
            }
        }
    }
}
