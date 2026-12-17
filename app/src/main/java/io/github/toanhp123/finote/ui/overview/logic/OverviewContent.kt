package io.github.toanhp123.finote.ui.overview.logic

import io.github.toanhp123.finote.ui.overview.OverviewState

/** Which body the Overview list draws. */
enum class OverviewContent { Retry, Loading, Empty, Report }

// A month the user moves to while the list is empty keeps the empty layout: the old report is still there to wait on.
// A month that loads after an error shows the skeleton, not the error of the month before it.
fun contentOf(state: OverviewState): OverviewContent =
    when {
        state.report == null && state.hasError && !state.isLoading -> OverviewContent.Retry

        state.hasTransactions == false && (!state.isLoading || state.report != null) -> OverviewContent.Empty

        state.report != null -> OverviewContent.Report

        // No report and no error: the first answer, or a retry, is on its way.
        else -> OverviewContent.Loading
    }
