package io.github.toanhp123.finote.ui.search.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.format.displayName
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.search.SearchIntent
import io.github.toanhp123.finote.ui.search.SearchPicker
import io.github.toanhp123.finote.ui.search.SearchState
import io.github.toanhp123.finote.ui.search.logic.labelRes

/**
 * One chip per filter: time, account, category, tag. A chip shows the filter's name until a value is chosen, then the
 * value, and is filled. A tap opens that filter's sheet.
 */
@Composable
fun SearchFilterChips(
    state: SearchState,
    onIntent: (SearchIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filter = state.filter
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = FinoteTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(FinoteTheme.spacing.sm),
    ) {
        item(key = "time") {
            val isSet = filter.time != SearchTime.ALL
            val text = stringResource(if (isSet) filter.time.labelRes() else R.string.search_time)
            FinoteChip(text, isSet, { onIntent(SearchIntent.ChipClicked(SearchPicker.TIME)) })
        }
        item(key = "account") {
            val account = state.accounts.firstOrNull { it.id == filter.accountId }
            val text = account?.let { displayName(it.name, it.nameKey) } ?: stringResource(R.string.cash_entry_account)
            FinoteChip(text, filter.accountId != null, { onIntent(SearchIntent.ChipClicked(SearchPicker.ACCOUNT)) })
        }
        item(key = "category") {
            val category = state.categories.firstOrNull { it.id == filter.categoryId }
            val text =
                category?.let { displayName(it.name, it.nameKey) } ?: stringResource(R.string.cash_entry_category)
            FinoteChip(text, filter.categoryId != null, { onIntent(SearchIntent.ChipClicked(SearchPicker.CATEGORY)) })
        }
        item(key = "tag") {
            val isSet = filter.tagIds.isNotEmpty()
            FinoteChip(tagText(state), isSet, { onIntent(SearchIntent.ChipClicked(SearchPicker.TAG)) })
        }
    }
}

/** The tag's name for one tag, "n tags" for more, or the filter's name while none is chosen. */
@Composable
private fun tagText(state: SearchState): String {
    val count = state.filter.tagIds.size
    val only = if (count == 1) state.tags.firstOrNull { it.id in state.filter.tagIds } else null
    return when {
        count == 0 -> stringResource(R.string.tag_label)
        only != null -> only.name
        else -> pluralStringResource(R.plurals.tag_count, count, count)
    }
}
