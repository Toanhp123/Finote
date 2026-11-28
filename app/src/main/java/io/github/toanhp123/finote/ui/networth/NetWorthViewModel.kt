package io.github.toanhp123.finote.ui.networth

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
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

        init {
            viewModelScope.launch {
                series
                    .catchStorage {
                        // Not retried: a DB-level failure. No message or cause is logged: financial data.
                        setState { copy(isLoading = false, hasError = true, months = emptyList()) }
                    }.collect { months ->
                        setState { copy(isLoading = false, hasError = false, months = months) }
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

                NetWorthIntent.Back -> {
                    sendEffect(NetWorthEffect.Close)
                }
            }
        }
    }
