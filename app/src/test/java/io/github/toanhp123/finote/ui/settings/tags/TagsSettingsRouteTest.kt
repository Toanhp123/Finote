package io.github.toanhp123.finote.ui.settings.tags

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.tag.usecase.ArchiveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.DeleteTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.SaveTagUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The route half of the load states: the error state's Retry, and LoadFailed as a snackbar whose action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TagsSettingsRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tags = FakeTagRepository(listOf(testTag(id = "a", name = "Anh")))

    private fun failStorage() {
        tags.observeFailure = StorageException(IllegalStateException("disk"))
    }

    private fun text(id: Int) = context.getString(id)

    private fun show(owner: LifecycleOwner? = null) {
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val tx = FakeTransactionRunner()
        val viewModel =
            TagsSettingsViewModel(
                ObserveTagsUseCase(tags),
                SaveTagUseCase(tags, tx, clock),
                ArchiveTagUseCase(tags, tx, clock),
                DeleteTagUseCase(tags, tx, clock),
                isDebuggable = true,
            )
        rule.setContent {
            val provided = if (owner == null) emptyArray() else arrayOf(LocalLifecycleOwner provides owner)
            CompositionLocalProvider(*provided) {
                FinoteTheme {
                    val snackbarState = rememberFinoteSnackbarState()
                    FinoteScaffold(snackbarState = snackbarState) {
                        TagsSettingsRoute(viewModel, snackbarState, onClose = {}, onOpenSearch = {})
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a first-load failure shows the error state and its Retry shows the list`() {
        failStorage()
        show()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        tags.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Anh").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh data shows`() {
        show()
        rule.onNodeWithText("Anh").assertIsDisplayed()

        failStorage()
        runBlocking { tags.insert(testTag(id = "b", name = "Bay")) }
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The data stays under the snackbar.
        rule.onNodeWithText("Anh").assertIsDisplayed()
        rule.onNodeWithText("Bay").assertDoesNotExist()

        tags.observeFailure = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Bay").assertIsDisplayed()
        rule.onNodeWithText("Anh").assertIsDisplayed()
    }

    @Test
    fun `coming back to the screen after an unused LoadFailed reloads the list`() {
        val owner = SteppedLifecycleOwner()
        owner.state = Lifecycle.State.RESUMED
        show(owner)
        rule.onNodeWithText("Anh").assertIsDisplayed()

        failStorage()
        runBlocking { tags.insert(testTag(id = "b", name = "Bay")) }
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        // A page over the screen: the user presses no Retry, and the data changes while the screen is away.
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        tags.observeFailure = null
        rule.waitForIdle()
        rule.onNodeWithText("Bay").assertDoesNotExist()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.waitForIdle()

        rule.onNodeWithText("Bay").assertIsDisplayed()
    }
}
