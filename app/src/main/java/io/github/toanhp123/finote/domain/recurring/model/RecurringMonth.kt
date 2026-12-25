package io.github.toanhp123.finote.domain.recurring.model

/** What the recurring plans say on one day: the periods to answer, and the bills still due in its month. */
data class RecurringMonth(
    val questions: List<PeriodItem>,
    val dues: MonthDues,
) {
    override fun toString() = "RecurringMonth(questions=${questions.size}, dues=$dues)"
}
