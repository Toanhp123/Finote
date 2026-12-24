package io.github.toanhp123.finote.ui.transactions

import androidx.annotation.StringRes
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
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.DayHeaderSpacer
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.finance.transactionDays
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.component.ReconcileSheet
import io.github.toanhp123.finote.ui.transactions.component.SearchEntry
import io.github.toanhp123.finote.ui.transactions.component.TransactionBanners
import io.github.toanhp123.finote.ui.transactions.component.TransactionFilterChips
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle
import kotlinx.coroutines.launch

@Composable
fun TransactionListRoute(
    viewModel: TransactionListViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenSetup: () -> Unit,
    onOpenDetail: (String) -> Unit,
    rowActions: TransactionRowActions,
    onOpenInbox: () -> Unit,
    onOpenSearch: () -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val reconcileError = stringResource(R.string.reconcile_error)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is TransactionListEffect.OpenDetail -> {
                onOpenDetail(effect.id)
            }

            TransactionListEffect.OpenInbox -> {
                onOpenInbox()
            }

            TransactionListEffect.ReconcileFailed -> {
                scope.launch { snackbarState.show(reconcileError) }
            }

            TransactionListEffect.LoadFailed -> {
                scope.launch {
                    val isRetried = snackbarState.show(loadError, retryLabel)
                    if (isRetried) viewModel.onIntent(TransactionListIntent.RetryClicked)
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(TransactionListIntent.Resumed)
        onPauseOrDispose {}
    }
    TransactionListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        modifier = modifier,
        contentPadding = contentPadding,
        isListenerOff = !rememberNotificationListenerEnabled(),
        onAddTransaction = onAddTransaction,
        onOpenSetup = onOpenSetup,
        onOpenSearch = onOpenSearch,
        rowActions = rowActions,
    )
}

/** [contentPadding] keeps the last row clear of the nav bar. [isListenerOff] shows the banner. */
@Composable
fun TransactionListScreen(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    isListenerOff: Boolean = false,
    onAddTransaction: (TransactionType) -> Unit = {},
    onOpenSetup: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    rowActions: TransactionRowActions = TransactionRowActions(),
) {
    val collapse = rememberFinoteTitleCollapse()
    // A new state per filter: the pinned chips work from any scroll position, and another list opens at its top.
    val listState = key(state.selectedAccountId, state.isPendingOnly) { rememberLazyListState() }
    // On a short window the pinned controls could cover the whole list, so there they scroll away with it.
    val isShort = isShortWindow()
    val controls = @Composable { TopControls(state, onIntent, onOpenSearch) }
    // The sheet is drawn after the body in the same Box, so an inline overlay (preview mode) covers the top bar.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().nestedScroll(collapse.connection)) {
            FinoteLargeTopBar(
                title = stringResource(R.string.tab_transactions),
                collapse = collapse,
                isDividerShown = listState.canScrollBackward,
                pinned = { if (!isShort) controls() },
                actions = {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = stringResource(R.string.overview_add_cd),
                        onClick = { onAddTransaction(TransactionType.EXPENSE) },
                    )
                },
            )
            TransactionList(
                state = state,
                onIntent = onIntent,
                contentPadding = contentPadding,
                collapse = collapse,
                listState = listState,
                topControls = { if (isShort) controls() },
                isListenerOff = isListenerOff,
                onAddTransaction = onAddTransaction,
                onOpenSetup = onOpenSetup,
                rowActions = rowActions,
            )
        }
        ReconcileSheet(
            account = state.reconcilingAccountId?.let(state.accountsById::get),
            onSubmit = { onIntent(TransactionListIntent.ReconcileSubmitted(it)) },
            onDismiss = { onIntent(TransactionListIntent.ReconcileDismissed) },
        )
    }
}

// One list, so the banners scroll away with the rows and the title can collapse.
@Composable
private fun TransactionList(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    listState: LazyListState,
    topControls: @Composable () -> Unit,
    isListenerOff: Boolean,
    onAddTransaction: (TransactionType) -> Unit,
    onOpenSetup: () -> Unit,
    rowActions: TransactionRowActions,
) {
    val resources = LocalResources.current
    TrackBodyScroll(collapse, listState)
    val accountNames =
        remember(state.accountsById, resources) {
            state.accountsById.mapValues { resources.displayName(it.value.name, it.value.nameKey) }
        }
    // A row on an archived or ignored account stays read-only: it has no menu and no swipe.
    val openableAccountIds = remember(state.accounts) { state.accounts.mapTo(mutableSetOf()) { it.id } }
    LazyColumn(state = listState, contentPadding = contentPadding) {
        // Always there, as it also holds the top gap: a list at its top stays there when a newer day is added.
        item(key = "top") {
            Column {
                topControls()
                TransactionBanners(state, onIntent, isListenerOff, onOpenSetup)
            }
        }
        bodyItems(state, onIntent, onAddTransaction, accountNames, openableAccountIds, rowActions)
    }
}

