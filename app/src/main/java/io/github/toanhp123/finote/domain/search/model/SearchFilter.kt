package io.github.toanhp123.finote.domain.search.model

import io.github.toanhp123.finote.domain.search.service.SearchText

enum class SearchTime { ALL, THIS_MONTH, LAST_MONTH, THIS_YEAR }

/** What the search screen holds. [categoryId] is a leaf or a parent; a parent also matches its children. */
data class SearchFilter(
    val text: String = "",
    val time: SearchTime = SearchTime.ALL,
    val accountId: String? = null,
    val categoryId: String? = null,
    val tagIds: Set<String> = emptySet(),
) {
    /** True when there is nothing to search for: no letter or digit in [text] and every filter at its default. */
    val isEmpty: Boolean get() = SearchText.matchExpression(text) == null && copy(text = "") == SearchFilter()

    // The text must never reach a log or crash report.
    override fun toString() = "SearchFilter(time=$time)"
}
