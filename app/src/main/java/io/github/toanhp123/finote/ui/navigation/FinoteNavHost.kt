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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import io.github.toanhp123.finote.ui.common.theme.FinoteMotion
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.SettingsRoute
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditRoute
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditViewModel
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsRoute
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
import io.github.toanhp123.finote.ui.transactions.TransactionListRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun FinoteNavHost(
    shouldStartAtSetup: Boolean,
    isToolsEnabled: Boolean,
    openTabRequest: Int,
    modifier: Modifier = Modifier,
) {
    val start: NavKey = if (shouldStartAtSetup) Setup(isFromOnboarding = true) else Overview
    val backStack = rememberNavBackStack(start)
    // The activity bumps the counter on a tap on a budget alert; 0 means no request.
    LaunchedEffect(openTabRequest) { if (openTabRequest > 0) openTabFromAlert(backStack) }
    val snackbarState = rememberFinoteSnackbarState()
    val motion = FinoteTheme.motion
    val navBar by hiltViewModel<NavBarViewModel>().state.collectAsStateWithLifecycle()
    // The booking sheet leaves before its message ends, so the message belongs to this scope, not to the entry.
    val scope = rememberCoroutineScope()
    val handled = stringResource(R.string.inbox_snack_handled)
    FinoteScaffold(
        modifier = modifier,
        snackbarState = snackbarState,
        bottomBar =
            if (isTabBarVisible(backStack)) {
                {
                    TabBar(
                        selected = currentTab(backStack),
                        hasSettingsBadge = navBar.hasSettingsBadge,
                        onSelect = { selectTab(backStack, it) },
                    )
                }
            } else {
                null
            },
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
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
                    overviewEntry(backStack, padding)
                    overviewPushedEntries(backStack, padding)
                    entry<Transactions> {
                        TransactionListRoute(
                            viewModel = hiltViewModel(),
                            snackbarState = snackbarState,
                            onOpenSetup = { openSetup(backStack) },
                            onOpenEditor = { id -> openEditor(backStack, id) },
                            onOpenInbox = { openFailedInbox(backStack) },
                            contentPadding = padding,
                        )
                    }
                    budgetEntry(backStack, padding)
                    settingsEntries(backStack, snackbarState, padding)
                    accountEditEntry(backStack, snackbarState, padding, scope)
                    categoryEditEntry(backStack, snackbarState, padding)
                    keywordRuleEntries(backStack, snackbarState, padding)
                    inboxEntry(backStack, snackbarState, padding)
                    if (isToolsEnabled) logsEntry(backStack, snackbarState, padding)
                    editorEntry(backStack)
                    bookingEntry(backStack) { scope.launch { snackbarState.show(handled) } }
                    entry<Setup> { key ->
                        SetupRoute(
                            viewModel = hiltViewModel(),
                            onFinish = { finishSetup(backStack, key) },
                            modifier = Modifier.padding(padding),
                        )
                    }
                },
        )
    }
}

private fun fadeThrough(motion: FinoteMotion): ContentTransform =
    fadeIn(tween(motion.pageFadeInMillis, delayMillis = motion.pageFadeOutMillis)) togetherWith
        fadeOut(tween(motion.pageFadeOutMillis))

/** The edit sheet. It has no inline UI: the sheet opens its own window, so the list below stays visible. */
private fun EntryProviderScope<NavKey>.editorEntry(backStack: MutableList<NavKey>) {
    entry<EditTransaction>(metadata = SheetSceneStrategy.sheet()) { key ->
        CashEntryRoute(
            viewModel =
                hiltViewModel<CashEntryViewModel, CashEntryViewModel.Factory>(
                    creationCallback = { it.create(key.id) },
                ),
            onClose = { closeEditor(backStack, key) },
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
        Budget -> R.drawable.ic_pie_chart
        Settings -> R.drawable.ic_settings
        else -> error("not a top-level tab: $this")
    }

@StringRes
private fun NavKey.labelRes(): Int =
    when (this) {
        Overview -> R.string.tab_overview
        Transactions -> R.string.tab_transactions
        Budget -> R.string.tab_budget
        Settings -> R.string.tab_settings
        else -> error("not a top-level tab: $this")
    }
