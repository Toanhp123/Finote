package io.github.toanhp123.finote.ui.common.theme.color

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

data class FinoteColors(
    val income: MoneyColorRole,
    val expense: MoneyColorRole,
    val transfer: MoneyColorRole,
    /** Near a limit: past the warning mark, before it is crossed. */
    val warning: MoneyColorRole,
    val background: Color,
    val card: Color,
    /** Surface above [card]: sheets, menus, dialogs. */
    val raised: Color,
    /** Quiet fill for chips, inputs and tracks. Steps off [background], [card] and [raised]. */
    val fill: Color,
    /** The chosen segment on a [fill] track: lighter than the track in both modes. */
    val fillSelected: Color,
    /** Constant per mode: a 1dp divider that reads on every surface. Not a scheme role. */
    val hairline: Color,
    /** Column of a past period in a column chart: secondary text color at 70%, beside the accent of the current one. */
    val chartMuted: Color,
    /** Fill of the dot that flags something new. Draw it inside [badgeRing]. */
    val badge: Color,
    /** Ring around [badge] that keeps it readable on the selected tab and cards. */
    val badgeRing: Color,
    val disabledAlpha: Float = 0.38f,
    /** Still usable but de-emphasized, unlike [disabledAlpha]. */
    val mutedAlpha: Float = 0.6f,
) {
    /** Tick or icon color that reads on [swatch]: white or near-black, whichever contrasts more. */
    fun onSwatch(swatch: Color): Color =
        if (contrast(SwatchLight, swatch) >= contrast(SwatchDark, swatch)) SwatchLight else SwatchDark
}

// Tuned so a muted column keeps 3:1 on the card in both modes (ContrastTest).
private const val CHART_MUTED_ALPHA = 0.7f

private val SwatchLight = Color(0xFFFFFFFF)
private val SwatchDark = Color(0xFF141413)

private fun contrast(
    fg: Color,
    bg: Color,
): Float = (maxOf(fg.luminance(), bg.luminance()) + 0.05f) / (minOf(fg.luminance(), bg.luminance()) + 0.05f)

data class MoneyColorRole(
    val color: Color,
    val onColor: Color,
    val container: Color,
    val onContainer: Color,
)

internal fun finoteColors(
    scheme: ColorScheme,
    isDark: Boolean,
): FinoteColors =
    if (isDark) {
        FinoteColors(
            income = DarkIncome,
            expense = DarkExpense,
            transfer = DarkTransfer,
            warning = DarkWarning,
            background = scheme.background,
            card = scheme.surfaceContainerLowest,
            raised = scheme.surfaceContainerHigh,
            fill = scheme.surfaceContainerHighest,
            fillSelected = Color(0xFF3E3E3A),
            hairline = Color(0x17FFFFF0),
            chartMuted = scheme.onSurfaceVariant.copy(alpha = CHART_MUTED_ALPHA),
            badge = scheme.error,
            badgeRing = scheme.onPrimary,
        )
    } else {
        FinoteColors(
            income = LightIncome,
            expense = LightExpense,
            transfer = LightTransfer,
            warning = LightWarning,
            background = scheme.background,
            card = scheme.surfaceContainerLowest,
            raised = scheme.surfaceContainerHigh,
            fill = scheme.surfaceContainerHighest,
            fillSelected = Color(0xFFFFFFFF),
            hairline = Color(0x141C1C14),
            chartMuted = scheme.onSurfaceVariant.copy(alpha = CHART_MUTED_ALPHA),
            badge = scheme.error,
            badgeRing = scheme.onPrimary,
        )
    }
