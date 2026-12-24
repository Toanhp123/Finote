package io.github.toanhp123.finote.ui.settings.accounts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.ui.common.ObserveEffects
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.FinoteCard
import io.github.toanhp123.finote.ui.common.component.display.FinoteErrorState
import io.github.toanhp123.finote.ui.common.component.display.FinoteRowList
import io.github.toanhp123.finote.ui.common.component.display.FinoteSkeletonList
import io.github.toanhp123.finote.ui.common.component.layout.FinoteTopBar
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.accounts.component.AccountGroupRow
import io.github.toanhp123.finote.ui.settings.accounts.component.AccountRow
import io.github.toanhp123.finote.ui.settings.accounts.component.ArchivedSection
import io.github.toanhp123.finote.ui.settings.accounts.component.ReorderList
import io.github.toanhp123.finote.ui.settings.accounts.logic.AccountListItem
import kotlinx.coroutines.launch

@Composable
fun AccountsSettingsRoute(
    viewModel: AccountsSettingsViewModel,
    snackbarState: FinoteSnackbarState,
    onEvent: (AccountsSettingsEffect.PageEvent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.accounts_snack_failed)
    val loadError = stringResource(R.string.load_error)
    val retryLabel = stringResource(R.string.action_retry)
    ObserveEffects(viewModel.effects) { effect ->
        when (effect) {
            is AccountsSettingsEffect.PageEvent -> {
                onEvent(effect)
            }

            AccountsSettingsEffect.ActionFailed -> {
                scope.launch { snackbarState.show(failed) }
            }

            AccountsSettingsEffect.LoadFailed -> {
                scope.launch {
                    if (snackbarState.show(loadError, retryLabel)) {
                        viewModel.onIntent(AccountsSettingsIntent.RetryClicked)
                    }
                }
            }
        }
    }
    // A page over this screen cancels the snackbar, so a failure nobody retried is retried on the way back.
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(AccountsSettingsIntent.Resumed)
        onPauseOrDispose {}
    }
    // Back leaves the reorder mode first, without saving.
    BackHandler(enabled = state.reorder != null) { viewModel.onIntent(AccountsSettingsIntent.ReorderCancelled) }
    AccountsSettingsScreen(state, viewModel::onIntent, onOpenMenu, onClose, modifier, contentPadding)
}

