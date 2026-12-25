package io.github.toanhp123.finote.ui.budget

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.budget.component.BudgetRowMenu
import io.github.toanhp123.finote.ui.budget.component.BudgetTotalCard
import io.github.toanhp123.finote.ui.budgetedit.component.DeleteBudgetDialog
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.control.MonthSwitcher
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteEmptyState
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.display.NotificationOffBanner
import io.github.toanhp123.finote.ui.common.component.finance.BudgetRow
import io.github.toanhp123.finote.ui.common.component.finance.CategoryIcon
import io.github.toanhp123.finote.ui.common.component.layout.FinoteLargeTopBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.layout.TrackBodyScroll
import io.github.toanhp123.finote.ui.common.component.layout.rememberFinoteTitleCollapse
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.format.iconRes
import io.github.toanhp123.finote.ui.common.format.todayMarkerOf
import io.github.toanhp123.finote.ui.common.notification.areBudgetAlertsEnabled
import io.github.toanhp123.finote.ui.common.notification.rememberEnableNotifications
import io.github.toanhp123.finote.ui.common.rememberLastNonNull
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.common.theme.STALE_ALPHA
import io.github.toanhp123.finote.ui.navigation.EditBudget
import io.github.toanhp123.finote.ui.navigation.ReportList
import kotlinx.coroutines.launch

private const val SKELETON_ROWS = 3

@Composable
fun BudgetRoute(
    viewModel: BudgetViewModel,
    snackbarState: FinoteSnackbarState,
    onOpenReport: (ReportList) -> Unit,
    onOpenEditor: (EditBudget) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    val deleteError = stringResource(R.string.budget_error_failed)
    var isAlertsEnabled by remember { mutableStateOf(areBudgetAlertsEnabled(context)) }
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is BudgetEffect.OpenReport -> {
                onOpenReport(effect.key)
            }

            is BudgetEffect.OpenEditor -> {
                onOpenEditor(effect.key)
            }

            BudgetEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) viewModel.onIntent(BudgetIntent.RetryClicked)
                }
            }

            BudgetEffect.DeleteFailed -> {
                scope.launch { snackbarState.show(deleteError) }
            }
        }
    }
    // Resume retries a load that failed; the user can flip the alert setting while the app is away.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(BudgetIntent.Resumed)
        isAlertsEnabled = areBudgetAlertsEnabled(context)
        onPauseOrDispose {}
    }
    val enableAlerts = rememberEnableNotifications { isAlertsEnabled = areBudgetAlertsEnabled(context) }
    BudgetScreen(
        state = state,
        onIntent = viewModel::onIntent,
        isBannerShown = !isAlertsEnabled && (state.total != null || state.rows.isNotEmpty()),
        onEnableAlerts = enableAlerts,
        modifier = modifier,
        contentPadding = contentPadding,
    )
    val deleting = state.rows.find { it.status.budget.id == state.deletingId }?.category
    DeleteBudgetDialog(
        isVisible = state.deletingId != null,
        onConfirm = { viewModel.onIntent(BudgetIntent.DeleteConfirmed) },
        onDismiss = { viewModel.onIntent(BudgetIntent.DeleteDismissed) },
        // Kept while the dialog closes.
        name = rememberLastNonNull(deleting)?.let { displayName(it.name, it.nameKey) },
    )
}

