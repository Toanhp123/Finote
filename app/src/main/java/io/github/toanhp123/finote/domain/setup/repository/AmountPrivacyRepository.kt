package io.github.toanhp123.finote.domain.setup.repository

import kotlinx.coroutines.flow.StateFlow

/** Whether the user hid the amounts of the app. */
interface AmountPrivacyRepository {
    /** The stored choice, known from the first read. */
    val isHidden: StateFlow<Boolean>

    fun setHidden(isHidden: Boolean)
}