@Composable
private fun isShortWindow(): Boolean {
    val height =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    return height < FinoteTheme.sizes.shortWindowHeight
}

@Composable
private fun TopControls(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val spacing = FinoteTheme.spacing
    Column(
        modifier = Modifier.padding(vertical = spacing.sm),
        verticalArrangement = Arrangement.spacedBy(spacing.md),
    ) {
        SearchEntry(onClick = onOpenSearch, modifier = Modifier.padding(horizontal = spacing.lg))
        TransactionFilterChips(state, onIntent)
    }
}

private fun LazyListScope.bodyItems(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    accountNames: Map<String, String>,
    openableAccountIds: Set<String>,
    rowActions: TransactionRowActions,
) {
    when {
        state.isLoading -> {
            item(key = "loading") { LoadingRows(hasNet = !state.isPendingOnly) }
        }

        state.hasError -> {
            item(key = "error") { FinoteErrorState(onRetry = { onIntent(TransactionListIntent.RetryClicked) }) }
        }

        state.days.isEmpty() -> {
            item(key = "empty") { EmptyItem(state, onAddTransaction) }
        }

        else -> {
            transactionDays(state.days, state.today, showNet = !state.isPendingOnly) { transaction ->
                TransactionItem(
                    transaction = transaction,
                    isAutoPaired = transaction.id in state.autoPairedIds,
                    selectedAccountId = state.selectedAccountId,
                    category = transaction.categoryId?.let(state.categoriesById::get),
                    accountNames = accountNames,
                    onClick = { onIntent(TransactionListIntent.RowClicked(transaction.id)) },
                    onLongClick =
                        remember(rowActions, transaction, openableAccountIds) {
                            rowActions.longClickOf(transaction, openableAccountIds)
                        },
                    onSwipe =
                        remember(rowActions, transaction, openableAccountIds) {
                            rowActions.swipeOf(transaction, openableAccountIds)
                        },
                )
            }
        }
    }
}

// A list of rows awaiting repayment is empty by the user's own doing, so it offers nothing to add.
@Composable
private fun EmptyItem(
    state: TransactionListState,
    onAddTransaction: (TransactionType) -> Unit,
) {
    FinoteEmptyState(
        iconRes = R.drawable.ic_receipt_long,
        title = stringResource(state.emptyTitle()),
        action =
            if (state.isPendingOnly) {
                null
            } else {
                {
                    FinoteButton(
                        text = stringResource(R.string.overview_add_expense),
                        onClick = { onAddTransaction(TransactionType.EXPENSE) },
                        leadingIcon = R.drawable.ic_add,
                    )
                }
            },
    )
}

@StringRes
private fun TransactionListState.emptyTitle(): Int =
    when {
        isPendingOnly -> R.string.transactions_empty_pending
        selectedAccountId == null -> R.string.transactions_empty
        else -> R.string.transactions_empty_account
    }

// The day cards draw the side margin `lg` themselves, so the skeleton rows take it too. The spacer holds the first day
// header's place, so the first loaded card lands where the first block was.
@Composable
private fun LoadingRows(hasNet: Boolean) {
    Column {
        DayHeaderSpacer(hasNet)
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg))
    }
}

@Composable
private fun TransactionItem(
    transaction: Transaction,
    category: Category?,
    accountNames: Map<String, String>,
    isAutoPaired: Boolean,
    selectedAccountId: String?,
    onClick: () -> Unit,
    onLongClick: ((MenuSource) -> Unit)?,
    onSwipe: ((RowSwipe) -> Unit)?,
) {
    val deletedLabel = stringResource(R.string.transactions_deleted_account)
    val title = category?.let { displayName(it.name, it.nameKey) } ?: stringResource(transaction.type.fallbackTitle())
    TransactionRow(
        title = title,
        subtitle =
            rowSubtitle(
                transaction,
                accountNames::get,
                deletedLabel,
                pendingLabel = stringResource(R.string.reimbursement_pending),
                settledLabel = stringResource(R.string.reimbursement_settled),
                autoPairedLabel = stringResource(R.string.transactions_auto_paired).takeIf { isAutoPaired },
                refundLabel =
                    stringResource(
                        R.string.refund_label,
                    ).takeIf { transaction.type == TransactionType.REFUND },
                excludedLabel = stringResource(R.string.transactions_not_in_reports),
            ),
        amount = transaction.amount,
        kind = moneyKindOf(transaction),
        iconRes = category?.let { iconRes(it.icon) } ?: transaction.type.fallbackIcon(),
        colorArgb = category?.color ?: FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        // Like the day net: a transfer seen from its destination account carries no fee.
        fee = if (selectedAccountId == null || selectedAccountId == transaction.accountId) transaction.feeAmount else 0,
        isMuted = transaction.isExcludedFromAnalytics,
        onClick = onClick,
        onLongClick = onLongClick,
        onSwipe = onSwipe,
    )
}
