package io.github.toanhp123.finote.data.account.repository

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.domain.account.repository.BalanceCutoffRepository
import javax.inject.Inject

private const val PREFS_NAME = "balance_cutoff"
private const val KEY_CUTOFF = "cutoff"

/** One timestamp in SharedPreferences: no money, too small for DataStore. */
class BalanceCutoffRepositoryImpl
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : BalanceCutoffRepository {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override suspend fun getCutoff(): Long? =
            if (prefs.contains(KEY_CUTOFF)) prefs.getLong(KEY_CUTOFF, 0L) else null

        override suspend fun setCutoff(cutoff: Long) = prefs.edit { putLong(KEY_CUTOFF, cutoff) }
    }
