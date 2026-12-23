package io.github.toanhp123.finote.ui.search

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.search.usecase.ObserveSearchResultsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** The route half of the same-key rule: the ViewModel's LoadFailed becomes a snackbar, and its action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class SearchRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val at = Instant.parse("2026-11-03T05:00:00Z").toEpochMilli()
    private val search = FlakySearchRepository()
    private val accounts = FakeAccountRepository().apply { stored[A] = testAccount(A) }
    private val categories =
        FakeCategoryRepository().apply {
            stored["food"] = testCategory("food", name = "Food")
            stored["rent"] = testCategory("rent", name = "Rent")
        }

    private fun text(id: Int) = context.getString(id)

    private fun spend(
        id: String,
        categoryId: String,
    ): Transaction = tx(TransactionType.EXPENSE, 10_000, account = A, at = at).copy(id = id, categoryId = categoryId)

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh rows show`() {
        search.rows = listOf(spend("t1", "food"))
        val viewModel =
            SearchViewModel(
                tagId = "tag-1",
                observeResults = ObserveSearchResultsUseCase(search, categories, accounts, clock),
                observeTags = ObserveTagsUseCase(FakeTagRepository(listOf(testTag("tag-1", "Trip")))),
                observeCategories = ObserveCategoriesUseCase(categories),
                observeAccounts = ObserveAccountsUseCase(accounts),
                currentDay = CurrentDay(clock),
                isDebuggable = true,
            )
        rule.setContent {
            FinoteTheme {
                val snackbarState = rememberFinoteSnackbarState()
                FinoteScaffold(snackbarState = snackbarState) {
                    SearchRoute(
                        viewModel = viewModel,
                        snackbarState = snackbarState,
                        onOpenEditor = {},
                        onClose = {},
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Food").assertIsDisplayed()

        search.failure = StorageException(SQLiteException("disk"))
        search.notifyChanged()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed()
        // The rows stay under the snackbar.
        rule.onNodeWithText("Food").assertIsDisplayed()

        search.failure = null
        search.rows = listOf(spend("t1", "food"), spend("t2", "rent"))
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Rent").assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
    }
}
