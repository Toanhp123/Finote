package io.github.toanhp123.finote.ui.settings.capture

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.notification.usecase.CheckRulesNowUseCase
import io.github.toanhp123.finote.domain.notification.usecase.DeleteAdKeywordUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveAdKeywordsUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveParserRulesUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleCheckingUseCase
import io.github.toanhp123.finote.domain.notification.usecase.ObserveRuleUpdateStatusUseCase
import io.github.toanhp123.finote.domain.notification.usecase.SetRuleAutoUpdateUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.settings.logic.summarizeBanks
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationCaptureSettingsViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them hides the deps
    @Inject
    constructor(
        observeStatus: ObserveRuleUpdateStatusUseCase,
        observeRules: ObserveParserRulesUseCase,
        observeChecking: ObserveRuleCheckingUseCase,
        observeKeywords: ObserveAdKeywordsUseCase,
        private val checkRulesNow: CheckRulesNowUseCase,
        private val setAutoUpdate: SetRuleAutoUpdateUseCase,
        private val deleteKeyword: DeleteAdKeywordUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<
            NotificationCaptureSettingsState,
            NotificationCaptureSettingsIntent,
            NotificationCaptureSettingsEffect,
        >(NotificationCaptureSettingsState(), isDebuggable) {
        private val retry = LoadRetry { sendEffect(NotificationCaptureSettingsEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    combine(observeRules(), observeKeywords()) { rules, keywords ->
                        summarizeBanks(rules) to keywords
                    }.catchStorage {
                        // Ends this run only; the user's Retry starts the next. Nothing is logged: rules are data.
                        // The key is fixed, so a failure with the banks on screen is a reload failure (same-key
                        // rule).
                        if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                    }.collect { (banks, keywords) ->
                        setState { copy(isLoading = false, hasError = false, banks = banks, adKeywords = keywords) }
                    }
                }
            }
            // The two below are not part of the storage chain: a failure keeps their last value and is not a load
            // failure. The status comes from preferences, so the switch moves whatever the banks do.
            viewModelScope.launch {
                observeStatus()
                    // The defaults stay, but the switch shows: a skeleton that never resolves is worse than a default.
                    .catchStorage { setState { copy(isStatusLoaded = true) } }
                    .collect { status ->
                        setState {
                            copy(
                                isStatusLoaded = true,
                                isAutoUpdateEnabled = status.isAutoUpdateEnabled,
                                lastCheck = status.lastCheck,
                            )
                        }
                    }
            }
            // Only the spinner of the check button.
            viewModelScope.launch {
                observeChecking()
                    .catchStorage {}
                    .collect { value -> setState { copy(isChecking = value) } }
            }
        }

        // The banks and keywords are on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: NotificationCaptureSettingsIntent) {
            when (intent) {
                NotificationCaptureSettingsIntent.AccessClicked -> {
                    sendEffect(NotificationCaptureSettingsEffect.OpenListenerSettings)
                }

                is NotificationCaptureSettingsIntent.AutoUpdateToggled -> {
                    viewModelScope.launch { setAutoUpdate(intent.isEnabled) }
                }

                NotificationCaptureSettingsIntent.CheckNowClicked -> {
                    if (!state.value.isChecking) checkRulesNow()
                }

                is NotificationCaptureSettingsIntent.AdKeywordDeleteClicked -> {
                    launchCatching(onStorageError = { sendEffect(NotificationCaptureSettingsEffect.ActionFailed) }) {
                        deleteKeyword(intent.keywordId)
                    }
                }

                NotificationCaptureSettingsIntent.BackClicked -> {
                    sendEffect(NotificationCaptureSettingsEffect.Close)
                }

                NotificationCaptureSettingsIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                NotificationCaptureSettingsIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }
    }
