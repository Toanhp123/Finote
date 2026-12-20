package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelFitTest {
    @Test
    fun `floor is a readable minimum when half the size is smaller`() {
        assertEquals(11f, fitFloor(13.sp, fontScale = 1f).value, 0f)
        assertEquals(11f, fitFloor(15.sp, fontScale = 1f).value, 0f)
    }

    @Test
    fun `floor is half the size when that is already readable`() {
        assertEquals(14.5f, fitFloor(29.sp, fontScale = 1f).value, 0f)
    }

    @Test
    fun `floor never exceeds the size itself`() {
        assertEquals(10f, fitFloor(10.sp, fontScale = 1f).value, 0f)
    }

    @Test
    fun `at a large font the half rule alone applies`() {
        assertEquals(6.5f, fitFloor(13.sp, fontScale = 2f).value, 0f)
    }
}
