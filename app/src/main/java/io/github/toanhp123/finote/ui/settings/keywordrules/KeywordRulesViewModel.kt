package io.github.toanhp123.finote.ui.settings.keywordrules

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveKeywordRulesUseCase
import io.github.toanhp123.finote.domain.category.usecase.SetSystemRuleActiveUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.navigation.EditKeywordRule
import io.github.toanhp123.finote.ui.settings.keywordrules.logic.KeywordRuleItem
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KeywordRulesViewModel
    @Inject
    constructor(
        observeRules: ObserveKeywordRulesUseCase,
        observeCategories: ObserveCategoriesUseCase,
        private val setSystemActive: SetSystemRuleActiveUseCase,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<KeywordRulesState, KeywordRulesIntent, KeywordRulesEffect>(KeywordRulesState(), isDebuggable) {
        private val retry = LoadRetry { sendEffect(KeywordRulesEffect.LoadFailed) }

        init {
            viewModelScope.launch {
                // Each Retry restarts the whole chain, so a cold source that failed is subscribed again.
                retry.collectRuns {
                    combine(observeRules(), observeCategories()) { rules, categories ->
                        val byId = categories.associateBy { it.id }
                        rules.map { KeywordRuleItem(it, byId[it.categoryId]) }.partition { it.rule.isUserDefined }
                    }.catchStorage {
                        // Ends this run only; the user's Retry starts the next. The key is fixed, so a failure with
                        // the rules on screen is a reload failure (same-key rule).
                        if (isShown()) retry.loadFailed() else setState { copy(isLoading = false, hasError = true) }
                    }.collect { (user, system) ->
                        setState {
                            copy(
                                isLoading = false,
                                hasError = false,
                                user = user.sortedByDescending { it.rule.createdAt },
                                system = system.sortedBy { it.rule.normalizedKeyword },
                            )
                        }
                    }
                }
            }
        }

        // The rules are on screen: not loading, not an error.
        private fun isShown() = with(state.value) { !isLoading && !hasError }

        override fun onIntent(intent: KeywordRulesIntent) {
            when (intent) {
                KeywordRulesIntent.AddClicked -> {
                    sendEffect(KeywordRulesEffect.OpenEditRule(EditKeywordRule()))
                }

                is KeywordRulesIntent.RuleClicked -> {
                    sendEffect(KeywordRulesEffect.OpenEditRule(EditKeywordRule(intent.id)))
                }

                is KeywordRulesIntent.SystemRuleToggled -> {
                    launchCatching(onStorageError = { sendEffect(KeywordRulesEffect.ActionFailed) }) {
                        setSystemActive(intent.id, intent.isActive)
                    }
                }

                KeywordRulesIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                KeywordRulesIntent.Resumed -> {
                    retry.restartIfFailed()
                }
            }
        }
    }
