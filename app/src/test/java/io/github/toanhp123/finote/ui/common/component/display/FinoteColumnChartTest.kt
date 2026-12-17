package io.github.toanhp123.finote.ui.common.component.display

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val DESCRIPTION = "Six months"
private const val MONTHS = 6
private const val CLICKED = 2
private const val MIN_TARGET = 48
private const val STEP = 1_000L
private val CHART_WIDTH = 328.dp

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")
class FinoteColumnChartTest {
    @get:Rule
    val rule = createComposeRule()

    private var density = Density(1f)
    private var chartHeight = 0.dp
    private val clicks = mutableListOf<Int>()
    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun show(
        count: Int = MONTHS,
        withSelection: Boolean = true,
    ) = rule.setContent {
        FinoteTheme {
            density = LocalDensity.current
            chartHeight = FinoteTheme.sizes.chartHeight
            Box(Modifier.width(CHART_WIDTH)) {
                FinoteColumnChart(
                    columns = List(count) { ChartColumn((it + 1) * STEP, "T$it", isCurrent = it == count - 1) },
                    contentDescription = DESCRIPTION,
                    selection =
                        ColumnSelection(onSelect = { clicks += it }, description = { "Month $it" })
                            .takeIf { withSelection },
                )
            }
        }
    }

    private fun chartBox(): Rect = rule.onNodeWithContentDescription(DESCRIPTION).fetchSemanticsNode().boundsInRoot

    @Test
    fun `no selection adds no click targets`() {
        show(withSelection = false)

        rule.onAllNodes(button).assertCountEquals(0)
    }

    @Test
    fun `each column is a button`() {
        show()

        rule.onAllNodes(button).assertCountEquals(MONTHS)
        repeat(MONTHS) { i ->
            rule
                .onNode(hasContentDescription("Month $i"))
                .assertWidthIsAtLeast(MIN_TARGET.dp)
                .assertHeightIsEqualTo(chartHeight)
        }
    }

    @Test
    fun `selected follows isCurrent`() {
        show()

        rule.onNode(hasContentDescription("Month ${MONTHS - 1}")).assertIsSelected()
        rule.onNode(hasContentDescription("Month 0")).assertIsNotSelected()
    }

    @Test
    fun `click selects`() {
        show()

        rule.onNode(hasContentDescription("Month $CLICKED")).performClick()

        assertEquals(listOf(CLICKED), clicks)
    }

    @Test
    fun `two column slots are centered`() {
        show(count = 2)

        val box = chartBox()
        val left =
            rule
                .onNode(hasContentDescription("Month 0"))
                .fetchSemanticsNode()
                .boundsInRoot.left
        // Four of the six slots are empty: two of them sit left of the first column.
        assertEquals(box.left + box.width * (4f / 2) / MONTHS, left, 1f)
    }
}
