package io.github.toanhp123.finote.ui.common.theme.color

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

data class FinoteColors(
    val income: MoneyColorRole,
    val expense: MoneyColorRole,
    val transfer: MoneyColorRole,
    /** Near a limit: past the warning mark, before it is crossed. */
    val warning: MoneyColorRole,
    val hero: HeroColors,
    val glass: GlassColors,
    val background: Color,
    val card: Color,
    /** Fill of the dot that flags something new. Draw it inside [badgeRing]. */
    val badge: Color,
    /** Ring around [badge] that keeps it readable on the selected tab, glass, and cards. */
    val badgeRing: Color,
    val disabledAlpha: Float = 0.38f,
    /** Still usable but de-emphasized, unlike [disabledAlpha]. */
    val mutedAlpha: Float = 0.6f,
)

data class MoneyColorRole(
    val color: Color,
    val onColor: Color,
    val container: Color,
    val onContainer: Color,
)

data class HeroColors(
    val start: Color,
    val end: Color,
    val onHero: Color,
) {
    val chipContainer: Color = onHero.copy(alpha = 0.2f)
}

/** [fill] is for a surface over a blur, [solidFill] for one without. */
data class GlassColors(
    val fill: Color,
    val solidFill: Color,
    val stroke: Color,
)

/** Hero, glass, background and card follow [scheme], so they change with Dynamic Color. */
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
            hero = HeroColors(scheme.primaryContainer, scheme.tertiaryContainer, scheme.onPrimaryContainer),
            glass =
                GlassColors(
                    fill = scheme.surfaceContainerHigh.copy(alpha = 0.70f),
                    solidFill = scheme.surfaceContainerHigh,
                    stroke = scheme.outline,
                ),
            background = scheme.surface,
            card = scheme.surfaceContainer,
            badge = scheme.error,
            badgeRing = scheme.onPrimary,
        )
    } else {
        FinoteColors(
            income = LightIncome,
            expense = LightExpense,
            transfer = LightTransfer,
            warning = LightWarning,
            hero = HeroColors(scheme.primary, scheme.tertiary, scheme.onPrimary),
            glass =
                GlassColors(
                    fill = scheme.surfaceContainerHigh.copy(alpha = 0.75f),
                    solidFill = scheme.surfaceContainerHigh,
                    stroke = scheme.outline,
                ),
            background = scheme.surfaceContainer,
            card = scheme.surfaceContainerLowest,
            badge = scheme.error,
            badgeRing = scheme.onPrimary,
        )
    }
