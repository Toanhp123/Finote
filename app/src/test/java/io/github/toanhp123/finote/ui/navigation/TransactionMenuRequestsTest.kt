package io.github.toanhp123.finote.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.component.display.RowSwipe
import io.github.toanhp123.finote.ui.common.component.finance.TransactionRow
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteSnackbar
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.format.MoneyKind
import io.github.toanhp123.finote.ui.common.notification.OPEN_TAB_BUDGET
import io.github.toanhp123.finote.ui.common.notification.OpenTabRequest
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuIntent
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuRoute
import io.github.toanhp123.finote.ui.transactionmenu.menuViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The host's request holder and the real menu route over a back stack, with a read the test releases. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionMenuRequestsTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val backStack = NavBackStack(mutableStateListOf<NavKey>(Overview, Transactions))
    private val restoration = StateRestorationTester(rule)
    private var alert by mutableStateOf<OpenTabRequest?>(null)
    private val transactions = FakeTransactionRepository(activeAccounts = setOf(A))
    private val read = CompletableDeferred<Unit>()
    private val gated =
        object : TransactionRepository by transactions {
            override suspend fun getTransaction(id: String): Transaction? {
                read.await()
                return transactions.getTransaction(id)
            }
        }
    private lateinit var requests: TransactionMenuRequests
    private lateinit var source: MenuSource

    @Composable
    private fun SwipeRow(
        row: Transaction,
        onSwipe: ((RowSwipe) -> Unit)?,
    ) = TransactionRow(
        title = "Row ${row.id}",
        subtitle = "Cash",
        amount = row.amount,
        kind = MoneyKind.Expense,
        iconRes = R.drawable.ic_restaurant,
        colorArgb = 0,
        modifier = Modifier.testTag(row.id),
        onClick = {},
        onSwipe = onSwipe,
    )

    private fun show(swipeRows: List<Transaction> = emptyList()) {
        transactions.stored["a"] = tx(TransactionType.EXPENSE, 10_000).copy(id = "a")
        transactions.stored["j"] =
            spend("j").copy(type = TransactionType.ADJUSTMENT, adjustmentDirection = AdjustmentDirection.IN)
        swipeRows.forEach { transactions.stored[it.id] = it }
        val viewModel = menuViewModel(transactions, reads = gated)
        restoration.setContent {
            FinoteTheme {
                FinoteModalHost {
                    requests = rememberTransactionMenuRequests(backStack)
                    source = rememberMenuSource("Food")
                    val snackbarState = rememberFinoteSnackbarState()
                    val rowActions = rememberTransactionRowActions(requests, viewModel::onIntent)
                    OpenTabFromAlertEffect(alert, backStack) {
                        viewModel.onIntent(TransactionMenuIntent.ConfirmDismissed)
                    }
                    Column {
                        Box(Modifier.menuSource(source)) { Text("Food") }
                        swipeRows.forEach { row -> key(row.id) { SwipeRow(row, rowActions.swipeOf(row, setOf(A))) } }
                        FinoteSnackbar(host = snackbarState.host)
                    }
                    TransactionMenuRoute(
                        viewModel = viewModel,
                        request = requests.current,
                        snackbarState = snackbarState,
                        onOpenEditor = { replaceEditor(backStack, it) },
                        onCloseDetail = { closeDetail(backStack, it) },
                        onSettleDelete = requests::settle,
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun delete() = rule.onNodeWithText(context.getString(R.string.action_delete))

    private fun question() = rule.onNodeWithText(context.getString(R.string.transactions_delete_adjustment_title))

    /** Picks Delete on the correction "j", which has no undo and so still asks. */
    private fun askDelete() {
        read.complete(Unit)
        rule.runOnIdle { requests.open("j", source) }
        rule.waitForIdle()
        delete().performClick()
        rule.waitForIdle()
        question().assertIsDisplayed()
    }

    private fun alert(target: String) {
        rule.runOnIdle { alert = OpenTabRequest(target) }
        rule.waitForIdle()
    }

    private fun spend(id: String) = tx(TransactionType.EXPENSE, 10_000).copy(id = id)

    private fun swipe(id: String) {
        rule.onNodeWithTag(id).performTouchInput { swipeLeft() }
        rule.waitForIdle()
    }

    private fun undo() {
        rule.onNodeWithText(context.getString(R.string.action_undo)).performClick()
        rule.waitForIdle()
    }

    private fun assertOut(
        id: String,
        isOut: Boolean,
    ) {
        val left =
            rule
                .onNodeWithTag(id)
                .fetchSemanticsNode()
                .positionInRoot.x
        if (isOut) assertTrue("row $id is out, at $left", left < 0f) else assertEquals("row $id is back", 0f, left, 0f)
    }

    @Test
    fun `a request left alone opens the menu after the read`() {
        show()

        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()
        read.complete(Unit)
        rule.waitForIdle()

        delete().assertIsDisplayed()
    }

    @Test
    fun `a tap while the menu is read drops the menu`() {
        show()

        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()
        rule.runOnIdle { openDetail(backStack, "b") }
        rule.waitForIdle()
        read.complete(Unit)
        rule.waitForIdle()

        delete().assertDoesNotExist()
        assertNull(requests.current)
    }

    @Test
    fun `a late long press on another row opens nothing over a detail`() {
        backStack.add(TransactionDetail("b"))
        show()

        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()

        assertNull(requests.current)
    }

    @Test
    fun `the menu of the detail's own row still opens`() {
        backStack.add(TransactionDetail("a"))
        show()

        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()
        read.complete(Unit)
        rule.waitForIdle()

        delete().assertIsDisplayed()
    }

    @Test
    fun `delete from the detail closes it and deletes`() {
        backStack.add(TransactionDetail("a"))
        show()
        read.complete(Unit)
        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()

        delete().performClick()
        rule.waitForIdle()

        assertEquals(listOf(Overview, Transactions), backStack.toList())
        assertNotNull(transactions.stored.getValue("a").deletedAt)
    }

    @Test
    fun `an alert closes the question`() {
        show()
        askDelete()

        alert(OPEN_TAB_BUDGET)

        question().assertDoesNotExist()
        assertEquals(listOf(Overview, Budget), backStack.toList())
        assertNull(transactions.stored.getValue("j").deletedAt)
    }

    @Test
    fun `an alert that changes nothing keeps it`() {
        show()
        askDelete()

        alert("settings")

        question().assertIsDisplayed()
    }

    @Test
    fun `the question stays when the detail under it closes`() {
        backStack.add(TransactionDetail("j"))
        show()

        askDelete()

        assertEquals(listOf(Overview, Transactions), backStack.toList())
    }

    @Test
    fun `the question survives a rotation`() {
        show()
        askDelete()

        restoration.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        question().assertIsDisplayed()
    }

    // The rows below come from a fixed list: it never drops one, so a row that is out stays where it can be seen.

    /** A screen whose list is [ids], with the reads already released: a delete reads the row too. */
    private fun showRows(vararg ids: String) {
        read.complete(Unit)
        show(ids.map(::spend))
    }

    @Test
    fun `a swiped row that fails to delete comes back`() {
        showRows("a")
        transactions.failWrite = StorageException(RuntimeException())

        swipe("a")

        // The message shows that the swipe did reach the delete.
        rule.onNodeWithText(context.getString(R.string.transactions_delete_error)).assertIsDisplayed()
        assertOut("a", isOut = false)
        assertNull(transactions.stored.getValue("a").deletedAt)
    }

    @Test
    fun `undo before the list drops the row brings it back`() {
        showRows("a")
        swipe("a")
        assertOut("a", isOut = true)

        undo()

        assertOut("a", isOut = false)
        assertNull(transactions.stored.getValue("a").deletedAt)
    }

    @Test
    fun `a swipe of another row leaves the first one out`() {
        showRows("a", "b")
        swipe("a")

        swipe("b")

        assertOut("a", isOut = true)
        assertOut("b", isOut = true)
        undo()
        assertOut("a", isOut = true)
        assertOut("b", isOut = false)
    }

    @Test
    fun `undo brings a row back after another swipe found its row gone`() {
        showRows("a", "b")
        swipe("a")
        transactions.stored["b"] = transactions.stored.getValue("b").copy(deletedAt = 1)

        swipe("b")
        undo()

        assertOut("a", isOut = false)
        assertOut("b", isOut = true)
    }
}
