package io.github.toanhp123.finote.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteSearchField
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.DayHeaderSpacer
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.finance.transactionDays
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.search.component.AccountPickerSheet
import io.github.toanhp123.finote.ui.search.component.CategoryPickerSheet
import io.github.toanhp123.finote.ui.search.component.SearchFilterChips
import io.github.toanhp123.finote.ui.search.component.SearchTotalLine
import io.github.toanhp123.finote.ui.search.component.TagPickerSheet
import io.github.toanhp123.finote.ui.search.component.TimePickerSheet
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle
import kotlinx.coroutines.launch

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenDetail: (String) -> Unit,
    rowActions: TransactionRowActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is SearchEffect.OpenDetail -> {
                onOpenDetail(effect.id)
            }

            SearchEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(SearchIntent.RetryClicked)
                }
            }
        }
    }
    // A sheet over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(SearchIntent.Resumed)
        onPauseOrDispose {}
    }
    SearchScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onClose,
        modifier = modifier,
        contentPadding = contentPadding,
        rowActions = rowActions,
    )
}

/** [contentPadding] is the pushed-list padding of the result list. The field takes focus when the screen opens. */
@Composable
fun SearchScreen(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    rowActions: TransactionRowActions = TransactionRowActions(),
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val spacing = FinoteTheme.spacing
    val isContent =
        !state.hasError && !state.filter.isEmpty && !state.isLoading && state.result?.days?.isNotEmpty() == true
    // A new state per content body, so a later list does not open at the scroll of an earlier one.
    val listState = key(isContent) { rememberLazyListState() }
    Column(modifier = modifier.fillMaxSize().imePadding()) {
        FinoteTopBar(
            title = stringResource(R.string.search_title),
            onBack = onBack,
            isDividerShown = isContent && listState.canScrollBackward,
            pinned = {
                // D3: `sm` under the title row, `md` between the field and the chips; the chips are a top control, so
                // the first content sits `xl` under them.
                FinoteSearchField(
                    value = state.filter.text,
                    onValueChange = { onIntent(SearchIntent.TextChanged(it)) },
                    placeholder = stringResource(R.string.search_title),
                    modifier = Modifier.padding(start = spacing.lg, top = spacing.sm, end = spacing.lg),
                    focusRequester = focusRequester,
                )
                SearchFilterChips(state, onIntent, Modifier.padding(top = spacing.md, bottom = spacing.xl))
                // D3: the total line to the first day header is `sm`; the header adds no padding of its own.
                state.result?.takeIf { isContent }?.let {
                    SearchTotalLine(it.totals, Modifier.padding(bottom = spacing.sm))
                }
            },
        )
        SearchBody(state, onIntent, contentPadding, listState = listState, rowActions = rowActions)
    }
    SearchPickers(state, onIntent)
}

@Composable
private fun SearchBody(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
    rowActions: TransactionRowActions,
) {
    val result = state.result
    when {
        state.hasError -> {
            FinoteErrorState(onRetry = { onIntent(SearchIntent.RetryClicked) })
        }

        // Nothing typed, or only punctuation, and no chip: the screen explains itself instead of listing everything.
        state.filter.isEmpty -> {
            FinoteEmptyState(R.drawable.ic_search, stringResource(R.string.search_empty_hint))
        }

        state.isLoading -> {
            // The day cards draw the side margin `lg` themselves, so the skeleton rows take it too. The spacer holds
            // the first day header's place.
            DayHeaderSpacer(hasNet = false)
            FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg))
        }

        result == null || result.days.isEmpty() -> {
            FinoteEmptyState(R.drawable.ic_search, stringResource(R.string.search_no_results))
        }

        else -> {
            ResultList(state, result, onIntent, contentPadding, listState = listState, rowActions = rowActions)
        }
    }
}

@Composable
private fun ResultList(
    state: SearchState,
    result: SearchResult,
    onIntent: (SearchIntent) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
    rowActions: TransactionRowActions,
) {
    val resources = LocalResources.current
    val accountNames =
        remember(state.accounts, resources) {
            state.accounts.associate { it.id to resources.displayName(it.name, it.nameKey) }
        }
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }
    LazyColumn(state = listState, contentPadding = contentPadding) {
        transactionDays(result.days, state.today, showNet = false) { transaction ->
            SearchRow(
                transaction = transaction,
                state = state,
                accountNames = accountNames,
                category = transaction.categoryId?.let(categoriesById::get),
                onClick = { onIntent(SearchIntent.RowClicked(transaction.id)) },
                onLongClick =
                    remember(rowActions, transaction, state.openableAccountIds) {
                        rowActions.longClickOf(transaction, state.openableAccountIds)
                    },
                onSwipe =
                    remember(rowActions, transaction, state.openableAccountIds) {
                        rowActions.swipeOf(transaction, state.openableAccountIds)
                    },
            )
        }
    }
}

@Composable
private fun SearchRow(
    transaction: Transaction,
    state: SearchState,
    accountNames: Map<String, String>,
    category: Category?,
    onClick: () -> Unit,
    onLongClick: ((MenuSource) -> Unit)?,
    onSwipe: ((RowSwipe) -> Unit)?,
) {
    val title = category?.let { displayName(it.name, it.nameKey) } ?: stringResource(transaction.type.fallbackTitle())
    val accountId = state.filter.accountId
    TransactionRow(
        title = title,
        subtitle =
            rowSubtitle(
                transaction,
                accountNames::get,
                stringResource(R.string.transactions_deleted_account),
                pendingLabel = stringResource(R.string.reimbursement_pending),
                settledLabel = stringResource(R.string.reimbursement_settled),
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
        // Like the list: a transfer seen from its destination account carries no fee.
        fee = if (accountId == null || accountId == transaction.accountId) transaction.feeAmount else 0,
        isMuted = transaction.isExcludedFromAnalytics,
        onClick = onClick,
        onLongClick = onLongClick,
        onSwipe = onSwipe,
    )
}

/** The four sheets. Only the one named by [SearchState.picker] is visible. */
@Composable
private fun SearchPickers(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
) {
    val filter = state.filter
    val onDismiss = { onIntent(SearchIntent.PickerDismissed) }
    val onClear = { onIntent(SearchIntent.PickerCleared) }
    TimePickerSheet(
        isVisible = state.picker == SearchPicker.TIME,
        selected = filter.time,
        onPick = { onIntent(SearchIntent.TimePicked(it)) },
        onClear = onClear,
        onDismiss = onDismiss,
    )
    AccountPickerSheet(
        isVisible = state.picker == SearchPicker.ACCOUNT,
        accounts = state.accounts.filter(Account::isUsable),
        selectedId = filter.accountId,
        onPick = { onIntent(SearchIntent.AccountPicked(it)) },
        onClear = onClear,
        onDismiss = onDismiss,
    )
    CategoryPickerSheet(
        isVisible = state.picker == SearchPicker.CATEGORY,
        categories = state.categories,
        selectedId = filter.categoryId,
        onPick = { onIntent(SearchIntent.CategoryPicked(it)) },
        onClear = onClear,
        onDismiss = onDismiss,
    )
    TagPickerSheet(
        isVisible = state.picker == SearchPicker.TAG,
        tags = state.tags,
        selectedIds = filter.tagIds,
        onToggle = { onIntent(SearchIntent.TagToggled(it)) },
        onClear = onClear,
        onDismiss = onDismiss,
    )
}
