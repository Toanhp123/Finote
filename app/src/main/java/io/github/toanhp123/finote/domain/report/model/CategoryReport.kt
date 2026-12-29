package io.github.toanhp123.finote.domain.report.model

/**
 * [rows] are the category's rows of the viewed month. [months] end at that month, oldest first; leading months without
 * any entry are left out, so it can be empty. [parts] add up to `rows.total`; empty without a subcategory entry.
 */
data class CategoryReport(
    val rows: ReportRows,
    val months: List<MonthAmount>,
    val parts: List<CategoryPart>,
) {
    // Amounts must never reach a log or crash report.
    override fun toString() = "CategoryReport(rows=${rows.rows.size}, parts=${parts.size})"
}

/** What sits on [categoryId] itself: a subcategory, or the page's own category. */
data class CategoryPart(
    val categoryId: String,
    val amount: Long,
) {
    override fun toString() = "CategoryPart(categoryId=$categoryId)"
}
