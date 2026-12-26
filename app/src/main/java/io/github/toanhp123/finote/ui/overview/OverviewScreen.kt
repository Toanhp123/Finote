package io.github.toanhp123.finote.ui.overview

import androidx.compose.animation.animateContentSize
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteFab
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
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
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.rememberLoadFailedSnackbar
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.AccountsBlock
import io.github.toanhp123.finote.ui.overview.component.AttentionBlock
import io.github.toanhp123.finote.ui.overview.component.DuesSheet
import io.github.toanhp123.finote.ui.overview.component.HERO_ITEM_TAG
import io.github.toanhp123.finote.ui.overview.component.HeroSkeleton
import io.github.toanhp123.finote.ui.overview.component.OverviewHero
import io.github.toanhp123.finote.ui.overview.component.RecentBlock
import io.github.toanhp123.finote.ui.overview.logic.OverviewContent
import io.github.toanhp123.finote.ui.overview.logic.accountTiles
import io.github.toanhp123.finote.ui.overview.logic.attentionRowsOf
import io.github.toanhp123.finote.ui.overview.logic.contentOf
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
    onOpenTransaction: (String) -> Unit,
    rowActions: TransactionRowActions,
    onOpenTransactionsTab: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenAccount: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val showLoadFailed =
        rememberLoadFailedSnackbar(snackbarState, viewModel.isFailureStanding) {
            viewModel.onIntent(OverviewIntent.RetryClicked)
        }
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

            is OverviewEffect.OpenTransaction -> {
                onOpenTransaction(effect.id)
            }

            OverviewEffect.OpenTransactionsTab -> {
                onOpenTransactionsTab()
            }

            OverviewEffect.OpenRecurring -> {
                onOpenRecurring()
            }

            is OverviewEffect.OpenAccount -> {
                onOpenAccount(effect.id)
            }

            OverviewEffect.OpenAccounts -> {
                onOpenAccounts()
            }

            OverviewEffect.LoadFailed -> {
                showLoadFailed()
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
 * "turn on capture", because with the listener off a fresh install has nothing to wait for; with rows it is one of the
 * attention rows. The account cards and the net worth row close the list. The floating "add expense" button is always
 * there; the list ends above it, whatever its height at the font scale.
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
                actions = { AmountsEye(state.isAmountsHidden, onIntent) },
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
        DuesSheet(
            dues = state.hero?.dues,
            isVisible = state.isDuesOpen,
            today = state.today,
            onRecurring = { onIntent(OverviewIntent.RecurringClicked) },
            onDismiss = { onIntent(OverviewIntent.DuesDismissed) },
        )
    }
}

// The icon shows the state, the description says what a tap does.
@Composable
private fun AmountsEye(
    isHidden: Boolean,
    onIntent: (OverviewIntent) -> Unit,
) {
    FinoteIconButton(
        iconRes = if (isHidden) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
        contentDescription = stringResource(if (isHidden) R.string.amounts_show_cd else R.string.amounts_hide_cd),
        onClick = { onIntent(OverviewIntent.AmountsToggled) },
    )
}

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
    val side = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        when (contentOf(state)) {
            OverviewContent.Retry -> {
                retryItem(onIntent)
            }

            OverviewContent.Loading -> {
                loadingItems(state, onIntent, side)
            }

            OverviewContent.Empty -> {
                emptyItems(state, onIntent, side, isListenerOff, onOpenSetup)
            }

            OverviewContent.Report -> {
                reportItems(state, onIntent, side, rowActions, isListenerOff, onOpenSetup)
            }
        }
    }
}

private fun LazyListScope.retryItem(onIntent: (OverviewIntent) -> Unit) {
    item(key = "error") { FinoteErrorState(onRetry = { onIntent(OverviewIntent.RetryClicked) }) }
}

// The hero is the item the other states draw, without the hero a failed report may have left, so it is a skeleton in
// every loading state. The rows under it take the side margin the cards draw (`side`).
private fun LazyListScope.loadingItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
) {
    heroItem(state.copy(hero = null), onIntent, side)
    item(key = "loading") {
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg), rows = SKELETON_ROWS)
    }
}

// A report or a hero that has not answered yet is a skeleton; the pair is never drawn half. One box holds both, so it
// keeps its size across the swap and a card shorter than its skeleton closes the gap in motion, not in a jump.
private fun LazyListScope.heroItem(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    modifier: Modifier,
) {
    item(key = "hero") {
        // After the margin, so the clip of the size animation sits on the card's own edge.
        Box(modifier.testTag(HERO_ITEM_TAG).animateContentSize(FinoteTheme.motion.standardSize)) {
            if (state.hero == null) HeroSkeleton(state) else OverviewHero(state, onIntent)
        }
    }
}

// No row at all: the card sits at zero, and the one add action is the floating button the text names. No icon: the
// card is above it, and on a short phone the floating button must not cover the turn-on action.
private fun LazyListScope.emptyItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
) {
    heroItem(state, onIntent, side)
    attentionItem(state, onIntent, side, isListenerOff, onOpenSetup)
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
    accountsItem(state, onIntent, side)
}

private fun LazyListScope.attentionItem(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
) {
    val rows = attentionRowsOf(state, isListenerOff)
    if (rows.isEmpty()) return
    item(key = "attention") {
        AttentionBlock(
            rows = rows,
            onCategoryClick = { onIntent(OverviewIntent.BucketClicked(ReportFilter.ByCategory(it))) },
            onUncategorizedClick = { onIntent(OverviewIntent.BucketClicked(ReportFilter.Uncategorized)) },
            onCaptureClick = onOpenSetup,
            onRecurringClick = { onIntent(OverviewIntent.RecurringClicked) },
            modifier = side,
        )
    }
}

private fun LazyListScope.reportItems(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
    rowActions: TransactionRowActions,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
) {
    heroItem(state, onIntent, side)
    attentionItem(state, onIntent, side, isListenerOff, onOpenSetup)
    // Rows are named by their accounts: without the account list (not read, or failed) the block is hidden.
    val accounts = state.accounts
    if (state.recent.isNotEmpty() && accounts != null) {
        item(key = "recent") {
            RecentBlock(
                recent = state.recent,
                accounts = accounts,
                categoriesById = state.categoriesById,
                onRowClick = { onIntent(OverviewIntent.RecentClicked(it)) },
                rowActions = rowActions,
                onViewAll = { onIntent(OverviewIntent.RecentViewAllClicked) },
                modifier = side,
            )
        }
    }
    accountsItem(state, onIntent, side)
}

// The cards need the account list, read and not failed, and the bank names, so no card flashes a package name. The
// net worth row follows net worth alone.
private fun LazyListScope.accountsItem(
    state: OverviewState,
    onIntent: (OverviewIntent) -> Unit,
    side: Modifier,
) {
    val names = state.bankNames
    val tiles = if (names == null) emptyList() else accountTiles(state.accounts.orEmpty(), names, state.today)
    if (tiles.isEmpty() && state.netWorth == NetWorthCardUi.Hidden) return
    item(key = "accounts") { AccountsBlock(tiles, state.netWorth, onIntent, side) }
}
