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
    val navBarHeight: Dp = 64.dp,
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
    val switchTrackWidth: Dp = 52.dp,
    val switchTrackHeight: Dp = 32.dp,
    val switchThumb: Dp = 24.dp,
    val chartHeight: Dp = 160.dp,
    val chartStroke: Dp = 2.5.dp,
    /** Diameter of the dot that marks today on a line chart. */
    val chartDot: Dp = 8.dp,
    /** Width of a column in a column chart, before the chart scales its columns to fit. */
    val chartColumn: Dp = 16.dp,
    /** Rounding of the outer end of a column in a column chart. */
    val chartColumnRadius: Dp = 4.dp,
    /** Length of the line sample in a chart legend. */
    val legendSwatch: Dp = 16.dp,
    /** Height of a share bar under a list row. */
    val barHeight: Dp = 6.dp,
)
