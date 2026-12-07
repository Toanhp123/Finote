package io.github.toanhp123.finote.ui.cashentry

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveUsableAccountsUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.notification.model.AdjustmentToken
import io.github.toanhp123.finote.domain.notification.model.BookInboxResult
import io.github.toanhp123.finote.domain.notification.usecase.BookInboxItemUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DismissInboxItemUseCase
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionFields
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.AddManualTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UpdateTransactionUseCase
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.cashentry.logic.CashEntryDefaults
import io.github.toanhp123.finote.ui.cashentry.logic.CashEntryLists
import io.github.toanhp123.finote.ui.cashentry.logic.CashEntryStart
import io.github.toanhp123.finote.ui.cashentry.logic.CashEntryStartReader
import io.github.toanhp123.finote.ui.cashentry.logic.InboxSource
import io.github.toanhp123.finote.ui.cashentry.logic.RuleOfferActions
import io.github.toanhp123.finote.ui.cashentry.logic.RuleOfferState
import io.github.toanhp123.finote.ui.cashentry.logic.afterBooking
import io.github.toanhp123.finote.ui.cashentry.logic.afterForm
import io.github.toanhp123.finote.ui.cashentry.logic.afterTag
import io.github.toanhp123.finote.ui.cashentry.logic.afterTagSaved
import io.github.toanhp123.finote.ui.cashentry.logic.busy
import io.github.toanhp123.finote.ui.cashentry.logic.draftSaving
import io.github.toanhp123.finote.ui.cashentry.logic.draftWriteFailed
import io.github.toanhp123.finote.ui.cashentry.logic.filledFrom
import io.github.toanhp123.finote.ui.cashentry.logic.filledFromInbox
import io.github.toanhp123.finote.ui.cashentry.logic.offeredFor
import io.github.toanhp123.finote.ui.cashentry.logic.ruleOffer
import io.github.toanhp123.finote.ui.cashentry.logic.ruleWriteFailed
import io.github.toanhp123.finote.ui.cashentry.logic.ruleWriting
import io.github.toanhp123.finote.ui.cashentry.logic.saveErrorOf
import io.github.toanhp123.finote.ui.cashentry.logic.toCategoryType
import io.github.toanhp123.finote.ui.cashentry.logic.toEdit
import io.github.toanhp123.finote.ui.cashentry.logic.toInboxBooking
import io.github.toanhp123.finote.ui.cashentry.logic.withCreateLists
import io.github.toanhp123.finote.ui.cashentry.logic.withEditLists
import io.github.toanhp123.finote.ui.cashentry.logic.withInboxLists
import io.github.toanhp123.finote.ui.cashentry.logic.withKeyword
import io.github.toanhp123.finote.ui.cashentry.logic.withLiveTags
import io.github.toanhp123.finote.ui.cashentry.logic.withRowTags
import io.github.toanhp123.finote.ui.cashentry.logic.withRuleName
import io.github.toanhp123.finote.ui.cashentry.logic.withoutConfirms
import io.github.toanhp123.finote.ui.common.BaseViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

