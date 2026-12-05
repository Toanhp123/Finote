package io.github.toanhp123.finote.ui.common.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

/** Amount styles use tabular figures so digits line up in a column. */
data class FinoteTypography(
    val material: Typography = Typography(),
    val amountLarge: TextStyle = amountStyle(32, 40, FontWeight.Bold),
    val amountMedium: TextStyle = amountStyle(20, 28, FontWeight.SemiBold),
    val amountSmall: TextStyle = amountStyle(14, 20, FontWeight.SemiBold),
)

private fun amountStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
) = TextStyle(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    fontFeatureSettings = "tnum",
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.None),
)
