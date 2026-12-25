package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.R

/** The label and size of a month's spending: refunds above spending read in their own words, never as an expense. */
fun spentFigureOf(expense: Long): Pair<Int, Long> =
    if (expense < 0) {
        R.string.overview_spent_refund to Math.negateExact(expense)
    } else {
        R.string.overview_spent to expense
    }