/** [contentPadding] keeps the last row clear of the nav bar. [isBannerShown] shows the alerts-off banner. */
@Composable
fun BudgetScreen(
    state: BudgetState,
    onIntent: (BudgetIntent) -> Unit,
    modifier: Modifier = Modifier,
    isBannerShown: Boolean = false,
    onEnableAlerts: () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(),
) {
    val collapse = rememberFinoteTitleCollapse()
    val listState = rememberLazyListState()
    var menu by remember { mutableStateOf<BudgetMenuRequest?>(null) }
    Column(modifier = modifier.fillMaxSize().nestedScroll(collapse.connection)) {
        FinoteLargeTopBar(
            title = stringResource(R.string.tab_budget),
            collapse = collapse,
            isDividerShown = listState.canScrollBackward,
            pinned = {
                MonthSwitcher(
                    month = state.month,
                    isNextEnabled = state.month < state.currentMonth,
                    onPrevious = { onIntent(BudgetIntent.PreviousMonth) },
                    onNext = { onIntent(BudgetIntent.NextMonth) },
                )
            },
            actions = {
                if (state.isAddEnabled) {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_add,
                        contentDescription = stringResource(R.string.budget_add),
                        onClick = { onIntent(BudgetIntent.AddClicked) },
                    )
                }
            },
        )
        BudgetList(
            state = state,
            onIntent = onIntent,
            onOpenMenu = { menu = it },
            isBannerShown = isBannerShown,
            onEnableAlerts = onEnableAlerts,
            contentPadding = contentPadding,
            collapse = collapse,
            listState = listState,
        )
    }
    BudgetRowMenu(menu, onIntent, onDismiss = { menu = null })
}

private enum class Content { Loading, Retry, Empty, Cards }

// While a month loads, the old content stays (dimmed); a skeleton shows only when there is nothing to keep (D5): on
// the first load and after an error. An empty month that answered is something to keep.
private fun contentOf(
    state: BudgetState,
    hasAnswer: Boolean,
): Content {
    val isEmpty = state.total == null && state.rows.isEmpty()
    return when {
        state.isLoading && isEmpty && !hasAnswer -> Content.Loading
        state.hasError && !state.isLoading -> Content.Retry
        isEmpty -> Content.Empty
        else -> Content.Cards
    }
}

// The month switcher is pinned in the top bar, not in this list, so it stays while loading and on an error: the month
// is known, and another month retries.
@Composable
private fun BudgetList(
    state: BudgetState,
    onIntent: (BudgetIntent) -> Unit,
    onOpenMenu: (BudgetMenuRequest) -> Unit,
    isBannerShown: Boolean,
    onEnableAlerts: () -> Unit,
    contentPadding: PaddingValues,
    collapse: FinoteTitleCollapse,
    listState: LazyListState,
) {
    TrackBodyScroll(collapse, listState)
    // True once a month settled without an error; an error clears it, so a retry shows the skeleton again.
    var hasAnswer by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading, state.hasError) { if (!state.isLoading) hasAnswer = !state.hasError }
    val staleAlpha =
        animateFloatAsState(
            targetValue = if (state.isLoading) STALE_ALPHA else 1f,
            animationSpec = FinoteTheme.motion.standard,
            label = "stale",
        )
    val side = Modifier.padding(horizontal = FinoteTheme.spacing.lg)
    LazyColumn(
        state = listState,
        // The switcher keeps `sm` of the `xl` under it inside the top bar, above its divider.
        contentPadding =
            PaddingValues(
                top = FinoteTheme.spacing.xl - FinoteTheme.spacing.sm,
                bottom = contentPadding.calculateBottomPadding(),
            ),
        // D3: items are sections (`xl`); a heading or hint sits with its card inside one item (`sm`).
        verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.xl),
    ) {
        if (isBannerShown) {
            item(key = "banner") {
                NotificationOffBanner(stringResource(R.string.budget_alerts_off), onEnableAlerts, side)
            }
        }
        when (contentOf(state, hasAnswer)) {
            Content.Loading -> {
                loadingItems()
            }

            Content.Retry -> {
                retryItem(onIntent)
            }

            Content.Empty -> {
                emptyItem(state, onIntent)
            }

            Content.Cards -> {
                cardItems(state, onIntent, onOpenMenu, side, side.graphicsLayer { alpha = staleAlpha.value })
            }
        }
    }
}

private fun LazyListScope.retryItem(onIntent: (BudgetIntent) -> Unit) {
    item(key = "error") { FinoteErrorState(onRetry = { onIntent(BudgetIntent.RetryClicked) }) }
}

