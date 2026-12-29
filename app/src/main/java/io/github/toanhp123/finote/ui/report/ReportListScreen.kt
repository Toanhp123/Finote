package io.github.toanhp123.finote.ui.report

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.report.model.categoryIdOrNull
import io.github.toanhp123.finote.domain.report.model.isIncome
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.DayHeader
import io.github.toanhp123.finote.ui.common.component.finance.MoneyText
import io.github.toanhp123.finote.ui.common.component.finance.MonthAmountBlock
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRowActions
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.formatMonthYear
import io.github.toanhp123.finote.ui.common.format.isMonthsShown
import io.github.toanhp123.finote.ui.common.format.moneyOf
import io.github.toanhp123.finote.ui.common.format.todayMarkerOf
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.report.component.CategoryBudgetBar
import io.github.toanhp123.finote.ui.report.component.CategoryPartList
import io.github.toanhp123.finote.ui.transactions.component.TransactionListRow
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun ReportListRoute(
    viewModel: ReportListViewModel,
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
            is ReportListEffect.OpenDetail -> {
                onOpenDetail(effect.id)
            }

            ReportListEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(ReportListIntent.RetryClicked)
                }
            }
        }
    }
    // A rebuild cancels the snackbar above; the ViewModel restarts a load that ended on a kept-data failure.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(ReportListIntent.Resumed)
        onPauseOrDispose {}
    }
    ReportListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        onBack = onClose,
        modifier = modifier,
        contentPadding = contentPadding,
        rowActions = rowActions,
    )
}

@Composable
fun ReportListScreen(
    state: ReportListState,
    onIntent: (ReportListIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    rowActions: TransactionRowActions = TransactionRowActions(),
) {
    // A category page keeps its blocks in a month without rows.
    val isContent = !state.isLoading && !state.hasError && (state.rows.isNotEmpty() || state.category != null)
    // A new state per content body, so a later list does not open at the scroll of an earlier one.
    val listState = key(isContent) { rememberLazyListState() }
    Column(modifier = modifier.fillMaxSize()) {
        FinoteTopBar(
            title = state.title(),
            onBack = onBack,
            isDividerShown = isContent && listState.canScrollBackward,
        )
        // In the list the summary is its first item, so it scrolls away with the rows at a large font.
        if (!isContent) {
            Summary(state, Modifier.padding(top = contentPadding.calculateTopPadding()))
        }
        when {
            state.isLoading -> {
                FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg))
            }

            state.hasError -> {
                FinoteErrorState(onRetry = { onIntent(ReportListIntent.RetryClicked) })
            }

            isContent -> {
                RowList(state, onIntent, contentPadding, listState = listState, rowActions = rowActions)
            }

            else -> {
                EmptyRows()
            }
        }
    }
}

@Composable
private fun ReportListState.title(): String =
    when (val shown = filter) {
        is ReportFilter.ByCategory, is ReportFilter.IncomeByCategory -> {
            // A name the state holds stays through a reload failure. With none yet (loading, or a first load that
            // failed) the title is blank: the uncategorized fallback would read as a wrong title.
            categoriesById[shown.categoryIdOrNull]?.let { displayName(it.name, it.nameKey) }
                ?: if (isLoading || hasError) "" else stringResource(R.string.transactions_uncategorized)
        }

        ReportFilter.Uncategorized, ReportFilter.UncategorizedIncome -> {
            stringResource(R.string.transactions_uncategorized)
        }

        ReportFilter.TransferFees -> {
            stringResource(R.string.overview_bucket_fees)
        }

        is ReportFilter.ByMerchant -> {
            shown.name
        }

        ReportFilter.AllSpending -> {
            stringResource(R.string.overview_spent)
        }
    }

@Composable
private fun EmptyRows() = FinoteEmptyState(R.drawable.ic_receipt_long, stringResource(R.string.report_list_empty))

// Income reads as income. Every other amount is spending, where a refund reads as money back.
private fun amountOf(
    amount: Long,
    filter: ReportFilter,
): Pair<Long, MoneyKind> = if (filter.isIncome && amount > 0) amount to MoneyKind.Income else moneyOf(amount)

/**
 * The month under the title, and the total that equals the number tapped on Overview or Reports. They stack, so at a
 * large font neither squeezes the other.
 */
