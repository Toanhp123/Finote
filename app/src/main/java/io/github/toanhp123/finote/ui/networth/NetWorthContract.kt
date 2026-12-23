package io.github.toanhp123.finote.ui.networth

import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth

enum class NetWorthRange { LAST_12, ALL }

private const val RANGE_MONTHS = 12

/**
 * [months] runs oldest to newest and ends at the current month; an empty list after loading means no counted account.
 * [shownMonths] is the part the chart and the list show for [range].
 */
data class NetWorthState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val months: List<NetWorthMonth> = emptyList(),
    val range: NetWorthRange = NetWorthRange.LAST_12,
) {
    val shownMonths: List<NetWorthMonth>
        get() = if (range == NetWorthRange.LAST_12) months.takeLast(RANGE_MONTHS) else months

    val isRangeToggleVisible: Boolean
        get() = months.size > RANGE_MONTHS

    val latest: NetWorthMonth?
        get() = months.lastOrNull()

    // The months hold totals: they must never reach a log or crash report.
    override fun toString() =
        "NetWorthState(isLoading=$isLoading, hasError=$hasError, months=${months.size}, range=$range)"
}

sealed interface NetWorthIntent {
    /** The screen came to the front; a reload failure the snackbar lost is retried. */
    data object Resumed : NetWorthIntent

    data class RangeSelected(
        val range: NetWorthRange,
    ) : NetWorthIntent

    data object Back : NetWorthIntent

    /** The user asked to load the screen again after a storage error. */
    data object RetryClicked : NetWorthIntent
}

sealed interface NetWorthEffect {
    data object Close : NetWorthEffect

    /** A reload failed while the series on screen kept its data: the screen offers a Retry in a snackbar. */
    data object LoadFailed : NetWorthEffect
}
