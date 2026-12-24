package io.github.toanhp123.finote.ui.overview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteFab
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.NoBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.plusBottom
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.STALE_ALPHA
import io.github.toanhp123.finote.ui.overview.component.AttentionBlock
import io.github.toanhp123.finote.ui.overview.component.BucketList
import io.github.toanhp123.finote.ui.overview.component.HeroSkeleton
import io.github.toanhp123.finote.ui.overview.component.MerchantList
import io.github.toanhp123.finote.ui.overview.component.OverviewHero
import io.github.toanhp123.finote.ui.overview.component.PaceCard
import io.github.toanhp123.finote.ui.overview.component.RecentBlock
import io.github.toanhp123.finote.ui.overview.component.TrendBlock
import io.github.toanhp123.finote.ui.overview.logic.OverviewContent
import io.github.toanhp123.finote.ui.overview.logic.attentionRows
import io.github.toanhp123.finote.ui.overview.logic.budgetForBlocks
import io.github.toanhp123.finote.ui.overview.logic.contentOf
import io.github.toanhp123.finote.ui.overview.logic.isHeroStale
import io.github.toanhp123.finote.ui.overview.logic.isTrendShown
import io.github.toanhp123.finote.ui.overview.logic.positiveTotal
import kotlinx.coroutines.launch
import java.time.YearMonth

private const val SKELETON_ROWS = 3

@Composable
fun OverviewRoute(
    viewModel: OverviewViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenReport: (YearMonth, ReportFilter) -> Unit,
    onOpenNetWorth: () -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    onOpenSetup: () -> Unit,
    onOpenBudgetEditor: () -> Unit,
    onOpenBudgetTab: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    rowActions: TransactionRowActions,
    onOpenTransactionsTab: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is OverviewEffect.OpenReport -> {
                onOpenReport(effect.month, effect.filter)
            }

            OverviewEffect.OpenNetWorth -> {
                onOpenNetWorth()
            }

            OverviewEffect.OpenBudgetEditor -> {
                onOpenBudgetEditor()
            }

            OverviewEffect.OpenBudgetTab -> {
                onOpenBudgetTab()
            }

            is OverviewEffect.OpenTransaction -> {
                onOpenTransaction(effect.id)
            }

            OverviewEffect.OpenTransactionsTab -> {
                onOpenTransactionsTab()
            }

            OverviewEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(OverviewIntent.RetryClicked)
                }
            }
        }
    }
    // Resume retries a load that failed; the day and the month come from CurrentDay.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(OverviewIntent.Resumed)
        onPauseOrDispose {}
    }
    OverviewScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        contentPadding = contentPadding,
        isListenerOff = !rememberNotificationListenerEnabled(),
        onAddTransaction = onAddTransaction,
        onOpenSetup = onOpenSetup,
        rowActions = rowActions,
    )
}

/**
 * [contentPadding] keeps the last block clear of the nav bar. [isListenerOff] turns the empty state's action into
 * "turn on capture", because with the listener off a fresh install has nothing to wait for. The floating "add expense"
 * button is always there; the list ends above it, whatever its height at the font scale.
 */
@Composable
fun OverviewScreen(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    isListenerOff: Boolean = false,
    onAddTransaction: (TransactionType) -> Unit = {},
    onOpenSetup: () -> Unit = {},
    rowActions: TransactionRowActions = TransactionRowActions(),
) {
    val collapse = rememberFinoteTitleCollapse()
    val listState = rememberLazyListState()
    val isBodyKnown = state.hasTransactions != null || state.hasError
    val lg = FinoteTheme.spacing.lg
    var fabHeight by remember { mutableIntStateOf(0) }
    // The button's own height, its margin under it and the same again as a gap above it.
    val fabRoom = with(LocalDensity.current) { fabHeight.toDp() } + lg + lg
    val listPadding = contentPadding.plusBottom(fabRoom, LocalLayoutDirection.current)
    Box(modifier.fillMaxSize()) {
        // On the root, so the list under the bar collapses the title.
        Column(Modifier.fillMaxSize().nestedScroll(collapse.connection)) {
            FinoteLargeTopBar(
                title = stringResource(R.string.tab_overview),
                collapse = collapse,
                isDividerShown = isBodyKnown && listState.canScrollBackward,
                pinned = {
                    if (isBodyKnown) {
                        MonthSwitcher(
                            month = state.month,
                            isNextEnabled = state.month < state.currentMonth,
                            onPrevious = { onIntent(OverviewIntent.PreviousMonth) },
                            onNext = { onIntent(OverviewIntent.NextMonth) },
                        )
                    }
                },
            )
            if (isBodyKnown) {
                OverviewList(state, onIntent, listPadding, collapse, listState, isListenerOff, onOpenSetup, rowActions)
            } else {
                // Unknown yet: an empty body, not a guessed layout that a fresh install would swap away.
                NoBodyScroll(collapse)
                Box(Modifier.fillMaxSize())
            }
        }
        // Over the list, not in it: `contentPadding` already holds the nav bar and the snackbar's room.
        FinoteFab(
            text = stringResource(R.string.overview_add_expense),
            iconRes = R.drawable.ic_add,
            onClick = { onAddTransaction(TransactionType.EXPENSE) },
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = lg, bottom = lg + contentPadding.calculateBottomPadding())
                    .onSizeChanged { fabHeight = it.height },
        )
    }
}

