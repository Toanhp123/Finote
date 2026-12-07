package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ChartGridTest {
    @get:Rule
    val rule = createComposeRule()

    private val delta = 1e-9

    private fun assertYs(
        expected: List<Double>,
        actual: List<Double>,
    ) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEach { (e, a) -> assertEquals(e, a, delta) }
    }

    @Test
    fun `mixed column grid steps from zero up to the ceiling`() {
        val ys = chartGridYs(floorY = -3_000_000.0, ceilY = 8_000_000.0, fromZero = true)

        assertYs(listOf(8_000_000.0 / 3, 16_000_000.0 / 3, 8_000_000.0, 0.0), ys)
    }

    @Test
    fun `all negative column grid steps from zero down to the floor`() {
        val ys = chartGridYs(floorY = -6.0, ceilY = 0.0, fromZero = true)

        assertYs(listOf(-2.0, -4.0, -6.0, 0.0), ys)
    }

    @Test
    fun `all positive column grid steps from zero up to the ceiling`() {
        val ys = chartGridYs(floorY = 0.0, ceilY = 9.0, fromZero = true)

        assertYs(listOf(3.0, 6.0, 9.0, 0.0), ys)
    }

    @Test
    fun `column grid has one line at zero and no other near it`() {
        val ys = chartGridYs(floorY = -6.0, ceilY = 0.0, fromZero = true)

        assertEquals(1, ys.count { it == 0.0 })
    }

    @Test
    fun `line grid keeps equal steps above the floor`() {
        val ys = chartGridYs(floorY = 10.0, ceilY = 40.0, fromZero = false)

        assertYs(listOf(20.0, 30.0, 40.0), ys)
        assertTrue(ys.none { it == 10.0 })
    }

    @Test
    fun `grid draws under the layers`() {
        var grid = emptyList<Any>()
        rule.setContent { FinoteTheme { grid = rememberChartGrid(0.0, 9.0, fromZero = true) } }

        rule.waitForIdle()

        assertEquals(4, grid.size)
        assertTrue(grid.all { it is UnderLayers })
    }
}
