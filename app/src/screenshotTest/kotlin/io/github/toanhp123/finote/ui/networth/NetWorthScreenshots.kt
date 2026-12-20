package io.github.toanhp123.finote.ui.networth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.ui.PHONE
import io.github.toanhp123.finote.ui.ScreenPreviews
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import java.time.YearMonth

private val NOVEMBER: YearMonth = YearMonth.of(2026, 11)
private const val STEP = 4_200_000L
private const val LONG_MONTHS = 30
private const val SHORT_MONTHS = 3

// Three months: fewer than 12 columns, no toggle, the first month has no change.
@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthThreeMonthsPreview() = Frame(loaded(series(SHORT_MONTHS) { 120_000_000 + it * STEP }))

// A new user: one month, no change line, one narrow column.
@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthOneMonthPreview() = Frame(loaded(series(1) { 5_000_000 }))

// Thirty months: the toggle shows and the chart holds the last twelve.
@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthThirtyMonthsPreview() = Frame(loaded(series(LONG_MONTHS) { 40_000_000 + it * STEP }))

@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthAllRangePreview() =
    Frame(loaded(series(LONG_MONTHS) { 40_000_000 + it * STEP }).copy(range = NetWorthRange.ALL))

// Debt larger than savings: the total is negative and the fall reads in red.
@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthNegativePreview() = Frame(loaded(series(SHORT_MONTHS) { -20_000_000 - it * STEP }))

// Flat: every month the same, so the change reads "no change".
@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthFlatPreview() = Frame(loaded(series(SHORT_MONTHS) { 50_000_000 }))

@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthLoadingPreview() = Frame(NetWorthState())

@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthErrorPreview() = Frame(NetWorthState(isLoading = false, hasError = true))

@PreviewTest
@ScreenPreviews
@Composable
private fun NetWorthEmptyPreview() = Frame(NetWorthState(isLoading = false))

// Vietnamese month labels and number format.
@PreviewTest
@Preview(name = "Vietnamese", device = PHONE, locale = "vi")
@Composable
private fun NetWorthVietnamesePreview() = Frame(loaded(series(LONG_MONTHS) { 40_000_000 + it * STEP }))

@Composable
private fun Frame(state: NetWorthState) {
    FinoteTheme {
        Box(Modifier.fillMaxSize().background(FinoteTheme.colors.background)) {
            NetWorthScreen(
                state = state,
                onIntent = {},
                modifier = Modifier.statusBarsPadding(),
                // What `ScaffoldPadding.list` hands a pushed list screen.
                contentPadding = PaddingValues(vertical = FinoteTheme.spacing.sm),
            )
        }
    }
}

private fun loaded(months: List<NetWorthMonth>) = NetWorthState(isLoading = false, months = months)

/** [count] months ending in November 2026, oldest first; the total of the month at index i is `totalOf(i)`. */
private fun series(
    count: Int,
    totalOf: (Int) -> Long,
) = List(count) { index ->
    NetWorthMonth(
        month = NOVEMBER.minusMonths((count - 1 - index).toLong()),
        total = totalOf(index),
        change = if (index == 0) null else totalOf(index) - totalOf(index - 1),
    )
}
