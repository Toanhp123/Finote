package io.github.toanhp123.finote.ui.common.component.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantMonogramTest {
    @Test
    fun `vietnamese initial keeps its letter`() = assertEquals("Đ", monogramOf("điện lực"))

    @Test
    fun `digit is a monogram`() = assertEquals("7", monogramOf("7-Eleven"))

    @Test
    fun `symbol start has no monogram`() = assertNull(monogramOf("@home"))

    @Test
    fun `blank name has no monogram`() = assertNull(monogramOf("  "))

    @Test
    fun `color is stable and case blind`() =
        assertEquals(monogramColorArgb("Highlands"), monogramColorArgb(" highlands "))
}