// The month switcher is pinned in the top bar, not in this list, so it stays while loading and on an error: the month
// is known, and another month retries.
@Composable
private fun OverviewList(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    listState: LazyListState,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
    rowActions: TransactionRowActions,
) {
    TrackBodyScroll(collapse, listState)
    // While the next month loads, the old figures stay, dimmed, instead of a skeleton that would drop them.
    val staleAlpha =
        animateFloatAsState(
            targetValue = if (state.isLoading) STALE_ALPHA else 1f,
            animationSpec = FinoteTheme.motion.standard,
            label = "stale",
        )
    // The hero lags the month until its report and budget both answered, so it dims by that, not by `isLoading`.
    val heroAlpha =
        animateFloatAsState(
            targetValue = if (isHeroStale(state)) STALE_ALPHA else 1f,
            animationSpec = FinoteTheme.motion.standard,
            label = "staleHero",
        )
    val side = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    val hero = side.graphicsLayer { alpha = heroAlpha.value }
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
        when (contentOf(state)) {
            OverviewContent.Retry -> {
                retryItem(onIntent)
            }

            OverviewContent.Loading -> {
                loadingItems(state, side)
            }

            OverviewContent.Empty -> {
                emptyItems(state, onIntent, hero, isListenerOff, onOpenSetup)
            }

            OverviewContent.Report -> {
                val stale = side.graphicsLayer { alpha = staleAlpha.value }
                reportItems(state, onIntent, hero, stale, rowActions)
            }
        }
    }
}

private fun LazyListScope.retryItem(onIntent: (OverviewIntent) -> Unit) {
    item(key = "error") { FinoteErrorState(onRetry = { onIntent(OverviewIntent.RetryClicked) }) }
}

// The hero card is drawn invisibly under its skeleton, so the block is as tall as the card that replaces it, whatever
// its net worth row and font scale. The rows under it take the side margin the cards draw (`side`).
private fun LazyListScope.loadingItems(
    state: OverviewState,
    side: Modifier,
) {
    item(key = "hero") { HeroSkeleton(state, side) }
    item(key = "loading") {
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg), rows = SKELETON_ROWS)
    }
}

// A report or a hero that has not answered yet is a skeleton; the pair is never drawn half.
private fun LazyListScope.heroItem(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier,
) {
    item(key = "hero") {
        if (state.hero == null) HeroSkeleton(state, modifier) else OverviewHero(state, onIntent, modifier)
    }
}

// No row at all: the card sits at zero, and the one add action is the floating button the text names. No icon: the
// card is above it, and on a short phone the floating button must not cover the turn-on action.
private fun LazyListScope.emptyItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    hero: Modifier,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
) {
    heroItem(state, onIntent, hero)
    item(key = "empty") {
        FinoteEmptyState(
            iconRes = null,
            title = stringResource(R.string.overview_empty),
            action =
                if (isListenerOff) {
                    { FinoteButton(text = stringResource(R.string.overview_turn_on_capture), onClick = onOpenSetup) }
                } else {
                    null
                },
        )
    }
}

// [hero] and [stale] carry the dimming of a month that is still loading.
private fun LazyListScope.reportItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    hero: Modifier,
    stale: Modifier,
    rowActions: TransactionRowActions,
) {
    val report = checkNotNull(state.report)
    heroItem(state, onIntent, hero)
    // Blocks 2 and 3 read the budget of the month on screen or none: never the new report next to the old budget.
    val budget = budgetForBlocks(state)
    val uncategorized = if (state.hero?.month == state.month) report.uncategorizedCount else 0
    val rows = attentionRows(budget?.attention.orEmpty(), uncategorized, state.categoriesById)
    if (rows.isNotEmpty()) {
        item(key = "attention") {
            AttentionBlock(
                rows = rows,
                onCategoryClick = { onIntent(OverviewIntent.BucketClicked(ReportFilter.ByCategory(it))) },
                onUncategorizedClick = { onIntent(OverviewIntent.BucketClicked(ReportFilter.Uncategorized)) },
                onBudgetLink = { onIntent(OverviewIntent.BudgetLinkClicked) },
                modifier = stale,
            )
        }
    }
    item(key = "pace") {
        PaceCard(
            pace = report.pace,
            dayCount = report.month.lengthOfMonth(),
            hasFutureRows = report.hasFutureRows,
            isCurrentMonth = report.month == state.currentMonth,
            today = state.today,
            budgetAvailable = budget?.total?.available,
            modifier = stale,
        )
    }
    breakdownItems(state, report, onIntent, stale, rowActions)
}

// Where the month's money went: its buckets, the latest rows, the six-month trend and the top merchants.
private fun LazyListScope.breakdownItems(
    state: OverviewState,
    report: MonthReport,
    onIntent: (OverviewIntent) -> Unit,
    stale: Modifier,
    rowActions: TransactionRowActions,
) {
    if (positiveTotal(report.buckets) > 0) {
        item(key = "buckets") { BucketList(report, state.categoriesById, state.isBucketListExpanded, onIntent, stale) }
    }
    // Rows are named by their accounts: without the account list (not read, or failed) the block is hidden.
    val accounts = state.accounts
    if (state.month == state.currentMonth && state.recent.isNotEmpty() && accounts != null) {
        item(key = "recent") {
            RecentBlock(
                recent = state.recent,
                accounts = accounts,
                categoriesById = state.categoriesById,
                onRowClick = { onIntent(OverviewIntent.RecentClicked(it)) },
                rowActions = rowActions,
                onViewAll = { onIntent(OverviewIntent.RecentViewAllClicked) },
                modifier = stale,
            )
        }
    }
    if (isTrendShown(state.trend)) {
        item(key = "trend") {
            val select = { month: YearMonth -> onIntent(OverviewIntent.ColumnSelected(month)) }
            TrendBlock(state.trend, state.month, state.selectedMonth, select, stale)
        }
    }
    if (report.merchants.isNotEmpty()) {
        item(key = "merchants") {
            MerchantList(report.merchants, state.isMerchantListExpanded, onIntent, stale)
        }
    }
}
