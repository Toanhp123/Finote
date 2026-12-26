package io.github.toanhp123.finote.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.cashentry.CashEntryRoute
import io.github.toanhp123.finote.ui.cashentry.CashEntryViewModel
import io.github.toanhp123.finote.ui.common.component.layout.FinoteNavBar
import io.github.toanhp123.finote.ui.common.component.layout.FinoteNavItem
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.notification.OpenTabRequest
import io.github.toanhp123.finote.ui.common.theme.FinoteMotion
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.SettingsRoute
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditRoute
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditViewModel
import io.github.toanhp123.finote.ui.settings.capture.NotificationCaptureSettingsRoute
import io.github.toanhp123.finote.ui.settings.categories.CategoriesSettingsRoute
import io.github.toanhp123.finote.ui.settings.categoryedit.CategoryEditRoute
import io.github.toanhp123.finote.ui.settings.categoryedit.CategoryEditViewModel
import io.github.toanhp123.finote.ui.settings.inbox.FailedInboxRoute
import io.github.toanhp123.finote.ui.settings.keywordruleedit.KeywordRuleEditRoute
import io.github.toanhp123.finote.ui.settings.keywordruleedit.KeywordRuleEditViewModel
import io.github.toanhp123.finote.ui.settings.keywordrules.KeywordRulesRoute
import io.github.toanhp123.finote.ui.settings.logs.NotificationLogsRoute
import io.github.toanhp123.finote.ui.setup.SetupRoute
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuIntent
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuRoute
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun FinoteNavHost(
    shouldStartAtSetup: Boolean,
    isToolsEnabled: Boolean,
    openTabRequest: OpenTabRequest?,
    modifier: Modifier = Modifier,
) {
    val start: NavKey = if (shouldStartAtSetup) Setup(isFromOnboarding = true) else Overview
    val backStack = rememberNavBackStack(start)
    val onMenuIntent = hiltViewModel<TransactionMenuViewModel>()::onIntent
    // A question of the menu belongs to the page under it, so an alert that leaves that page closes it.
    OpenTabFromAlertEffect(openTabRequest, backStack) { onMenuIntent(TransactionMenuIntent.ConfirmDismissed) }
    val snackbarState = rememberFinoteSnackbarState()
    val motion = FinoteTheme.motion
    val navBar by hiltViewModel<NavBarViewModel>().state.collectAsStateWithLifecycle()
    // The booking sheet leaves before its message ends, so the message belongs to this scope, not to the entry.
    val scope = rememberCoroutineScope()
    val handled = stringResource(R.string.inbox_snack_handled)
    val menus = rememberTransactionMenuRequests(backStack)
    val rowActions = rememberTransactionRowActions(menus, onMenuIntent)
    val requestedAccount = remember { RequestedAccount() }
    val activityOwner = checkNotNull(LocalViewModelStoreOwner.current) // Reports' picks must outlive its tab entry.
    FinoteScaffold(
        modifier = modifier,
        snackbarState = snackbarState,
        bottomBar = {
            TabBar(
                selected = currentTab(backStack),
                hasSettingsBadge = navBar.hasSettingsBadge,
                onSelect = { selectTab(backStack, it) },
            )
        },
        isBottomBarVisible = isTabBarVisible(backStack),
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            sceneStrategies = remember { listOf(SheetSceneStrategy()) },
            // A short fade-through replaces the default full-width slide, for tabs and pushed pages alike.
            transitionSpec = { fadeThrough(motion) },
            popTransitionSpec = { fadeThrough(motion) },
            predictivePopTransitionSpec = { fadeThrough(motion) },
            entryProvider =
                entryProvider<NavKey> {
                    // A tab keeps room for the bar and a pushed page does not, each for its whole life.
                    overviewEntry(backStack, snackbarState, padding.bar, rowActions, requestedAccount)
                    overviewPushedEntries(backStack, snackbarState, padding, rowActions)
                    transactionsEntries(backStack, snackbarState, padding, rowActions, requestedAccount)
                    analysisEntry(backStack, snackbarState, padding.bar) { hiltViewModel(activityOwner) }
                    budgetEntry(backStack, snackbarState, padding.bar)
                    settingsEntries(backStack, snackbarState, padding)
                    accountsEntry(backStack, snackbarState, padding.list, requestedAccount)
                    accountEditEntry(backStack, snackbarState, padding.page, scope)
                    categoryEditEntry(backStack, snackbarState, padding.page)
                    keywordRuleEntries(backStack, snackbarState, padding)
                    recurringEntries(backStack, snackbarState, padding, scope)
                    inboxEntry(backStack, snackbarState, padding)
                    if (isToolsEnabled) logsEntry(backStack, snackbarState, padding)
                    editorEntry(backStack)
                    transactionDetailEntry(backStack, menus::open)
                    bookingEntry(backStack) { scope.launch { snackbarState.show(handled) } }
                    setupEntry(backStack, padding.page)
                },
        )
    }
    // One menu for every list and the detail sheet, above all of them.
    TransactionMenuRoute(
        viewModel = hiltViewModel(),
        request = menus.current,
        snackbarState = snackbarState,
        onOpenEditor = { replaceEditor(backStack, it) },
        onCloseDetail = { closeDetail(backStack, it) },
        onSettleDelete = menus::settle,
    )
}

