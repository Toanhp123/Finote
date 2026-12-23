package io.github.toanhp123.finote.domain.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** The day every screen shows as today. It moves only on [refresh]: the loop that runs while the app is on screen. */
@Singleton
class CurrentDay
    @Inject
    constructor(
        private val clock: Clock,
    ) {
        private val today = MutableStateFlow(LocalDate.now(clock))
        val date: StateFlow<LocalDate> = today.asStateFlow()

        fun refresh() {
            today.value = LocalDate.now(clock)
        }
    }
