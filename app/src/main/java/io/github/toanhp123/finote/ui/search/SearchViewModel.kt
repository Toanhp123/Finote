package io.github.toanhp123.finote.ui.search

import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.search.usecase.ObserveSearchResultsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.search.logic.isOpenableFromSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

private const val TEXT_DELAY_MILLIS = 150L

/**
 * Searches the ledger by the typed text and the chips. A chip change runs at once; typed text waits
 * [TEXT_DELAY_MILLIS] after the last key, and clearing the text does not wait. A tag id opens the screen with that tag
 * chosen, so a tag is also a report.
 */
@HiltViewModel(assistedFactory = SearchViewModel.Factory::class)
class SearchViewModel
    @Suppress("LongParameterList") // why: Hilt injects one collaborator per use case; grouping them would hide the deps
    @AssistedInject
    constructor(
        @Assisted tagId: String?,
        observeResults: ObserveSearchResultsUseCase,
        observeTags: ObserveTagsUseCase,
        observeCategories: ObserveCategoriesUseCase,
        observeAccounts: ObserveAccountsUseCase,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<SearchState, SearchIntent, SearchEffect>(
            SearchFilter(tagIds = setOfNotNull(tagId)).let {
                SearchState(filter = it, isLoading = !it.isEmpty, today = LocalDate.now(clock))
            },
            isDebuggable,
        ) {
        @AssistedFactory
        interface Factory {
            fun create(tagId: String?): SearchViewModel
        }

        /** What the query runs for. It trails [SearchState.filter] only by the typing delay. */
        private val applied = MutableStateFlow(state.value.filter)
        private var textJob: Job? = null

        /** The filter the shown result was computed for, so a new filter with no rows yet reads as loading. */
        private var resultFor: SearchFilter? = null

        init {
            @OptIn(ExperimentalCoroutinesApi::class)
            val answers =
                applied.flatMapLatest { filter ->
                    observeResults(filter)
                        .map<SearchResult, Pair<SearchFilter, SearchResult?>> { filter to it }
                        // A failed query ends only this filter's flow, so the next filter retries.
                        .catchStorage { emit(filter to null) }
                }
            viewModelScope.launch {
                answers.collect { (filter, result) ->
                    resultFor = filter
                    setState {
                        copy(
                            isLoading = false,
                            hasError = result == null,
                            result = result,
                            today = LocalDate.now(clock),
                        )
                    }
                }
            }
            viewModelScope.launch {
                combine(observeAccounts(), observeCategories(), observeTags()) { a, c, t -> Triple(a, c, t) }
                    // The lists only fill the chips and pickers; a failed flow leaves them as they were.
                    .catchStorage { }
                    .collect { (accountList, categoryList, tagList) ->
                        setState {
                            copy(
                                accounts = accountList,
                                categories = categoryList,
                                tags = tagList,
                                // Same rule as the transaction list: an archived or ignored account is read-only.
                                openableAccountIds =
                                    accountList.filter(Account::isUsable).mapTo(mutableSetOf()) { it.id },
                            )
                        }
                    }
            }
        }

        override fun onIntent(intent: SearchIntent) {
            when (intent) {
                is SearchIntent.TextChanged -> {
                    changeText(intent.text)
                }

                is SearchIntent.ChipClicked -> {
                    setState { copy(picker = intent.picker) }
                }

                is SearchIntent.TimePicked -> {
                    applyChip { copy(time = intent.time) }
                }

                is SearchIntent.AccountPicked -> {
                    applyChip { copy(accountId = intent.id) }
                }

                is SearchIntent.CategoryPicked -> {
                    applyChip { copy(categoryId = intent.id) }
                }

                is SearchIntent.TagToggled -> {
                    applyChip(isClosing = false) {
                        copy(tagIds = if (intent.id in tagIds) tagIds - intent.id else tagIds + intent.id)
                    }
                }

                SearchIntent.PickerCleared -> {
                    clearPicker()
                }

                SearchIntent.PickerDismissed -> {
                    setState { copy(picker = null) }
                }

                is SearchIntent.RowClicked -> {
                    openRow(intent.id)
                }
            }
        }

        private fun changeText(text: String) {
            textJob?.cancel()
            setState { withFilter(filter.copy(text = text)) }
            if (text.isEmpty()) {
                applied.update { it.copy(text = "") }
            } else {
                textJob =
                    viewModelScope.launch {
                        delay(TEXT_DELAY_MILLIS)
                        applied.update { it.copy(text = text) }
                    }
            }
        }

        /** A chip change applies the whole typed filter, so text still waiting for its delay goes with it. */
        private fun applyChip(
            isClosing: Boolean = true,
            change: SearchFilter.() -> SearchFilter,
        ) {
            textJob?.cancel()
            setState {
                withFilter(filter.change()).copy(picker = if (isClosing) null else picker)
            }
            applied.value = state.value.filter
        }

        private fun clearPicker() {
            val shown = state.value.picker
            applyChip {
                when (shown) {
                    SearchPicker.TIME -> copy(time = SearchTime.ALL)
                    SearchPicker.ACCOUNT -> copy(accountId = null)
                    SearchPicker.CATEGORY -> copy(categoryId = null)
                    SearchPicker.TAG -> copy(tagIds = emptySet())
                    null -> this
                }
            }
        }

        private fun openRow(id: String) {
            val current = state.value
            val row = current.result?.days?.firstNotNullOfOrNull { day -> day.transactions.firstOrNull { it.id == id } }
            if (row != null && row.isOpenableFromSearch(current.openableAccountIds)) {
                sendEffect(SearchEffect.OpenEditor(id))
            }
        }

        /** A filter with nothing shown for it yet reads as loading, unless older rows are still on screen. */
        private fun SearchState.withFilter(next: SearchFilter): SearchState =
            copy(
                filter = next,
                isLoading = !next.isEmpty && next != resultFor && result?.days.isNullOrEmpty(),
            )
    }
