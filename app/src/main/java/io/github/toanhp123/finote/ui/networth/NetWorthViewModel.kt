package io.github.toanhp123.finote.ui.networth

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.toanhp123.finote.domain.common.IsDebuggable
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.networth.usecase.ObserveNetWorthUseCase
import io.github.toanhp123.finote.ui.common.BaseViewModel
import io.github.toanhp123.finote.ui.common.LoadRetry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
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

        private val retry = LoadRetry { sendEffect(NetWorthEffect.LoadFailed) }

        // The month of the series on screen: a failure of another month is the error state, never the old series.
        private var shownMonth: YearMonth? = null

        init {
            // A failed month becomes a null result for that month, so a new month loads on its own. A reload of the
            // month already on screen keeps it instead (same-key rule). One catch, and the source ends after it
            // throws, so one failure sends one LoadFailed. No cause is logged: financial data.
            @OptIn(ExperimentalCoroutinesApi::class)
            val series =
                currentMonth.flatMapLatest { month ->
                    retry.startAttempt()
                    observeNetWorth(month)
                        .map<List<NetWorthMonth>, Shown> { Shown(month, it) }
                        .catchStorage { if (isShown(month)) retry.loadFailed() else emit(Shown(month, null)) }
                }
            viewModelScope.launch {
                retry.collectRuns {
                    series.collect { shown ->
                        // A result of the month the user just left can still arrive once; the new one follows.
                        if (shown.month != currentMonth.value) return@collect
                        retry.resultCollected(shown)
                        shownMonth = shown.month
                        setState {
                            copy(isLoading = false, hasError = shown.months == null, months = shown.months.orEmpty())
                        }
                    }
                }
            }
        }

        // Data of this month is on screen: not loading, not an error.
        private fun isShown(month: YearMonth) = with(state.value) { shownMonth == month && !isLoading && !hasError }

        override fun onIntent(intent: NetWorthIntent) {
            when (intent) {
                NetWorthIntent.Resumed -> {
                    currentMonth.value = YearMonth.now(clock)
                    retry.restartIfFailed()
                }

                is NetWorthIntent.RangeSelected -> {
                    setState { copy(range = intent.range) }
                }

                NetWorthIntent.RetryClicked -> {
                    retry.retryClicked(state.value.hasError) { setState { copy(isLoading = true, hasError = false) } }
                }

                NetWorthIntent.Back -> {
                    sendEffect(NetWorthEffect.Close)
                }
            }
        }

        /** The series of [month]; null [months] is a failed month. */
        private data class Shown(
            val month: YearMonth,
            val months: List<NetWorthMonth>?,
        )
    }
