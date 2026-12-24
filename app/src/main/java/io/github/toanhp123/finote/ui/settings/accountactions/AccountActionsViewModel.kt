package io.github.toanhp123.finote.ui.settings.accountactions

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.error.AccountError
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.model.AccountAction
import io.github.toanhp123.finote.domain.account.service.AccountActionRules
import io.github.toanhp123.finote.domain.account.usecase.ArchiveAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountMergeMovesUseCase
import io.github.toanhp123.finote.domain.account.usecase.CountTrashableTransactionsUseCase
import io.github.toanhp123.finote.domain.account.usecase.DeleteAccountUseCase
import io.github.toanhp123.finote.domain.account.usecase.GetMergeDroppedStartUseCase
import io.github.toanhp123.finote.domain.account.usecase.MergeAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountIdentifiersUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.account.usecase.ObserveBankAppsUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetAccountIgnoredUseCase
import io.github.toanhp123.finote.domain.account.usecase.SetPrimaryAccountUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.transaction.usecase.ReconcileBalanceUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.accountactions.logic.withAccounts
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The account sheet, its questions and the actions on an account, drawn over the accounts list. It reads the accounts
 * by itself; the list owns the message of a failed load.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountActionsViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @Inject
    constructor(
        private val observeAccounts: ObserveAccountsUseCase,
        private val observeIdentifiers: ObserveAccountIdentifiersUseCase,
        observeBankApps: ObserveBankAppsUseCase,
        private val setPrimary: SetPrimaryAccountUseCase,
        private val archiveAccount: ArchiveAccountUseCase,
        private val deleteAccount: DeleteAccountUseCase,
        private val setIgnored: SetAccountIgnoredUseCase,
        private val mergeAccounts: MergeAccountsUseCase,
        private val countMergeMoves: CountMergeMovesUseCase,
        private val getDroppedStart: GetMergeDroppedStartUseCase,
        private val countTrashable: CountTrashableTransactionsUseCase,
        private val reconcile: ReconcileBalanceUseCase,
        currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<AccountActionsState, AccountActionsIntent, AccountActionsEffect>(
            AccountActionsState(today = currentDay.date.value),
            isDebuggable,
        ) {
        private val retry = LoadRetry {}

        // The one request that waits: a read before a question opens, or a request that waits for a list.
        private var questionRead: Job? = null
        private var waitingMerge: Pair<String, String>? = null
        private var isMenuWaiting = false
        private var reconciling: Job? = null

        // Accounts an own delete or merge takes away: their leaving is not news.
        private val leavingIds = mutableSetOf<String>()

        init {
            viewModelScope.launch {
                observeBankApps()
                    .catchStorage {
                        // The names stay as they were. Nothing is logged.
                    }.collect { apps ->
                        setState { copy(bankNames = apps.associate { it.packageName to it.bankName }) }
                    }
            }
            viewModelScope.launch {
                retry.collectRuns {
                    observeAccounts().catchStorage { onReadFailed() }.collect { onAccounts(it) }
                }
            }
            viewModelScope.launch {
                state
                    .map { it.openedId }
                    .distinctUntilChanged()
                    .flatMapLatest { id ->
                        setState { copy(identifiers = emptyList()) }
                        // A failed read leaves the numbers out. Nothing is logged.
                        if (id == null) emptyFlow() else observeIdentifiers(id).catchStorage {}
                    }.collect { masks -> setState { copy(identifiers = masks) } }
            }
            viewModelScope.launch { currentDay.date.collect { day -> setState { copy(today = day) } } }
        }

        override fun onIntent(intent: AccountActionsIntent) {
            when (intent) {
                is AccountActionsIntent.Opened -> open(intent.id)
                AccountActionsIntent.SheetDismissed -> setState { copy(openedId = null) }
                is AccountActionsIntent.MenuRequested -> requestMenu()
                is AccountActionsIntent.ActionPicked -> pick(intent.id, intent.action)
                is AccountActionsIntent.MergeSuggested -> suggestMerge(intent.sourceId, intent.targetId)
                AccountActionsIntent.ViewTransactionsClicked -> viewTransactions()
                AccountActionsIntent.ListLeft -> dismissQuestion()
                is AccountActionsIntent.ReconcileSubmitted -> reconcileTo(intent.actual)
                is AccountActionsIntent.MergeTargetPicked -> pickTarget(intent.targetId)
                is AccountActionsIntent.TrashToggled -> toggleTrash(intent.isChecked)
                AccountActionsIntent.Confirmed -> confirm()
                AccountActionsIntent.QuestionDismissed -> dismissQuestion()
                AccountActionsIntent.RetryClicked, AccountActionsIntent.Resumed -> restartRead()
            }
        }

        private fun onAccounts(accounts: List<Account>) {
            retry.resultCollected(accounts)
            val before = state.value
            val loaded = withAccounts(before, accounts)
            // A question that closes under its own read (the target picker) takes the read with it: one message.
            if (before.question != null && loaded.state.question == null) questionRead?.cancel()
            setState { loaded.state }
            if (loaded.goneIds.any { it !in leavingIds }) sendEffect(AccountActionsEffect.ShowGone)
            isMenuWaiting = false
            waitingMerge?.let { (sourceId, targetId) ->
                waitingMerge = null
                askMerge(sourceId, targetId)
            }
        }

        private fun onReadFailed() {
            val accounts = state.value.accounts
            if (accounts == null) {
                setState { copy(hasError = true) }
            } else {
                retry.loadFailed()
                // A sheet still waiting for its account would keep its skeleton for good.
                val openedId = state.value.openedId
                if (openedId != null && accounts.none { it.id == openedId }) {
                    setState { copy(openedId = null) }
                    sendStorageFailed()
                }
            }
            if (isMenuWaiting) sendEffect(AccountActionsEffect.MenuFailed)
            if (waitingMerge != null) sendStorageFailed()
            isMenuWaiting = false
            waitingMerge = null
        }

        // A read that ended starts again; [isForced] restarts a running one too, for a fresh list. Always the last
        // step of an intent: the new read can fail inside it.
        private fun restartRead(isForced: Boolean = false) =
            retry.retryClicked(state.value.hasError || isForced) { setState { copy(hasError = false) } }

        // A read or a wait from before must not open over what the user does now.
        private fun dropPending() {
            questionRead?.cancel()
            waitingMerge = null
            isMenuWaiting = false
        }

        private fun open(id: String) {
            dismissQuestion()
            if (id !in leavingIds) setState { copy(openedId = id) }
            // An id the list does not hold is settled by a fresh read: it shows the account or says it is gone.
            restartRead(isForced = account(id) == null)
        }

        private fun requestMenu() {
            dismissQuestion()
            if (state.value.accounts == null) isMenuWaiting = true
            restartRead()
        }

        private fun suggestMerge(
            sourceId: String,
            targetId: String,
        ) {
            if (sourceId in leavingIds || targetId in leavingIds) return
            dismissQuestion()
            // Judged on a fresh list only: an ended read may lack a new account and holds old balances.
            waitingMerge = sourceId to targetId
            restartRead(isForced = true)
        }

        private fun pick(
            id: String,
            action: AccountAction,
        ) {
            dismissQuestion()
            // An account an own write takes away takes no action and is no merge target.
            val accounts =
                state.value.accounts
                    .orEmpty()
                    .filterNot { it.id in leavingIds }
            val account = accounts.firstOrNull { it.id == id } ?: return
            if (action !in AccountActionRules.actionsOf(account, accounts)) return
            setState { copy(openedId = null) }
            when (action) {
                AccountAction.EDIT -> {
                    sendEffect(AccountActionsEffect.OpenEditor(id))
                }

                AccountAction.RECONCILE -> {
                    ask(AccountQuestion.Reconcile(id))
                }

                AccountAction.SET_PRIMARY -> {
                    write(AccountDone.STARRED, account) { setPrimary(id) }
                }

                AccountAction.MERGE -> {
                    ask(AccountQuestion.MergeTarget(id, AccountActionRules.mergeCandidates(accounts, account)))
                }

                AccountAction.IGNORE -> {
                    askIgnore(id)
                }

                AccountAction.FOLLOW_AGAIN -> {
                    write(AccountDone.FOLLOWED, account) {
                        setIgnored(id, ignored = false, shouldTrashOldTransactions = false)
                    }
                }

                AccountAction.ARCHIVE -> {
                    write(AccountDone.ARCHIVED, account) { archiveAccount(id, archived = true) }
                }

                AccountAction.UNARCHIVE -> {
                    write(AccountDone.UNARCHIVED, account) { archiveAccount(id, archived = false) }
                }

                AccountAction.DELETE -> {
                    ask(AccountQuestion.Delete(id))
                }
            }
        }

        private fun viewTransactions() {
            val id = state.value.openedId ?: return
            setState { copy(openedId = null) }
            sendEffect(AccountActionsEffect.OpenTransactions(id))
        }

        private fun account(id: String) = state.value.accounts?.firstOrNull { it.id == id }

        private fun ask(question: AccountQuestion) = setState { copy(question = question) }

        private fun dismissQuestion() {
            dropPending()
            setState { copy(question = null) }
        }

        private fun askIgnore(id: String) {
            questionRead =
                launchCatching(onStorageError = ::sendStorageFailed) {
                    val count = countTrashable(id)
                    if (account(id) == null) closeAsGone() else ask(AccountQuestion.Ignore(id, count))
                }
        }

        private fun pickTarget(targetId: String) {
            dropPending()
            val picker = state.value.question as? AccountQuestion.MergeTarget ?: return
            if (picker.targets.any { it.id == targetId }) askMerge(picker.accountId, targetId)
        }

        private fun askMerge(
            sourceId: String,
            targetId: String,
        ) {
            questionRead =
                launchCatching(onStorageError = ::sendStorageFailed) {
                    val count = countMergeMoves(sourceId)
                    val droppedStart = getDroppedStart(sourceId, targetId)
                    val source = account(sourceId)
                    val target = account(targetId)
                    if (source == null || target == null) {
                        closeAsGone()
                    } else {
                        ask(AccountQuestion.Merge(MergeQuestion(source, target, count, droppedStart)))
                    }
                }
        }

        // An account left while the numbers loaded: the target picker, if it asked, closes too.
        private fun closeAsGone() {
            setState { copy(question = null) }
            sendEffect(AccountActionsEffect.ShowGone)
        }

        private fun toggleTrash(isChecked: Boolean) =
            setState {
                val ignore = question as? AccountQuestion.Ignore
                copy(question = ignore?.copy(shouldTrash = isChecked) ?: question)
            }

        // The question stays until the save worked, so a refused or failed one keeps what was typed.
        private fun reconcileTo(actual: Long) {
            val asked = state.value.question as? AccountQuestion.Reconcile ?: return
            if (reconciling?.isActive == true) return
            reconciling =
                launchCatching(onStorageError = ::sendStorageFailed) {
                    when (reconcile(asked.accountId, actual)) {
                        // The user may have opened another question while the write ran.
                        is Outcome.Ok -> setState { if (question == asked) copy(question = null) else this }

                        is Outcome.Err -> sendEffect(AccountActionsEffect.ShowReconcileFailed)
                    }
                }
        }

        private fun confirm() {
            when (val question = state.value.question) {
                is AccountQuestion.Merge -> {
                    answer(question, AccountDone.MERGED) {
                        mergeAccounts(question.accountId, question.question.target.id)
                    }
                }

                is AccountQuestion.Ignore -> {
                    // Ticked with nothing to trash must not trash: this is the only guard.
                    val shouldTrash = question.shouldTrash && question.trashableCount > 0
                    answer(question, AccountDone.IGNORED) {
                        setIgnored(question.accountId, ignored = true, shouldTrashOldTransactions = shouldTrash)
                    }
                }

                is AccountQuestion.Delete -> {
                    answer(question, AccountDone.DELETED) { deleteAccount(question.accountId) }
                }

                // Reconcile and the target picker answer through their own intents.
                is AccountQuestion.Reconcile, is AccountQuestion.MergeTarget, null -> {
                    return
                }
            }
        }

        // The question is cleared before the write starts, so a second tap finds nothing to confirm.
        private fun answer(
            question: AccountQuestion,
            done: AccountDone,
            block: suspend () -> Outcome<*, AccountError>,
        ) {
            val account = account(question.accountId) ?: return
            setState { copy(question = null) }
            write(done, account, block)
        }

        /** Runs a write on [account], then says [done] or why not. */
        private fun write(
            done: AccountDone,
            account: Account,
            block: suspend () -> Outcome<*, AccountError>,
        ) {
            val before = state.value.accounts.orEmpty()
            val isLeaving = done == AccountDone.DELETED || done == AccountDone.MERGED
            if (isLeaving) leavingIds += account.id
            // Only a failed write takes the id back: after a good one the new list arrives later than the result.
            val stay = { if (isLeaving) leavingIds -= account.id }
            val onFailure = {
                stay()
                sendStorageFailed()
            }
            launchCatching(onStorageError = onFailure) {
                when (val outcome = block()) {
                    is Outcome.Ok -> {
                        sendEffect(AccountActionsEffect.ShowDone(done, account, isStarLost(before)))
                    }

                    is Outcome.Err -> {
                        stay()
                        sendEffect(AccountActionsEffect.ShowError(outcome.error))
                    }
                }
            }
        }

        // A failed second read counts as "not lost": the write worked, so it must not show an error.
        private suspend fun isStarLost(before: List<Account>): Boolean =
            before.any { it.isPrimary } &&
                observeAccounts().catchStorage { emit(before) }.first().none { it.isPrimary }

        private fun sendStorageFailed() = sendEffect(AccountActionsEffect.ShowStorageFailed)
    }
