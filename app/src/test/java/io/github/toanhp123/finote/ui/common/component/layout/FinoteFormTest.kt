package io.github.toanhp123.finote.ui.common.component.layout

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.component.control.FinoteButton
import io.github.toanhp123.finote.ui.common.component.control.FinoteChip
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LONG_COUNT = 30
private val NO_PADDING = PaddingValues()

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37])
class FinoteFormTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `form keeps the footer visible when content is long`() {
        rule.setContent {
            FinoteTheme {
                FinoteForm(contentPadding = NO_PADDING, footer = { FinoteButton(text = "Save", onClick = {}) }) {
                    repeat(LONG_COUNT) { Text("Row $it") }
                }
            }
        }

        rule.onNodeWithText("Save").assertIsDisplayed()
    }

    @Test
    fun `form footer is absent when null`() {
        rule.setContent { FinoteTheme { FinoteForm(NO_PADDING) { Text("Row") } } }

        rule.onNodeWithText("Row").assertIsDisplayed()
        rule.onAllNodesWithText("Save").assertCountEquals(0)
    }

    @Test
    fun `first child sits 8dp under the top of the form`() {
        rule.setContent { FinoteTheme { FinoteForm(NO_PADDING) { Text("First", Modifier.testTag("first")) } } }

        rule.onNodeWithTag("first").assertTopPositionInRootIsEqualTo(8.dp)
    }

    @Test
    fun `without a footer the last child ends 8dp above the bottom of the form`() {
        rule.setContent {
            FinoteTheme {
                FinoteForm(NO_PADDING, Modifier.testTag("form")) {
                    repeat(LONG_COUNT) { Text("Row $it", Modifier.testTag("row$it")) }
                }
            }
        }
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, Float.MAX_VALUE) }
        rule.waitForIdle()

        val formBottom = rule.onNodeWithTag("form").getUnclippedBoundsInRoot().bottom
        val lastBottom = rule.onNodeWithTag("row${LONG_COUNT - 1}").getUnclippedBoundsInRoot().bottom
        assertEquals(8f, (formBottom - lastBottom).value, 0.01f)
    }

    // The scroll pads `xs` under the last child and the footer pads `lg - xs` over its content, so the sum stays `lg`.
    @Test
    fun `the footer sits lg below the last child of scrolled content`() {
        rule.setContent {
            FinoteTheme {
                FinoteForm(NO_PADDING, footer = { Box(Modifier.fillMaxWidth().height(48.dp).testTag("footer")) }) {
                    Box(Modifier.fillMaxWidth().height(2000.dp).testTag("last"))
                }
            }
        }
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, Float.MAX_VALUE) }
        rule.waitForIdle()

        val lastBottom = rule.onNodeWithTag("last").getUnclippedBoundsInRoot().bottom
        val footerTop = rule.onNodeWithTag("footer").getUnclippedBoundsInRoot().top
        assertEquals(16f, (footerTop - lastBottom).value, 0.01f)
    }

    // A control under 48dp ends the content: the scroll clips at the content, so it pads `xs` to keep the touch margin.
    @Test
    fun `a tap 3dp below a small last control, above the footer, hits it`() {
        var clicked = 0
        rule.setContent {
            FinoteTheme {
                FinoteForm(NO_PADDING, footer = { Text("Save") }) {
                    Box(Modifier.fillMaxWidth().height(2000.dp))
                    FinoteChip(text = "Food", selected = false, onClick = { clicked++ })
                }
            }
        }
        rule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, Float.MAX_VALUE) }
        rule.waitForIdle()

        rule.onNodeWithText("Food").performTouchInput { click(Offset(centerX, height + 3.dp.toPx())) }

        assertEquals(1, clicked)
    }

    @Test
    fun `uses the passed scroll state`() {
        lateinit var state: ScrollState
        rule.setContent {
            state = rememberScrollState()
            FinoteTheme {
                FinoteForm(NO_PADDING, scrollState = state) {
                    repeat(LONG_COUNT + 10) { Text("Row $it") }
                }
            }
        }

        rule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
        rule.waitForIdle()

        assertTrue(state.value > 0)
    }

    // The form applies the padding itself: it is not drawn by the caller as well, and not twice.
    @Test
    fun `the footer sits the bottom content padding above the form bottom`() {
        rule.setContent {
            FinoteTheme {
                FinoteForm(
                    contentPadding = PaddingValues(bottom = 48.dp),
                    footer = { Text("Save", Modifier.testTag("footer")) },
                ) { Text("Row") }
            }
        }

        val rootBottom = rule.onRoot().getUnclippedBoundsInRoot().bottom
        val footerBottom = rule.onNodeWithTag("footer").getUnclippedBoundsInRoot().bottom
        // The footer wraps its child in `lg`: its text ends `lg` above the footer's own bottom edge.
        assertEquals(48f + 16f, (rootBottom - footerBottom).value, 0.01f)
    }
}