@Composable
fun AccountsSettingsScreen(
    state: AccountsSettingsState,
    onIntent: (AccountsSettingsIntent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val draft = state.reorder
    val isContent = !state.isLoading && !state.hasError && draft == null
    // A new state when the list comes back, so its scroll position does not leak from the last one.
    val scrollState = key(isContent) { rememberScrollState() }
    Column(modifier = modifier.fillMaxSize()) {
        AccountsTopBar(
            isReorder = draft != null,
            canReorder = state.items.size > 1,
            onIntent = onIntent,
            onBack = onBack,
            isDividerShown = isContent && scrollState.canScrollBackward,
        )
        when {
            state.isLoading -> {
                val side = FinoteTheme.spacing.lg
                FinoteSkeletonList(PaddingValues(start = side, top = contentPadding.calculateTopPadding(), end = side))
            }

            state.hasError -> {
                FinoteErrorState(onRetry = { onIntent(AccountsSettingsIntent.RetryClicked) })
            }

            draft != null -> {
                ReorderList(draft, onIntent, Modifier.weight(1f), contentPadding)
            }

            else -> {
                AccountList(state, onIntent, onOpenMenu, contentPadding, scrollState, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AccountsTopBar(
    isReorder: Boolean,
    canReorder: Boolean,
    onIntent: (AccountsSettingsIntent) -> Unit,
    onBack: () -> Unit,
    isDividerShown: Boolean,
) {
    if (isReorder) {
        FinoteTopBar(
            title = stringResource(R.string.accounts_reorder),
            actions = {
                FinoteIconButton(
                    iconRes = R.drawable.ic_close,
                    contentDescription = stringResource(R.string.accounts_reorder_cancel),
                    onClick = { onIntent(AccountsSettingsIntent.ReorderCancelled) },
                )
                FinoteIconButton(
                    iconRes = R.drawable.ic_check,
                    contentDescription = stringResource(R.string.accounts_reorder_done),
                    onClick = { onIntent(AccountsSettingsIntent.ReorderDone) },
                )
            },
        )
    } else {
        FinoteTopBar(
            title = stringResource(R.string.settings_accounts_title),
            onBack = onBack,
            isDividerShown = isDividerShown,
            actions = {
                if (canReorder) {
                    FinoteIconButton(
                        iconRes = R.drawable.ic_swap_vert,
                        contentDescription = stringResource(R.string.accounts_reorder),
                        onClick = { onIntent(AccountsSettingsIntent.ReorderClicked) },
                    )
                }
                FinoteIconButton(
                    iconRes = R.drawable.ic_add,
                    contentDescription = stringResource(R.string.accounts_add),
                    onClick = { onIntent(AccountsSettingsIntent.AddClicked) },
                )
            },
        )
    }
}

@Composable
private fun AccountList(
    state: AccountsSettingsState,
    onIntent: (AccountsSettingsIntent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
    contentPadding: PaddingValues,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val spacing = FinoteTheme.spacing
    val byId = remember(state.items) { state.items.flatMap { it.accounts }.associateBy { it.id } }
    val rows = remember(state.items, state.expanded) { state.accountRows() }
    // The partner of an account that carries a merge suggestion, or null.
    val partnerOf = { account: Account -> state.suggestions[account.id]?.let(byId::get) }
    Column(
        modifier =
            modifier
                .verticalScroll(scrollState)
                .padding(contentPadding)
                .padding(horizontal = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xl),
    ) {
        FinoteCard(modifier = Modifier.fillMaxWidth(), contentPadding = spacing.none) {
            val memberIndent = { row: AccountsRow -> if (row is AccountsRow.Member) spacing.lg else spacing.none }
            FinoteRowList(
                rows,
                hasLeading = false,
                indent = memberIndent,
                isShown = { it !is AccountsRow.Member || it.isOpen },
                // By key, so an open menu stays on its account when a row arrives above it.
                key = { it.key },
            ) { row ->
                when (row) {
                    is AccountsRow.Single -> {
                        AccountRow(
                            row.account,
                            onIntent,
                            onOpenMenu,
                            partner = partnerOf(row.account),
                            nextDue = state.nextDue[row.account.id],
                        )
                    }

                    is AccountsRow.Member -> {
                        AccountRow(
                            row.account,
                            onIntent,
                            onOpenMenu,
                            indent = spacing.lg,
                            partner = partnerOf(row.account),
                            nextDue = state.nextDue[row.account.id],
                        )
                    }

                    is AccountsRow.Header -> {
                        AccountGroupRow(
                            group = row.group,
                            isExpanded = row.group.packageName in state.expanded,
                            hasSuggestion = row.group.members.any { it.id in state.suggestions },
                            onIntent = onIntent,
                        )
                    }
                }
            }
        }
        if (state.archived.isNotEmpty()) {
            ArchivedSection(state.archived, state.isArchivedExpanded, onIntent, onOpenMenu)
        }
    }
}

/** One row of the accounts card: an account, a bank group, or a member that shows under its open group. */
private sealed interface AccountsRow {
    val key: String

    data class Single(
        val account: Account,
    ) : AccountsRow {
        override val key get() = account.id
    }

    data class Header(
        val group: AccountListItem.Group,
    ) : AccountsRow {
        override val key get() = group.key
    }

    data class Member(
        val account: Account,
        val isOpen: Boolean,
    ) : AccountsRow {
        override val key get() = account.id
    }
}

/** Flattens the items so the dividers fall between every row, also between a group and its members. */
private fun AccountsSettingsState.accountRows(): List<AccountsRow> =
    items.flatMap { item ->
        when (item) {
            is AccountListItem.Single -> {
                listOf(AccountsRow.Single(item.account))
            }

            is AccountListItem.Group -> {
                val isOpen = item.packageName in expanded
                listOf(AccountsRow.Header(item)) + item.members.map { AccountsRow.Member(it, isOpen) }
            }
        }
    }
