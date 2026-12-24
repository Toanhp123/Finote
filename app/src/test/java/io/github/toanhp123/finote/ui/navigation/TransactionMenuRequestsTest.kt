package io.github.toanhp123.finote.ui.navigation

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.GetOpenedTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.component.overlay.MenuSource
import io.github.toanhp123.finote.ui.common.component.overlay.menuSource
import io.github.toanhp123.finote.ui.common.component.overlay.rememberFinoteSnackbarState
import io.github.toanhp123.finote.ui.common.component.overlay.rememberMenuSource
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuRoute
import io.github.toanhp123.finote.ui.transactionmenu.TransactionMenuViewModel
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

/** The host's request holder and the real menu route over a back stack, with a read the test releases. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w360dp-h640dp")
class TransactionMenuRequestsTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val backStack = mutableStateListOf<NavKey>(Overview, Transactions)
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

    private fun show() {
        transactions.stored["a"] = tx(TransactionType.EXPENSE, 10_000).copy(id = "a")
        val pairs = FakeTransferPairRepository(transactions)
        val viewModel =
            TransactionMenuViewModel(
                getOpened = GetOpenedTransactionUseCase(gated, pairs),
                deleteTransaction =
                    DeleteTransactionUseCase(transactions, FakeTransactionRunner(), Clock.systemUTC()),
                unpairTransfer =
                    UnpairTransferUseCase(transactions, pairs, FakeTransactionRunner(), Clock.systemUTC()),
                isDebuggable = true,
            )
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    requests = rememberTransactionMenuRequests(backStack)
                    source = rememberMenuSource("Food")
                    Box(Modifier.menuSource(source)) { Text("Food") }
                    TransactionMenuRoute(
                        viewModel = viewModel,
                        request = requests.current,
                        snackbarState = rememberFinoteSnackbarState(),
                        onOpenEditor = { replaceEditor(backStack, it) },
                        onCloseDetail = { closeDetail(backStack, it) },
                    )
                }
            }
        }
        rule.waitForIdle()
    }

    private fun delete() = rule.onNodeWithText(context.getString(R.string.action_delete))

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
    fun `delete from the detail closes it, asks, then deletes`() {
        backStack.add(TransactionDetail("a"))
        show()
        read.complete(Unit)
        rule.runOnIdle { requests.open("a", source) }
        rule.waitForIdle()

        delete().performClick()
        rule.waitForIdle()

        assertEquals(listOf(Overview, Transactions), backStack.toList())
        rule.onNodeWithText(context.getString(R.string.cash_entry_delete_title)).assertIsDisplayed()
        assertNull(transactions.stored.getValue("a").deletedAt)

        // The menu has left: the one "Delete" now is the dialog's button.
        delete().performClick()
        rule.waitForIdle()

        assertNotNull(transactions.stored.getValue("a").deletedAt)
    }
}
