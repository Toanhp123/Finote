package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Test

class FinoteTitleCollapseTest {
    private val source = NestedScrollSource.UserInput

    private fun collapse() = FinoteTitleCollapse().apply { maxOffsetPx = 100f }

    @Test
    fun `scrolling up collapses first`() {
        val collapse = collapse()

        val consumed = collapse.connection.onPreScroll(Offset(0f, -30f), source)

        assertEquals(Offset(0f, -30f), consumed)
        assertEquals(30f, collapse.offsetPx, 0f)
        assertEquals(0.3f, collapse.fraction, 0.0001f)
    }

    @Test
    fun `collapse stops at the max`() {
        val collapse = collapse()

        val consumed = collapse.connection.onPreScroll(Offset(0f, -150f), source)

        assertEquals(Offset(0f, -100f), consumed)
        assertEquals(100f, collapse.offsetPx, 0f)
    }

    @Test
    fun `scrolling down expands only with leftover`() {
        val collapse = collapse()
        collapse.connection.onPreScroll(Offset(0f, -100f), source)

        val pre = collapse.connection.onPreScroll(Offset(0f, 40f), source)
        val post = collapse.connection.onPostScroll(Offset.Zero, Offset(0f, 40f), source)

        assertEquals(Offset.Zero, pre)
        assertEquals(Offset(0f, 40f), post)
        assertEquals(60f, collapse.offsetPx, 0f)
    }

    @Test
    fun `a smaller max clamps the offset`() {
        val collapse = collapse()
        collapse.connection.onPreScroll(Offset(0f, -100f), source)

        collapse.maxOffsetPx = 50f

        assertEquals(50f, collapse.offsetPx, 0f)
    }

    @Test
    fun `before the first measure nothing collapses`() {
        val collapse = FinoteTitleCollapse()

        val consumed = collapse.connection.onPreScroll(Offset(0f, -30f), source)

        assertEquals(Offset.Zero, consumed)
        assertEquals(0f, collapse.fraction, 0f)
    }
}
