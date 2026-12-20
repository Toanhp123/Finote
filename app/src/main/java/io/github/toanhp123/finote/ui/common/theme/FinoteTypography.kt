package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.toanhp123.finote.R

internal val Inter =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
    )

/** The smallest text size a shrinking label may reach; under it the text stops being readable. */
val minReadableFontSize = 11.sp

/** Amount styles use tabular figures so digits line up in a column. No token carries a color. */
data class FinoteTypography(
    val material: Typography = interTypography(),
    val largeTitle: TextStyle = interStyle(29, 36, FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
    val rowTitle: TextStyle = interStyle(15, 21, FontWeight.Medium),
    val rowSubtitle: TextStyle = interStyle(13, 19, FontWeight.Normal),
    val sectionLabel: TextStyle = interStyle(13, 18, FontWeight.SemiBold),
    val heading: TextStyle = material.titleLarge,
    val fieldLabel: TextStyle = material.labelMedium,
    val fieldText: TextStyle = material.bodyLarge,
    val body: TextStyle = material.bodyMedium,
    val bodyLong: TextStyle = material.bodyLarge,
    val caption: TextStyle = material.bodySmall,
    val amountLarge: TextStyle = amountStyle(35, 42, FontWeight.Bold),
    val amountMedium: TextStyle = amountStyle(20, 28, FontWeight.SemiBold),
    val amountSmall: TextStyle = amountStyle(15, 20, FontWeight.SemiBold),
    val currencySign: SpanStyle = SpanStyle(fontSize = 0.6.em),
)

private fun interStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
) = TextStyle(fontFamily = Inter, fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight)

private fun amountStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
) = interStyle(size, lineHeight, weight).copy(
    fontFeatureSettings = "tnum",
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None),
)

private fun interTypography(): Typography {
    val base = Typography()
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = Inter),
        displayMedium = base.displayMedium.copy(fontFamily = Inter),
        displaySmall = base.displaySmall.copy(fontFamily = Inter),
        headlineLarge = base.headlineLarge.copy(fontFamily = Inter),
        headlineMedium = base.headlineMedium.copy(fontFamily = Inter),
        headlineSmall = base.headlineSmall.copy(fontFamily = Inter),
        titleLarge = base.titleLarge.copy(fontFamily = Inter),
        titleMedium = base.titleMedium.copy(fontFamily = Inter),
        titleSmall = base.titleSmall.copy(fontFamily = Inter),
        bodyLarge = base.bodyLarge.copy(fontFamily = Inter),
        bodyMedium = base.bodyMedium.copy(fontFamily = Inter),
        // Material's 16sp line height is under 1.4x the 12sp size; diacritics need the room.
        bodySmall = base.bodySmall.copy(fontFamily = Inter, lineHeight = 17.sp),
        labelLarge = base.labelLarge.copy(fontFamily = Inter),
        labelMedium = base.labelMedium.copy(fontFamily = Inter),
        labelSmall = base.labelSmall.copy(fontFamily = Inter),
    )
}
