package io.github.toanhp123.finote.ui.settings.logs

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.notification.usecase.ObserveNotificationLogsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.logic.summarizeBanks
import io.github.toanhp123.finote.ui.settings.logs.logic.corpusSampleJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationLogsViewModel
    @Inject
    constructor(
        observeLogs: ObserveNotificationLogsUseCase,
        observeRules: ObserveParserRulesUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<NotificationLogsState, NotificationLogsIntent, NotificationLogsEffect>(
            NotificationLogsState(),
            isDebuggable,
        ) {
        private val retry = LoadRetry { sendEffect(NotificationLogsEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                // Each Retry restarts the chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    observeLogs()
                        .catchStorage {
                            // Ends this run only; the user's Retry starts the next. Nothing is logged: notifications
                            // are private. The key is fixed, so a failure with the list on screen is a reload
                            // failure (same-key rule).
                            if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                        }.collect { logs ->
                            setState {
                                // The open sheet follows its log through list changes and closes when it is gone.
                                copy(
                                    isLoading = false,
                                    hasError = false,
                                    logs = logs,
                                    selected = selected?.let { open -> logs.firstOrNull { it.id == open.id } },
                                )
                            }
                        }
                }
            }
            collectInto(observeRules()) { rules ->
                copy(bankNames = summarizeBanks(rules).associate { it.packageName to it.bankName })
            }
        }

        private fun <T> collectInto(
            flow: Flow<T>,
            reduce: NotificationLogsState.(T) -> NotificationLogsState,
        ) {
            viewModelScope.launch {
                flow
                    .catchStorage {
                        // A bank without a name shows its package. Nothing is logged: rules are data.
                    }.collect { value -> setState { reduce(value) } }
            }
        }

        // The list is on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: NotificationLogsIntent) {
            when (intent) {
                is NotificationLogsIntent.LogClicked -> {
                    val log = state.value.logs.firstOrNull { it.id == intent.id }
                    if (log != null) setState { copy(selected = log) }
                }

                NotificationLogsIntent.SheetDismissed -> {
                    setState { copy(selected = null) }
                }

                NotificationLogsIntent.CopyClicked -> {
                    val current = state.value
                    val log = current.selected?.takeIf { current.isCopyEnabled } ?: return
                    sendEffect(NotificationLogsEffect.CopySample(corpusSampleJson(log)))
                }

                NotificationLogsIntent.BackClicked -> {
                    sendEffect(NotificationLogsEffect.Close)
                }

                NotificationLogsIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                NotificationLogsIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }
    }
