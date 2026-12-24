package io.github.toanhp123.finote.ui.settings.trash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.service.trashDaysLeft
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteButtonStyle
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.finance.DayHeader
import io.github.toanhp123.finote.ui.common.component.finance.DayHeaderSpacer
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.component.TrashDetailSheet
import io.github.toanhp123.finote.ui.settings.trash.component.TrashRestoreDialog
import io.github.toanhp123.finote.ui.settings.trash.component.TrashRow
import io.github.toanhp123.finote.ui.settings.trash.component.TrashRowMenu
import io.github.toanhp123.finote.ui.settings.trash.logic.TrashDay
import io.github.toanhp123.finote.ui.settings.trash.logic.restoredMessage
import kotlinx.coroutines.launch
import java.time.ZoneId

/** A day of many rows is several cards, so a lazy list composes only the ones on screen. */
private const val ROWS_PER_CARD = 20

/** From this font scale the title and "Select all" do not share one bar. */
private const val STACK_FONT_SCALE = 1.5f

@Composable
fun TrashRoute(
    viewModel: TrashViewModel,
    snackbarState: FinoteSnackbarState,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val overflow = stringResource(R.string.trash_overflow)
    val failed = stringResource(R.string.category_snack_failed)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is TrashEffect.Restored -> {
                scope.launch { snackbarState.show(resources.restoredMessage(effect.result)) }
            }

            TrashEffect.RestoreRefused -> {
                scope.launch { snackbarState.show(overflow) }
            }

            TrashEffect.RestoreFailed -> {
                scope.launch { snackbarState.show(failed) }
            }

            TrashEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(TrashIntent.RetryClicked)
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(TrashIntent.Resumed)
        onPauseOrDispose {}
    }
    TrashScreen(state, viewModel::onIntent, onClose, modifier, contentPadding)
}

@Composable
fun TrashScreen(
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val isContent = !state.isLoading && !state.hasError && state.trash.items.isNotEmpty()
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val listState = key(isContent) { rememberLazyListState() }
    // Not saved: a rotation closes the menu, as in the transaction lists.
    var menu by remember { mutableStateOf<TrashMenuRequest?>(null) }
    // Back leaves the select mode first. An open sheet or dialog is composed later, so it goes before this.
    BackHandler(enabled = state.selected != null) { onIntent(TrashIntent.SelectionClosed) }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TrashTopBar(
                selectedCount = state.selected?.size,
                canSelect = isContent,
                isDividerShown = isContent && listState.canScrollBackward,
                onIntent = onIntent,
                onBack = onBack,
            )
            when {
                state.isLoading -> {
                    Loading(contentPadding)
                }

                state.hasError -> {
                    FinoteErrorState(onRetry = { onIntent(TrashIntent.RetryClicked) })
                }

                // Its own branch, not an item of the list: the list gives no height to center in.
                state.trash.items.isEmpty() -> {
                    FinoteEmptyState(
                        iconRes = R.drawable.ic_delete,
                        title = stringResource(R.string.trash_empty),
                        message = stringResource(R.string.trash_note),
                        modifier = Modifier.padding(contentPadding),
                    )
                }

                else -> {
                    TrashList(state, onIntent, { menu = it }, listState, contentPadding, Modifier.weight(1f))
                    state.selected?.let { RestoreFooter(it.size, state.isRestoring, onIntent, contentPadding) }
                }
            }
        }
        TrashRowMenu(menu, onIntent, onDismiss = { menu = null })
        TrashDetailSheet(state, onIntent)
        TrashRestoreDialog(state.warnings, state.accountsById, onIntent)
    }
}

@Composable
private fun TrashTopBar(
    selectedCount: Int?,
    canSelect: Boolean,
    isDividerShown: Boolean,
    onIntent: (TrashIntent) -> Unit,
    onBack: () -> Unit,
) {
    if (selectedCount == null) {
        FinoteTopBar(
            title = stringResource(R.string.trash_title),
            onBack = onBack,
            isDividerShown = isDividerShown,
            actions = {
                if (canSelect) {
                    FinoteButton(
                        text = stringResource(R.string.trash_select),
                        onClick = { onIntent(TrashIntent.SelectClicked) },
                        style = FinoteButtonStyle.Ghost,
                    )
                }
            },
        )
        return
    }
    val isStacked = LocalDensity.current.fontScale >= STACK_FONT_SCALE
    Column {
        FinoteTopBar(
            title = pluralStringResource(R.plurals.trash_selected, selectedCount, selectedCount),
            isDividerShown = isDividerShown,
            actions = {
                if (!isStacked) SelectAllButton(onIntent)
                FinoteIconButton(
                    iconRes = R.drawable.ic_close,
                    contentDescription = stringResource(R.string.trash_close),
                    onClick = { onIntent(TrashIntent.SelectionClosed) },
                )
            },
        )
        if (isStacked) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = FinoteTheme.spacing.xs),
                horizontalArrangement = Arrangement.End,
            ) {
                SelectAllButton(onIntent)
            }
        }
    }
}

