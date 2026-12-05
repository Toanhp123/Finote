package io.github.toanhp123.finote.ui.common.format

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AmountInputFormatTest {
    private val vi = Locale.forLanguageTag("vi")
    private val en = Locale.forLanguageTag("en")

    private fun shown(
        text: String,
        locale: Locale = en,
    ) = GroupedDigitsTransformation(locale).filter(AnnotatedString(text)).text.text

    @Test
    fun `vi groups with dots`() {
        assertEquals("1.234.567", shown("1234567", vi))
    }

    @Test
    fun `en groups with commas`() {
        assertEquals("1,234,567", shown("1234567", en))
    }

    @Test
    fun `empty and short stay as is`() {
        listOf("", "7", "999").forEach { assertEquals(it, shown(it)) }
    }

    @Test
    fun `nineteen digits`() {
        assertEquals("9,223,372,036,854,775,807", shown("9223372036854775807"))
    }

    @Test
    fun `leading minus stays outside the grouping`() {
        assertEquals("-1,234", shown("-1234"))
        assertEquals("-123", shown("-123"))
    }

    @Test
    fun `offsets round trip`() {
        listOf("", "7", "1234", "1234567", "-1234567", "9223372036854775807").forEach { text ->
            val mapping = GroupedDigitsTransformation(en).filter(AnnotatedString(text)).offsetMapping
            for (offset in 0..text.length) {
                assertEquals(text, offset, mapping.transformedToOriginal(mapping.originalToTransformed(offset)))
            }
        }
    }

    @Test
    fun `cursor skips the separator after its digit and the end maps to the end`() {
        val result = GroupedDigitsTransformation(en).filter(AnnotatedString("1234567"))
        assertEquals(2, result.offsetMapping.originalToTransformed(1))
        assertEquals(result.text.length, result.offsetMapping.originalToTransformed(7))
        assertEquals(7, result.offsetMapping.transformedToOriginal(result.text.length))
    }
}
