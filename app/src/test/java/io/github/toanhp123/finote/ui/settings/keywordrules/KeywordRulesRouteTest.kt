package io.github.toanhp123.finote.ui.settings.keywordrules

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeKeywordRuleRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.category.usecase.ObserveKeywordRulesUseCase
import io.github.toanhp123.finote.domain.category.usecase.SetSystemRuleActiveUseCase
import io.github.toanhp123.finote.domain.category.usecase.testRule
import io.github.toanhp123.finote.domain.common.StorageException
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
class KeywordRulesRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val categories = FakeCategoryRepository().apply { stored["food"] = testCategory(id = "food") }
    private val rules = FakeKeywordRuleRepository(listOf(rule("grab")))

    private fun text(id: Int) = context.getString(id)

    private fun rule(keyword: String) = testRule(id = keyword, keyword = keyword, categoryId = "food")

    private fun show() {
        val clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)
        val viewModel =
            KeywordRulesViewModel(
                ObserveKeywordRulesUseCase(rules),
                ObserveCategoriesUseCase(categories),
                SetSystemRuleActiveUseCase(rules, clock),
                isDebuggable = true,
            )
        rule.setContent {
            FinoteTheme {
                val snackbarState = rememberFinoteSnackbarState()
                FinoteScaffold(snackbarState = snackbarState) {
                    KeywordRulesRoute(viewModel, snackbarState, onOpenRule = {}, onClose = {})
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a first-load failure shows the error state and its Retry shows the rules`() {
        categories.failObserve = StorageException(IllegalStateException("disk"))
        show()
        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()

        categories.failObserve = null
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("grab").assertIsDisplayed()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh rules show`() {
        show()
        rule.onNodeWithText("grab").assertIsDisplayed()

        categories.failObserve = StorageException(IllegalStateException("disk"))
        categories.notifyChanged()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        // The rules stay under the snackbar.
        rule.onNodeWithText("grab").assertIsDisplayed()

        categories.failObserve = null
        runBlocking { rules.upsertUserRule(rule("taxi")) }
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("taxi").assertIsDisplayed()
        rule.onNodeWithText("grab").assertIsDisplayed()
    }
}
