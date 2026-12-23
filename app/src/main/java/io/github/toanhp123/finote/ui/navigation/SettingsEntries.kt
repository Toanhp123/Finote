package io.github.toanhp123.finote.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.toanhp123.finote.ui.common.component.layout.ScaffoldPadding
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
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
import io.github.toanhp123.finote.ui.settings.tags.TagsSettingsRoute
import io.github.toanhp123.finote.ui.settings.trash.TrashRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** The Settings tab and the pages it opens. */
internal fun EntryProviderScope<NavKey>.settingsEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    scaffoldPadding: ScaffoldPadding,
) {
    // The pages pushed on top of the tab never show the bar; each is a list that is the whole page.
    val padding = scaffoldPadding.list
    entry<Settings> {
        SettingsRoute(
            viewModel = hiltViewModel(),
            onOpenCapture = { openNotificationCaptureSettings(backStack) },
            onOpenAccounts = { openPage(backStack, AccountsSettings) },
            onOpenRecurring = { openPage(backStack, RecurringSettings) },
            onOpenCategories = { openPage(backStack, CategoriesSettings) },
            onOpenKeywordRules = { openPage(backStack, KeywordRulesSettings) },
            onOpenTags = { openPage(backStack, TagsSettings) },
            onOpenInbox = { openFailedInbox(backStack) },
            onOpenLogs = { openPage(backStack, NotificationLogs) },
            onOpenTrash = { openPage(backStack, TrashSettings) },
            contentPadding = scaffoldPadding.bar,
        )
    }
    entry<AccountsSettings> {
        AccountsSettingsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenAccount = { key -> openPage(backStack, key) },
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding,
        )
    }
    entry<CategoriesSettings> {
        CategoriesSettingsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenCategory = { key -> openPage(backStack, key) },
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding,
        )
    }
    entry<TagsSettings> {
        TagsSettingsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onClose = { backStack.removeLastOrNull() },
            onOpenSearch = { tagId -> openPage(backStack, Search(tagId)) },
            contentPadding = padding,
        )
    }
    trashEntry(backStack, snackbarState, padding)
    entry<NotificationCaptureSettings> {
        NotificationCaptureSettingsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding,
        )
    }
}

private fun EntryProviderScope<NavKey>.trashEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
) {
    entry<TrashSettings> {
        TrashRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding,
        )
    }
}

/**
 * The account create and edit screen, full screen. The message of a close that the account caused is shown from
 * [scope], the host's, because the entry is gone before the message ends.
 */
internal fun EntryProviderScope<NavKey>.accountEditEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
    scope: CoroutineScope,
) {
    entry<EditAccount> { key ->
        AccountEditRoute(
            viewModel =
                hiltViewModel<AccountEditViewModel, AccountEditViewModel.Factory>(
                    creationCallback = { it.create(key.id, key.mergeTargetId) },
                ),
            snackbarState = snackbarState,
            onClose = { message ->
                backStack.remove(key)
                if (message != null) scope.launch { snackbarState.show(message) }
            },
            contentPadding = padding,
        )
    }
}

/** The category create and edit screen, full screen. A new subcategory opens another one on top of it. */
internal fun EntryProviderScope<NavKey>.categoryEditEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: PaddingValues,
) {
    entry<EditCategory> { key ->
        CategoryEditRoute(
            viewModel =
                hiltViewModel<CategoryEditViewModel, CategoryEditViewModel.Factory>(
                    creationCallback = { it.create(key) },
                ),
            snackbarState = snackbarState,
            onClose = { backStack.remove(key) },
            onOpenCategory = { openPage(backStack, it) },
            contentPadding = padding,
        )
    }
}

/** The keyword rules page and its create and edit screen, full screen. */
internal fun EntryProviderScope<NavKey>.keywordRuleEntries(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
) {
    entry<KeywordRulesSettings> {
        KeywordRulesRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenRule = { key -> openPage(backStack, key) },
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding.list,
        )
    }
    entry<EditKeywordRule> { key ->
        KeywordRuleEditRoute(
            viewModel =
                hiltViewModel<KeywordRuleEditViewModel, KeywordRuleEditViewModel.Factory>(
                    creationCallback = { it.create(key) },
                ),
            snackbarState = snackbarState,
            onClose = { backStack.remove(key) },
            // The edit screen applies the keyboard inset itself, so the padding must say it already took the bar inset.
            modifier = Modifier.padding(padding.page).consumeWindowInsets(padding.page),
        )
    }
}

/** The failed notifications inbox. Every build has it. */
internal fun EntryProviderScope<NavKey>.inboxEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
) {
    entry<FailedInbox> {
        FailedInboxRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onOpenBooking = { itemId -> openBooking(backStack, itemId) },
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding.list,
        )
    }
}

/** The notification log page. Registered only when tools are enabled, so a release build has no way to reach it. */
internal fun EntryProviderScope<NavKey>.logsEntry(
    backStack: MutableList<NavKey>,
    snackbarState: FinoteSnackbarState,
    padding: ScaffoldPadding,
) {
    entry<NotificationLogs> {
        NotificationLogsRoute(
            viewModel = hiltViewModel(),
            snackbarState = snackbarState,
            onClose = { backStack.removeLastOrNull() },
            contentPadding = padding.list,
        )
    }
}

/** Opens [key]. A second call while it is on top does nothing, so a double tap cannot stack it. */
private fun openPage(
    backStack: MutableList<NavKey>,
    key: NavKey,
) {
    if (backStack.lastOrNull() != key) backStack.add(key)
}
