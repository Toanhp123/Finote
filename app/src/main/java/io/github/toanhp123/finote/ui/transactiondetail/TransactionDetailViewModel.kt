package io.github.toanhp123.finote.ui.transactiondetail

import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.notification.usecase.GetNotificationLogUseCase
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.usecase.GetOpenedTransactionUseCase
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import kotlinx.coroutines.flow.first

/** Reads the row [id] once: every action on it closes the sheet, so it never shows an old value. */
@HiltViewModel(assistedFactory = TransactionDetailViewModel.Factory::class)
class TransactionDetailViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        private val getOpened: GetOpenedTransactionUseCase,
        private val observeAccounts: ObserveAccountsUseCase,
        private val observeCategories: ObserveCategoriesUseCase,
        private val observeTags: ObserveTagsUseCase,
        private val getTagIds: GetTransactionTagIdsUseCase,
        private val getNotificationLog: GetNotificationLogUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<TransactionDetailState, TransactionDetailIntent, TransactionDetailEffect>(
            TransactionDetailState(),
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(id: String): TransactionDetailViewModel
        }

        init {
            load()
        }

        override fun onIntent(intent: TransactionDetailIntent) {
            when (intent) {
                TransactionDetailIntent.EditClicked -> edit()
                TransactionDetailIntent.Dismissed -> setState { copy(isVisible = false) }
                TransactionDetailIntent.RetryClicked -> if (state.value.hasError) load()
            }
        }

        private fun edit() {
            if (state.value.opened
                    ?.actions
                    ?.contains(TransactionAction.EDIT) == true
            ) {
                sendEffect(TransactionDetailEffect.OpenEditor(EditTransaction(id)))
            }
        }

        private fun load() {
            setState { copy(hasError = false) }
            launchCatching(onStorageError = { setState { copy(hasError = true) } }) {
                val opened = getOpened(id)
                if (opened == null) {
                    sendEffect(TransactionDetailEffect.Close)
                    return@launchCatching
                }
                val tagIds = getTagIds(id)
                val tags = observeTags().first().filter { it.id in tagIds }
                val accounts = observeAccounts().first().associateBy { it.id }
                val categories = observeCategories().first().associateBy { it.id }
                // A dropped secret leaves a log with no text: there is nothing to show.
                val source =
                    opened.transaction.notificationLogId
                        ?.let { getNotificationLog(it) }
                        ?.takeIf { it.title.isNotBlank() || it.content.isNotBlank() }
                        ?.let { SourceText(it.title, it.content) }
                setState {
                    copy(
                        opened = opened,
                        tags = tags,
                        accountsById = accounts,
                        categoriesById = categories,
                        source = source,
                    )
                }
            }
        }
    }
