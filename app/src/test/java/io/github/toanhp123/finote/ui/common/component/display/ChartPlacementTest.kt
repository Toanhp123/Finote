package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartPlacementTest {
    private val bounds = Size(300f, 100f)
    private val label = Size(50f, 12f)
    private val gap = 6f

    private fun place(line: List<Offset>): Rect = Rect(todayLabelTopLeft(line.last(), label, bounds, gap, line), label)

    private fun assertInside(rect: Rect) {
        assertTrue("outside bounds: $rect", rect.left >= 0f && rect.top >= 0f)
        assertTrue("outside bounds: $rect", rect.right <= bounds.width && rect.bottom <= bounds.height)
    }

    /** No sample along the segments falls inside [rect]. */
    private fun assertClear(
        rect: Rect,
        line: List<Offset>,
    ) {
        line.zipWithNext().forEach { (a, b) ->
            repeat(101) { i ->
                val p = Offset(a.x + (b.x - a.x) * i / 100f, a.y + (b.y - a.y) * i / 100f)
                assertTrue("line crosses $rect at $p", !rect.contains(p))
            }
        }
    }

    @Test
    fun `label sits right of the dot when it fits`() {
        val rect = place(listOf(Offset(0f, 90f), Offset(100f, 50f)))

        assertEquals(106f, rect.left, 0f)
        assertEquals(50f, rect.center.y, 0f)
    }

    @Test
    fun `flat line at the right edge puts the label above`() {
        val rect = place(listOf(Offset(0f, 50f), Offset(296f, 50f)))

        assertTrue(rect.bottom <= 50f - gap)
        assertTrue(rect.right <= 290f)
    }

    @Test
    fun `peak at the last day stays inside`() {
        val line = listOf(Offset(0f, 96f), Offset(296f, 4f))
        val rect = place(line)

        assertInside(rect)
        assertClear(rect, line)
    }

    @Test
    fun `refund dip at the right edge stays inside`() {
        val line = listOf(Offset(0f, 20f), Offset(296f, 96f))
        val rect = place(line)

        assertInside(rect)
        assertClear(rect, line)
    }

    @Test
    fun `plot point keeps the dot inside`() {
        assertEquals(Offset(296f, 4f), plotPoint(1f, 1f, Size(300f, 100f), 4f))
        assertEquals(Offset(4f, 96f), plotPoint(0f, 0f, Size(300f, 100f), 4f))
    }
}
