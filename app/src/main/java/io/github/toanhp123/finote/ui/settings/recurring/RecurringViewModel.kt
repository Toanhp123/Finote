package io.github.toanhp123.finote.ui.settings.recurring

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.recurring.usecase.ObserveRecurringUseCase
import io.github.toanhp123.finote.domain.recurring.usecase.SyncRecurringUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerMessage
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.PeriodAnswerActions
import io.github.toanhp123.finote.ui.settings.recurring.logic.edited
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RecurringViewModel
    @Inject
    constructor(
        observeRecurring: ObserveRecurringUseCase,
        sync: SyncRecurringUseCase,
        private val actions: PeriodAnswerActions,
        private val currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<RecurringState, RecurringIntent, RecurringEffect>(RecurringState(), isDebuggable) {
        private val retry = LoadRetry { sendEffect(RecurringEffect.LoadFailed) }

        init {
            // A payment recorded elsewhere pays its period now. A failure shows nothing: the worker syncs again.
            launchCatching(onStorageError = {}) { sync() }
            viewModelScope.launch {
                retry.collectRuns {
                    currentDay.date
                        .flatMapLatest { today -> observeRecurring(today) }
                        .catchStorage {
                            if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                        }.collect { overview ->
                            setState { copy(isLoading = false, hasError = false, overview = overview) }
                        }
                }
            }
        }

        // The plans are on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: RecurringIntent) {
            when (intent) {
                RecurringIntent.AddClicked -> {
                    sendEffect(RecurringEffect.OpenPlan(null))
                }

                is RecurringIntent.PlanClicked -> {
                    sendEffect(RecurringEffect.OpenPlan(intent.planId))
                }

                is RecurringIntent.QuestionClicked -> {
                    openSheet(intent.periodId)
                }

                is RecurringIntent.Answer -> {
                    answer(intent.intent)
                }

                RecurringIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                RecurringIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }

        private fun openSheet(periodId: String) {
            val item =
                state.value.overview.questions
                    .find { it.period.id == periodId } ?: return
            val sheet = AnswerSheetState(item.plan, item.period, currentDay.date.value)
            setState { copy(sheet = sheet) }
            launchCatching(onStorageError = { closeSheet(AnswerMessage.LOAD_FAILED) }) {
                val loaded = actions.load(sheet)
                if (isOpen(periodId)) setState { copy(sheet = loaded) }
            }
        }

        private fun answer(intent: AnswerIntent) {
            val sheet = state.value.sheet ?: return
            when (intent) {
                AnswerIntent.Dismissed -> {
                    setState { copy(sheet = null) }
                }

                is AnswerIntent.Edit -> {
                    setState { copy(sheet = sheet.edited(intent)) }
                }

                is AnswerIntent.Save -> {
                    save(sheet, intent)
                }
            }
        }

        private fun save(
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
                result.message?.let { sendEffect(RecurringEffect.Answered(it)) }
            }
        }

        private fun isOpen(periodId: String) =
            state.value.sheet
                ?.period
                ?.id == periodId

        private fun closeSheet(message: AnswerMessage) {
            setState { copy(sheet = null) }
            sendEffect(RecurringEffect.Answered(message))
        }
    }
