package io.github.toanhp123.finote.ui.settings.recurring

import android.app.NotificationManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PeriodStatus
import io.github.toanhp123.finote.domain.recurring.model.PlanItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.ui.common.SteppedLifecycleOwner
import io.github.toanhp123.finote.ui.common.component.layout.FinoteScaffold
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerIntent
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.DatedCandidate
import io.github.toanhp123.finote.ui.settings.recurring.logic.edited
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h1600dp")
class RecurringScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun day(
        month: Int,
        day: Int,
    ): LocalDate = LocalDate.of(2027, month, day)

    private fun candidate(
        id: String,
        action: CandidateAction = CandidateAction.LINK,
    ) = DatedCandidate(PeriodCandidate(testRow(day(1, 2), id = id).copy(merchantName = "Shop $id"), action), day(1, 2))

    private fun sheet(
        vararg candidates: DatedCandidate,
        isRecordable: Boolean = true,
        toAccountId: String? = null,
    ) = AnswerSheetState(
        plan = testPlan(toAccountId = toAccountId),
        period = testPeriod(day(1, 1)),
        today = day(1, 10),
        candidates = candidates.toList(),
        accounts =
            listOf(testAccount(id = "cash", name = "Wallet"), testAccount(id = "savings", name = "Savings"))
                .associateBy { it.id },
        isRecordable = isRecordable,
    )

    private fun show(
        state: RecurringState,
        onIntent: (RecurringIntent) -> Unit = {},
    ) {
        rule.setContent {
            FinoteTheme { FinoteModalHost { RecurringScreen(state = state, onIntent = onIntent, onBack = {}) } }
        }
    }

    private fun showSheet(sheet: AnswerSheetState) = show(RecurringState(isLoading = false, sheet = sheet))

    private fun top(text: String) =
        rule
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .positionInRoot.y

    @Test
    fun `empty groups are hidden`() {
        val plan = testPlan(name = "Internet")
        show(
            RecurringState(
                isLoading = false,
                overview = RecurringOverview(upcoming = listOf(PlanItem(plan, day(1, 1), PlanItemState.WILL_ASK))),
            ),
        )

        rule.onNodeWithText(text(R.string.recurring_section_upcoming)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.recurring_section_questions)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.recurring_section_paused)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.recurring_empty_title)).assertDoesNotExist()
    }

    @Test
    fun `nothing at all says there is no plan`() {
        show(RecurringState(isLoading = false))

        rule.onNodeWithText(text(R.string.recurring_empty_title)).assertIsDisplayed()
    }

    @Test
    fun `each line says its state in words`() {
        fun item(
            name: String,
            state: PlanItemState,
        ) = PlanItem(testPlan(id = name, name = name), day(2, 1), state, testAccount(name = "Fake bank"))
        show(
            RecurringState(
                isLoading = false,
                overview =
                    RecurringOverview(
                        questions =
                            listOf(PeriodItem(testPlan(name = "Rent"), testPeriod(day(1, 1)), daysLate = 9)),
                        upcoming =
                            listOf(
                                item("a", PlanItemState.WILL_WRITE),
                                item("b", PlanItemState.WILL_ASK),
                                item("c", PlanItemState.WAITING_FOR_BANK),
                                item("d", PlanItemState.ACCOUNT_UNUSABLE),
                            ),
                    ),
            ),
        )

        val late = context.resources.getQuantityString(R.plurals.recurring_days_late, 9, 9)
        rule.onNodeWithText(late, substring = true).assertIsDisplayed()
        listOf(
            text(R.string.recurring_state_write),
            text(R.string.recurring_state_ask),
            text(R.string.recurring_state_waiting, "Fake bank"),
            text(R.string.recurring_state_unusable),
        ).forEach { rule.onNodeWithText(it, substring = true).assertIsDisplayed() }
    }

    @Test
    fun `the date picker offers no day after today`() {
        showSheet(sheet())
        rule.onNodeWithText(text(R.string.cash_entry_date)).performScrollTo().performClick()

        fun dayCell(label: String) =
            rule.onNode(hasText(label, substring = true) or hasContentDescription(label, substring = true))

        dayCell("January 10, 2027").assertIsEnabled()
        dayCell("January 11, 2027").assertIsNotEnabled()
    }

    @Test
    fun `the sheet shows the ledger rows, then record, then skip`() {
        showSheet(sheet(candidate("1")))

        val order =
            listOf(
                top(text(R.string.recurring_answer_this)),
                top(text(R.string.recurring_answer_record_expense)),
                top(text(R.string.recurring_answer_skip)),
            )

        assertTrue(order.toString(), order == order.sorted() && order.distinct().size == order.size)
    }

    @Test
    fun `three ledger rows show, and the fold button shows and folds the rest`() {
        var sheet by mutableStateOf(sheet(candidate("1"), candidate("2"), candidate("3"), candidate("4")))
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    RecurringScreen(
                        state = RecurringState(isLoading = false, sheet = sheet),
                        onIntent = {
                            val answer = (it as RecurringIntent.Answer).intent
                            sheet = sheet.edited(answer as AnswerIntent.Edit)
                        },
                        onBack = {},
                    )
                }
            }
        }
        rule.onNodeWithText("Shop 3").assertExists()
        rule.onNodeWithText("Shop 4").assertDoesNotExist()

        val more = context.resources.getQuantityString(R.plurals.action_show_more, 1, 1)
        rule.onNodeWithText(more).performScrollTo().performClick()

        rule.onNodeWithText("Shop 4").assertExists()

        rule.onNodeWithText(text(R.string.action_collapse)).performScrollTo().performClick()

        rule.onNodeWithText("Shop 4").assertDoesNotExist()
    }

    @Test
    fun `record is absent while it is not recordable`() {
        showSheet(sheet(isRecordable = false))

        rule.onNodeWithText(text(R.string.recurring_answer_record_expense)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.amount_label)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.recurring_answer_skip)).assertIsDisplayed()
    }

    @Test
    fun `a note row has a note and no button`() {
        showSheet(sheet(candidate("1", CandidateAction.NOTE)))

        rule.onNodeWithText(text(R.string.recurring_answer_note)).assertExists()
        rule.onNodeWithText(text(R.string.recurring_answer_this)).assertDoesNotExist()
    }

    @Test
    fun `a convert row says it becomes a transfer to the other account`() {
        showSheet(sheet(candidate("1", CandidateAction.CONVERT), toAccountId = "savings"))

        rule.onNodeWithText(text(R.string.recurring_answer_convert, "Savings")).assertExists()
        assertEquals(
            1,
            rule.onAllNodesWithText(text(R.string.recurring_answer_this)).fetchSemanticsNodes().size,
        )
    }

    private fun showRoute(
        fixture: RecurringFixture,
        owner: SteppedLifecycleOwner,
    ) {
        val viewModel = fixture.viewModel()
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                FinoteTheme {
                    FinoteModalHost {
                        val snackbarState = rememberFinoteSnackbarState()
                        FinoteScaffold(snackbarState = snackbarState) {
                            RecurringRoute(viewModel, snackbarState, onOpenPlan = {}, onClose = {})
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun `the banner follows the notification setting on resume`() {
        val fixture = RecurringFixture()
        runBlocking { fixture.store(testPlan(start = day(1, 1)), testPeriod(day(1, 1))) }
        val owner = SteppedLifecycleOwner()
        showRoute(fixture, owner)
        rule.onNodeWithText(text(R.string.recurring_reminders_off)).assertDoesNotExist()

        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(false)
        rule.runOnUiThread { owner.state = Lifecycle.State.STARTED }
        rule.runOnUiThread { owner.state = Lifecycle.State.RESUMED }

        rule.onNodeWithText(text(R.string.recurring_reminders_off)).assertIsDisplayed()
    }

    @Test
    fun `moving a link on an automatic plan says that the app will write the next period`() {
        val fixture = RecurringFixture()
        runBlocking {
            fixture.store(
                testPlan(start = day(1, 1), shouldAutoCreate = true, autoWriteFrom = day(1, 2)),
                testPeriod(day(1, 1)),
                testPeriod(day(2, 1), status = PeriodStatus.PAID, transactionId = "row"),
            )
        }
        fixture.addRow("row", day(1, 5))
        showRoute(fixture, SteppedLifecycleOwner())

        // The question comes first; the same plan has its upcoming line too.
        rule.onAllNodesWithText("Rent").onFirst().performClick()
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.recurring_answer_this)).performScrollTo().performClick()
        rule.waitForIdle()

        rule.onNodeWithText(text(R.string.recurring_message_next_written)).assertIsDisplayed()
    }
}
