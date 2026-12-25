package io.github.toanhp123.finote.ui.common.component.layout

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.component.display.fitFloor
import io.github.toanhp123.finote.ui.common.theme.FinoteSpacing
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

private val TAB_TITLES =
    listOf(
        R.string.tab_overview,
        R.string.tab_transactions,
        R.string.tab_analysis,
        R.string.tab_budget,
        R.string.tab_settings,
    )

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // the legacy mode measures every glyph as one pixel, so nothing would wrap
class FinoteLargeTopBarTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var collapse: FinoteTitleCollapse

    private var fontScale by mutableFloatStateOf(1f)
    private var hasAction by mutableStateOf(true)
    private var isDividerShown by mutableStateOf(false)

    private fun showWithList(title: String = "Transactions") {
        rule.setContent {
            FinoteTheme {
                val state = rememberFinoteTitleCollapse()
                collapse = state
                Column(Modifier.fillMaxSize().nestedScroll(state.connection)) {
                    FinoteLargeTopBar(title = title, collapse = state)
                    LazyColumn(Modifier.testTag("list")) { items(60) { Text("row $it") } }
                }
            }
        }
    }

    /** The bar alone, tagged "bar"; its action (when [hasAction]) is tagged "action". Driven by [fontScale]. */
    private fun showBar(title: String = "Transactions") {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme {
                    collapse = rememberFinoteTitleCollapse()
                    FinoteLargeTopBar(
                        title = title,
                        collapse = collapse,
                        modifier = Modifier.testTag("bar"),
                        isDividerShown = isDividerShown,
                        actions = {
                            if (hasAction) {
                                FinoteIconButton(
                                    iconRes = R.drawable.ic_search,
                                    contentDescription = "Search",
                                    onClick = {},
                                    modifier = Modifier.testTag("action"),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    // Collapses fully, then gives back what the fraction leaves expanded: no cap, so any fraction is reachable.
    private fun setFraction(fraction: Float) {
        rule.runOnIdle {
            collapse.connection.onPreScroll(Offset(0f, -10_000f), NestedScrollSource.UserInput)
            collapse.connection.onPostScroll(
                consumed = Offset.Zero,
                available = Offset(0f, collapse.maxOffsetPx * (1f - fraction)),
                source = NestedScrollSource.UserInput,
            )
        }
        rule.waitForIdle()
    }

    private fun bounds(tag: String): Rect = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun headingBounds(): Rect =
        rule
            .onAllNodes(isHeading())
            .onFirst()
            .fetchSemanticsNode()
            .boundsInRoot

    @Test
    fun `exactly one heading at any collapse`() {
        showWithList()
        rule.onAllNodes(isHeading()).assertCountEquals(1)

        rule.runOnIdle {
            collapse.connection.onPreScroll(Offset(0f, -collapse.maxOffsetPx / 2), NestedScrollSource.UserInput)
        }
        rule.waitForIdle()
        rule.onAllNodes(isHeading()).assertCountEquals(1)
        rule.onAllNodesWithText("Transactions").assertCountEquals(1)

        repeat(3) { rule.onNodeWithTag("list").performTouchInput { swipeUp() } }
        rule.waitForIdle()

        assertEquals(collapse.maxOffsetPx, collapse.offsetPx, 0f)
        rule.onAllNodes(isHeading()).assertCountEquals(1)
    }

    @Test
    fun `bar height shrinks by exactly the offset`() {
        showBar()
        val expanded =
            rule
                .onNodeWithTag("bar")
                .fetchSemanticsNode()
                .size.height

        for (fraction in listOf(0.5f, 1f)) {
            setFraction(fraction)
            val height =
                rule
                    .onNodeWithTag("bar")
                    .fetchSemanticsNode()
                    .size.height
            assertEquals(collapse.offsetPx, (expanded - height).toFloat(), 1f)
        }
    }

    @Test
    fun `title never overlaps the action`() {
        showBar()
        for (scale in listOf(1f, 2f)) {
            rule.runOnIdle { fontScale = scale }
            var expandedHeight = 0f
            for (fraction in listOf(0f, 0.5f, 1f)) {
                setFraction(fraction)
                val heading = headingBounds()
                assertTrue(
                    "scale $scale fraction $fraction: ${heading.right} > ${bounds("action").left}",
                    heading.right <= bounds("action").left + 1f,
                )
                if (fraction == 0f) expandedHeight = heading.height
                if (fraction == 1f) assertTrue(heading.height < expandedHeight)
            }
        }
    }

    @Test
    fun `collapsed title stays inside the row at font scale 2`() {
        fontScale = 2f
        showBar()
        setFraction(1f)

        val heading = headingBounds()
        val bar = bounds("bar")
        assertTrue("top ${heading.top} < ${bar.top}", heading.top >= bar.top - 1f)
        assertTrue("bottom ${heading.bottom} > ${bar.bottom}", heading.bottom <= bar.bottom + 1f)
    }

    @Test
    fun `a title that auto size shrinks still collapses to the row at font scale 2`() {
        fontScale = 2f
        lateinit var density: Density
        lateinit var titleLarge: TextStyle
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme {
                    density = LocalDensity.current
                    titleLarge = FinoteTheme.typography.material.titleLarge
                    FinoteLargeTopBar(
                        title = "Extraordinarilylongtitlewithoutanyspaces",
                        collapse = rememberFinoteTitleCollapse().also { collapse = it },
                        modifier = Modifier.testTag("bar"),
                    )
                }
            }
        }
        setFraction(1f)

        // At fraction 1 the bar is exactly the row tall. The heading's bounds include the layer scale.
        val rowHeight = bounds("bar").height
        val lineHeight = with(density) { titleLarge.lineHeight.toPx() }
        val height = headingBounds().height
        assertTrue("heading $height > row $rowHeight", height <= rowHeight + 1f)
        assertTrue("heading $height < 0.8 * line $lineHeight", height >= 0.8f * lineHeight)
    }

    @Test
    fun `release mid way does not snap`() {
        showBar()
        setFraction(0.5f)
        val offset = collapse.offsetPx

        rule.mainClock.advanceTimeBy(1_000)

        assertEquals(offset, collapse.offsetPx, 0f)
    }

    @Test
    fun `every large title shows in full at font scale 2`() {
        lateinit var measurer: TextMeasurer
        lateinit var style: TextStyle
        lateinit var density: Density
        lateinit var spacing: FinoteSpacing
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FinoteTheme {
                    // Same provider block as the bar, so the measurer sees the doubled font scale (P13).
                    measurer = rememberTextMeasurer()
                    style = FinoteTheme.typography.largeTitle
                    density = LocalDensity.current
                    spacing = FinoteTheme.spacing
                    FinoteLargeTopBar(
                        title = "Transactions",
                        collapse = rememberFinoteTitleCollapse().also { collapse = it },
                        modifier = Modifier.testTag("bar"),
                        actions = {
                            FinoteIconButton(
                                iconRes = R.drawable.ic_search,
                                contentDescription = "Search",
                                onClick = {},
                                modifier = Modifier.testTag("action"),
                            )
                        },
                    )
                }
            }
        }
        val slotWidth =
            bounds("bar").width - 2 * with(density) { (spacing.xs + spacing.md).toPx() } - bounds("action").width
        val context = ApplicationProvider.getApplicationContext<Context>()

        rule.runOnIdle {
            for (tag in listOf("vi", "en", "ja", "zh-CN")) {
                val config =
                    Configuration(
                        context.resources.configuration,
                    ).apply { setLocale(Locale.forLanguageTag(tag)) }
                val localized = context.createConfigurationContext(config)
                for (id in TAB_TITLES) {
                    val text = localized.getString(id)
                    val layout =
                        measurer.measure(
                            text = text,
                            style = style.copy(fontSize = fitFloor(style.fontSize, 2f)),
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1,
                            constraints = Constraints(maxWidth = slotWidth.toInt()),
                        )
                    assertFalse("'$text' ($tag) overflows at its smallest size", layout.hasVisualOverflow)
                }
            }
        }
    }

    @Test
    fun `toggling the action keeps one layout pass`() {
        hasAction = false
        // Long enough to fill the slot, so a stale slot width would show as an overlap.
        showBar(title = "A very long title that has to shrink and ellipsize")
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread {
            hasAction = true
            Snapshot.sendApplyNotifications() // tell the composer now, so the next frame holds the whole change
        }
        rule.mainClock.advanceTimeByFrame()

        assertTrue(headingBounds().right <= bounds("action").left + 1f)
    }

    @Test
    fun `divider flag follows isDividerShown`() {
        showBar()
        rule.onNode(SemanticsMatcher.expectValue(TopBarDividerShown, false)).assertExists()

        rule.runOnIdle { isDividerShown = true }

        rule.onNode(SemanticsMatcher.expectValue(TopBarDividerShown, true)).assertExists()
    }

    @Test
    fun `the pinned slot stays under the title and above the divider when collapsed`() {
        rule.setContent {
            FinoteTheme {
                collapse = rememberFinoteTitleCollapse()
                FinoteLargeTopBar(
                    title = "Transactions",
                    collapse = collapse,
                    pinned = { Text("month", Modifier.testTag("pinned")) },
                )
            }
        }

        setFraction(1f)

        assertTrue(headingBounds().bottom <= bounds("pinned").top + 1f)
        val divider = rule.onNode(SemanticsMatcher.keyIsDefined(TopBarDividerShown)).fetchSemanticsNode()
        assertEquals(bounds("pinned").bottom, divider.boundsInRoot.bottom, 0f)
    }

    @Test
    fun `a lazy list that fits does not collapse the title`() {
        rule.setContent {
            FinoteTheme {
                val state = rememberFinoteTitleCollapse()
                val listState = rememberLazyListState()
                collapse = state
                TrackBodyScroll(state, listState)
                Column(Modifier.fillMaxSize().nestedScroll(state.connection)) {
                    FinoteLargeTopBar(title = "Transactions", collapse = state)
                    LazyColumn(Modifier.testTag("list"), state = listState) { items(2) { Text("row $it") } }
                }
            }
        }

        rule.onNodeWithTag("list").performTouchInput { swipeUp() }
        rule.waitForIdle()

        assertEquals(0f, collapse.fraction, 0f)
        rule.onAllNodes(isHeading()).onFirst().assertIsDisplayed()
    }

    @Test
    fun `title expands again when the collapsed list shrinks to fit`() {
        var rows by mutableIntStateOf(60)
        rule.setContent {
            FinoteTheme {
                val state = rememberFinoteTitleCollapse()
                val listState = rememberLazyListState()
                collapse = state
                TrackBodyScroll(state, listState)
                Column(Modifier.fillMaxSize().nestedScroll(state.connection)) {
                    FinoteLargeTopBar(title = "Transactions", collapse = state)
                    LazyColumn(Modifier.testTag("list"), state = listState) { items(rows) { Text("row $it") } }
                }
            }
        }
        repeat(3) { rule.onNodeWithTag("list").performTouchInput { swipeUp() } }
        rule.waitForIdle()
        assertEquals(1f, collapse.fraction, 0f)

        rule.runOnIdle { rows = 2 }
        rule.waitForIdle()

        assertEquals(0f, collapse.fraction, 0f)
    }

    @Test
    fun `a lazy list reports its overflow including the bottom padding`() {
        var overflowPx = 0f
        rule.setContent {
            FinoteTheme {
                val state = rememberFinoteTitleCollapse()
                val listState = rememberLazyListState()
                collapse = state
                overflowPx = with(LocalDensity.current) { 30.dp.toPx() }
                TrackBodyScroll(state, listState)
                // One item of 180dp and 50dp of padding in a 200dp list: 30dp does not fit.
                LazyColumn(
                    modifier = Modifier.height(200.dp),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 50.dp),
                ) { item { Box(Modifier.height(180.dp)) } }
            }
        }
        rule.waitForIdle()

        assertEquals(overflowPx, collapse.bodyOverflowPx, 1f)
    }

    @Test
    fun `collapse survives save and restore`() {
        val tester = StateRestorationTester(rule)
        tester.setContent {
            FinoteTheme {
                collapse = rememberFinoteTitleCollapse()
                FinoteLargeTopBar(title = "Settings", collapse = collapse)
            }
        }
        rule.runOnIdle {
            assertTrue(collapse.maxOffsetPx > 0f)
            collapse.connection.onPreScroll(Offset(0f, -10_000f), NestedScrollSource.UserInput)
        }

        tester.emulateSavedInstanceStateRestore()

        rule.runOnIdle {
            assertTrue(collapse.maxOffsetPx > 0f)
            assertEquals(collapse.maxOffsetPx, collapse.offsetPx, 0f)
        }
    }
}
