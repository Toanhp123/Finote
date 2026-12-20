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
    fun `overflow below the title height limits the collapse`() {
        val collapse = collapse().apply { bodyOverflowPx = 40f }

        val consumed = collapse.connection.onPreScroll(Offset(0f, -100f), source)
        // The body reports its overflow with the title collapsed, so the offset is added back.
        collapse.bodyOverflowPx = 0f + collapse.offsetPx

        assertEquals(Offset(0f, -40f), consumed)
        assertEquals(40f, collapse.offsetPx, 0f)
    }

    @Test
    fun `body that stops scrolling expands the title`() {
        val collapse = collapse()
        collapse.connection.onPreScroll(Offset(0f, -100f), source)

        collapse.bodyOverflowPx = 0f

        assertEquals(0f, collapse.offsetPx, 0f)
        assertEquals(0f, collapse.fraction, 0f)
        assertEquals(Offset.Zero, collapse.connection.onPreScroll(Offset(0f, -30f), source))
    }

    @Test
    fun `scrollable again collapses as before`() {
        val collapse = collapse()
        collapse.bodyOverflowPx = 0f
        collapse.bodyOverflowPx = Float.POSITIVE_INFINITY

        val consumed = collapse.connection.onPreScroll(Offset(0f, -30f), source)

        assertEquals(Offset(0f, -30f), consumed)
    }

    @Test
    fun `before the first measure nothing collapses`() {
        val collapse = FinoteTitleCollapse()

        val consumed = collapse.connection.onPreScroll(Offset(0f, -30f), source)

        assertEquals(Offset.Zero, consumed)
        assertEquals(0f, collapse.fraction, 0f)
    }
}
