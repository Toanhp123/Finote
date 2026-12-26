package io.github.toanhp123.finote.ui.common.component.finance

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.ui.common.AmountsAlwaysShown
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteBottomSheet
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteDialog
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.format.formatMoney
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.overview.component.DuesSheet
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsScreen
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** Overlays are drawn by the modal host, so they take the choice of the place they are opened from. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h900dp")
class AmountVisibilityTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun money(amount: Long) = formatMoney(amount, MoneyKind.Neutral, Locale.US)

    private val mask get() = context.getString(R.string.amount_mask)

    private fun showHidden(content: @Composable () -> Unit) {
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides true) {
                    FinoteModalHost { content() }
                }
            }
        }
        rule.waitForIdle()
    }

    @Composable
    private fun Amount(amount: Long) = MoneyText(amount = amount, kind = MoneyKind.Neutral)

    @Test
    fun `a sheet in the modal host stays readable`() {
        showHidden {
            AmountsAlwaysShown {
                FinoteBottomSheet(isVisible = true, onDismiss = {}) { Amount(1_234_000) }
                FinoteDialog(
                    isVisible = true,
                    title = "Title",
                    confirmText = "OK",
                    onConfirm = {},
                    onDismiss = {},
                    content = { Amount(5_678_000) },
                )
            }
        }

        rule.onNodeWithText(money(1_234_000)).assertExists()
        rule.onNodeWithText(money(5_678_000)).assertExists()
    }

    @Test
    fun `a sheet without the exemption is masked`() {
        val today = LocalDate.of(2026, 11, 15)
        val dues = MonthDues(YearMonth.of(2026, 11), listOf(DueBill(testPlan(amount = 1_234_000), listOf(today))))

        showHidden { DuesSheet(dues = dues, isVisible = true, today = today, onRecurring = {}, onDismiss = {}) }

        rule.onAllNodesWithText(money(1_234_000), substring = true).assertCountEquals(0)
        rule.onAllNodesWithText(context.getString(R.string.amount_hidden_cd), substring = true).onFirst().assertExists()
    }

    @Test
    fun `the merge question from the accounts page shows its amount`() {
        val wallet = testAccount(id = "a", name = "Wallet", initialBalance = 1_234_000).copy(isInitialized = true)
        val other = testAccount(id = "b", name = "Other", initialBalance = 5_678_000)
        val state =
            AccountActionsState(
                today = LocalDate.of(2026, 12, 24),
                accounts = listOf(wallet, other),
                question = AccountQuestion.Merge(MergeQuestion(wallet, other, count = 2, droppedStart = 9_012_000)),
            )

        showHidden { AccountActionsScreen(state = state, menu = null, onMenuChange = {}, onIntent = {}) }

        rule.onNodeWithText(money(1_234_000)).assertExists()
        rule.onNodeWithText(money(5_678_000)).assertExists()
        rule.onNodeWithText(money(9_012_000), substring = true).assertExists()
        rule.onNodeWithText(mask).assertDoesNotExist()
    }

    @Test
    fun `no change line while hidden`() {
        showHidden { NetWorthChangeLine(change = 850_000) }

        // The amount would be masked anyway: the arrow, its color and these words must go too.
        rule.onNodeWithText(context.getString(R.string.net_worth_vs_last_month)).assertDoesNotExist()
    }
}
