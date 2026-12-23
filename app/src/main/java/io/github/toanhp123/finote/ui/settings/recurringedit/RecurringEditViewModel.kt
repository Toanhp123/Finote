package io.github.toanhp123.finote.ui.settings.recurringedit

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.common.Outcome
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.domain.recurring.model.SaveRecurringResult
import io.github.toanhp123.finote.domain.recurring.service.firstTracked
import io.github.toanhp123.finote.domain.recurring.usecase.DeleteRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.ObserveRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SaveRecurringPlanUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SetRecurringPlanActiveUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerMessage
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.PeriodAnswerActions
import io.github.toanhp123.finote.ui.settings.recurring.logic.edited
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditMessage
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.isNewSchedule
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.normalized
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toPlanDraft
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Creates a plan ([id] null) or edits one. The form is filled once from the stored plan; later emissions update the
 * history and the pickers, never what the user typed.
 */
@HiltViewModel(assistedFactory = RecurringEditViewModel.Factory::class)
class RecurringEditViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        @Assisted private val id: String?,
        private val observePlan: ObserveRecurringPlanUseCase,
        private val observeAccounts: ObserveAccountsUseCase,
        private val observeCategories: ObserveCategoriesUseCase,
        private val savePlan: SaveRecurringPlanUseCase,
        private val setActive: SetRecurringPlanActiveUseCase,
        private val deletePlan: DeleteRecurringPlanUseCase,
        private val actions: PeriodAnswerActions,
        private val currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<RecurringEditState, RecurringEditIntent, RecurringEditEffect>(
            RecurringEditState(id = id, today = currentDay.date.value),
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(id: String?): RecurringEditViewModel
        }

        // Held while the notification permission is asked.
        private var savedMessage: RecurringEditMessage? = null

        // Set before an own delete, so the plan vanishing from the database is not reported as done elsewhere.
        private var isDeleting = false
        private var isClosed = false

        init {
            load()
            viewModelScope.launch {
                currentDay.date.collect { day -> setState { copy(today = day) } }
            }
        }

        // A failure without the form on screen offers a Retry. A failed collection has ended, so never two run.
        private fun load() {
            viewModelScope.launch {
                val plan = id?.let(observePlan::invoke) ?: flowOf(null)
                combine(plan, observeAccounts(), observeCategories()) { detail, accounts, categories ->
                    Triple(detail, accounts, categories)
                }.catchStorage {
                    if (state.value.draft == null) {
                        setState { copy(hasError = true) }
                    } else {
                        sendEffect(RecurringEditEffect.Answered(AnswerMessage.LOAD_FAILED))
                    }
                }.collect { (detail, accounts, categories) -> onLoaded(detail, accounts, categories) }
            }
        }

        private fun onLoaded(
            detail: RecurringPlanDetail?,
            accounts: List<Account>,
            categories: List<Category>,
        ) {
            if (id != null && detail == null) {
                if (!isDeleting) close(RecurringEditMessage.Gone)
                return
            }
            setState {
                val filled = draft ?: detail?.plan?.toEditDraft() ?: RecurringEditDraft(startDate = today)
                copy(detail = detail, accounts = accounts, categories = categories).withDraft(filled)
            }
        }

        private fun RecurringEditState.withDraft(next: RecurringEditDraft): RecurringEditState {
            val isTracked = firstTracked(next.accountIds, accounts.associateBy { it.id }) != null
            return copy(draft = next.normalized(isTracked))
        }

        override fun onIntent(intent: RecurringEditIntent) {
            when (intent) {
                is RecurringEditIntent.DraftChanged -> {
                    setState { withDraft(intent.draft).copy(error = null, picker = null) }
                }

                is RecurringEditIntent.PickerOpened -> {
                    setState { copy(picker = intent.picker) }
                }

                RecurringEditIntent.PickerDismissed -> {
                    setState { copy(picker = null) }
                }

                RecurringEditIntent.SaveClicked -> {
                    save()
                }

                RecurringEditIntent.ActiveToggled -> {
                    toggleActive()
                }

                RecurringEditIntent.DeleteClicked -> {
                    if (!state.value.isBusy) setState { copy(isDeleteAsked = true) }
                }

                RecurringEditIntent.DeleteDismissed -> {
                    setState { copy(isDeleteAsked = false) }
                }

                RecurringEditIntent.DeleteConfirmed -> {
                    delete()
                }

                RecurringEditIntent.PermissionAnswered -> {
                    close(savedMessage)
                }

                RecurringEditIntent.RetryClicked -> {
                    retry()
                }

                is RecurringEditIntent.PeriodClicked -> {
                    openSheet(intent.periodId)
                }

                is RecurringEditIntent.ReopenClicked -> {
                    reopen(intent.periodId)
                }

                is RecurringEditIntent.Answer -> {
                    answer(intent.intent)
                }
            }
        }

        private fun retry() {
            if (!state.value.hasError) return
            setState { copy(hasError = false) }
            load()
        }

        private fun save() {
            val draft = state.value.draft ?: return
            if (state.value.isBusy || !draft.isSaveable) return
            // Read before the write: the database then emits the new plan.
            val isNewSchedule = draft.isNewSchedule(state.value.detail?.plan)
            write {
                when (val outcome = savePlan(draft.toPlanDraft(id))) {
                    is Outcome.Ok -> saved(outcome.value, isNewSchedule)
                    is Outcome.Err -> setState { copy(isBusy = false, error = outcome.error.toEditError(draft)) }
                }
            }
        }

        // Another edit skips the open period in the next due date, so only a new schedule says it.
        private fun saved(
            result: SaveRecurringResult,
            isNewSchedule: Boolean,
        ) {
            savedMessage = RecurringEditMessage.Saved(result.nextDueDate).takeIf { isNewSchedule }
            if (result.shouldAskNotificationPermission) {
                sendEffect(RecurringEditEffect.AskNotificationPermission)
            } else {
                close(savedMessage)
            }
        }

        private fun toggleActive() {
            val plan = state.value.detail?.plan ?: return
            if (state.value.isBusy) return
            write {
                val outcome = setActive(plan.id, !plan.isActive)
                val error = RecurringEditError.FAILED.takeIf { outcome is Outcome.Err }
                setState { copy(isBusy = false, error = error) }
            }
        }

        private fun delete() {
            val plan = state.value.detail?.plan ?: return
            if (state.value.isBusy || !state.value.isDeleteAsked) return
            setState { copy(isDeleteAsked = false) }
            isDeleting = true
            write {
                // The only refusal is a plan that is already gone.
                val outcome = deletePlan(plan.id)
                close(RecurringEditMessage.Gone.takeIf { outcome is Outcome.Err })
            }
        }

        private fun write(block: suspend () -> Unit) {
            setState { copy(isBusy = true, error = null) }
            launchCatching(
                onStorageError = {
                    isDeleting = false
                    setState { copy(isBusy = false, error = RecurringEditError.FAILED) }
                },
            ) { block() }
        }

        private fun close(message: RecurringEditMessage?) {
            if (isClosed) return
            isClosed = true
            sendEffect(RecurringEditEffect.Close(message))
        }

        private fun reopen(periodId: String) {
            if (state.value.isBusy) return
            setState { copy(isBusy = true) }
            launchCatching(
                onStorageError = {
                    setState { copy(isBusy = false) }
                    sendEffect(RecurringEditEffect.Answered(AnswerMessage.FAILED))
                },
            ) {
                val message = actions.reopen(periodId)
                setState { copy(isBusy = false) }
                message?.let { sendEffect(RecurringEditEffect.Answered(it)) }
            }
        }

        private fun openSheet(periodId: String) {
            val detail = state.value.detail ?: return
            val period = detail.periods.find { it.id == periodId && it.status == PeriodStatus.OPEN } ?: return
            val sheet = AnswerSheetState(detail.plan, period, currentDay.date.value)
            setState { copy(sheet = sheet) }
            launchCatching(onStorageError = { closeSheet(AnswerMessage.LOAD_FAILED) }) {
                val loaded = actions.load(sheet)
                if (isOpen(periodId)) setState { copy(sheet = loaded) }
            }
        }

        private fun answer(intent: AnswerIntent) {
            val sheet = state.value.sheet ?: return
            when (intent) {
                AnswerIntent.Dismissed -> setState { copy(sheet = null) }
                is AnswerIntent.Edit -> setState { copy(sheet = sheet.edited(intent)) }
                is AnswerIntent.Save -> answerWith(sheet, intent)
            }
        }

        private fun answerWith(
            sheet: AnswerSheetState,
            intent: AnswerIntent.Save,
        ) {
            val saving = actions.startSaving(sheet) ?: return
            setState { copy(sheet = saving) }
            // Storage errors are handled in the actions; this is for a bug in a release build.
            launchCatching(onStorageError = { closeSheet(AnswerMessage.FAILED) }) {
                val result = actions.save(saving, intent)
                // Closed meanwhile: it stays closed, and only the message is left.
                if (isOpen(sheet.period.id)) setState { copy(sheet = result.sheet) }
                result.message?.let { sendEffect(RecurringEditEffect.Answered(it)) }
            }
        }

        private fun isOpen(periodId: String) =
            state.value.sheet
                ?.period
                ?.id == periodId

        private fun closeSheet(message: AnswerMessage) {
            setState { copy(sheet = null) }
            sendEffect(RecurringEditEffect.Answered(message))
        }
    }
