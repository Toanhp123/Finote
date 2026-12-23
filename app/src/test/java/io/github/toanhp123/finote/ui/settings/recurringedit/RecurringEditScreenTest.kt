package io.github.toanhp123.finote.ui.settings.recurringedit

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.RecurringPlanDetail
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.format.formatMediumDate
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditError
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.toEditDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class RecurringEditScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun date(day: Int) = LocalDate.of(2027, 1, day)

    private val accounts =
        listOf(
            testAccount(id = "cash", name = "Wallet"),
            testAccount(id = "bank", name = "Fake bank").copy(bankPackageName = "fake.bank"),
        )

    private fun newPlan(change: RecurringEditDraft.() -> RecurringEditDraft = { this }) =
        RecurringEditState(today = date(10), draft = RecurringEditDraft(date(10)).change(), accounts = accounts)

    private val intents = mutableListOf<RecurringEditIntent>()
    private var backs = 0

    private fun show(
        state: RecurringEditState,
        fontScale: Float = 1f,
    ) {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                FinoteTheme {
                    FinoteModalHost {
                        RecurringEditScreen(state = state, onIntent = { intents += it }, onBack = { backs++ })
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun node(
        id: Int,
        vararg args: Any,
    ) = rule.onNodeWithText(text(id, *args))

    @Test
    fun `save is off until the form is filled`() {
        show(newPlan())

        node(R.string.recurring_edit_title_new).assertIsDisplayed()
        node(R.string.cash_entry_save).assertIsNotEnabled()
    }

    @Test
    fun `a filled form saves`() {
        show(newPlan { copy(name = "Rent", amountText = "1000", accountId = "cash") })

        node(R.string.cash_entry_save).assertIsEnabled().performClick()

        assertEquals(listOf<RecurringEditIntent>(RecurringEditIntent.SaveClicked), intents)
    }

    @Test
    fun `an untracked account offers the automatic switch and says reminders can be late`() {
        show(newPlan { copy(accountId = "cash") })

        node(R.string.recurring_edit_auto).performScrollTo().assertIsDisplayed()
        node(R.string.recurring_edit_late).performScrollTo().assertIsDisplayed()
        node(R.string.recurring_edit_remind_same_day).assertExists()
        node(R.string.recurring_edit_waits, "Wallet").assertDoesNotExist()
    }

    @Test
    fun `a tracked account shows the waiting line instead of the switch`() {
        show(newPlan { copy(accountId = "bank") })

        node(R.string.recurring_edit_waits, "Fake bank").performScrollTo().assertIsDisplayed()
        node(R.string.recurring_edit_auto).assertDoesNotExist()
        node(R.string.recurring_edit_late).assertExists()
    }

    @Test
    fun `an automatic plan offers no reminder on the day itself`() {
        show(newPlan { copy(accountId = "cash", shouldAutoCreate = true) })

        node(R.string.recurring_edit_remind_same_day).assertDoesNotExist()
    }

    @Test
    fun `an account that cannot be used is said`() {
        val plan = testPlan(accountId = "old")
        show(
            RecurringEditState(
                id = plan.id,
                today = date(10),
                draft = plan.toEditDraft(),
                accounts = accounts + testAccount(id = "old", name = "Old").copy(isArchived = true),
                detail = RecurringPlanDetail(plan, emptyList()),
            ),
        )

        node(R.string.recurring_edit_account_unusable).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a refusal is said above save`() {
        show(newPlan().copy(error = RecurringEditError.START_DATE))

        node(R.string.recurring_edit_error_start).assertIsDisplayed()
    }

    private fun editing(
        type: TransactionType = TransactionType.EXPENSE,
        isActive: Boolean = true,
    ): RecurringEditState {
        val plan =
            testPlan(
                type = type,
                toAccountId = "bank".takeIf { type == TransactionType.TRANSFER },
                isActive = isActive,
            )
        return RecurringEditState(
            id = plan.id,
            today = date(10),
            draft = plan.toEditDraft(),
            accounts = accounts,
            detail =
                RecurringPlanDetail(
                    plan,
                    listOf(
                        testPeriod(date(4)),
                        testPeriod(date(3), PeriodStatus.PAID, transactionId = "mine"),
                        testPeriod(date(2), PeriodStatus.PAID, transactionId = "app"),
                        testPeriod(date(1), PeriodStatus.SKIPPED),
                    ),
                    unlinkable = setOf("plan-${date(3)}"),
                ),
        )
    }

    private fun day(day: Int) = formatMediumDate(date(day), Locale.getDefault())

    @Test
    fun `history says each status in words`() {
        show(editing())

        node(R.string.recurring_period_open).performScrollTo().assertIsDisplayed()
        node(R.string.recurring_period_skipped).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(day(2)).assertExists()
    }

    @Test
    fun `not this one is on the paid period the user linked, reopen on the skipped one`() {
        show(editing())

        // One button: the row the app wrote offers none.
        node(R.string.recurring_period_not_this).performScrollTo().performClick()
        node(R.string.recurring_period_reopen).performScrollTo().performClick()

        assertEquals(
            listOf<RecurringEditIntent>(
                RecurringEditIntent.ReopenClicked("plan-${date(3)}"),
                RecurringEditIntent.ReopenClicked("plan-${date(1)}"),
            ),
            intents,
        )
    }

    @Test
    fun `a tap on the open period asks for the answer sheet`() {
        show(editing())

        rule.onNodeWithText(day(4)).performScrollTo().performClick()

        assertEquals(listOf<RecurringEditIntent>(RecurringEditIntent.PeriodClicked("plan-${date(4)}")), intents)
    }

    @Test
    fun `a transfer plan says that a converted row stays a transfer`() {
        show(editing(TransactionType.TRANSFER))

        node(R.string.recurring_period_transfer_note).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an expense plan does not`() {
        show(editing())

        node(R.string.recurring_period_transfer_note).assertDoesNotExist()
    }

    @Test
    fun `pause on an active plan, resume on a paused one, delete last`() {
        show(editing(isActive = false))

        node(R.string.recurring_edit_resume).performScrollTo().assertIsDisplayed()
        node(R.string.recurring_edit_pause).assertDoesNotExist()
        node(R.string.recurring_edit_delete).performScrollTo().performClick()

        assertEquals(listOf<RecurringEditIntent>(RecurringEditIntent.DeleteClicked), intents)
    }

    @Test
    fun `delete asks and says the ledger rows stay`() {
        show(editing().copy(isDeleteAsked = true))

        node(R.string.recurring_delete_text).assertIsDisplayed()
    }

    @Test
    fun `while a write runs, save, pause and delete are off`() {
        show(editing().copy(isBusy = true))

        node(R.string.recurring_edit_pause).performScrollTo().assertIsNotEnabled()
        node(R.string.recurring_edit_delete).performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `picking an account changes the draft`() {
        show(newPlan().copy(picker = RecurringPicker.ACCOUNT))

        rule.onNodeWithText("Fake bank").performClick()

        val draft = RecurringEditDraft(date(10), accountId = "bank")
        assertEquals(listOf<RecurringEditIntent>(RecurringEditIntent.DraftChanged(draft)), intents)
    }

    @Test
    fun `the first date picker offers no day before today`() {
        show(newPlan().copy(picker = RecurringPicker.START_DATE))

        rule.onNodeWithText("January 9, 2027", substring = true).assertIsNotEnabled()
        rule.onNodeWithText("January 11, 2027", substring = true).assertIsEnabled()
    }

    @Test
    fun `back leaves the form`() {
        show(editing())

        rule.onNodeWithContentDescription(text(R.string.cd_back)).performClick()

        assertEquals(1, backs)
    }

    @Test
    fun `back does nothing while a write runs`() {
        show(editing().copy(isBusy = true))

        rule.onNodeWithContentDescription(text(R.string.cd_back)).performClick()

        assertEquals(0, backs)
    }

    @Test
    fun `text at 200 percent wraps inside the screen`() {
        show(newPlan { copy(accountId = "bank") }, fontScale = 2f)

        val line = node(R.string.recurring_edit_waits, "Fake bank").performScrollTo()

        line.assertIsDisplayed()
        val bounds = line.getBoundsInRoot()
        assertTrue("$bounds", bounds.right <= 360.dp)
        // One line of body text at this scale is under 56 dp.
        assertTrue("$bounds", bounds.bottom - bounds.top > 56.dp)
    }
}
