package io.github.toanhp123.finote.ui.common.component.overlay

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class FinoteSnackbarStateTest {
    @get:Rule
    val rule = createComposeRule()

    private lateinit var state: FinoteSnackbarState
    private lateinit var scope: CoroutineScope

    @Before
    fun setContent() {
        rule.setContent {
            FinoteTheme {
                state = rememberFinoteSnackbarState()
                scope = rememberCoroutineScope()
                FinoteSnackbar(host = state.host)
            }
        }
    }

    @Test
    fun `it shows before messages that wait`() {
        show("A")
        show("B")
        assertShown("A")

        showFirst("U")
        assertShown("U")
        assertGone("A", "B")

        press("Undo")
        assertShown("B")
    }

    @Test
    fun `a pushed-aside message with an action comes back`() {
        val a = show("A", "Retry")

        showFirst("U")
        assertGone("A")
        assertFalse(a.isCompleted)

        press("Undo")
        assertShown("A")
        press("Retry")
        assertTrue(a.getCompleted())
    }

    @Test
    fun `a pushed-aside message without an action is dropped`() {
        val a = show("A")

        showFirst("U")
        assertFalse(a.getCompleted())

        press("Undo")
        assertGone("A", "U")
    }

    @Test
    fun `it ends by itself and returns false`() {
        val u = showFirst("U")

        rule.mainClock.advanceTimeBy(9_000)
        assertShown("U")
        rule.mainClock.advanceTimeBy(2_000)

        assertGone("U")
        assertFalse(u.getCompleted())
    }

    @Test
    fun `a message with an action still waits for the user`() {
        val a = show("A", "Retry")

        rule.mainClock.advanceTimeBy(60_000)

        assertShown("A")
        assertFalse(a.isCompleted)
    }

    @Test
    fun `a dismissed message with an action does not come back`() {
        val a = show("A", "Retry")

        rule.runOnUiThread { state.host.currentSnackbarData?.dismiss() }
        rule.waitForIdle()

        assertGone("A")
        assertFalse(a.getCompleted())
    }

    @Test
    fun `the action returns true`() {
        val u = showFirst("U")

        press("Undo")

        assertTrue(u.getCompleted())
        assertGone("U")
    }

    @Test
    fun `a press that lands together with the push counts as a press`() {
        val a = show("A", "Retry")

        rule.runOnUiThread {
            state.host.currentSnackbarData?.performAction()
            // Undispatched: it pushes before the pressed message has resumed.
            scope.async(start = CoroutineStart.UNDISPATCHED) { state.showFirst("U", "Undo") }
        }
        rule.waitForIdle()

        assertTrue(a.getCompleted())
        press("Undo")
        assertGone("A")
    }

    @Test
    fun `cancelling the caller takes the message away and lets the next one show`() {
        val u = showFirst("U")
        show("B")

        u.cancel()
        rule.waitForIdle()

        assertGone("U")
        assertShown("B")
    }

    @Test
    fun `cancelling a shown or waiting show lets the next one show`() {
        val a = show("A", "Retry")
        val b = show("B", "Retry B")
        show("C")

        b.cancel()
        a.cancel()
        rule.waitForIdle()

        assertGone("A", "B")
        assertShown("C")
    }

    @Test
    fun `a new one takes the place of the last one`() {
        val first = showFirst("U1")
        // No action: if it slipped in between, the second push would drop it for good.
        show("B")

        // As an effect restarts: the old caller is cancelled and the new one starts before either has run.
        first.cancel()
        showFirst("U2")

        assertShown("U2")
        assertGone("U1", "B")
        press("Undo")
        assertShown("B")
    }

    private fun show(
        message: String,
        actionLabel: String? = null,
    ) = scope.async { state.show(message, actionLabel) }.also { rule.waitForIdle() }

    private fun showFirst(message: String) =
        scope.async { state.showFirst(message, "Undo") }.also { rule.waitForIdle() }

    private fun press(label: String) {
        rule.onNodeWithText(label).performClick()
        rule.waitForIdle()
    }

    private fun assertShown(message: String) {
        rule.onNodeWithText(message).assertExists()
    }

    private fun assertGone(vararg messages: String) {
        messages.forEach { rule.onNodeWithText(it).assertDoesNotExist() }
    }
}
