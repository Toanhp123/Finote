package io.github.toanhp123.finote.ui.transactions

import androidx.annotation.StringRes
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.finance.transactionDays
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.rememberNotificationListenerEnabled
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.component.BalanceDriftBanner
import io.github.toanhp123.finote.ui.transactions.component.DeleteAdjustmentDialog
import io.github.toanhp123.finote.ui.transactions.component.FailedInboxBanner
import io.github.toanhp123.finote.ui.transactions.component.ListenerOffBanner
import io.github.toanhp123.finote.ui.transactions.component.ReconcileSheet
import io.github.toanhp123.finote.ui.transactions.component.SearchEntry
import io.github.toanhp123.finote.ui.transactions.component.TransactionFilterChips
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.isOpenable
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle
import kotlinx.coroutines.launch

private const val SKELETON_ROWS = 6

@Composable
fun TransactionListRoute(
    viewModel: TransactionListViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenSetup: () -> Unit,
    onOpenEditor: (String) -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSearch: () -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val deleteError = stringResource(R.string.transactions_delete_error)
    val reconcileError = stringResource(R.string.reconcile_error)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is TransactionListEffect.OpenEditor -> {
                onOpenEditor(effect.id)
            }

            TransactionListEffect.OpenInbox -> {
                onOpenInbox()
            }

            TransactionListEffect.DeleteFailed -> {
                scope.launch { snackbarState.show(deleteError) }
            }

            TransactionListEffect.ReconcileFailed -> {
                scope.launch { snackbarState.show(reconcileError) }
            }
        }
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
) {
    val collapse = rememberFinoteTitleCollapse()
    // The dialog is drawn after the body in the same Box, so an inline overlay (preview mode) covers the top bar.
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().nestedScroll(collapse.connection)) {
            FinoteLargeTopBar(
                title = stringResource(R.string.tab_transactions),
                collapse = collapse,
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
                isListenerOff = isListenerOff,
                onAddTransaction = onAddTransaction,
                onOpenSetup = onOpenSetup,
                onOpenSearch = onOpenSearch,
            )
        }
        DeleteAdjustmentDialog(isVisible = state.deletingId != null, onIntent = onIntent)
        ReconcileSheet(
            account = state.reconcilingAccountId?.let(state.accountsById::get),
            onSubmit = { onIntent(TransactionListIntent.ReconcileSubmitted(it)) },
            onDismiss = { onIntent(TransactionListIntent.ReconcileDismissed) },
        )
    }
}

// One list, so the search entry, the banners and the chips scroll away with the rows and the title can collapse.
// The chips stay while loading and on an error: picking another account retries.
@Composable
private fun TransactionList(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    isListenerOff: Boolean,
    onAddTransaction: (TransactionType) -> Unit,
    onOpenSetup: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val resources = LocalResources.current
    val listState = rememberLazyListState()
    TrackBodyScroll(collapse, listState)
    val accountNames =
        remember(state.accountsById, resources) {
            state.accountsById.mapValues { resources.displayName(it.value.name, it.value.nameKey) }
        }
    // A row on an archived or ignored account stays read-only.
    val openableAccountIds = remember(state.accounts) { state.accounts.mapTo(mutableSetOf()) { it.id } }
    val side = Modifier.padding(horizontal = FinoteTheme.spacing.lg, vertical = FinoteTheme.spacing.sm)
    LazyColumn(state = listState, contentPadding = contentPadding) {
        headerItems(state, onIntent, side, isListenerOff, onOpenSetup, onOpenSearch)
        bodyItems(state, onIntent, onAddTransaction, accountNames, openableAccountIds)
    }
}

private fun LazyListScope.headerItems(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    side: Modifier,
    isListenerOff: Boolean,
    onOpenSetup: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    item(key = "search") { SearchEntry(onClick = onOpenSearch, modifier = side) }
    if (isListenerOff) item(key = "listener-off") { ListenerOffBanner(onClick = onOpenSetup, modifier = side) }
    if (state.inboxBannerCount > 0) {
        item(key = "inbox") {
            FailedInboxBanner(
                count = state.inboxBannerCount,
                onReview = { onIntent(TransactionListIntent.InboxBannerClicked) },
                onClose = { onIntent(TransactionListIntent.InboxBannerClosed) },
                modifier = side,
            )
        }
    }
    // No item without a banner: an empty one would still take its place in the list.
    if (state.shownDrifts().isNotEmpty()) item(key = "drift") { DriftBanners(state, onIntent, side) }
    item(key = "chips") {
        TransactionFilterChips(state, onIntent, Modifier.padding(vertical = FinoteTheme.spacing.sm))
    }
}

private fun LazyListScope.bodyItems(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    onAddTransaction: (TransactionType) -> Unit,
    accountNames: Map<String, String>,
    openableAccountIds: Set<String>,
) {
    when {
        state.isLoading -> {
            item(key = "loading") { LoadingRows() }
        }

        state.hasError -> {
            item(key = "error") { ErrorItem(onIntent) }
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
                    onClick =
                        if (transaction.isOpenable(openableAccountIds)) {
                            { onIntent(TransactionListIntent.RowClicked(transaction.id)) }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun ErrorItem(onIntent: (TransactionListIntent) -> Unit) {
    FinoteEmptyState(
        iconRes = R.drawable.ic_receipt_long,
        title = stringResource(R.string.transactions_error),
        action = {
            FinoteButton(
                text = stringResource(R.string.action_retry),
                onClick = { onIntent(TransactionListIntent.RetryClicked) },
            )
        },
    )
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

@Composable
private fun DriftBanners(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    // One banner for the first drift; the rest only count, so many drifting accounts do not push the list away.
    val shown = state.shownDrifts()
    val drift = shown.firstOrNull() ?: return
    val account = state.accountsById.getValue(drift.accountId)
    BalanceDriftBanner(
        accountName = resources.displayName(account.name, account.nameKey),
        onReconcile = { onIntent(TransactionListIntent.ReconcileClicked(drift.accountId)) },
        modifier = modifier,
        otherCount = shown.size - 1,
    )
}

// A drift on a gone account has no name to show.
private fun TransactionListState.shownDrifts() = drifts.filter { it.accountId in accountsById }

@StringRes
private fun TransactionListState.emptyTitle(): Int =
    when {
        isPendingOnly -> R.string.transactions_empty_pending
        selectedAccountId == null -> R.string.transactions_empty
        else -> R.string.transactions_empty_account
    }

@Composable
private fun LoadingRows() {
    Column(
        modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        repeat(SKELETON_ROWS) { FinoteSkeleton(Modifier.fillMaxWidth().height(FinoteTheme.sizes.touchTarget)) }
    }
}

@Composable
private fun TransactionItem(
    transaction: Transaction,
    category: Category?,
    accountNames: Map<String, String>,
    isAutoPaired: Boolean,
    selectedAccountId: String?,
    onClick: (() -> Unit)?,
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
    )
}
