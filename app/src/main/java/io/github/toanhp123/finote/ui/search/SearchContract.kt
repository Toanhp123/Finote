package io.github.toanhp123.finote.ui.search

import io.github.toanhp123.finote.domain.account.model.Account
import io.github.toanhp123.finote.domain.category.model.Category
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.search.model.SearchTime
import io.github.toanhp123.finote.domain.tag.model.Tag
import java.time.LocalDate

/** The sheet a filter chip opens. */
enum class SearchPicker { TIME, ACCOUNT, CATEGORY, TAG }

/**
 * [filter] is what the user typed and chose; its text leads the applied filter by the typing delay. [result] is null
 * until the first answer and after an error. [accounts] holds every live account, so a row of an archived one still
 * shows its name; the account picker lists only the usable ones. [openableAccountIds] are the accounts a row may open
 * the editor for. [picker] is the open sheet, if any.
 */
data class SearchState(
    val filter: SearchFilter,
    val isLoading: Boolean,
    /** The ViewModel clock's date; the screen never reads a clock. */
    val today: LocalDate,
    val result: SearchResult? = null,
    val hasError: Boolean = false,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val openableAccountIds: Set<String> = emptySet(),
    val picker: SearchPicker? = null,
) {
    // The filter holds the query text, and the result holds amounts: neither may reach a log or crash report.
    override fun toString() = "SearchState"
}

sealed interface SearchIntent {
    data class TextChanged(
        val text: String,
    ) : SearchIntent

    data class ChipClicked(
        val picker: SearchPicker,
    ) : SearchIntent

    data class TimePicked(
        val time: SearchTime,
    ) : SearchIntent

    data class AccountPicked(
        val id: String?,
    ) : SearchIntent

    data class CategoryPicked(
        val id: String?,
    ) : SearchIntent

    data class TagToggled(
        val id: String,
    ) : SearchIntent

    data object PickerCleared : SearchIntent

    data object PickerDismissed : SearchIntent

    data class RowClicked(
        val id: String,
    ) : SearchIntent

    /** Subscribes the query again; does nothing unless the search failed. */
    data object RetryClicked : SearchIntent

    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : SearchIntent
}

sealed interface SearchEffect {
    data class OpenEditor(
        val id: String,
    ) : SearchEffect

    /** A reload of the results on screen failed; the rows stay and the screen offers a Retry. */
    data object LoadFailed : SearchEffect
}
