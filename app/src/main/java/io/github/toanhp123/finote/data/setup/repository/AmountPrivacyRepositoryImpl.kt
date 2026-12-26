package io.github.toanhp123.finote.data.setup.repository

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.domain.setup.repository.AmountPrivacyRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

private const val PREFS_NAME = "amount_privacy"
private const val KEY_IS_HIDDEN = "is_hidden"

/**
 * One boolean in SharedPreferences, read when this is built so the first frame has it. A singleton: the flow is the
 * only way a writer reaches the readers.
 */
@Singleton
class AmountPrivacyRepositoryImpl
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : AmountPrivacyRepository {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val hidden = MutableStateFlow(prefs.getBoolean(KEY_IS_HIDDEN, false))

        override val isHidden: StateFlow<Boolean> = hidden.asStateFlow()

        override fun setHidden(isHidden: Boolean) {
            prefs.edit { putBoolean(KEY_IS_HIDDEN, isHidden) }
            hidden.value = isHidden
        }
    }