private fun LazyListScope.emptyItem(
    state: BudgetState,
    onIntent: (BudgetIntent) -> Unit,
) {
    item(key = "empty") {
        FinoteEmptyState(
            iconRes = R.drawable.ic_pie_chart,
            title = stringResource(R.string.budget_empty),
            action =
                if (state.isAddEnabled) {
                    {
                        FinoteButton(
                            text = stringResource(R.string.budget_add),
                            onClick = { onIntent(BudgetIntent.AddClicked) },
                            leadingIcon = R.drawable.ic_add,
                        )
                    }
                } else {
                    null
                },
        )
    }
}

// The cards draw the side margin `lg` themselves, so the skeleton rows take it too.
private fun LazyListScope.loadingItems() {
    item(key = "loading") {
        FinoteSkeletonList(contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg), rows = SKELETON_ROWS)
    }
}

// [stale] carries the dimming of a month that is still loading; the section header is not dimmed.
private fun LazyListScope.cardItems(
    state: BudgetState,
    onIntent: (BudgetIntent) -> Unit,
    onOpenMenu: (BudgetMenuRequest) -> Unit,
    side: Modifier,
    stale: Modifier,
) {
    state.total?.let { total ->
        item(key = "total") {
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                BudgetTotalCard(
                    status = total,
                    dues = state.dues,
                    today = state.today,
                    isCurrentMonth = state.isLive,
                    onClick = { onIntent(BudgetIntent.TotalClicked) },
                    modifier = stale,
                    onEdit = editOf(state, onIntent, total.budget.id),
                )
                // No category rows: only the total card has a tick, so the hint stands alone under it.
                if (state.rows.isEmpty() && state.isCurrentMonth) MarkerHint(side)
            }
        }
    }
    if (state.rows.isNotEmpty()) {
        item(key = "rows") {
            val marker = todayMarkerOf(state.today, state.isLive)
            Column(verticalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm)) {
                SectionHeader(isMarkerHintShown = state.isCurrentMonth, modifier = side)
                FinoteCard(modifier = stale.fillMaxWidth(), contentPadding = FinoteTheme.spacing.none) {
                    FinoteRowList(items = state.rows, hasLeading = true, key = { it.status.budget.id }) { row ->
                        val category = row.category
                        val budgetId = row.status.budget.id
                        BudgetRow(
                            status = row.status,
                            title = displayName(category.name, category.nameKey),
                            onClick = { onIntent(BudgetIntent.RowClicked(category.id)) },
                            leading = {
                                CategoryIcon(
                                    iconRes = iconRes(category.icon),
                                    colorArgb = category.color,
                                    contentDescription = null,
                                )
                            },
                            marker = marker,
                            onLongClick =
                                if (state.isLive) ({ onOpenMenu(BudgetMenuRequest(budgetId, it)) }) else null,
                            onEdit = editOf(state, onIntent, budgetId),
                            onDelete =
                                if (state.isLive) ({ onIntent(BudgetIntent.DeleteClicked(budgetId)) }) else null,
                        )
                    }
                }
            }
        }
    }
}

// The cards of the month on screen: while another month loads, the old cards (of another month) stay, dimmed, and a
// past month is read-only, so only a loaded current month has edit, delete and today's tick.
private val BudgetState.isLive get() = isCurrentMonth && !isLoading

private fun editOf(
    state: BudgetState,
    onIntent: (BudgetIntent) -> Unit,
    budgetId: String,
): (() -> Unit)? = if (state.isLive) ({ onIntent(BudgetIntent.EditClicked(budgetId)) }) else null

@Composable
private fun SectionHeader(
    isMarkerHintShown: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.budget_section_categories),
            modifier = Modifier.weight(1f).semantics { heading() },
            color = FinoteTheme.scheme.onSurfaceVariant,
            style = FinoteTheme.typography.sectionLabel,
        )
        if (isMarkerHintShown) MarkerHint()
    }
}

@Composable
private fun MarkerHint(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.budget_marker_hint),
        modifier = modifier,
        color = FinoteTheme.scheme.onSurfaceVariant,
        style = FinoteTheme.typography.caption,
    )
}