@HiltViewModel(assistedFactory = CashEntryViewModel.Factory::class)
class CashEntryViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        // Null: the sheet adds a transaction. Otherwise it edits this one.
        @Assisted("transaction") private val transactionId: String?,
        // Not null: the sheet books this failed inbox item (from-log mode). Then [transactionId] is null.
        @Assisted("inbox") private val inboxItemId: String?,
        // The type a new transaction starts with; ignored in edit and from-log mode, which take it from their source.
        @Assisted("type") startType: TransactionType?,
        private val observeUsableAccounts: ObserveUsableAccountsUseCase,
        private val observeCategories: ObserveCategoriesUseCase,
        private val observeTags: ObserveTagsUseCase,
        private val saveTag: SaveTagUseCase,
        private val startReader: CashEntryStartReader,
        private val addManualTransaction: AddManualTransactionUseCase,
        private val updateTransaction: UpdateTransactionUseCase,
        private val deleteTransaction: DeleteTransactionUseCase,
        private val unpairTransfer: UnpairTransferUseCase,
        private val bookInboxItem: BookInboxItemUseCase,
        private val dismissInboxItem: DismissInboxItemUseCase,
        private val ruleOffers: RuleOfferActions,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<CashEntryState, CashEntryIntent, CashEntryEffect>(
            CashEntryState(
                date = LocalDate.now(clock),
                type =
                    if (transactionId == null && inboxItemId == null) {
                        startType ?: TransactionType.EXPENSE
                    } else {
                        TransactionType.EXPENSE
                    },
                isEditing = transactionId != null,
                isLoading = transactionId != null || inboxItemId != null,
            ),
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(
                @Assisted("transaction") transactionId: String?,
                @Assisted("inbox") inboxItemId: String? = null,
                @Assisted("type") startType: TransactionType? = null,
            ): CashEntryViewModel
        }

        private var allCategories: List<Category> = emptyList()
        private var allTags: List<Tag> = emptyList()

        // The first read; the combine gives the same one with every list. Null until the first lists came.
        private var start: CashEntryStart? = null

        init {
            viewModelScope.launch {
                // The first read is inside the flow, so a failure reaches catch; the lists then stay empty.
                combine(
                    flow { emit(startReader.read(transactionId, inboxItemId)) },
                    observeUsableAccounts(),
                    observeCategories(),
                    observeTags(),
                ) { start, a, c, t -> CashEntryLists(start, a, c, t) }
                    .catchStorage {
                        // Save stays disabled with no accounts. Nothing is logged: accounts and notes are private.
                        if (state.value.isLoading) sendEffect(CashEntryEffect.Close)
                    }.collect { onLists(it.start, it.accounts, it.categories, it.tags) }
            }
        }

        @Suppress("CyclomaticComplexMethod") // why: a flat table of intents; each branch calls one reducer or helper
        override fun onIntent(intent: CashEntryIntent) {
            when (intent) {
                is CashEntryIntent.FormStep -> {
                    setState { afterForm(intent, allCategories, LocalDate.now(clock)) }
                }

                is CashEntryIntent.NoteChanged -> {
                    setState { copy(note = intent.note.take(MAX_NOTE_LENGTH)) }
                }

                CashEntryIntent.SaveClicked -> {
                    save()
                }

                CashEntryIntent.Dismissed -> {
                    setState { copy(isVisible = false) }
                }

                // Delete and unpair act in edit mode only, the adjustment and dismiss intents in from-log mode only.
                CashEntryIntent.DeleteClicked,
                CashEntryIntent.DeleteConfirmed,
                CashEntryIntent.DeleteDismissed,
                CashEntryIntent.UnpairClicked,
                CashEntryIntent.UnpairConfirmed,
                CashEntryIntent.UnpairDismissed,
                CashEntryIntent.AdjustmentConfirmed,
                CashEntryIntent.AdjustmentDismissed,
                CashEntryIntent.DismissFromCovered,
                -> {
                    onEdit(intent)
                    onInbox(intent)
                }

                is CashEntryIntent.RuleStep -> {
                    onRule(intent)
                }

                is CashEntryIntent.TagStep -> {
                    if (intent == CashEntryIntent.TagDraftSaved) saveTagDraft() else setState { afterTag(intent) }
                }
            }
        }

        private fun onLists(
            start: CashEntryStart,
            accountList: List<Account>,
            categoryList: List<Category>,
            tagList: List<Tag>,
        ) {
            allCategories = categoryList
            allTags = tagList
            // Create mode: the last choices seed the categories on the first lists only.
            val isFirst = this.start == null
            this.start = start
            when {
                inboxItemId != null -> onInboxLists(start.inbox, accountList, categoryList)
                transactionId == null -> setState { withCreateLists(start.choices, isFirst, accountList, categoryList) }
                state.value.isLoading -> onFirstEditLists(start, accountList, categoryList)
                else -> onLaterEditLists(accountList, categoryList)
            }
            setState { withLiveTags(tagList) }
        }

        // The row fills the form once. A row that cannot be edited, or whose account is gone, closes the screen.
        private fun onFirstEditLists(
            start: CashEntryStart,
            accountList: List<Account>,
            categoryList: List<Category>,
        ) {
            val row = start.row
            if (row == null || row.type == TransactionType.ADJUSTMENT || accountList.none { it.id == row.accountId }) {
                sendEffect(CashEntryEffect.Close)
                return
            }
            val category =
                CashEntryDefaults.pickCategory(categoryList, row.categoryId, row.type.toCategoryType(), row.categoryId)
            setState {
                filledFrom(row, accountList, categoryList.offeredFor(row.type, row.categoryId), category, clock)
                    .copy(isAutoPaired = start.isAutoPaired, keptCategoryId = row.categoryId)
                    .withRowTags(start.tagIds, allTags)
            }
        }

        // Never picks another account: a source that left the list ends the edit. Close is sent on the visible to
        // hidden step only, so it goes out once; the sheet may never report "settled hidden" itself.
        private fun onLaterEditLists(
            accountList: List<Account>,
            categoryList: List<Category>,
        ) {
            if (state.value.isVisible && accountList.none { it.id == state.value.selectedAccountId }) {
                sendEffect(CashEntryEffect.Close)
            }
            setState { withEditLists(accountList, categoryList) }
        }

        // The item fills the form once. An item that is gone ends the sheet with the "already handled" message.
        private fun onInboxLists(
            inbox: InboxSource?,
            accountList: List<Account>,
            categoryList: List<Category>,
        ) {
            when {
                inbox == null -> {
                    if (state.value.isVisible) {
                        setState { copy(isVisible = false) }
                        sendEffect(CashEntryEffect.ShowAlreadyHandled)
                        sendEffect(CashEntryEffect.Close)
                    }
                }

                state.value.isLoading -> {
                    setState { filledFromInbox(inbox, accountList, visible(inbox.prefill.type), clock) }
                }

                else -> {
                    setState { withInboxLists(accountList, categoryList) }
                }
            }
        }

        private fun visible(type: TransactionType): List<Category> =
            allCategories.offeredFor(type, state.value.keptCategoryId)

        private fun save() {
            val s = state.value
            val amount = (s.result as? AmountResult.Ok)?.amount
            val accountId = s.selectedAccountId
            if (!s.isSaveEnabled || amount == null || accountId == null) return
            if (start?.inbox != null) return saveInbox(null)
            // Destination and fee belong to a transfer only; a transfer has no category.
            val isTransfer = s.type == TransactionType.TRANSFER
            val categoryId = if (isTransfer) null else s.selectedCategoryIds[s.type]
            val toId = if (isTransfer) s.destinationId else null
            val fee = if (isTransfer) s.fee else 0L
            val offer = start?.row?.ruleOffer(s.type, s.note, categoryId)
            leaveAfter(offer) {
                if (transactionId == null) {
                    val tags = s.selectedTagIds
                    addManualTransaction(amount, s.type, accountId, categoryId, s.date, s.note, toId, fee, tags)
                } else {
                    val fields = TransactionFields(amount, fee, s.type, accountId, toId, categoryId)
                    updateTransaction(transactionId, s.toEdit(fields))
                }
            }
        }

        // The name is saved as typed; a refusal or a storage failure keeps the dialog open. A second tap does nothing.
        private fun saveTagDraft() {
            val draft = state.value.tagDraft?.takeUnless { it.isSaving } ?: return
            setState { draftSaving() }
            launchCatching(onStorageError = { setState { draftWriteFailed() } }) {
                val outcome = saveTag(null, draft.name, draft.color)
                setState { afterTagSaved(outcome) }
            }
        }

        // From-log mode never calls AddManualTransactionUseCase: one use case books the item and settles its logs.
        // [confirmation] is null on a plain Save and the dialog's token after a confirm; the use case checks it
        // against the current account and time and asks again when they differ.
        private fun saveInbox(confirmation: AdjustmentToken?) {
            val inbox = start?.inbox ?: return
            val booking = state.value.toInboxBooking(inbox, clock.zone) ?: return
            val offer = inbox.ruleOffer(booking)
            setState { busy().copy(isCoveredNotice = false, pendingConfirmation = null) }
            launchCatching(onStorageError = { showSaveError() }) {
                val result = bookInboxItem(booking, confirmation)
                if (result == BookInboxResult.Booked) showOffer(offer) else setState { afterBooking(result) }
                if (result == BookInboxResult.AlreadyHandled) sendEffect(CashEntryEffect.ShowAlreadyHandled)
            }
        }

        // The adjustment and dismiss intents. Anything else, and any intent outside from-log mode or while a save
        // runs, does nothing.
        private fun onInbox(intent: CashEntryIntent) {
            val inbox = start?.inbox?.takeUnless { state.value.isSaving } ?: return
            when (intent) {
                CashEntryIntent.AdjustmentConfirmed -> state.value.pendingConfirmation?.let { saveInbox(it) }
                CashEntryIntent.AdjustmentDismissed -> setState { copy(pendingConfirmation = null) }
                CashEntryIntent.DismissFromCovered -> dismissInbox(inbox)
                else -> return
            }
        }

        // Dismissed or already handled, the sheet leaves; only the second says why.
        private fun dismissInbox(inbox: InboxSource) {
            setState { busy() }
            launchCatching(onStorageError = { showSaveError() }) {
                if (!dismissInboxItem(inbox.item.id, inbox.item.logIds)) sendEffect(CashEntryEffect.ShowAlreadyHandled)
                setState { copy(isVisible = false) }
            }
        }

        // Runs [action] with the sheet busy and both confirm dialogs closed: Ok hides the sheet, or shows the rule step
        // for [offer] (isSaving stays true either way so a second save cannot run), Err shows the save error.
        private fun leaveAfter(
            offer: RuleOfferState? = null,
            action: suspend () -> Outcome<*, TransactionError>,
        ) {
            setState { busy().withoutConfirms() }
            launchCatching(onStorageError = { showSaveError() }) {
                when (val outcome = action()) {
                    is Outcome.Ok -> showOffer(offer)
                    is Outcome.Err -> showSaveError(saveErrorOf(outcome.error))
                }
            }
        }

        // The delete and unpair intents. Anything else, and any intent in create mode or while a save runs, does
        // nothing.
        private fun onEdit(intent: CashEntryIntent) {
            if (transactionId == null || state.value.isSaving) return
            when (intent) {
                CashEntryIntent.DeleteClicked -> setState { copy(isDeleteConfirmOpen = true) }
                CashEntryIntent.DeleteConfirmed -> leaveAfter { deleteTransaction(transactionId) }
                CashEntryIntent.UnpairClicked -> setState { copy(isUnpairConfirmOpen = true) }
                CashEntryIntent.UnpairConfirmed -> leaveAfter { unpairTransfer(transactionId) }
                CashEntryIntent.DeleteDismissed, CashEntryIntent.UnpairDismissed -> setState { withoutConfirms() }
                else -> return
            }
        }

        // The rule step after a save. Skip leaves even during a rule write (the row is saved); the rest waits for it.
        private fun onRule(intent: CashEntryIntent.RuleStep) {
            val offer = state.value.ruleOffer ?: return
            if (offer.isSaving && intent != CashEntryIntent.RuleSkipped) return
            when (intent) {
                is CashEntryIntent.RuleKeywordChanged -> showOffer(offer.withKeyword(intent.text))
                is CashEntryIntent.RuleNameChanged -> setState { withRuleName(intent.text) }
                CashEntryIntent.RuleSaveClicked -> writeRule { ruleOffers.save(offer) }
                CashEntryIntent.BulkApplyConfirmed -> writeRule { ruleOffers.applyToPast(offer) }
                CashEntryIntent.RuleSkipped, CashEntryIntent.BulkApplyDismissed -> setState { copy(isVisible = false) }
            }
        }

        // Shows [offer], then whether its keyword is a user rule already; until then, or after a failed look-up, it
        // offers Create. Null: nothing to offer, the sheet leaves.
        private fun showOffer(offer: RuleOfferState?) {
            setState { if (offer == null) copy(isVisible = false) else copy(ruleOffer = offer) }
            if (offer != null) launchCatching(onStorageError = {}) { setState(ruleOffers.lookUp(offer)) }
        }

        // The step is busy while [write] runs, so a second tap does nothing. A storage failure keeps it with the error.
        private fun writeRule(write: suspend () -> CashEntryState.() -> CashEntryState) {
            val offer = state.value.ruleOffer ?: return
            setState { ruleWriting(offer) }
            launchCatching(onStorageError = { setState { ruleWriteFailed(offer) } }) { setState(write()) }
        }

        private fun showSaveError(error: CashEntrySaveError = CashEntrySaveError.GENERIC) =
            setState { copy(isSaving = false, saveError = error) }

        companion object {
            const val MAX_NOTE_LENGTH = 200
        }
    }
