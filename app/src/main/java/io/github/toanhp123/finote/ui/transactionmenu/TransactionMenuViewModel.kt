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
                    val isAdjustment = menu.transaction.type == TransactionType.ADJUSTMENT
                    ask(id, if (isAdjustment) MenuConfirmKind.DELETE_ADJUSTMENT else MenuConfirmKind.DELETE)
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
                MenuConfirmKind.DELETE, MenuConfirmKind.DELETE_ADJUSTMENT -> delete(confirm.id)
                MenuConfirmKind.UNPAIR -> unpair(confirm.id)
            }
        }

        private fun delete(id: String) {
            launchCatching(onStorageError = { showError(TransactionMenuError.DELETE) }) {
                if (deleteTransaction(id) is Outcome.Err) showError(TransactionMenuError.DELETE)
            }
        }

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