@Composable
private fun Summary(
    state: ReportListState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = FinoteTheme.spacing.lg, end = FinoteTheme.spacing.lg, bottom = FinoteTheme.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xs),
    ) {
        Text(
            text = formatMonthYear(state.month, LocalConfiguration.current.locales[0]),
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.body,
        )
        if (!state.isLoading && !state.hasError) {
            val (amount, kind) = amountOf(state.total, state.filter)
            MoneyText(
                amount = amount,
                kind = kind,
                style = FinoteTheme.typography.amountMedium,
                shrinkToFit = true,
            )
        }
    }
}

@Composable
private fun RowList(
    state: ReportListState,
    onIntent: (ReportListIntent) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
    rowActions: TransactionRowActions,
) {
    val resources = LocalResources.current
    val accountNames =
        remember(state.accountsById, resources) {
            state.accountsById.mapValues { resources.displayName(it.value.name, it.value.nameKey) }
        }
    // The list does not space its items: a day after the first gets `xl` above its header, as in `transactionDays`.
    LazyColumn(state = listState, contentPadding = contentPadding) {
        item(key = "summary") { Summary(state) }
        categoryItems(state, onIntent)
        // Only a category page reaches the list without rows: its blocks stay above the empty text.
        if (state.rows.isEmpty()) item(key = "empty") { EmptyRows() }
        state.days.forEachIndexed { index, day ->
            item(key = "day-${day.date}") {
                val spacing = FinoteTheme.spacing
                Column(
                    modifier = Modifier.animateItem().padding(top = if (index == 0) spacing.none else spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    DayHeader(day.date, state.today, net = null)
                    FinoteCard(Modifier.padding(horizontal = spacing.lg), contentPadding = spacing.none) {
                        FinoteRowList(day.rows, key = { it.transaction.id }) { row ->
                            ReportRowItem(
                                row = row,
                                state = state,
                                accountNames = accountNames,
                                onClick = { onIntent(ReportListIntent.RowClicked(row.transaction.id)) },
                                onLongClick =
                                    remember(rowActions, row.transaction, state.openableAccountIds) {
                                        rowActions.longClickOf(row.transaction, state.openableAccountIds)
                                    },
                                // A report shows a transfer by its fee: a swipe would delete the whole transfer.
                                onSwipe =
                                    remember(rowActions, row.transaction, state.openableAccountIds) {
                                        rowActions.swipeOf(row.transaction, state.openableAccountIds)
                                    }.takeIf { row.transaction.type != TransactionType.TRANSFER },
                            )
                        }
                    }
                }
            }
        }
    }
}

// The blocks of a category page, each with the gap to what follows. A block with nothing to say adds no item.
private fun LazyListScope.categoryItems(
    state: ReportListState,
    onIntent: (ReportListIntent) -> Unit,
) {
    val blocks = state.category ?: return
    val categoryId = state.filter.categoryIdOrNull ?: return
    blocks.budget?.let { status ->
        item(key = "budget") {
            val marker = todayMarkerOf(state.today, isCurrentMonth = state.month == YearMonth.from(state.today))
            CategoryBudgetBar(status, marker, Modifier.blockPadding())
        }
    }
    if (isMonthsShown(blocks.months)) {
        item(key = "months") {
            MonthAmountBlock(
                title = stringResource(R.string.category_months),
                chartDescription = stringResource(R.string.category_months_cd),
                months = blocks.months,
                viewedMonth = state.month,
                selectedMonth = state.selectedMonth,
                isIncome = false,
                onSelect = { onIntent(ReportListIntent.ColumnSelected(it)) },
                modifier = Modifier.blockPadding(),
            )
        }
    }
    if (blocks.parts.isNotEmpty()) {
        item(key = "parts") {
            CategoryPartList(blocks.parts, categoryId, state.categoriesById, Modifier.blockPadding())
        }
    }
}

@Composable
private fun Modifier.blockPadding() =
    padding(start = FinoteTheme.spacing.lg, end = FinoteTheme.spacing.lg, bottom = FinoteTheme.spacing.xl)

// The amount is the row's share (the fee in a fee list), so the fee line stays off: it would show twice.
@Composable
private fun ReportRowItem(
    row: ReportRow,
    state: ReportListState,
    accountNames: Map<String, String>,
    onClick: () -> Unit,
    onLongClick: ((MenuSource) -> Unit)?,
    onSwipe: ((RowSwipe) -> Unit)?,
) {
    val transaction = row.transaction
    val category = transaction.categoryId?.let(state.categoriesById::get)
    val (amount, kind) = amountOf(row.amount, state.filter)
    TransactionListRow(
        transaction = transaction,
        category = category,
        accountNames = accountNames,
        onClick = onClick,
        onLongClick = onLongClick,
        onSwipe = onSwipe,
        amount = amount,
        kind = kind,
        fee = 0,
    )
}
