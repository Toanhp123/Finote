package io.github.toanhp123.finote.ui.search.logic

import androidx.annotation.StringRes
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.search.model.SearchTime

/** The words for a time choice, on its chip once chosen and in the time sheet. */
@StringRes
fun SearchTime.labelRes(): Int =
    when (this) {
        SearchTime.ALL -> R.string.search_time_all
        SearchTime.THIS_MONTH -> R.string.search_time_this_month
        SearchTime.LAST_MONTH -> R.string.search_time_last_month
        SearchTime.THIS_YEAR -> R.string.search_time_this_year
    }
