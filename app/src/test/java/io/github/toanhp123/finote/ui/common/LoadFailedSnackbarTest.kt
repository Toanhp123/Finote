package io.github.toanhp123.finote.ui.common

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class LoadFailedSnackbarTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val owner = SteppedLifecycleOwner()
    private val isFailureStanding = MutableStateFlow(true)
    private var retries = 0
    private lateinit var snackbarState: FinoteSnackbarState
    private lateinit var scope: CoroutineScope
    private lateinit var onLoadFailed: () -> Unit

    private fun text(id: Int) = context.getString(id)

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                FinoteTheme {
                    snackbarState = rememberFinoteSnackbarState()
                    scope = rememberCoroutineScope()
                    FinoteScaffold(snackbarState = snackbarState) {
                        onLoadFailed =
                            rememberLoadFailedSnackbar(snackbarState, isFailureStanding) { retries++ }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun move(to: Lifecycle.State) {
        rule.runOnUiThread { owner.state = to }
        rule.waitForIdle()
    }

    private fun failLoad() {
        rule.runOnIdle { onLoadFailed() }
        rule.waitForIdle()
    }

    private fun showResumed() {
        owner.state = Lifecycle.State.RESUMED
        show()
    }

    private fun assertSnackbars(count: Int) {
        rule.onAllNodesWithText(text(R.string.load_error)).assertCountEquals(count)
    }

    private fun pressRetry() {
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()
    }

    @Test
    fun `a failure on screen shows the snackbar and its action retries`() {
        showResumed()
        failLoad()
        assertSnackbars(1)

        pressRetry()

        assertEquals(1, retries)
        assertSnackbars(0)
    }

    @Test
    fun `a failure that no longer stands shows nothing`() {
        showResumed()
        isFailureStanding.value = false

        failLoad()

        assertSnackbars(0)
    }

    @Test
    fun `the snackbar goes when the failure stops standing`() {
        showResumed()
        failLoad()
        assertSnackbars(1)

        isFailureStanding.value = false
        rule.waitForIdle()

        assertSnackbars(0)
    }

    @Test
    fun `a failure heard before the screen is resumed is dropped`() {
        owner.state = Lifecycle.State.STARTED
        show()

        failLoad()
        assertSnackbars(0)
        move(Lifecycle.State.RESUMED)

        assertSnackbars(0)
    }

    @Test
    fun `a pause takes the snackbar away`() {
        showResumed()
        failLoad()

        move(Lifecycle.State.STARTED)
        assertSnackbars(0)
        move(Lifecycle.State.RESUMED)

        assertSnackbars(0)
    }

    @Test
    fun `a second failure does not queue a second snackbar`() {
        showResumed()
        failLoad()
        failLoad()
        assertSnackbars(1)

        pressRetry()

        assertSnackbars(0)
    }

    @Test
    fun `an Undo goes first and the error comes back after it`() {
        showResumed()
        failLoad()

        rule.runOnIdle { scope.launch { snackbarState.showFirst("Deleted", "Undo") } }
        rule.waitForIdle()
        assertSnackbars(0)
        rule.onNodeWithText("Undo").performClick()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
    }
}
