package io.github.toanhp123.finote.ui.common.format

import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth

private const val NET_WORTH_POINTS = 6

/** The net worth card. It always follows today, never the month the user browses. */
sealed interface NetWorthCardUi {
    data object Loading : NetWorthCardUi

    /** No counted account, or a fresh install with nothing to show yet, or a storage error. */
    data object Hidden : NetWorthCardUi

    data class Shown(
        val total: Long,
        val change: Long?,
        val points: List<Long> = emptyList(),
    ) : NetWorthCardUi {
        // The total must never reach a log or crash report.
        override fun toString() = "Shown"
    }
}

// A fresh install (no row, total 0) shows nothing, as before; any other counted total is worth a card.
fun netWorthCardOf(
    series: List<NetWorthMonth>,
    hasTransactions: Boolean,
): NetWorthCardUi {
    val latest = series.lastOrNull()
    return if (latest == null || (!hasTransactions && latest.total == 0L)) {
        NetWorthCardUi.Hidden
    } else {
        NetWorthCardUi.Shown(latest.total, latest.change, series.takeLast(NET_WORTH_POINTS).map { it.total })
    }
}
