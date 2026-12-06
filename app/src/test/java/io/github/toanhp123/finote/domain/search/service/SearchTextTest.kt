package io.github.toanhp123.finote.domain.search.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchTextTest {
    @Test
    fun `tokens become quoted prefix terms joined by a space`() {
        assertEquals("\"pho*\" \"bo*\"", SearchText.matchExpression("pho bo"))
    }

    @Test
    fun `only d-stroke is folded here, the tokenizer folds the rest`() {
        assertEquals("\"Dường*\"", SearchText.matchExpression("Đường"))
        assertEquals("\"dong*\"", SearchText.matchExpression("đong"))
    }

    @Test
    fun `quotes, stars and punctuation split tokens and never reach the output`() {
        assertEquals("\"a*\" \"b*\" \"c*\"", SearchText.matchExpression("a\"b-c*"))
        assertEquals("\"50*\" \"000*\"", SearchText.matchExpression("50.000"))
    }

    @Test
    fun `text with no letter or digit has no expression`() {
        assertNull(SearchText.matchExpression("!!! 😀"))
        assertNull(SearchText.matchExpression(""))
    }

    @Test
    fun `decomposed input is composed before tokenizing`() {
        assertEquals("\"Tiến*\"", SearchText.matchExpression("Tiến"))
    }

    @Test
    fun `a whole-text number is an amount`() {
        assertEquals(50_000L, SearchText.amountOf("50000"))
        assertEquals(50_000L, SearchText.amountOf("50.000"))
        assertEquals(50_000L, SearchText.amountOf("50,000"))
        assertEquals(1_250_000L, SearchText.amountOf("1,250,000"))
        assertEquals(50_000L, SearchText.amountOf("50k"))
        assertEquals(1_250_000L, SearchText.amountOf("1.250k"))
        assertEquals(50_000L, SearchText.amountOf(" 50K "))
    }

    @Test
    fun `anything else is not an amount`() {
        listOf(
            "0",
            "-50",
            "50.5",
            "50.00",
            "5.0000",
            "1.000,000",
            "99999999999999999999",
            "9223372036854775807k",
            "grab 50k",
            "k",
            "",
        ).forEach { assertNull(it, SearchText.amountOf(it)) }
    }
}
