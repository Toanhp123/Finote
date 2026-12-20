package io.github.toanhp123.finote.domain.search.model

/**
 * What a search asks for. A null field or an empty set adds no filter. [matchExpression] is an FTS4 expression and
 * [amount] a VND value, both from `SearchText`; [amount] only widens a text match, it never searches alone.
 * [startInclusive] and [endExclusive] are epoch ms.
 */
@Suppress("LongParameterList") // why: one field per filter the search screen offers
data class SearchCriteria(
    val matchExpression: String?,
    val amount: Long?,
    val startInclusive: Long?,
    val endExclusive: Long?,
    val accountId: String?,
    val categoryIds: Set<String>,
    val tagIds: Set<String>,
) {
    // The expression and the amount come from what the user typed and must never reach a log or crash report.
    override fun toString() = "SearchCriteria"
}
