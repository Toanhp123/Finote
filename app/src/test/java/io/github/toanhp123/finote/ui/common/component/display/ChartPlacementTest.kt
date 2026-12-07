package io.github.toanhp123.finote.ui.common.component.display

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartPlacementTest {
    @Test
    fun `label sits right of the dot when it fits`() {
        assertEquals(LabelSide.End, todayLabelSide(dotX = 100f, labelWidth = 50f, chartWidth = 300f, gap = 4f))
    }

    @Test
    fun `label flips left at the right edge`() {
        assertEquals(LabelSide.Start, todayLabelSide(dotX = 280f, labelWidth = 50f, chartWidth = 300f, gap = 4f))
    }

    @Test
    fun `first day keeps the label right`() {
        assertEquals(LabelSide.End, todayLabelSide(dotX = 0f, labelWidth = 50f, chartWidth = 300f, gap = 4f))
    }
}
