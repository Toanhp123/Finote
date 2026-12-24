package io.github.toanhp123.finote.ui.settings.accounts

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.usecase.DismissMergeSuggestionUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveMergeSuggestionsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ReorderAccountsUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.accounts.logic.AccountListItem
import io.github.toanhp123.finote.ui.settings.accounts.logic.groupAccounts
import io.github.toanhp123.finote.ui.settings.accounts.logic.nextDueDates
import io.github.toanhp123.finote.ui.settings.accounts.logic.reorderedIds
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsSettingsViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        observeAccounts: ObserveAccountsUseCase,
        observeBankApps: ObserveBankAppsUseCase,
        observeSuggestions: ObserveMergeSuggestionsUseCase,
        private val dismissSuggestion: DismissMergeSuggestionUseCase,
        private val reorderAccounts: ReorderAccountsUseCase,
        currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<AccountsSettingsState, AccountsSettingsIntent, AccountsSettingsEffect>(
            AccountsSettingsState(),
            isDebuggable,
        ) {
        private val retry = LoadRetry { sendEffect(AccountsSettingsEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    combine(
                        observeAccounts(),
                        observeBankApps(),
                        observeSuggestions(),
                        currentDay.date,
                    ) { accounts, apps, suggestions, today ->
                        val names = apps.associate { it.packageName to it.bankName }
                        val archived = accounts.filter { it.isArchived && it.deletedAt == null }
                        AccountsSettingsState(
                            items = groupAccounts(accounts, names),
                            archived = archived.sortedBy { it.sortOrder },
                            suggestions = suggestions,
                            nextDue = nextDueDates(accounts, today),
                        )
                    }.catchStorage {
                        // Ends this run only; the user's Retry starts the next. Nothing is logged: accounts and
                        // balances are private. The key is fixed, so a failure with the list on screen is a reload
                        // failure (same-key rule).
                        if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                    }.collect { loaded ->
                        setState {
                            copy(
                                isLoading = false,
                                hasError = false,
                                items = loaded.items,
                                archived = loaded.archived,
                                suggestions = loaded.suggestions,
                                nextDue = loaded.nextDue,
                            )
                        }
                    }
                }
            }
        }

        // The list is on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: AccountsSettingsIntent) {
            when (intent) {
                is AccountsSettingsIntent.AccountClicked -> {
                    sendEffect(AccountsSettingsEffect.ShowAccount(intent.id))
                }

                AccountsSettingsIntent.AddClicked -> {
                    sendEffect(AccountsSettingsEffect.CreateAccount)
                }

                is AccountsSettingsIntent.GroupToggled -> {
                    setState { copy(expanded = expanded.toggled(intent.packageName)) }
                }

                AccountsSettingsIntent.ArchivedToggled -> {
                    setState { copy(isArchivedExpanded = !isArchivedExpanded) }
                }

                is AccountsSettingsIntent.SuggestionClicked -> {
                    reviewMerge(intent.id)
                }

                is AccountsSettingsIntent.SuggestionDismissed -> {
                    dismiss(intent.id)
                }

                AccountsSettingsIntent.ReorderClicked -> {
                    setState { copy(reorder = items) }
                    sendEffect(AccountsSettingsEffect.ReorderStarted)
                }

                is AccountsSettingsIntent.ReorderMoved -> {
                    setState { copy(reorder = reorder?.moved(intent.from, intent.to)) }
                }

                AccountsSettingsIntent.ReorderDone -> {
                    finishReorder()
                }

                AccountsSettingsIntent.ReorderCancelled -> {
                    setState { copy(reorder = null) }
                }

                AccountsSettingsIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                    sendEffect(AccountsSettingsEffect.ReloadRequested)
                }

                AccountsSettingsIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }

        private fun reviewMerge(id: String) {
            val partner = state.value.suggestions[id] ?: return
            sendEffect(AccountsSettingsEffect.ReviewMerge(id, partner))
        }

        private fun dismiss(id: String) {
            val partner = state.value.suggestions[id] ?: return
            launchCatching(onStorageError = ::sendActionFailed) { dismissSuggestion(id, partner) }
        }

        private fun finishReorder() {
            val draft = state.value.reorder ?: return
            // Leaves the mode first, so a second tap on Done finds nothing to write.
            setState { copy(reorder = null) }
            // Archived accounts follow the live ones, so every account ends with its own sort order.
            val ids = reorderedIds(draft) + state.value.archived.map { it.id }
            launchCatching(onStorageError = ::sendActionFailed) {
                if (reorderAccounts(ids) is Outcome.Err) sendActionFailed()
            }
        }

        private fun sendActionFailed() = sendEffect(AccountsSettingsEffect.ActionFailed)
    }

private fun Set<String>.toggled(value: String) = if (value in this) this - value else this + value

private fun List<AccountListItem>.moved(
    from: Int,
    to: Int,
): List<AccountListItem> =
    if (from !in indices || to !in indices) this else toMutableList().apply { add(to, removeAt(from)) }
