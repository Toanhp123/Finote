package io.github.toanhp123.finote.ui.transactions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBalanceDriftUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.notification.model.InboxAlerts
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxBannerUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveFailedInboxUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveInboxAlertsUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionDay
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveAutoPairedIdsUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ObserveTransactionListUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.transactions.logic.isOpenable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TransactionListViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        private val savedStateHandle: SavedStateHandle,
        observeList: ObserveTransactionListUseCase,
        observeAccounts: ObserveAccountsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        observeDrifts: ObserveBalanceDriftUseCase,
        private val reconcileBalance: ReconcileBalanceUseCase,
        private val deleteTransaction: DeleteTransactionUseCase,
        observeAutoPairedIds: ObserveAutoPairedIdsUseCase,
        observeInboxAlerts: ObserveInboxAlertsUseCase,
        private val observeInbox: ObserveFailedInboxUseCase,
        private val dismissInboxBanner: DismissInboxBannerUseCase,
        currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<TransactionListState, TransactionListIntent, TransactionListEffect>(
            TransactionListState(today = currentDay.date.value),
            isDebuggable,
        ) {
        // An attempt starts with each list subscription and each retry run, so the catches of one failure (the list
        // and the screen's own sources) send one LoadFailed.
        private val retry = LoadRetry { sendEffect(TransactionListEffect.LoadFailed) }

        init {
            viewModelScope.launch { currentDay.date.collect { setState { copy(today = it) } } }

            // The choices live in the handle only, so they survive process death.
            val selected = savedStateHandle.getStateFlow<String?>(SELECTED_ACCOUNT_KEY, null)
            val pending = savedStateHandle.getStateFlow(PENDING_ONLY_KEY, false)

            // A failed list becomes a null day list for a new choice, so picking another chip retries. A reload of
            // the choice already on screen keeps its rows instead (same-key rule).
            @OptIn(ExperimentalCoroutinesApi::class)
            val listing =
                combine(selected, pending, ::keyOf).flatMapLatest { (id, isPending) ->
                    retry.startAttempt()
                    observeList(id, isPending)
                        .map<List<TransactionDay>, Listing> { Listing(id, isPending, it) }
                        .catchStorage {
                            if (isShown(id, isPending)) retry.loadFailed() else emit(Listing(id, isPending, null))
                        }
                }
            // Each Retry restarts the whole run and subscribes every cold source again: a storage error ends a
            // collector for good, so without it the banners would stay gone until the screen is recreated.
            viewModelScope.launch {
                retry.collectRuns {
                    coroutineScope {
                        launch { showList(combine(listing, observeAccounts(), observeCategories(), ::Triple)) }
                        // A failed drift flow only hides the banner; the list has its own error state.
                        launch {
                            observeDrifts()
                                .catchStorage { emit(emptyList()) }
                                .collect { setState { copy(drifts = it) } }
                        }
                        // Same for the label: a failed flow only drops it.
                        launch {
                            observeAutoPairedIds()
                                .catchStorage { emit(emptySet()) }
                                .collect { setState { copy(autoPairedIds = it) } }
                        }
                        // The banner is only a hint; a failed flow drops it. Nothing is logged: the inbox holds
                        // notifications.
                        launch {
                            observeInboxAlerts()
                                .catchStorage {
                                    emit(InboxAlerts(shownCount = 0, hasUnseen = false, isBannerVisible = false))
                                }.collect { alerts ->
                                    setState {
                                        copy(inboxBannerCount = if (alerts.isBannerVisible) alerts.shownCount else 0)
                                    }
                                }
                        }
                    }
                }
            }
        }

        // Rows of this choice are on screen: not loading, not an error.
        private fun isShown(
            accountId: String?,
            isPendingOnly: Boolean,
        ) = with(state.value) {
            selectedAccountId == accountId && this.isPendingOnly == isPendingOnly && !isLoading && !hasError
        }

        private fun savedKey(): Pair<String?, Boolean> {
            val isPending = savedStateHandle.get<Boolean>(PENDING_ONLY_KEY) == true
            return keyOf(savedStateHandle.get<String>(SELECTED_ACCOUNT_KEY), isPending)
        }

        // A storage error ends this run only; the user's Retry starts the next. No message or cause is logged: the
        // content is financial data.
        private suspend fun showList(inputs: Flow<Triple<Listing, List<Account>, List<Category>>>) {
            inputs
                .catchStorage {
                    val (id, isPending) = savedKey()
                    if (isShown(id, isPending)) {
                        retry.loadFailed()
                    } else {
                        setState { copy(isLoading = false, hasError = true, days = emptyList()) }
                    }
                }.collect { (list, accountList, categoryList) ->
                    // A list of the choice the user just left can still arrive once; the new one follows.
                    if (list.key != savedKey()) return@collect
                    val id = list.accountId
                    val chips = accountList.filter(Account::isUsable)
                    if (id != null && chips.none { it.id == id }) {
                        // The chosen account is gone; days of the stale choice are dropped, `days` re-runs for all.
                        savedStateHandle[SELECTED_ACCOUNT_KEY] = null
                    } else {
                        val dayList = list.days.orEmpty()
                        retry.resultCollected(list)
                        setState {
                            copy(
                                isLoading = false,
                                hasError = list.days == null,
                                accounts = chips,
                                selectedAccountId = id,
                                isPendingOnly = list.isPendingOnly,
                                days = dayList,
                                accountsById = accountList.associateBy { it.id },
                                categoriesById = categoryList.associateBy { it.id },
                            )
                        }
                    }
                }
        }

        override fun onIntent(intent: TransactionListIntent) {
            when (intent) {
                is TransactionListIntent.SelectAccount -> {
                    retry.restartAfter(state.value.hasError) {
                        savedStateHandle[PENDING_ONLY_KEY] = false
                        savedStateHandle[SELECTED_ACCOUNT_KEY] = intent.accountId
                    }
                }

                TransactionListIntent.SelectPending -> {
                    retry.restartAfter(state.value.hasError) {
                        savedStateHandle[SELECTED_ACCOUNT_KEY] = null
                        savedStateHandle[PENDING_ONLY_KEY] = true
                    }
                }

                is TransactionListIntent.RowClicked -> {
                    openRow(intent.id)
                }

                TransactionListIntent.DeleteConfirmed -> {
                    deleteAdjustment()
                }

                TransactionListIntent.DeleteDismissed -> {
                    setState { copy(deletingId = null) }
                }

                is TransactionListIntent.ReconcileClicked -> {
                    setState { copy(reconcilingAccountId = intent.accountId) }
                }

                is TransactionListIntent.ReconcileSubmitted -> {
                    reconcile(intent.actualBalance)
                }

                TransactionListIntent.ReconcileDismissed -> {
                    setState { copy(reconcilingAccountId = null) }
                }

                TransactionListIntent.InboxBannerClicked -> {
                    sendEffect(TransactionListEffect.OpenInbox)
                }

                TransactionListIntent.InboxBannerClosed -> {
                    closeInboxBanner()
                }

                TransactionListIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                TransactionListIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }

        // The ids are the items shown now, so the banner returns only for an item that is not among them.
        // A failed write keeps the banner; nothing is logged: the inbox holds notifications.
        private fun closeInboxBanner() {
            launchCatching(onStorageError = {}) {
                val shown = observeInbox().first().filterNot { it.isHidden }.mapTo(mutableSetOf()) { it.id }
                dismissInboxBanner(shown)
            }
        }

        // A row on an archived or ignored account is not openable: the editor could not pick it as a source.
        private fun openRow(id: String) {
            val current = state.value
            val liveIds = current.accounts.mapTo(mutableSetOf()) { it.id }
            val row = current.days.firstNotNullOfOrNull { day -> day.transactions.firstOrNull { it.id == id } }
            when {
                row == null || !row.isOpenable(liveIds) -> {}

                row.type == TransactionType.ADJUSTMENT -> {
                    setState { copy(deletingId = id) }
                }

                else -> {
                    sendEffect(TransactionListEffect.OpenEditor(id))
                }
            }
        }

        // Clearing deletingId first makes a second confirm do nothing. Nothing is logged: financial data.
        private fun deleteAdjustment() {
            val id = state.value.deletingId ?: return
            setState { copy(deletingId = null) }
            launchCatching(onStorageError = ::sendDeleteFailed) {
                if (deleteTransaction(id) is Outcome.Err) sendDeleteFailed()
            }
        }

        private fun sendDeleteFailed() = sendEffect(TransactionListEffect.DeleteFailed)

        // The sheet closes only on success, so a failed save keeps what the user typed. The drift flow re-emits once
        // the adjustment or the acknowledgement lands, which removes the banner. Nothing is logged: financial data.
        private fun reconcile(actualBalance: Long) {
            val accountId = state.value.reconcilingAccountId ?: return
            launchCatching(onStorageError = ::sendReconcileFailed) {
                when (reconcileBalance(accountId, actualBalance)) {
                    is Outcome.Ok -> setState { copy(reconcilingAccountId = null) }
                    is Outcome.Err -> sendReconcileFailed()
                }
            }
        }

        private fun sendReconcileFailed() = sendEffect(TransactionListEffect.ReconcileFailed)

        /** The list for one filter choice; a null [days] is a failed list. */
        private data class Listing(
            val accountId: String?,
            val isPendingOnly: Boolean,
            val days: List<TransactionDay>?,
        ) {
            val key get() = accountId to isPendingOnly
        }

        private companion object {
            const val SELECTED_ACCOUNT_KEY = "selected_account_id"
            const val PENDING_ONLY_KEY = "pending_only"
        }
    }

// The pending view lists every account, so it excludes an account choice.
private fun keyOf(
    accountId: String?,
    isPending: Boolean,
) = if (isPending) null to true else accountId to false
