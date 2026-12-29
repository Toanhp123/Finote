package io.github.toanhp123.finote.domain.report.model

/**
 * Which slice of a month's spending or income a report row list shows. Named apart from the `Category` domain model.
 */
sealed interface ReportFilter {
    /** [categoryId] is a top-level category id: its children roll into it. */
    data class ByCategory(
        val categoryId: String,
    ) : ReportFilter

    data object Uncategorized : ReportFilter

    data object TransferFees : ReportFilter

    /** Every spending entry of the month, so the rows total `MonthReport.expense`. Never a bucket. */
    data object AllSpending : ReportFilter

    data class ByMerchant(
        val name: String,
    ) : ReportFilter {
        // A merchant name must never reach a log or crash report.
        override fun toString() = "ByMerchant"
    }

    /** Income of a top-level category id: its children roll into it. */
    data class IncomeByCategory(
        val categoryId: String,
    ) : ReportFilter

    data object UncategorizedIncome : ReportFilter
}

val ReportFilter.isIncome: Boolean
    get() = this is ReportFilter.IncomeByCategory || this == ReportFilter.UncategorizedIncome

/** The category of a filter that shows one, spending or income; null for any other. */
val ReportFilter.categoryIdOrNull: String?
    get() =
        when (this) {
            is ReportFilter.ByCategory -> categoryId
            is ReportFilter.IncomeByCategory -> categoryId
            else -> null
        }
