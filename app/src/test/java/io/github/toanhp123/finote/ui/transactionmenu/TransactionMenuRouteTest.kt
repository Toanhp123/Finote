package io.github.toanhp123.finote.ui.transactionmenu

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbar
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactions.logic.fallbackTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The real route and snackbar: what the undo message says and what becomes of the offer. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionMenuRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val row = tx(TransactionType.EXPENSE, 45_000).copy(id = "a", categoryId = "food")
    private val repo = FakeTransactionRepository(activeAccounts = setOf(A))
    private val categories = FakeCategoryRepository()
    private val settled = mutableListOf<Pair<String, Boolean>>()
    private val restoration = StateRestorationTester(rule)
    private lateinit var viewModel: TransactionMenuViewModel
    private var isHidden by mutableStateOf(false)

    private fun showAndDelete(deleted: Transaction = row) {
        repo.stored["a"] = deleted
        categories.stored["food"] = testCategory("food", name = "Food")
        viewModel = menuViewModel(repo, categories = categories)
        restoration.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides isHidden) {
                    FinoteModalHost {
                        val snackbarState = rememberFinoteSnackbarState()
                        TransactionMenuRoute(
                            viewModel = viewModel,
                            request = null,
                            snackbarState = snackbarState,
                            onOpenEditor = {},
                            onCloseDetail = {},
                            onSettleDelete = { id, isDeleted -> settled += id to isDeleted },
                        )
                        FinoteSnackbar(host = snackbarState.host)
                    }
                }
            }
        }
        rule.runOnIdle { viewModel.onIntent(TransactionMenuIntent.DeleteRequested("a")) }
        rule.waitForIdle()
    }

    private fun message(
        title: String,
        amount: Long = 45_000,
    ) = rule.onNodeWithText(
        context.getString(
            R.string.transaction_menu_deleted,
            title,
            formatMoney(amount, MoneyKind.Neutral, context.resources.configuration.locales[0]),
        ),
    )

    private fun undo() {
        rule.onNodeWithText(context.getString(R.string.action_undo)).performClick()
        rule.waitForIdle()
    }

    @Test
    fun `the message names the row and undoes it`() {
        showAndDelete()
        message("Food").assertIsDisplayed()

        undo()

        message("Food").assertDoesNotExist()
        assertNull(repo.stored.getValue("a").deletedAt)
        assertEquals(listOf("a" to true, "a" to false), settled)
    }

    @Test
    fun `a second delete changes the message to that row`() {
        repo.stored["b"] = row.copy(id = "b", amount = 70_000)
        showAndDelete()

        rule.runOnIdle { viewModel.onIntent(TransactionMenuIntent.DeleteRequested("b")) }
        rule.waitForIdle()

        message("Food").assertDoesNotExist()
        message("Food", amount = 70_000).assertIsDisplayed()

        undo()

        assertNull(repo.stored.getValue("b").deletedAt)
        assertNotNull(repo.stored.getValue("a").deletedAt)
    }

    @Test
    fun `the message comes back after a rotation`() {
        showAndDelete()

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        message("Food").assertIsDisplayed()
        undo()
        assertNull(repo.stored.getValue("a").deletedAt)
    }

    @Test
    fun `hiding amounts while the message shows takes its amount away and keeps undo`() {
        showAndDelete()

        rule.runOnIdle { isHidden = true }
        rule.waitForIdle()

        message("Food").assertDoesNotExist()
        val hidden = context.getString(R.string.amount_hidden_cd)
        rule
            .onNodeWithText(context.getString(R.string.transaction_menu_deleted, "Food", hidden))
            .assertIsDisplayed()
        undo()
        assertNull(repo.stored.getValue("a").deletedAt)
    }

    @Test
    fun `it times out and the offer ends`() {
        showAndDelete()

        rule.mainClock.advanceTimeBy(11_000)
        rule.waitForIdle()

        message("Food").assertDoesNotExist()
        assertNull(viewModel.state.value.offer)
        assertNotNull(repo.stored.getValue("a").deletedAt)
    }

    @Test
    fun `an unlabelled row is named by its type`() {
        showAndDelete(row.copy(categoryId = null))

        message(context.getString(TransactionType.EXPENSE.fallbackTitle())).assertIsDisplayed()
    }
}
