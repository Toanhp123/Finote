package io.github.toanhp123.finote.ui.transactionmenu

import androidx.navigation3.runtime.NavKey
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.GetOpenedTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.domain.trash.error.UndoError
import io.github.toanhp123.finote.domain.trash.usecase.DeleteWithUndoUseCase
import io.github.toanhp123.finote.domain.trash.usecase.UndoDeleteUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import io.github.toanhp123.finote.ui.navigation.RecordRefund
import kotlinx.coroutines.Job
import javax.inject.Inject

@HiltViewModel
class TransactionMenuViewModel
    @Inject
    constructor(
        private val getOpened: GetOpenedTransactionUseCase,
        private val deleteTransaction: DeleteTransactionUseCase,
        private val deleteWithUndo: DeleteWithUndoUseCase,
        private val undoDelete: UndoDeleteUseCase,
        private val unpairTransfer: UnpairTransferUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<TransactionMenuState, TransactionMenuIntent, TransactionMenuEffect>(
            TransactionMenuState(),
            isDebuggable,
        ) {
        private var read: Job? = null

        override fun onIntent(intent: TransactionMenuIntent) {
            when (intent) {
                is TransactionMenuIntent.MenuRequested -> open(intent.id)
                TransactionMenuIntent.MenuDismissed -> close()
                is TransactionMenuIntent.ActionPicked -> pick(intent.action)
                TransactionMenuIntent.ConfirmAccepted -> accept()
                TransactionMenuIntent.ConfirmDismissed -> setState { copy(confirm = null) }
                is TransactionMenuIntent.DeleteRequested -> delete(intent.id)
                is TransactionMenuIntent.UndoClicked -> undo(intent.id)
                is TransactionMenuIntent.OfferEnded -> endOffer(intent.id)
            }
        }

        private fun open(id: String) {
            close()
            val onFailure = {
                sendEffect(TransactionMenuEffect.CloseDetail(id))
                showError(TransactionMenuError.LOAD)
            }
            read =
                launchCatching(onStorageError = onFailure) {
                    val opened = getOpened(id)
                    if (opened == null || opened.actions.isEmpty()) {
                        sendEffect(TransactionMenuEffect.CloseDetail(id))
                    } else {
                        setState { copy(menu = opened) }
                    }
                }
        }

        private fun close() {
            read?.cancel()
            setState { copy(menu = null) }
        }

        private fun pick(action: TransactionAction) {
            val menu = state.value.menu?.takeIf { action in it.actions } ?: return
            close()
            val id = menu.transaction.id
            when (action) {
                TransactionAction.EDIT -> {
                    openEditor(EditTransaction(id))
                }

                TransactionAction.CHANGE_CATEGORY -> {
                    openEditor(EditTransaction(id, shouldStartOnCategory = true))
                }

                TransactionAction.RECORD_REFUND -> {
                    openEditor(RecordRefund(id))
                }

                TransactionAction.UNPAIR -> {
                    ask(id, MenuConfirmKind.UNPAIR)
                }

                TransactionAction.DELETE -> {
                    // A correction has no undo, so it still asks.
                    if (menu.transaction.type == TransactionType.ADJUSTMENT) {
                        ask(id, MenuConfirmKind.DELETE_ADJUSTMENT)
                    } else {
                        sendEffect(TransactionMenuEffect.CloseDetail(id))
                        delete(id)
                    }
                }
            }
        }

        private fun openEditor(key: NavKey) = sendEffect(TransactionMenuEffect.OpenEditor(key))

        private fun ask(
            id: String,
            kind: MenuConfirmKind,
        ) {
            sendEffect(TransactionMenuEffect.CloseDetail(id))
            setState { copy(confirm = MenuConfirm(id, kind)) }
        }

        // The question is cleared before the write starts, so a second tap finds nothing to accept.
        private fun accept() {
            val confirm = state.value.confirm ?: return
            setState { copy(confirm = null) }
            when (confirm.kind) {
                MenuConfirmKind.DELETE_ADJUSTMENT -> deleteAdjustment(confirm.id)
                MenuConfirmKind.UNPAIR -> unpair(confirm.id)
            }
        }

        // Only a delete that wrote replaces the offer: a failed or empty one keeps the way back to the one before.
        private fun delete(id: String) {
            val onFailure = {
                showError(TransactionMenuError.DELETE)
                settle(id, isDeleted = false)
            }
            launchCatching(onStorageError = onFailure) {
                when (val result = deleteWithUndo(id)) {
                    is Outcome.Ok -> {
                        result.value?.let { setState { copy(offer = it) } }
                        settle(id, isDeleted = true)
                    }

                    is Outcome.Err -> {
                        onFailure()
                    }
                }
            }
        }

        // Only the last delete can be undone, and this one cannot, so it ends the offer.
        private fun deleteAdjustment(id: String) {
            launchCatching(onStorageError = { showError(TransactionMenuError.DELETE) }) {
                when (deleteTransaction(id)) {
                    is Outcome.Ok -> setState { copy(offer = null) }
                    is Outcome.Err -> showError(TransactionMenuError.DELETE)
                }
            }
        }

        // The offer is taken before the write starts, so a second tap finds nothing to undo.
        private fun undo(id: String) {
            val offer = state.value.offer?.takeIf { it.receipt.row.id == id } ?: return
            setState { copy(offer = null) }
            launchCatching(onStorageError = { showError(TransactionMenuError.UNDO) }) {
                when (val result = undoDelete(offer.receipt)) {
                    is Outcome.Ok -> {
                        settle(id, isDeleted = false)
                    }

                    is Outcome.Err -> {
                        val isChanged = result.error == UndoError.CHANGED
                        showError(if (isChanged) TransactionMenuError.UNDO_CHANGED else TransactionMenuError.UNDO)
                    }
                }
            }
        }

        private fun endOffer(id: String) =
            setState {
                if (offer?.receipt?.row?.id == id) copy(offer = null) else this
            }

        private fun settle(
            id: String,
            isDeleted: Boolean,
        ) = sendEffect(TransactionMenuEffect.DeleteSettled(id, isDeleted))

        private fun unpair(id: String) {
            launchCatching(onStorageError = { showError(TransactionMenuError.UNPAIR) }) {
                val result = unpairTransfer(id)
                if (result is Outcome.Err) {
                    val isAccount = result.error == TransactionError.AccountUnusable
                    showError(if (isAccount) TransactionMenuError.ACCOUNT_UNUSABLE else TransactionMenuError.UNPAIR)
                }
            }
        }

        private fun showError(error: TransactionMenuError) = sendEffect(TransactionMenuEffect.ShowError(error))
    }
