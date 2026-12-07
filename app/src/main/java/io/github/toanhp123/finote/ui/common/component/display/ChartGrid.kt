package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme

private const val GRID_LINES = 3

/**
 * The quiet grid of a chart with no Y axis. The chart must fix its Y range to [floorY]..[ceilY] so the hairlines land
 * where they say. With [fromZero] (a column chart) they sit at equal steps from zero toward the longer side, plus one
 * at zero; otherwise [GRID_LINES] hairlines at equal steps above [floorY].
 */
@Composable
internal fun rememberChartGrid(
    floorY: Double,
    ceilY: Double,
    fromZero: Boolean = false,
): List<HorizontalLine> {
    val line = rememberLineComponent(fill = Fill(FinoteTheme.colors.hairline), thickness = FinoteTheme.sizes.border)
    return remember(line, floorY, ceilY, fromZero) {
        chartGridYs(floorY, ceilY, fromZero).map { y -> HorizontalLine(y = { y }, line = line) }
    }
}

/** The Y of each grid hairline. With [fromZero] no line but the last coincides with zero or sits just above it. */
internal fun chartGridYs(
    floorY: Double,
    ceilY: Double,
    fromZero: Boolean,
): List<Double> =
    if (fromZero) {
        val top = if (ceilY > 0) ceilY else floorY
        (1..GRID_LINES).map { k -> k * top / GRID_LINES } + 0.0
    } else {
        (1..GRID_LINES).map { k -> floorY + k * (ceilY - floorY) / GRID_LINES }
    }
