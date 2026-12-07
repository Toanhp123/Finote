package io.github.toanhp123.finote.ui.common.component.layout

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.control.FinoteIconButton
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE) // the legacy mode measures every glyph as one pixel, so nothing would wrap
class FinoteLargeTopBarTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var collapse: FinoteTitleCollapse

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

    @Test
    fun `exactly one heading at any collapse`() {
        showWithList()
        rule.onAllNodes(isHeading()).assertCountEquals(1)

        repeat(3) { rule.onNodeWithTag("list").performTouchInput { swipeUp() } }
        rule.waitForIdle()

        assertEquals(collapse.maxOffsetPx, collapse.offsetPx, 0f)
        rule.onAllNodes(isHeading()).assertCountEquals(1)
    }

    @Test
    fun `large title wraps at font scale 2`() {
        val title = "A very long title that has to wrap onto several lines"
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FinoteTheme { FinoteLargeTopBar(title = title, collapse = rememberFinoteTitleCollapse()) }
            }
        }

        val node = rule.onAllNodes(isHeading()).onFirst()
        node.assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        assertTrue(results.single().lineCount > 1)
        assertFalse(results.single().hasVisualOverflow)
    }

    @Test
    fun `small title of the large bar is one line at large font`() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                FinoteTheme {
                    collapse = rememberFinoteTitleCollapse()
                    FinoteLargeTopBar(
                        title = "Transactions",
                        collapse = collapse,
                        actions = {
                            FinoteIconButton(R.drawable.ic_search, contentDescription = "Search", onClick = {})
                        },
                    )
                }
            }
        }
        rule.runOnIdle { collapse.connection.onPreScroll(Offset(0f, -10_000f), NestedScrollSource.UserInput) }
        rule.waitForIdle()

        val results = mutableListOf<TextLayoutResult>()
        rule
            .onAllNodes(isHeading())
            .onFirst()
            .fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult]
            .action!!(results)
        assertEquals(1, results.single().lineCount)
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
