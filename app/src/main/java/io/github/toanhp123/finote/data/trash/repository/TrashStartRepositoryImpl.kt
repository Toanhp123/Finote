package io.github.toanhp123.finote.data.trash.repository

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.toanhp123.finote.domain.trash.repository.TrashStartRepository
import javax.inject.Inject

private const val PREFS_NAME = "trash_start"
private const val KEY_START = "start"

/** One timestamp in SharedPreferences. Losing it only gives every item another 30 days. */
class TrashStartRepositoryImpl
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : TrashStartRepository {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override suspend fun getStart(): Long? = if (prefs.contains(KEY_START)) prefs.getLong(KEY_START, 0L) else null

        override suspend fun setStart(start: Long) = prefs.edit { putLong(KEY_START, start) }
    }
