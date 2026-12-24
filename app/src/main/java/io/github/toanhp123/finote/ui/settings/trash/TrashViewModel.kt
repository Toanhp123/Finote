package io.github.toanhp123.finote.ui.settings.trash

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.error.TrashError
import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.domain.trash.model.TrashKey
import io.github.toanhp123.finote.domain.trash.usecase.ObserveTrashUseCase
import io.github.toanhp123.finote.domain.trash.usecase.RestoreTrashUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.trash.logic.trashDays
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class TrashViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        observeTrash: ObserveTrashUseCase,
        observeAccounts: ObserveAccountsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        private val observeTags: ObserveTagsUseCase,
        private val getTagIds: GetTransactionTagIdsUseCase,
        private val restoreTrash: RestoreTrashUseCase,
        currentDay: CurrentDay,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<TrashState, TrashIntent, TrashEffect>(TrashState(today = currentDay.date.value), isDebuggable) {
        private val retry = LoadRetry { sendEffect(TrashEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                retry.collectRuns {
                    // A new day subscribes again, which also reads a start the first purge stored in the meantime.
                    currentDay.date.collectLatest { today ->
                        retry.startAttempt()
                        setState { copy(today = today) }
                        combine(observeTrash(), observeAccounts(), observeCategories(), ::Triple)
                            .catchStorage {
                                if (isShown()) {
                                    retry.loadFailed()
                                } else {
                                    setState {
                                        copy(
                                            isLoading = false,
                                            hasError = true,
                                        )
                                    }
                                }
                            }.collect { (trash, accounts, categories) -> show(trash, accounts, categories) }
                    }
                }
            }
        }

        // The list is on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        /** A new list drops what is gone from the selection and the sheet. An empty one ends the select mode. */
        private fun show(
            trash: Trash,
            accounts: List<Account>,
            categories: List<Category>,
        ) {
            val keys = trash.items.mapTo(HashSet()) { it.key }
            val trashed = trash.items.filterIsInstance<TrashItem.DeletedAccount>().map { it.account }
            setState {
                val stillOpened = trash.items.firstOrNull { it.key == opened?.key }
                copy(
                    isLoading = false,
                    hasError = false,
                    trash = trash,
                    days = trashDays(trash.items, clock.zone),
                    accountsById = (accounts + trashed).associateBy { it.id },
                    categoriesById = categories.associateBy { it.id },
                    selected = selected?.intersect(keys)?.takeIf { keys.isNotEmpty() },
                    opened = stillOpened,
                    openedTags = if (stillOpened == null) emptyList() else openedTags,
                )
            }
        }

        override fun onIntent(intent: TrashIntent) {
            when (intent) {
                is TrashIntent.RowClicked -> {
                    clickRow(intent.key)
                }

                is TrashIntent.RowSelected -> {
                    setState { copy(selected = selected.orEmpty() + intent.key) }
                }

                is TrashIntent.RowRestoreClicked -> {
                    askRestore(intent.key)
                }

                TrashIntent.SelectClicked -> {
                    setState { copy(selected = emptySet()) }
                }

                TrashIntent.SelectAllClicked -> {
                    setState { copy(selected = trash.items.mapTo(HashSet()) { it.key }) }
                }

                TrashIntent.SelectionClosed -> {
                    setState { copy(selected = null) }
                }

                TrashIntent.RestoreClicked -> {
                    askRestore()
                }

                TrashIntent.SheetDismissed -> {
                    setState { copy(opened = null, openedTags = emptyList()) }
                }

                TrashIntent.RestoreConfirmed -> {
                    confirmRestore()
                }

                TrashIntent.RestoreCancelled -> {
                    cancelRestore()
                }

                TrashIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                TrashIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }

        private fun clickRow(key: TrashKey) {
            if (state.value.selected == null) {
                open(key)
            } else {
                setState { copy(selected = selected?.let { if (key in it) it - key else it + key }) }
            }
        }

        private fun open(key: TrashKey) {
            val item =
                state.value.trash.items
                    .firstOrNull { it.key == key } ?: return
            setState { copy(opened = item, openedTags = emptyList()) }
            if (item !is TrashItem.DeletedTransaction) return
            // Tags only decorate the sheet: a failed read stays silent.
            launchCatching(onStorageError = {}) {
                val ids = getTagIds(item.transaction.id)
                val tags = observeTags().first().filter { it.id in ids }
                // Another sheet, or none, may be open by now.
                setState { if (opened?.key == key) copy(openedTags = tags) else this }
            }
        }

        // The sheet closes first, so the dialog and the snackbar never sit over it.
        // [row] comes from a row's menu; without it the open sheet goes first, then the selection.
        private fun askRestore(row: TrashKey? = null) {
            val current = state.value
            if (current.isRestoring) return
            val keys = (row ?: current.opened?.key)?.let(::setOf) ?: current.selected.orEmpty()
            if (keys.isEmpty()) return
            setState { copy(pending = keys, warnings = emptySet(), opened = null, openedTags = emptyList()) }
            restore(keys, confirmed = emptySet())
        }

        // The dialog can still be tapped while it closes, and then nothing is pending.
        private fun confirmRestore() {
            val current = state.value
            if (current.isRestoring || current.pending.isEmpty()) return
            restore(current.pending, confirmed = current.warnings)
        }

        private fun cancelRestore() {
            if (!state.value.isRestoring) setState { copy(pending = emptySet(), warnings = emptySet()) }
        }

        private fun restore(
            keys: Set<TrashKey>,
            confirmed: Set<RestoreWarning>,
        ) {
            setState { copy(isRestoring = true) }
            launchCatching(onStorageError = { finishRestore(TrashEffect.RestoreFailed) }) {
                when (val outcome = restoreTrash(keys, confirmed)) {
                    is Outcome.Ok -> {
                        setState { copy(selected = null) }
                        finishRestore(TrashEffect.Restored(outcome.value))
                    }

                    is Outcome.Err -> {
                        when (val error = outcome.error) {
                            is TrashError.NeedsConfirmation -> {
                                setState { copy(warnings = error.reasons, isRestoring = false) }
                            }

                            TrashError.AmountOverflow -> {
                                finishRestore(TrashEffect.RestoreRefused)
                            }
                        }
                    }
                }
            }
        }

        private fun finishRestore(effect: TrashEffect) {
            setState { copy(pending = emptySet(), warnings = emptySet(), isRestoring = false) }
            sendEffect(effect)
        }
    }
