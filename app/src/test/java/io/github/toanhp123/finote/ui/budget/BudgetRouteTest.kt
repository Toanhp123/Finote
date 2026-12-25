package io.github.toanhp123.finote.ui.budget

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.sqlite.SQLiteException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.FakeBudgetRepository
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.budget.usecase.DeleteBudgetUseCase
import io.github.toanhp123.finote.domain.budget.usecase.EnsureBudgetMonthUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetAndBillsUseCase
import io.github.toanhp123.finote.domain.budget.usecase.ObserveBudgetMonthUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.CurrentDay
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.recurring.FakeRecurringRepository
import io.github.toanhp123.finote.domain.report.usecase.ObserveReportInputUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** The route half of the same-key rule: the ViewModel's LoadFailed becomes a snackbar, and its action retries. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class BudgetRouteTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val november = YearMonth.of(2026, 11)
    private val clock = MutableClock(Instant.parse("2026-11-15T05:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val currentDay = CurrentDay(clock)
    private val budgets = FakeBudgetRepository()
    private val categories = FakeCategoryRepository()
    private val transactions = FakeTransactionRepository()

    private fun text(id: Int) = context.getString(id)

    private fun viewModel(): BudgetViewModel {
        val reportInput = ObserveReportInputUseCase(transactions, FakeAccountRepository(), categories, clock)
        return BudgetViewModel(
            savedStateHandle = SavedStateHandle(),
            observeBudgetMonth =
                ObserveBudgetMonthUseCase(
                    budgets,
                    EnsureBudgetMonthUseCase(budgets, FakeTransactionRunner(), clock),
                    reportInput,
                    clock,
                ),
            observeCategories = ObserveCategoriesUseCase(categories),
            deleteBudget = DeleteBudgetUseCase(budgets, FakeTransactionRunner(), clock),
            observeBudgetAndBills =
                ObserveBudgetAndBillsUseCase(
                    budgets,
                    EnsureBudgetMonthUseCase(budgets, FakeTransactionRunner(), clock),
                    FakeRecurringRepository(transactions),
                    categories,
                    clock,
                ),
            currentDay = currentDay,
            isDebuggable = true,
        )
    }

    @Test
    fun `the delete dialog names the budget, and a failed delete says so and keeps the row`() {
        categories.stored["food"] = testCategory("food", name = "Food")
        budgets.setUp += november
        budgets.stored["b1"] = testBudget("b1", november, "food")
        budgets.failDelete = StorageException(SQLiteException("disk"))
        show(viewModel())

        rule.onNodeWithText("Food").performTouchInput { longClick() }
        rule.onNodeWithText(text(R.string.action_delete)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(context.getString(R.string.budget_delete_named_title, "Food")).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_delete)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.budget_error_failed)).assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
    }

    private fun show(viewModel: BudgetViewModel) {
        rule.setContent {
            FinoteTheme {
                val snackbarState = rememberFinoteSnackbarState()
                FinoteScaffold(snackbarState = snackbarState) {
                    BudgetRoute(viewModel, snackbarState, onOpenReport = {}, onOpenEditor = {})
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `a reload failure shows the snackbar, its Retry action reloads and fresh data shows`() {
        categories.stored["food"] = testCategory("food", name = "Food")
        budgets.setUp += november
        budgets.stored["b1"] = testBudget("b1", november, "food")
        show(viewModel())
        rule.onNodeWithText("Food").assertIsDisplayed()

        // The day rolls on inside the same month: the month is subscribed again and storage fails.
        transactions.failObserve = StorageException(SQLiteException("disk"))
        clock.now = Instant.parse("2026-11-16T05:00:00Z")
        rule.runOnIdle { currentDay.refresh() }
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.load_error)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.action_retry)).assertIsDisplayed()
        // The data stays under the snackbar.
        rule.onNodeWithText("Food").assertIsDisplayed()

        transactions.failObserve = null
        categories.stored["rent"] = testCategory("rent", name = "Rent")
        budgets.stored["b2"] = testBudget("b2", november, "rent")
        rule.onNodeWithText(text(R.string.action_retry)).performClick()
        rule.waitForIdle()

        rule.onNodeWithText("Rent").assertIsDisplayed()
        rule.onNodeWithText("Food").assertIsDisplayed()
    }
}
