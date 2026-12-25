package io.github.toanhp123.finote.ui.analysis.logic

import io.github.toanhp123.finote.domain.report.model.MonthReport
import java.math.BigDecimal
import java.math.RoundingMode

private const val PERCENT = 100L

/** The sentence under a month's net. */
sealed interface CashFlowNote {
    /** [percent] of the income was not spent. */
    data class Kept(
        val percent: Int,
    ) : CashFlowNote

    data class Overspent(
        val by: Long,
    ) : CashFlowNote {
        // Money must never reach a log or crash report.
        override fun toString() = "Overspent"
    }
}

/**
 * Overspending first; then the kept share, floored, when there is income and refunds do not pass spending. A kept
 * share is then 0..100. Null otherwise.
 */
fun cashFlowNoteOf(report: MonthReport): CashFlowNote? =
    when {
        report.net < 0 -> {
            CashFlowNote.Overspent(Math.negateExact(report.net))
        }

        report.income > 0 && report.expense >= 0 -> {
            val percent =
                BigDecimal(report.net)
                    .multiply(BigDecimal(PERCENT))
                    .divide(BigDecimal(report.income), 0, RoundingMode.FLOOR)
            CashFlowNote.Kept(percent.toInt())
        }

        else -> {
            null
        }
    }
