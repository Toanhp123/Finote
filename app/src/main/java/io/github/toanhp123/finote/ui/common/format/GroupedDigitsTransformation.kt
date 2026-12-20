package io.github.toanhp123.finote.ui.common.format

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val GROUP_SIZE = 3

/**
 * Shows a digits-only amount with the grouping separator of [locale] (`1.234.567` in Vietnamese). Display only: the
 * field value stays raw digits. One leading minus is kept as is (a provisional start balance can be negative).
 */
class GroupedDigitsTransformation(
    locale: Locale,
) : VisualTransformation {
    private val separator = DecimalFormatSymbols.getInstance(locale).groupingSeparator

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val signLength = if (raw.startsWith("-")) 1 else 0
        val digitCount = raw.length - signLength
        // Original indexes that get a separator in front of them; the one at position k sits at transformed k + index.
        val breaks = (1 until digitCount).filter { (digitCount - it) % GROUP_SIZE == 0 }.map { it + signLength }
        val grouped = StringBuilder()
        raw.forEachIndexed { index, char ->
            if (index in breaks) grouped.append(separator)
            grouped.append(char)
        }
        val mapping =
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset + breaks.count { it <= offset }

                override fun transformedToOriginal(offset: Int) =
                    offset - breaks.withIndex().count { (position, original) -> original + position < offset }
            }
        return TransformedText(AnnotatedString(grouped.toString()), mapping)
    }
}