private fun EntryProviderScope<NavKey>.setupEntry(
    backStack: MutableList<NavKey>,
    padding: PaddingValues,
) {
    entry<Setup> { key ->
        SetupRoute(
            viewModel = hiltViewModel(),
            onFinish = { finishSetup(backStack, key) },
            modifier = Modifier.padding(padding),
        )
    }
}

private fun fadeThrough(motion: FinoteMotion): ContentTransform =
    fadeIn(tween(motion.pageFadeInMillis, delayMillis = motion.pageFadeOutMillis)) togetherWith
        fadeOut(tween(motion.pageFadeOutMillis))

/**
 * The cash entry sheets: create, edit and refund mode. They draw in the main window over the page below, which stays
 * visible. A row of the sheet that opens another editor replaces the one on top.
 */
private fun EntryProviderScope<NavKey>.editorEntry(backStack: MutableList<NavKey>) {
    entry<AddTransaction>(metadata = SheetSceneStrategy.sheet()) { key ->
        CashEntryRoute(
            viewModel =
                hiltViewModel<CashEntryViewModel, CashEntryViewModel.Factory>(
                    creationCallback = { it.create(null, null, key.type) },
                ),
            onClose = { closeEditor(backStack, key) },
            onOpenEditor = { replaceEditor(backStack, it) },
        )
    }
    entry<EditTransaction>(metadata = SheetSceneStrategy.sheet()) { key ->
        CashEntryRoute(
            viewModel =
                hiltViewModel<CashEntryViewModel, CashEntryViewModel.Factory>(
                    creationCallback = { it.create(key.id, shouldStartOnCategory = key.shouldStartOnCategory) },
                ),
            onClose = { closeEditor(backStack, key) },
            onOpenEditor = { replaceEditor(backStack, it) },
        )
    }
    entry<RecordRefund>(metadata = SheetSceneStrategy.sheet()) { key ->
        CashEntryRoute(
            viewModel =
                hiltViewModel<CashEntryViewModel, CashEntryViewModel.Factory>(
                    creationCallback = { it.create(null, null, null, key.originalId) },
                ),
            onClose = { closeEditor(backStack, key) },
            onOpenEditor = { replaceEditor(backStack, it) },
        )
    }
}

/** The booking sheet of a failed inbox item: the cash entry sheet in from-log mode, drawn over the inbox. */
private fun EntryProviderScope<NavKey>.bookingEntry(
    backStack: MutableList<NavKey>,
    onShowStaleNotice: () -> Unit,
) {
    entry<BookInboxItem>(metadata = SheetSceneStrategy.sheet()) { key ->
        CashEntryRoute(
            viewModel =
                hiltViewModel<CashEntryViewModel, CashEntryViewModel.Factory>(
                    creationCallback = { it.create(null, key.itemId) },
                ),
            onClose = { backStack.remove(key) },
            onShowStaleNotice = onShowStaleNotice,
        )
    }
}

@Composable
private fun TabBar(
    selected: NavKey,
    hasSettingsBadge: Boolean,
    onSelect: (NavKey) -> Unit,
) {
    val items =
        TopLevelTabs.map {
            FinoteNavItem(
                it.iconRes(),
                stringResource(it.labelRes()),
                hasBadge =
                    it == Settings && hasSettingsBadge,
            )
        }
    FinoteNavBar(
        items = items,
        selectedIndex = TopLevelTabs.indexOf(selected),
        onSelect = { index -> onSelect(TopLevelTabs[index]) },
    )
}

@DrawableRes
private fun NavKey.iconRes(): Int =
    when (this) {
        Overview -> R.drawable.ic_home
        Transactions -> R.drawable.ic_receipt_long
        Analysis -> R.drawable.ic_bar_chart
        Budget -> R.drawable.ic_pie_chart
        Settings -> R.drawable.ic_settings
        else -> error("not a top-level tab: $this")
    }

@StringRes
private fun NavKey.labelRes(): Int =
    when (this) {
        Overview -> R.string.tab_overview
        Transactions -> R.string.tab_transactions
        Analysis -> R.string.tab_analysis
        Budget -> R.string.tab_budget
        Settings -> R.string.tab_settings
        else -> error("not a top-level tab: $this")
    }
