package io.github.toanhp123.finote.ui.search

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
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.search.usecase.ObserveSearchResultsUseCase
import io.github.toanhp123.finote.domain.tag.model.Tag
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import io.github.toanhp123.finote.ui.search.logic.isOpenableFromSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
        currentDay: CurrentDay,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<SearchState, SearchIntent, SearchEffect>(
            SearchFilter(tagIds = setOfNotNull(tagId)).let {
                SearchState(filter = it, isLoading = !it.isEmpty, today = currentDay.date.value)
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

        // The key is the applied filter. An attempt starts with each filter subscription and each retry run, so one
        // failure sends one LoadFailed.
        private val retry = LoadRetry { sendEffect(SearchEffect.LoadFailed) }

        init {
            viewModelScope.launch { currentDay.date.collect { setState { copy(today = it) } } }

            // A time chip is turned into dates when the query is built, so a new day resubscribes it.
            @OptIn(ExperimentalCoroutinesApi::class)
            val answers =
                combine(applied, currentDay.date) { filter, _ -> filter }.flatMapLatest { filter ->
                    retry.startAttempt()
                    observeResults(filter)
                        .map<SearchResult, Pair<SearchFilter, SearchResult?>> { filter to it }
                        // A failed query ends only this filter's flow, so the next filter retries. The rows of the
                        // same filter stay on screen (same-key rule); a first or new filter shows the error.
                        .catchStorage { if (isShown(filter)) retry.loadFailed() else emit(filter to null) }
                }
            val lists = combine(observeAccounts(), observeCategories(), observeTags()) { a, c, t -> Triple(a, c, t) }
            // Each Retry restarts the whole run: a storage error ends a collector for good.
            viewModelScope.launch {
                retry.collectRuns {
                    coroutineScope {
                        launch { showResults(answers) }
                        launch { showLists(lists) }
                    }
                }
            }
        }

        // Rows of this filter are on screen: a result is held, and it was computed for it.
        private fun isShown(filter: SearchFilter) = resultFor == filter && state.value.result != null

        private suspend fun showResults(answers: Flow<Pair<SearchFilter, SearchResult?>>) {
            answers.collect { (filter, result) ->
                resultFor = filter
                if (result != null) retry.resultCollected(result)
                setState { copy(isLoading = false, hasError = result == null, result = result) }
            }
        }

        private suspend fun showLists(lists: Flow<Triple<List<Account>, List<Category>, List<Tag>>>) {
            lists
                // The lists only fill the chips and pickers; a failed flow leaves them as they were.
                .catchStorage { }
                .collect { (accountList, categoryList, tagList) ->
                    setState {
                        copy(
                            accounts = accountList,
                            categories = categoryList,
                            tags = tagList,
                            // Same rule as the transaction list: an archived or ignored account is read-only.
                            openableAccountIds = accountList.filter(Account::isUsable).mapTo(mutableSetOf()) { it.id },
                        )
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

                SearchIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                SearchIntent.Resumed -> {
                    retry.restartIfFailed()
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
