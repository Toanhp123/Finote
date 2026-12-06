package io.github.toanhp123.finote.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteSearchField
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeleton
import io.github.toanhp123.finote.ui.common.component.finance.DayHeader
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.search.component.AccountPickerSheet
import io.github.toanhp123.finote.ui.search.component.CategoryPickerSheet
import io.github.toanhp123.finote.ui.search.component.SearchFilterChips
import io.github.toanhp123.finote.ui.search.component.SearchTotalLine
import io.github.toanhp123.finote.ui.search.component.TagPickerSheet
import io.github.toanhp123.finote.ui.search.component.TimePickerSheet
import io.github.toanhp123.finote.ui.search.logic.isOpenableFromSearch
import io.github.toanhp123.finote.ui.transactions.logic.fallbackIcon
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import io.github.toanhp123.finote.ui.transactions.logic.moneyKindOf
import io.github.toanhp123.finote.ui.transactions.logic.rowSubtitle

private const val SKELETON_ROWS = 6

@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    onOpenEditor: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is SearchEffect.OpenEditor -> {
                onOpenEditor(effect.id)
            }
        }
    }
    SearchScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onClose,
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/** [contentPadding] keeps the last row clear of the system bar. The field takes focus when the screen opens. */
@Composable
fun SearchScreen(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        modifier = modifier.fillMaxSize().imePadding(),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
    ) {
        FinoteTopBar(title = stringResource(R.string.search_title), onBack = onBack)
        FinoteSearchField(
            value = state.filter.text,
            onValueChange = { onIntent(SearchIntent.TextChanged(it)) },
            placeholder = stringResource(R.string.search_title),
            modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
            focusRequester = focusRequester,
        )
        SearchFilterChips(state, onIntent)
        SearchBody(state, onIntent, contentPadding)
    }
    SearchPickers(state, onIntent)
}

@Composable
private fun SearchBody(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val result = state.result
    when {
        state.hasError -> {
            FinoteEmptyState(R.drawable.ic_receipt_long, stringResource(R.string.transactions_error))
        }

        // Nothing typed, or only punctuation, and no chip: the screen explains itself instead of listing everything.
        state.filter.isEmpty -> {
            FinoteEmptyState(R.drawable.ic_search, stringResource(R.string.search_empty_hint))
        }

        state.isLoading -> {
            LoadingRows()
        }

        result == null || result.days.isEmpty() -> {
            FinoteEmptyState(R.drawable.ic_search, stringResource(R.string.search_no_results))
        }

        else -> {
            SearchTotalLine(result.totals)
            ResultList(state, result, onIntent, contentPadding)
        }
    }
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
private fun ResultList(
    state: SearchState,
    result: SearchResult,
    onIntent: (SearchIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val resources = LocalResources.current
    val accountNames =
        remember(state.accounts, resources) {
            state.accounts.associate { it.id to resources.displayName(it.name, it.nameKey) }
        }
    val categoriesById = remember(state.categories) { state.categories.associateBy { it.id } }
    val sectionTop = FinoteTheme.spacing.xl - FinoteTheme.spacing.md
    LazyColumn(
        contentPadding = PaddingValues(bottom = FinoteTheme.spacing.sm + contentPadding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.md),
    ) {
        result.days.forEachIndexed { index, day ->
            item(key = "day-${day.date}") {
                // The column gap is `md`; a header after a day's rows gets `xl` in all (section tier).
                val sectionGap = if (index == 0) Modifier else Modifier.padding(top = sectionTop)
                DayHeader(day, state.today, showNet = false, modifier = sectionGap)
            }
            items(day.transactions, key = { it.id }) { transaction ->
                SearchRow(
                    transaction = transaction,
                    state = state,
                    accountNames = accountNames,
                    category = transaction.categoryId?.let(categoriesById::get),
                    onClick =
                        if (transaction.isOpenableFromSearch(state.openableAccountIds)) {
                            { onIntent(SearchIntent.RowClicked(transaction.id)) }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun SearchRow(
    transaction: Transaction,
    state: SearchState,
    accountNames: Map<String, String>,
    category: Category?,
    onClick: (() -> Unit)?,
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
                excludedLabel = stringResource(R.string.transactions_not_in_reports),
            ),
        amount = transaction.amount,
        kind = moneyKindOf(transaction),
        iconRes = category?.let { iconRes(it.icon) } ?: transaction.type.fallbackIcon(),
        colorArgb = category?.color ?: FinoteTheme.scheme.onSurfaceVariant.toArgb(),
        modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
        // Like the list: a transfer seen from its destination account carries no fee.
        fee = if (accountId == null || accountId == transaction.accountId) transaction.feeAmount else 0,
        isMuted = transaction.isExcludedFromAnalytics,
        onClick = onClick,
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
