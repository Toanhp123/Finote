package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class FinoteSizes(
    val iconSm: Dp = 20.dp,
    val iconMd: Dp = 24.dp,
    val avatar: Dp = 40.dp,
    val touchTarget: Dp = 48.dp,
    /** Narrowest title a list row keeps next to its trailing content before the trailing content moves below. */
    val titleMinWidth: Dp = 96.dp,
    val border: Dp = 1.dp,
    /** Least height of the bottom bar, without the system bar. It grows with the font scale. */
    val navBarHeight: Dp = 72.dp,
    /** A window lower than this (landscape, split screen) has no room for controls pinned above a list. */
    val shortWindowHeight: Dp = 480.dp,
    val navItemWidth: Dp = 56.dp,
    val navItemHeight: Dp = 32.dp,
    /** Least height of the snackbar's content, before its own padding. */
    val snackbarMinHeight: Dp = 40.dp,
    /** Diameter of the dot that flags something new on an icon. */
    val badgeDot: Dp = 8.dp,
    /** Width of the ring around a badge dot. It adds to [badgeDot] on every side. */
    val badgeRing: Dp = 2.dp,
    val emptyIcon: Dp = 72.dp,
    val progressStroke: Dp = 2.dp,
    val sheetHandleWidth: Dp = 32.dp,
    val sheetHandleHeight: Dp = 4.dp,
    val dialogMaxWidth: Dp = 360.dp,
    /** Width of a context menu. */
    val menuWidth: Dp = 240.dp,
    /** Blur radius of the page behind a context menu. */
    val menuBlur: Dp = 16.dp,
    val switchTrackWidth: Dp = 52.dp,
    val switchTrackHeight: Dp = 32.dp,
    val switchThumb: Dp = 24.dp,
    val chartHeight: Dp = 160.dp,
    val chartStroke: Dp = 2.5.dp,
    /** Diameter of the dot that marks today on a line chart. */
    val chartDot: Dp = 8.dp,
    /** Gap between dots of a dotted chart line, twice the chart stroke. */
    val chartDotGap: Dp = 5.dp,
    /** Length of one dot of a dotted chart line: near zero, so the round cap alone makes the dot. */
    val chartDotLength: Dp = 0.1.dp,
    /** Width of a column in a column chart, before the chart scales its columns to fit. */
    val chartColumn: Dp = 16.dp,
    /** Rounding of the outer end of a column in a column chart. */
    val chartColumnRadius: Dp = 4.dp,
    /** Length of the line sample in a chart legend. */
    val legendSwatch: Dp = 16.dp,
    /** Height of a progress bar. */
    val barHeight: Dp = 6.dp,
    /** Height of a share bar, the stacked bar that splits a whole into colored parts. */
    val shareBarHeight: Dp = 12.dp,
    /** Gap between two parts of a share bar. */
    val shareGap: Dp = 2.dp,
    /** Least height of a delta chip. It grows with the font scale. */
    val chipHeight: Dp = 24.dp,
    /** Width of a sparkline, the small trend line beside a figure. */
    val sparklineWidth: Dp = 56.dp,
    /** Height of a sparkline. */
    val sparklineHeight: Dp = 24.dp,
    /** Least height of the floating action button. It grows with the font scale. */
    val fabHeight: Dp = 56.dp,
    /**
     * Width of an account card in a horizontal row, before the font scale. Not 160: on a 360 dp phone the third
     * card would start exactly at the screen edge, and nothing would show that the row scrolls. At 148 a part of it
     * shows.
     */
    val accountTile: Dp = 148.dp,
)
