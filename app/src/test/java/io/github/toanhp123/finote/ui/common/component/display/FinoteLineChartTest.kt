package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val DESCRIPTION = "Spending chart"
private const val DAYS = 30
private const val STEP = 1_000L
private const val FIFTEENTH = 15
private val CHART_WIDTH = 328.dp

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteLineChartTest {
    @get:Rule
    val rule = createComposeRule()

    private var density = Density(1f)
    private var chartHeight = 0.dp
    private var dot = 0.dp

    private fun show(
        xLabels: List<Int> = emptyList(),
        dayCount: Int = DAYS,
        line: ChartLine = ChartLine.Primary,
    ) = rule.setContent {
        FinoteTheme {
            density = LocalDensity.current
            chartHeight = FinoteTheme.sizes.chartHeight
            dot = FinoteTheme.sizes.chartDot
            Box(Modifier.width(CHART_WIDTH)) {
                FinoteLineChart(
                    series = listOf(ChartSeries(List(dayCount) { (it + 1) * STEP }, line)),
                    dayCount = dayCount,
                    contentDescription = DESCRIPTION,
                    xLabels = xLabels,
                )
            }
        }
    }

    private fun chartBox(): Rect = rule.onNode(hasContentDescription(DESCRIPTION)).fetchSemanticsNode().boundsInRoot

    private fun label(text: String): Rect =
        rule.onNode(hasText(text), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun dotPx(): Float = with(density) { dot.toPx() }

    private val anyText = SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)

    @Test
    fun `x labels show under the chart`() {
        show(xLabels = listOf(1, FIFTEENTH, DAYS))

        listOf("1", "15", "30").forEach { rule.onNode(hasText(it), useUnmergedTree = true).assertExists() }
        rule.onNode(hasContentDescription(DESCRIPTION)).assertHeightIsEqualTo(chartHeight)
        val box = chartBox()
        listOf("1", "15", "30").forEach { assertTrue("label $it below the box", label(it).top >= box.bottom) }
    }

    @Test
    fun `labels follow the plot x mapping`() {
        show(xLabels = listOf(1, FIFTEENTH, DAYS))

        val box = chartBox()
        val inset = dotPx() / 2
        assertEquals(box.left + inset, label("1").center.x, 1f)
        val expected = box.left + inset + 14f / 29f * (box.width - dotPx())
        assertEquals(expected, label("15").center.x, 1f)
    }

    @Test
    fun `the last label stays inside the box`() {
        show(xLabels = listOf(1, FIFTEENTH, DAYS))

        assertTrue(label("30").right <= chartBox().right)
    }

    @Test
    fun `no labels by default`() {
        show()

        rule.onAllNodes(anyText, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `no labels when dayCount is 1`() {
        show(xLabels = listOf(1), dayCount = 1)

        rule.onAllNodes(anyText, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun `a dotted series composes`() {
        show(line = ChartLine.Dotted)

        rule.onNode(hasContentDescription(DESCRIPTION)).assertExists()
    }
}