@Composable
private fun SelectAllButton(onIntent: (TrashIntent) -> Unit) {
    FinoteButton(
        text = stringResource(R.string.trash_select_all),
        onClick = { onIntent(TrashIntent.SelectAllClicked) },
        style = FinoteButtonStyle.Ghost,
    )
}

@Composable
private fun Note() {
    Text(
        text = stringResource(R.string.trash_note),
        modifier = Modifier.padding(horizontal = FinoteTheme.spacing.lg),
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.caption,
    )
}

// The note needs no storage; under it the blocks land where the first day's card will.
@Composable
private fun Loading(contentPadding: PaddingValues) {
    val spacing = FinoteTheme.spacing
    Column(Modifier.padding(top = contentPadding.calculateTopPadding())) {
        Note()
        DayHeaderSpacer(hasNet = false, modifier = Modifier.padding(top = spacing.xl))
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = spacing.lg))
    }
}

@Composable
private fun TrashList(
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    onOpenMenu: (TrashMenuRequest) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding =
            PaddingValues(
                top = contentPadding.calculateTopPadding(),
                // With the footer under it, the footer clears the system bar instead.
                bottom = if (state.selected == null) contentPadding.calculateBottomPadding() else spacing.xs,
            ),
    ) {
        item(key = "note") { Note() }
        state.days.forEach { day -> trashDay(day, state, onIntent, onOpenMenu) }
    }
}

/** A [DayHeader] and the day's rows, one card per [ROWS_PER_CARD] rows, with the gaps of `transactionDays`. */
private fun LazyListScope.trashDay(
    day: TrashDay,
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    onOpenMenu: (TrashMenuRequest) -> Unit,
) {
    item(key = "day-${day.date}") {
        DayHeader(
            date = day.date,
            today = state.today,
            net = null,
            modifier = Modifier.animateItem().padding(top = FinoteTheme.spacing.xl),
        )
    }
    day.items.chunked(ROWS_PER_CARD).forEachIndexed { index, rows ->
        item(key = "day-${day.date}-$index") {
            val spacing = FinoteTheme.spacing
            FinoteCard(
                modifier =
                    Modifier
                        .animateItem()
                        .fillMaxWidth()
                        .padding(start = spacing.lg, top = spacing.md, end = spacing.lg)
                        .animateContentSize(FinoteTheme.motion.standardSize),
                contentPadding = spacing.none,
            ) {
                // By key, so the menu stays on its item when a row above leaves.
                FinoteRowList(rows, key = { it.key }) { ItemRow(it, state, onIntent, onOpenMenu) }
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: TrashItem,
    state: TrashState,
    onIntent: (TrashIntent) -> Unit,
    onOpenMenu: (TrashMenuRequest) -> Unit,
) {
    TrashRow(
        item = item,
        accountsById = state.accountsById,
        categoriesById = state.categoriesById,
        daysLeft = trashDaysLeft(item.deletedAt, state.trash.startedAt, state.today, ZoneId.systemDefault()),
        isChecked = state.selected?.contains(item.key),
        onClick = { onIntent(TrashIntent.RowClicked(item.key)) },
        onLongClick = { source -> onOpenMenu(TrashMenuRequest(item.key, source)) },
    )
}

@Composable
private fun RestoreFooter(
    count: Int,
    isRestoring: Boolean,
    onIntent: (TrashIntent) -> Unit,
    contentPadding: PaddingValues,
) {
    val spacing = FinoteTheme.spacing
    // The footer of `FinoteForm`: `lg - xs` above and `lg` under. The list padding already holds `sm` of that `lg`.
    FinoteButton(
        text = stringResource(R.string.trash_restore_count, count),
        onClick = { onIntent(TrashIntent.RestoreClicked) },
        modifier =
            Modifier
                .padding(bottom = contentPadding.calculateBottomPadding())
                .padding(start = spacing.lg, top = spacing.lg - spacing.xs, end = spacing.lg, bottom = spacing.sm)
                .fillMaxWidth(),
        enabled = count > 0 && !isRestoring,
    )
}
