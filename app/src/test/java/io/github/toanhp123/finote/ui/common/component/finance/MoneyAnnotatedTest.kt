package io.github.toanhp123.finote.ui.common.component.finance

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.em
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyAnnotatedTest {
    private val sign = SpanStyle(fontSize = 0.6.em)
    private val dong = "\u20AB"

    @Test
    fun `sign after the number gets the span`() {
        val text = "12.450.000\u00A0$dong"
        val result = moneyAnnotated(text, sign)
        val start = text.indexOf(dong)
        assertEquals(text, result.text)
        assertEquals(1, result.spanStyles.size)
        assertEquals(start, result.spanStyles[0].start)
        assertEquals(start + 1, result.spanStyles[0].end)
        assertEquals(sign, result.spanStyles[0].item)
    }

    @Test
    fun `sign before the number gets the span`() {
        val result = moneyAnnotated("${dong}12,450,000", sign)
        assertEquals(1, result.spanStyles.size)
        assertEquals(0, result.spanStyles[0].start)
        assertEquals(1, result.spanStyles[0].end)
        assertEquals(sign, result.spanStyles[0].item)
    }

    @Test
    fun `null style leaves the text plain`() {
        val text = "12.450.000\u00A0$dong"
        val result = moneyAnnotated(text, null)
        assertTrue(result.spanStyles.isEmpty())
        assertEquals(text, result.text)
    }

    @Test
    fun `text without the sign stays plain`() {
        val result = moneyAnnotated("12.450.000", sign)
        assertTrue(result.spanStyles.isEmpty())
    }
}
