package io.github.toanhp123.finote.ui.transactions.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.TransactionListIntent
import io.github.toanhp123.finote.ui.transactions.TransactionListState
import kotlinx.coroutines.flow.first

/** One chip at a time: All, an account, or the reimbursements awaiting repayment, which always comes last. */
@Composable
fun TransactionFilterChips(
    state: TransactionListState,
    onIntent: (TransactionListIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    ScrollToSelectedChipEffect(state, listState)
    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
    ) {
        item(key = "all") {
            FinoteChip(
                text = stringResource(R.string.transactions_all),
                selected = state.selectedAccountId == null && !state.isPendingOnly,
                onClick = { onIntent(TransactionListIntent.SelectAccount(null)) },
            )
        }
        items(state.accounts, key = { it.id }) { account ->
            FinoteChip(
                text = displayName(account.name, account.nameKey),
                selected = state.selectedAccountId == account.id,
                onClick = { onIntent(TransactionListIntent.SelectAccount(account.id)) },
            )
        }
        item(key = "pending") {
            FinoteChip(
                text = stringResource(R.string.reimbursement_pending),
                selected = state.isPendingOnly,
                onClick = { onIntent(TransactionListIntent.SelectPending) },
            )
        }
    }
}

// Only a new choice or new account ids scroll: a new balance must not undo a scroll by hand. The last handled pair is
// saved, because the chips leave with the tab, or with the list on a short window, and come back.
@Composable
private fun ScrollToSelectedChipEffect(
    state: TransactionListState,
    listState: LazyListState,
) {
    val ids = state.accounts.map { it.id }
    // All is 0, an account is its position + 1, pending comes last.
    val selected = if (state.isPendingOnly) ids.size + 1 else ids.indexOf(state.selectedAccountId) + 1
    val choice = listOf(selected.toString()) + ids
    var handled by rememberSaveable { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(choice) {
        if (choice == handled) return@LaunchedEffect
        // The effect runs before new chips are laid out.
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it == ids.size + 2 }
        // Stored before the scroll: a finger that stops it must not make it run again.
        handled = choice
        if (!listState.isFullyVisible(selected)) listState.animateScrollToItem(selected)
    }
}

private fun LazyListState.isFullyVisible(index: Int) =
    with(layoutInfo) {
        visibleItemsInfo.any {
            it.index == index && it.offset >= 0 && it.offset + it.size <= viewportEndOffset - afterContentPadding
        }
    }
