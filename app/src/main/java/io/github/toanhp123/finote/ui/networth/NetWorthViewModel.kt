package io.github.toanhp123.finote.ui.networth

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class NetWorthViewModel
    @Inject
    constructor(
        observeNetWorth: ObserveNetWorthUseCase,
        private val clock: Clock,
        @IsDebuggable isDebuggable: Boolean,
    ) : BaseViewModel<NetWorthState, NetWorthIntent, NetWorthEffect>(NetWorthState(), isDebuggable) {
        // A new month resubscribes the use case, so the series always ends at the month the clock shows.
        private val currentMonth = MutableStateFlow(YearMonth.now(clock))

        @OptIn(ExperimentalCoroutinesApi::class)
        private val series = currentMonth.flatMapLatest { observeNetWorth(it) }

        // Each bump restarts the whole observation, so a cold source that failed is subscribed again.
        private val retry = MutableStateFlow(0)

        init {
            viewModelScope.launch {
                retry.collectLatest {
                    series
                        .catchStorage {
                            // Ends this run only; the user's Retry starts the next. No message or cause is logged.
                            setState { copy(isLoading = false, hasError = true, months = emptyList()) }
                        }.collect { months ->
                            setState { copy(isLoading = false, hasError = false, months = months) }
                        }
                }
            }
        }

        override fun onIntent(intent: NetWorthIntent) {
            when (intent) {
                NetWorthIntent.Resumed -> {
                    currentMonth.value = YearMonth.now(clock)
                }

                is NetWorthIntent.RangeSelected -> {
                    setState { copy(range = intent.range) }
                }

                NetWorthIntent.RetryClicked -> {
                    if (state.value.hasError) {
                        setState { copy(isLoading = true, hasError = false) }
                        retry.update { it + 1 }
                    }
                }

                NetWorthIntent.Back -> {
                    sendEffect(NetWorthEffect.Close)
                }
            }
        }
    }
