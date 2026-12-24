package io.github.toanhp123.finote.ui.settings.trash

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.trash.error.RestoreWarning
import io.github.toanhp123.finote.domain.trash.model.Restored
import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.settings.trash.logic.restoredMessage
import io.github.toanhp123.finote.ui.settings.trash.logic.trashDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TrashScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 12, 23)
    private val noon =
        today
            .atTime(12, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    private val intents = mutableListOf<TrashIntent>()

    private fun text(
        id: Int,
        vararg args: Any,
    ) = context.getString(id, *args)

    private fun plural(
        id: Int,
        count: Int,
    ) = context.resources.getQuantityString(id, count, count)

    private fun row(
        id: String,
        accountId: String = "cash",
    ) = TrashItem.DeletedTransaction(
        Transaction(
            id = id,
            amount = 45_000,
            feeAmount = 0,
            type = TransactionType.EXPENSE,
            adjustmentDirection = null,
            accountId = accountId,
            toAccountId = null,
            timestamp = noon,
            deletedAt = noon,
            createdAt = noon,
            updatedAt = noon,
            note = "note $id",
        ),
    )

    private fun state(vararg items: TrashItem): TrashState =
        TrashState(
            today = today,
            isLoading = false,
            trash = Trash(items.toList(), startedAt = noon),
            days = trashDays(items.toList(), zone),
            accountsById =
                listOf(
                    testAccount(id = "cash", name = "Wallet").copy(bankPackageName = null),
                    testAccount(id = "old", name = "Old bank").copy(deletedAt = noon),
                ).associateBy { it.id },
        )

    private fun show(state: TrashState) {
        rule.setContent {
            FinoteTheme { FinoteModalHost { TrashScreen(state = state, onIntent = intents::add, onBack = {}) } }
        }
    }

    private fun rowNode(id: String) = rule.onNode(hasText("note $id", substring = true))

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    private fun isChecked(state: ToggleableState) =
        SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    private fun longPress(id: String) {
        rowNode(id).performTouchInput { longClick() }
        rule.waitForIdle()
    }

    private fun menuRestore() = rule.onNodeWithText(text(R.string.trash_restore))

    private fun menuSelect() = rule.onNodeWithText(text(R.string.trash_long_click))

    @Test
    fun `a long press opens the menu with its two actions`() {
        show(state(row("a")))
        val longClick = rowNode("a").fetchSemanticsNode().config[SemanticsActions.OnLongClick]
        assertEquals(text(R.string.menu_open), longClick.label)
        rowNode("a").assert(hasRole(Role.Button))

        longPress("a")

        menuRestore().assertIsDisplayed()
        menuSelect().assertIsDisplayed()
        assertEquals(emptyList<TrashIntent>(), intents)
    }

    @Test
    fun `a tap opens the row`() {
        show(state(row("a")))

        rowNode("a").performClick()

        assertEquals(listOf<TrashIntent>(TrashIntent.RowClicked(row("a").key)), intents)
    }

    @Test
    fun `Select several starts the mode with that row`() {
        val item = row("a")
        var shown by mutableStateOf(state(item))
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    TrashScreen(
                        state = shown,
                        onIntent = {
                            intents += it
                            if (it is TrashIntent.RowSelected) shown = shown.copy(selected = setOf(it.key))
                        },
                        onBack = {},
                    )
                }
            }
        }
        longPress("a")

        menuSelect().performClick()
        rule.waitForIdle()

        assertEquals(listOf<TrashIntent>(TrashIntent.RowSelected(item.key)), intents)
        rowNode("a").assert(hasRole(Role.Checkbox)).assert(isChecked(ToggleableState.On))
        menuSelect().assertDoesNotExist()
    }

    @Test
    fun `Restore sends the row`() {
        show(state(row("a"), row("b")))
        longPress("b")

        menuRestore().performClick()
        rule.waitForIdle()

        assertEquals(listOf<TrashIntent>(TrashIntent.RowRestoreClicked(row("b").key)), intents)
        menuRestore().assertDoesNotExist()
    }

    @Test
    fun `in the select mode a row has no long press`() {
        show(state(row("a")).copy(selected = emptySet()))

        rowNode("a").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnLongClick))
    }

    @Test
    fun `the menu closes when its item leaves the trash`() {
        var shown by mutableStateOf(state(row("a"), row("b")))
        rule.setContent {
            FinoteTheme { FinoteModalHost { TrashScreen(state = shown, onIntent = intents::add, onBack = {}) } }
        }
        longPress("a")
        menuRestore().assertIsDisplayed()

        shown = state(row("b"))
        rule.waitForIdle()

        menuRestore().assertDoesNotExist()
        assertEquals(emptyList<TrashIntent>(), intents)
    }

    @Test
    fun `the menu follows its item when a row above leaves`() {
        var shown by mutableStateOf(state(row("a"), row("b")))
        rule.setContent {
            FinoteTheme { FinoteModalHost { TrashScreen(state = shown, onIntent = intents::add, onBack = {}) } }
        }
        longPress("b")

        shown = state(row("b"))
        rule.waitForIdle()
        menuRestore().performClick()
        rule.waitForIdle()

        assertEquals(listOf<TrashIntent>(TrashIntent.RowRestoreClicked(row("b").key)), intents)
    }

    @Test
    fun `in the mode a row is one checkbox with its state`() {
        val picked = row("a")
        show(state(picked, row("b")).copy(selected = setOf(picked.key)))

        // One merged node: the title, the days left and the state are read together.
        rowNode("a")
            .assert(hasRole(Role.Checkbox))
            .assert(isChecked(ToggleableState.On))
            .assert(hasText(plural(R.plurals.trash_days_left, 30)))
        rowNode("b").assert(hasRole(Role.Checkbox)).assert(isChecked(ToggleableState.Off))

        rowNode("b").performClick()
        assertEquals(listOf<TrashIntent>(TrashIntent.RowClicked(row("b").key)), intents)
    }

    @Test
    fun `the restore button is off at zero`() {
        var shown by mutableStateOf(state(row("a")).copy(selected = emptySet()))
        rule.setContent { FinoteTheme { TrashScreen(state = shown, onIntent = intents::add, onBack = {}) } }

        rule.onNodeWithText(text(R.string.trash_restore_count, 0)).assertIsNotEnabled()

        shown = shown.copy(selected = setOf(row("a").key))
        rule.onNodeWithText(text(R.string.trash_restore_count, 1)).assertIsEnabled()

        shown = shown.copy(isRestoring = true)
        rule.onNodeWithText(text(R.string.trash_restore_count, 1)).assertIsNotEnabled()
    }

    @Test
    fun `Back closes the mode before the screen`() {
        var left = 0
        rule.runOnUiThread {
            rule.activity.onBackPressedDispatcher.addCallback(
                object : OnBackPressedCallback(true) {
                    override fun handleOnBackPressed() {
                        left++
                    }
                },
            )
        }
        var shown by mutableStateOf(state(row("a")).copy(selected = emptySet()))
        rule.setContent { FinoteTheme { TrashScreen(state = shown, onIntent = intents::add, onBack = {}) } }

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertEquals(listOf<TrashIntent>(TrashIntent.SelectionClosed), intents)
        assertEquals(0, left)

        shown = shown.copy(selected = null)
        rule.waitForIdle()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        assertEquals(1, left)
    }

    @Test
    fun `three hundred rows of one day compose only what fits`() {
        show(state(*Array(300) { row("r$it") }))

        rowNode("r0").assertIsDisplayed()
        rowNode("r299").assertDoesNotExist()

        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("note r299", substring = true))
        rowNode("r299").assertIsDisplayed()
    }

    @Test
    fun `the dialog shows one sentence per reason`() {
        val reasons =
            setOf(
                RestoreWarning.CorrectedAfter(1),
                RestoreWarning.MergedAfter(2),
                RestoreWarning.IsCorrection(3),
                RestoreWarning.PeriodAnswered(4),
                RestoreWarning.SameBankAccount(returningId = "old", otherId = "cash"),
            )
        show(state(row("a")).copy(warnings = reasons))

        listOf(
            plural(R.plurals.trash_warn_corrected, 1),
            plural(R.plurals.trash_warn_merged, 2),
            plural(R.plurals.trash_warn_correction, 3),
            plural(R.plurals.trash_warn_period, 4),
            text(R.string.trash_warn_same_bank, "Old bank", "Wallet"),
        ).forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText(text(R.string.action_cancel)).performClick()
        assertEquals(listOf<TrashIntent>(TrashIntent.RestoreCancelled), intents)
    }

    @Test
    fun `at font scale 2 Select all leaves the bar and the title keeps its words whole`() {
        RuntimeEnvironment.setFontScale(2f)
        val items = Array(300) { row("r$it") }
        show(state(*items).copy(selected = items.mapTo(HashSet()) { it.key }))

        val title = rule.onNodeWithText(plural(R.plurals.trash_selected, 300))
        val layouts = mutableListOf<TextLayoutResult>()
        title.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        val layout = layouts.single()
        val string = layout.layoutInput.text.text
        for (line in 0 until layout.lineCount - 1) {
            assertEquals(' ', string[layout.getLineEnd(line) - 1])
        }
        assertFalse(layout.hasVisualOverflow)
        val selectAll = rule.onNodeWithText(text(R.string.trash_select_all))
        assertTrue(selectAll.getUnclippedBoundsInRoot().top >= title.getUnclippedBoundsInRoot().bottom)
    }

    @Test
    fun `the sheet names who got the money of a spend`() {
        val item = row("a").let { it.copy(transaction = it.transaction.copy(merchantName = "Highlands")) }
        show(state(item).copy(opened = item))

        // On the row and on the sheet.
        rule.onAllNodesWithText("Highlands", substring = true).assertCountEquals(2)
    }

    @Test
    fun `the sheet names who sent an income`() {
        val income = row("a").transaction.copy(type = TransactionType.INCOME, merchantName = "Acme")
        val item = TrashItem.DeletedTransaction(income)
        show(state(item).copy(opened = item))

        rule.onAllNodesWithText("Acme", substring = true).assertCountEquals(2)
    }

    @Test
    fun `the sheet says when a deleted account comes back`() {
        val item = row("a", accountId = "old")
        show(state(item).copy(opened = item))

        rule.onNodeWithText(text(R.string.trash_brings_account)).assertExists()
        rule.onNodeWithText(text(R.string.trash_restore)).performClick()
        assertEquals(listOf<TrashIntent>(TrashIntent.RestoreClicked), intents)
    }

    @Test
    fun `the snackbar adds a sentence for each thing that happened`() {
        val resources = context.resources

        assertEquals(
            plural(R.plurals.trash_done, 2),
            resources.restoredMessage(Restored(count = 2, extraAccounts = 0, unlinkedRefunds = 0, skippedTags = 0)),
        )
        assertEquals(
            listOf(
                text(R.string.trash_done_none),
                plural(R.plurals.trash_done_tags, 1),
            ).joinToString(" "),
            resources.restoredMessage(Restored(count = 0, extraAccounts = 0, unlinkedRefunds = 0, skippedTags = 1)),
        )
        assertEquals(
            listOf(
                plural(R.plurals.trash_done, 3),
                plural(R.plurals.trash_done_accounts, 1),
                plural(R.plurals.trash_done_refunds, 2),
            ).joinToString(" "),
            resources.restoredMessage(Restored(count = 3, extraAccounts = 1, unlinkedRefunds = 2, skippedTags = 0)),
        )
    }
}
