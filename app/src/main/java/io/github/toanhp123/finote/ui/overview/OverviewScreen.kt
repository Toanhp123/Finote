package io.github.toanhp123.finote.ui.overview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.NoBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.STALE_ALPHA
import io.github.toanhp123.finote.ui.overview.component.BucketList
import io.github.toanhp123.finote.ui.overview.component.MerchantList
import io.github.toanhp123.finote.ui.overview.component.NetWorthFooter
import io.github.toanhp123.finote.ui.overview.component.PaceCard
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

            OverviewEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(OverviewIntent.RetryClicked)
                }
            }
        }
    }
    // The month can change while the app is away; the ViewModel reads its clock again on each resume.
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
    )
}

/**
 * [contentPadding] keeps the last block clear of the nav bar. [isListenerOff] turns the empty state's action into
 * "turn on capture", because with the listener off a fresh install has nothing to wait for.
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
) {
    val collapse = rememberFinoteTitleCollapse()
    val listState = rememberLazyListState()
    val isBodyKnown = state.hasTransactions != null || state.hasError
    // On the root, so the list under the bar collapses the title.
    Column(modifier = modifier.fillMaxSize().nestedScroll(collapse.connection)) {
        FinoteLargeTopBar(
            title = stringResource(R.string.tab_overview),
            collapse = collapse,
            isDividerShown = isBodyKnown && listState.canScrollBackward,
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_add,
                    contentDescription = stringResource(R.string.overview_add_cd),
                    onClick = { onAddTransaction(TransactionType.EXPENSE) },
                )
            },
        )
        if (isBodyKnown) {
            OverviewList(
                state,
                onIntent,
                contentPadding,
                collapse,
                listState,
                isListenerOff,
                onAddTransaction,
                onOpenSetup,
            )
        } else {
            // Unknown yet: an empty body, not a guessed layout that a fresh install would swap away.
            NoBodyScroll(collapse)
            Box(Modifier.fillMaxSize())
        }
    }
}

private enum class Content { Retry, Loading, Empty, Report }

// A month the user moves to while the list is empty keeps the empty layout: the old report is still there to wait on.
// A month that loads after an error shows the skeleton, not the error of the month before it.
private fun contentOf(state: OverviewState): Content =
    when {
        state.report == null && state.hasError && !state.isLoading -> Content.Retry

        state.hasTransactions == false && (!state.isLoading || state.report != null) -> Content.Empty

        state.report != null -> Content.Report

        // No report and no error: the first answer, or a retry, is on its way.
        else -> Content.Loading
    }

// One list: the month header sticks, everything else scrolls under it. The header stays while loading and on an
// error: the month is known, and another month retries.
@Composable
private fun OverviewList(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    listState: LazyListState,
    isListenerOff: Boolean,
    onAddTransaction: (TransactionType) -> Unit,
    onOpenSetup: () -> Unit,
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
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        stickyHeader(key = "month") {
            MonthSwitcher(
                month = state.month,
                isNextEnabled = state.month < state.currentMonth,
                onPrevious = { onIntent(OverviewIntent.PreviousMonth) },
                onNext = { onIntent(OverviewIntent.NextMonth) },
                // Opaque, so rows scrolling under the header never show through.
                modifier = Modifier.background(FinoteTheme.colors.background),
            )
        }
        when (contentOf(state)) {
            Content.Retry -> {
                retryItem(onIntent)
            }

            Content.Loading -> {
                loadingItems(state, side)
            }

            Content.Empty -> {
                emptyItems(state, onIntent, side, isListenerOff, onAddTransaction, onOpenSetup)
            }

            Content.Report -> {
                val stale = side.graphicsLayer { alpha = staleAlpha.value }
                reportItems(state, onIntent, side, stale, onAddTransaction)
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
    item(key = "hero") {
        Box(side) {
            HeroCard(state, report = null, onIntent = {}, modifier = Modifier.alpha(0f).clearAndSetSemantics {})
            FinoteSkeleton(Modifier.matchParentSize(), FinoteTheme.shapes.xl)
        }
    }
    item(key = "loading") {
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg), rows = SKELETON_ROWS)
    }
}

// No row at all: the card sits at zero, and nothing offers a second action next to the one the state has.
private fun LazyListScope.emptyItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
    isListenerOff: Boolean,
    onAddTransaction: (TransactionType) -> Unit,
    onOpenSetup: () -> Unit,
) {
    item(key = "hero") { HeroCard(state, report = null, onIntent = onIntent, modifier = side) }
    item(key = "empty") {
        FinoteEmptyState(
            iconRes = R.drawable.ic_receipt_long,
            title = stringResource(R.string.transactions_empty),
            action = {
                if (isListenerOff) {
                    FinoteButton(text = stringResource(R.string.overview_turn_on_capture), onClick = onOpenSetup)
                } else {
                    FinoteButton(
                        text = stringResource(R.string.overview_add_expense),
                        onClick = { onAddTransaction(TransactionType.EXPENSE) },
                        leadingIcon = R.drawable.ic_add,
                    )
                }
            },
        )
    }
}

// [stale] carries the dimming of a month that is still loading. The buttons are not dimmed: they work while it loads.
private fun LazyListScope.reportItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
    stale: Modifier,
    onAddTransaction: (TransactionType) -> Unit,
) {
    val report = checkNotNull(state.report)
    item(key = "hero") { HeroCard(state, report, onIntent, stale) }
    item(key = "actions") { ActionButtons(onAddTransaction, side) }
    item(key = "pace") {
        PaceCard(
            pace = report.pace,
            dayCount = report.month.lengthOfMonth(),
            hasFutureRows = report.hasFutureRows,
            isCurrentMonth = state.month == state.currentMonth,
            modifier = stale,
        )
    }
    item(key = "buckets") {
        BucketList(
            buckets = report.buckets,
            categoriesById = state.categoriesById,
            hasShares = report.expense > 0,
            isExpanded = state.isBucketListExpanded,
            onToggle = { onIntent(OverviewIntent.ToggleBuckets) },
            onBucketClick = { onIntent(OverviewIntent.BucketClicked(it)) },
            modifier = stale,
        )
    }
    if (report.merchants.isNotEmpty()) {
        item(key = "merchants") {
            MerchantList(report.merchants, { onIntent(OverviewIntent.MerchantClicked(it)) }, stale)
        }
    }
}

// A null [report] draws zeros: nothing recorded yet, or a month still loading, so the card has no month and never
// slides a figure that did not change.
@Composable
private fun HeroCard(
    state: OverviewState,
    report: MonthReport?,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Refunds above spending read as their own words, never as a plain expense.
    val isRefund = report != null && report.expense < 0
    val netWorth = state.netWorth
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
        footer =
            if (netWorth == NetWorthCardUi.Hidden) {
                null
            } else {
                { NetWorthFooter(netWorth, onClick = { onIntent(OverviewIntent.NetWorthClicked) }) }
            },
    )
}

// Two equal buttons side by side while each label fits on one line; stacked full width when either does not,
// so a large font never breaks a word. Side by side they share the height of the taller one.
@Composable
private fun ActionButtons(
    onAddTransaction: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = FinoteTheme.spacing.md
    Layout(
        content = {
            FinoteButton(
                text = stringResource(R.string.overview_add_expense),
                onClick = { onAddTransaction(TransactionType.EXPENSE) },
                leadingIcon = R.drawable.ic_add,
            )
            FinoteButton(
                text = stringResource(R.string.overview_transfer),
                onClick = { onAddTransaction(TransactionType.TRANSFER) },
                style = FinoteButtonStyle.Secondary,
                leadingIcon = R.drawable.ic_swap_horiz,
            )
        },
        modifier = modifier,
    ) { buttons, constraints ->
        val gapPx = gap.roundToPx()
        val full = constraints.maxWidth
        val half = (full - gapPx) / 2
        if (buttons.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }) {
            val height = buttons.maxOf { it.minIntrinsicHeight(half) }
            val placeables = buttons.map { it.measure(Constraints.fixed(half, height)) }
            layout(full, height) {
                placeables[0].place(0, 0)
                placeables[1].place(half + gapPx, 0)
            }
        } else {
            val placeables = buttons.map { it.measure(Constraints.fixedWidth(full)) }
            layout(full, placeables.sumOf { it.height } + gapPx) {
                placeables[0].place(0, 0)
                placeables[1].place(0, placeables[0].height + gapPx)
            }
        }
    }
}
