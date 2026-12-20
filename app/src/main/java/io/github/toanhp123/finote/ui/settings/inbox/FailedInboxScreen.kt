package io.github.toanhp123.finote.ui.settings.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.inbox.component.AdKeywordSheet
import io.github.toanhp123.finote.ui.settings.inbox.component.HiddenSection
import io.github.toanhp123.finote.ui.settings.inbox.component.InboxItemRow
import kotlinx.coroutines.launch

/** [onOpenBooking] gets the item id; the host decides what opens. The ad sheet and its Undo live here. */
@Composable
fun FailedInboxRoute(
    viewModel: FailedInboxViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenBooking: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val handled = stringResource(R.string.inbox_snack_handled)
    val failed = stringResource(R.string.inbox_snack_failed)
    val adLearned = stringResource(R.string.inbox_snack_ad_learned)
    val undo = stringResource(R.string.inbox_snack_undo)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is FailedInboxEffect.OpenBooking -> {
                onOpenBooking(effect.itemId)
            }

            is FailedInboxEffect.ShowAdLearned -> {
                scope.launch {
                    if (snackbarState.show(adLearned, undo)) {
                        viewModel.onIntent(FailedInboxIntent.AdUndoClicked(effect.keywordId))
                    }
                }
            }

            FailedInboxEffect.ShowAlreadyHandled -> {
                scope.launch { snackbarState.show(handled) }
            }

            FailedInboxEffect.ShowActionFailed -> {
                scope.launch { snackbarState.show(failed) }
            }

            FailedInboxEffect.Close -> {
                onClose()
            }

            FailedInboxEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(FailedInboxIntent.RetryClicked)
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(FailedInboxIntent.Resumed)
        onPauseOrDispose {}
    }
    FailedInboxScreen(state, viewModel::onIntent, modifier, contentPadding)
}

@Composable
fun FailedInboxScreen(
    state: FailedInboxState,
    onIntent: (FailedInboxIntent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val isContent = !state.isLoading && !state.hasError && state.items.isNotEmpty()
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val listState = key(isContent) { rememberLazyListState() }
    Column(modifier = modifier.fillMaxSize()) {
        FinoteTopBar(
            title = stringResource(R.string.settings_inbox_title),
            onBack = { onIntent(FailedInboxIntent.BackClicked) },
            isDividerShown = isContent && listState.canScrollBackward,
        )
        when {
            state.isLoading -> {
                val side = FinoteTheme.spacing.lg
                FinoteSkeletonList(
                    PaddingValues(start = side, top = contentPadding.calculateTopPadding(), end = side),
                    itemHeight = itemCardHeight(),
                )
            }

            state.hasError -> {
                FinoteErrorState(onRetry = { onIntent(FailedInboxIntent.RetryClicked) })
            }

            state.items.isEmpty() -> {
                FinoteEmptyState(
                    iconRes = R.drawable.ic_inbox,
                    title = stringResource(R.string.inbox_empty_title),
                    message = stringResource(R.string.inbox_empty_message),
                )
            }

            else -> {
                InboxList(state, onIntent, contentPadding, listState = listState)
            }
        }
    }
    AdKeywordSheet(state.adSheet, onIntent)
}

/**
 * The height of an inbox card with one line of title, from the parts it stacks: its top padding, the bank line, the
 * title and the time (`xs` apart), and the button row (`sm` below). A Ghost button's target is the card's bottom edge,
 * so there is no bottom padding. The text lines follow the font scale, so the skeleton does not jump at a large font.
 */
@Composable
private fun itemCardHeight(): Dp {
    val spacing = FinoteTheme.spacing
    val typography = FinoteTheme.typography
    val lines =
        with(LocalDensity.current) {
            typography.caption.lineHeight.toDp() * 2 + typography.rowTitle.lineHeight.toDp()
        }
    return spacing.md + lines + spacing.xs * 2 + spacing.sm + FinoteTheme.sizes.touchTarget
}

@Composable
private fun InboxList(
    state: FailedInboxState,
    onIntent: (FailedInboxIntent) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState,
) {
    val spacing = FinoteTheme.spacing
    val shown = state.shown
    val hidden = state.hidden
    // The list spaces nothing itself: the gap above a card (`md`) or under the hidden header (`sm`, D3: a section
    // heading and its card) is the item's own top padding, so the two tiers do not add up.
    LazyColumn(state = listState, contentPadding = contentPadding) {
        itemsIndexed(shown, key = { _, item -> item.id }) { index, item ->
            ItemRow(item, state, onIntent, Modifier.padding(top = if (index == 0) spacing.none else spacing.md))
        }
        if (hidden.isNotEmpty()) {
            item(key = HIDDEN_HEADER_KEY) {
                HiddenSection(
                    count = hidden.size,
                    isExpanded = state.isHiddenExpanded,
                    onToggle = { onIntent(FailedInboxIntent.HiddenToggled) },
                    modifier = Modifier.padding(top = if (shown.isEmpty()) spacing.none else spacing.md),
                )
            }
            if (state.isHiddenExpanded) {
                itemsIndexed(hidden, key = { _, item -> item.id }) { index, item ->
                    val top = if (index == 0) spacing.sm else spacing.md
                    ItemRow(item, state, onIntent, Modifier.animateItem().padding(top = top))
                }
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: FailedInboxItem,
    state: FailedInboxState,
    onIntent: (FailedInboxIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    InboxItemRow(
        item = item,
        bankName = state.bankNames[item.packageName] ?: item.packageName,
        modifier = modifier.padding(horizontal = FinoteTheme.spacing.lg),
        onBook = { onIntent(FailedInboxIntent.ItemClicked(item.id)) },
        onDismiss = { onIntent(FailedInboxIntent.DismissClicked(item.id)) },
        onAd = { onIntent(FailedInboxIntent.AdClicked(item.id)) },
        onRestore = { onIntent(FailedInboxIntent.RestoreClicked(item.id)) },
    )
}

private const val HIDDEN_HEADER_KEY = "hidden-header"
