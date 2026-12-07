package io.github.toanhp123.finote.ui.overview

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.BalanceHeroCard
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.NoBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.BucketList
import io.github.toanhp123.finote.ui.overview.component.MerchantList
import io.github.toanhp123.finote.ui.overview.component.NetWorthCard
import io.github.toanhp123.finote.ui.overview.component.PaceCard
import java.time.YearMonth

private const val SKELETON_ROWS = 3
private const val CARD_SKELETON_HEIGHTS = 2

@Composable
fun OverviewRoute(
    viewModel: OverviewViewModel,
    onOpenReport: (YearMonth, ReportFilter) -> Unit,
    onOpenNetWorth: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is OverviewEffect.OpenReport -> onOpenReport(effect.month, effect.filter)
            OverviewEffect.OpenNetWorth -> onOpenNetWorth()
        }
    }
    // The month can change while the app is away; the ViewModel reads its clock again on each resume.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(OverviewIntent.Resumed)
        onPauseOrDispose {}
    }
    OverviewScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier, contentPadding = contentPadding)
}

/** [contentPadding] keeps the last block clear of the nav bar. */
@Composable
fun OverviewScreen(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val motion = FinoteTheme.motion
    val collapse = rememberFinoteTitleCollapse()
    // On the root, so every body under AnimatedContent (scrolling column, lazy list) collapses the title.
    Column(modifier = modifier.fillMaxSize().nestedScroll(collapse.connection)) {
        FinoteLargeTopBar(title = stringResource(R.string.tab_overview), collapse = collapse)
        AnimatedContent(
            targetState = bodyOf(state),
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                // A plain fade: the bodies differ in height, and a size animation would clip them as they swap.
                (
                    fadeIn(tween(motion.pageFadeInMillis, delayMillis = motion.pageFadeOutMillis)) togetherWith
                        fadeOut(tween(motion.pageFadeOutMillis))
                ) using null
            },
            label = "overviewBody",
        ) { body ->
            when (body) {
                // Unknown yet: an empty body, not a guessed layout that a fresh install would swap away.
                Body.Unknown -> {
                    NoBodyScroll(collapse)
                    Box(Modifier.fillMaxSize())
                }

                Body.Empty -> {
                    EmptyBody(state.netWorth, onIntent, contentPadding, collapse)
                }

                Body.Report -> {
                    ReportBlocks(state, onIntent, contentPadding, collapse)
                }
            }
        }
    }
}

private enum class Body { Unknown, Empty, Report }

// An error before the first answer still needs the report body: it holds the Retry button.
private fun bodyOf(state: OverviewState): Body =
    when (state.hasTransactions) {
        null -> if (state.hasError) Body.Report else Body.Unknown
        false -> if (state.isLoading) Body.Report else Body.Empty
        true -> Body.Report
    }

// No row at all: the card shows only once it has a total worth showing, never as a skeleton.
@Composable
private fun EmptyBody(
    netWorth: NetWorthCardUi,
    onIntent: (OverviewIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
) {
    val scrollState = rememberScrollState()
    TrackBodyScroll(collapse, scrollState)
    Column(
        modifier = Modifier.verticalScroll(scrollState).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        if (netWorth is NetWorthCardUi.Shown) {
            NetWorthCard(
                total = netWorth.total,
                change = netWorth.change,
                onClick = { onIntent(OverviewIntent.NetWorthClicked) },
                modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
            )
        }
        FinoteEmptyState(R.drawable.ic_receipt_long, stringResource(R.string.transactions_empty))
    }
}

// The card scrolls away; the month header sticks. It stays while loading and on an error: the month is known, and
// another month retries.
@Composable
private fun ReportBlocks(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
) {
    val sidePadding = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    val report = state.report
    val listState = rememberLazyListState()
    TrackBodyScroll(collapse, listState)
    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        netWorthItem(state.netWorth, onIntent, sidePadding)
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
        when {
            state.isLoading -> {
                item(key = "loading") { LoadingBlocks() }
            }

            report == null -> {
                item(key = "error") {
                    FinoteEmptyState(
                        iconRes = R.drawable.ic_receipt_long,
                        title = stringResource(R.string.transactions_error),
                        action = {
                            FinoteButton(
                                text = stringResource(R.string.action_retry),
                                onClick = { onIntent(OverviewIntent.RetryClicked) },
                            )
                        },
                    )
                }
            }

            else -> {
                reportItems(report, state, onIntent, sidePadding)
            }
        }
    }
}

private fun LazyListScope.netWorthItem(
    netWorth: NetWorthCardUi,
    onIntent: (OverviewIntent) -> Unit,
    sidePadding: Modifier,
) {
    if (netWorth == NetWorthCardUi.Loading) {
        item(key = "netWorth") {
            FinoteSkeleton(
                sidePadding.fillMaxWidth().height(FinoteTheme.sizes.touchTarget * CARD_SKELETON_HEIGHTS),
                FinoteTheme.shapes.lg,
            )
        }
    }
    if (netWorth is NetWorthCardUi.Shown) {
        item(key = "netWorth") {
            NetWorthCard(
                total = netWorth.total,
                change = netWorth.change,
                onClick = { onIntent(OverviewIntent.NetWorthClicked) },
                modifier = sidePadding,
            )
        }
    }
}

private fun LazyListScope.reportItems(
    report: MonthReport,
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    sidePadding: Modifier,
) {
    item(key = "hero") {
        // Refunds above spending read as their own words, never as a plain expense.
        val isRefund = report.expense < 0
        BalanceHeroCard(
            label = stringResource(if (isRefund) R.string.overview_spent_refund else R.string.overview_spent),
            amount = if (isRefund) Math.negateExact(report.expense) else report.expense,
            income = report.income,
            net = report.net,
            modifier = sidePadding,
        )
    }
    item(key = "pace") {
        PaceCard(
            pace = report.pace,
            dayCount = report.month.lengthOfMonth(),
            hasFutureRows = report.hasFutureRows,
            isCurrentMonth = state.month == state.currentMonth,
            modifier = sidePadding,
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
            modifier = sidePadding,
        )
    }
    if (report.merchants.isNotEmpty()) {
        item(key = "merchants") {
            MerchantList(report.merchants, { onIntent(OverviewIntent.MerchantClicked(it)) }, sidePadding)
        }
    }
}

@Composable
private fun LoadingBlocks() {
    Column(
        modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.chartHeight))
        repeat(SKELETON_ROWS) { FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget)) }
    }
}
