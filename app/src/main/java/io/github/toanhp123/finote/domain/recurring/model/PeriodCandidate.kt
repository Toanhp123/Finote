package io.github.toanhp123.finote.domain.recurring.model

import io.github.toanhp123.finote.domain.transaction.model.Transaction

/** What the answer sheet offers for a row: link it, turn it into the plan's transfer and link it, or only show it. */
enum class CandidateAction { LINK, CONVERT, NOTE }

/** [movedFrom] is the next period that has this row now; linking the row here reopens it. */
data class PeriodCandidate(
    val transaction: Transaction,
    val action: CandidateAction,
    val movedFrom: RecurringPeriod? = null,
)
