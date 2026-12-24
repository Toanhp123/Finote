package io.github.toanhp123.finote.ui.transactionmenu

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.B
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.common.FakeTransactionRunner
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.transaction.model.AdjustmentDirection
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.DeleteTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.GetOpenedTransactionUseCase
import io.github.toanhp123.finote.domain.transaction.usecase.UnpairTransferUseCase
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import io.github.toanhp123.finote.ui.navigation.RecordRefund
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionMenuViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repo = FakeTransactionRepository(activeAccounts = setOf(A, B))
    private val pairs = FakeTransferPairRepository(repo)
    private val effects = mutableListOf<TransactionMenuEffect>()

    /** A read of a gated id waits until the gate completes. */
    private val gates = mutableMapOf<String, CompletableDeferred<Unit>>()
    private var readFailure: Throwable? = null
    private val gatedRepo =
        object : TransactionRepository by repo {
            override suspend fun getTransaction(id: String): Transaction? {
                gates[id]?.await()
                readFailure?.let { throw it }
                return repo.getTransaction(id)
            }
        }

    @Test
    fun `a request opens the menu with the row's actions`() =
        runTest {
            put(spend("a"))
            val viewModel = open()

            viewModel.send(TransactionMenuIntent.MenuRequested("a"))

            assertEquals("a", viewModel.menuId())
            assertEquals(
                listOf(
                    TransactionAction.EDIT,
                    TransactionAction.CHANGE_CATEGORY,
                    TransactionAction.RECORD_REFUND,
                    TransactionAction.DELETE,
                ),
                viewModel.state.value.menu
                    ?.actions,
            )
        }

    @Test
    fun `a newer request drops the older read`() =
        runTest {
            put(spend("a"), spend("b"))
            val gate = CompletableDeferred<Unit>().also { gates["a"] = it }
            val viewModel = open()

            viewModel.send(TransactionMenuIntent.MenuRequested("a"))
            viewModel.send(TransactionMenuIntent.MenuRequested("b"))
            gate.complete(Unit)
            runCurrent()

            assertEquals("b", viewModel.menuId())
        }

    @Test
    fun `a dismiss while reading opens nothing`() =
        runTest {
            put(spend("a"))
            val gate = CompletableDeferred<Unit>().also { gates["a"] = it }
            val viewModel = open()

            viewModel.send(TransactionMenuIntent.MenuRequested("a"))
            viewModel.send(TransactionMenuIntent.MenuDismissed)
            gate.complete(Unit)
            runCurrent()

            assertNull(viewModel.state.value.menu)
            assertEquals(emptyList<TransactionMenuEffect>(), effects)
        }

    @Test
    fun `a row that is gone opens nothing and closes the detail`() =
        runTest {
            put(spend("archived").copy(accountId = ARCHIVED))
            val viewModel = open()

            viewModel.send(TransactionMenuIntent.MenuRequested("missing"))
            viewModel.send(TransactionMenuIntent.MenuRequested("archived"))

            assertNull(viewModel.state.value.menu)
            assertEquals(listOf(closeDetail("missing"), closeDetail("archived")), effects)
        }

    @Test
    fun `a failed read says so and closes the detail`() =
        runTest {
            readFailure = StorageException(RuntimeException())
            val viewModel = open()

            viewModel.send(TransactionMenuIntent.MenuRequested("a"))

            assertNull(viewModel.state.value.menu)
            assertEquals(listOf(closeDetail("a"), error(TransactionMenuError.LOAD)), effects)
        }

    @Test
    fun `edit, category and refund open their editor`() =
        runTest {
            put(spend("a"))
            val viewModel = open()

            listOf(TransactionAction.EDIT, TransactionAction.CHANGE_CATEGORY, TransactionAction.RECORD_REFUND).forEach {
                viewModel.pick("a", it)
                assertNull(viewModel.state.value.menu)
            }

            assertEquals(
                listOf(
                    TransactionMenuEffect.OpenEditor(EditTransaction("a")),
                    TransactionMenuEffect.OpenEditor(EditTransaction("a", shouldStartOnCategory = true)),
                    TransactionMenuEffect.OpenEditor(RecordRefund("a")),
                ),
                effects,
            )
        }

    @Test
    fun `an action the row does not allow does nothing`() =
        runTest {
            put(spend("a"))
            val viewModel = open()

            viewModel.pick("a", TransactionAction.UNPAIR)
            viewModel.send(TransactionMenuIntent.MenuDismissed)
            viewModel.send(TransactionMenuIntent.ActionPicked(TransactionAction.DELETE))

            assertNull(viewModel.state.value.confirm)
            assertEquals(emptyList<TransactionMenuEffect>(), effects)
        }

    @Test
    fun `delete asks first and a cancel writes nothing`() =
        runTest {
            put(spend("a"))
            val viewModel = open()

            viewModel.pick("a", TransactionAction.DELETE)

            assertNull(viewModel.state.value.menu)
            assertEquals(MenuConfirm("a", MenuConfirmKind.DELETE), viewModel.state.value.confirm)
            assertEquals(listOf(closeDetail("a")), effects)

            viewModel.send(TransactionMenuIntent.ConfirmDismissed)
            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertNull(viewModel.state.value.confirm)
            assertNull(repo.stored.getValue("a").deletedAt)
        }

    @Test
    fun `a confirmed delete moves the row to the trash`() =
        runTest {
            put(spend("a"))
            val viewModel = open()

            viewModel.pick("a", TransactionAction.DELETE)
            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertNull(viewModel.state.value.confirm)
            assertNotNull(repo.stored.getValue("a").deletedAt)
            assertEquals(listOf(closeDetail("a")), effects)
        }

    @Test
    fun `a second confirm does nothing`() =
        runTest {
            paired()
            val viewModel = open()
            viewModel.pick("t", TransactionAction.UNPAIR)

            viewModel.onIntent(TransactionMenuIntent.ConfirmAccepted)
            viewModel.onIntent(TransactionMenuIntent.ConfirmAccepted)
            runCurrent()

            assertEquals(1, pairs.unpairs)
            assertEquals(listOf(closeDetail("t")), effects)
        }

    @Test
    fun `an adjustment asks with its own words`() =
        runTest {
            put(
                spend("a").copy(
                    type = TransactionType.ADJUSTMENT,
                    adjustmentDirection = AdjustmentDirection.OUT,
                ),
            )
            val viewModel = open()

            viewModel.pick("a", TransactionAction.DELETE)

            assertEquals(MenuConfirm("a", MenuConfirmKind.DELETE_ADJUSTMENT), viewModel.state.value.confirm)
        }

    @Test
    fun `a failed delete says so`() =
        runTest {
            put(spend("a"))
            val viewModel = open()
            viewModel.pick("a", TransactionAction.DELETE)
            repo.failWrite = StorageException(RuntimeException())

            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertNull(repo.stored.getValue("a").deletedAt)
            assertEquals(listOf(closeDetail("a"), error(TransactionMenuError.DELETE)), effects)
        }

    @Test
    fun `a refused delete says so`() =
        runTest {
            put(spend("a"))
            val viewModel = open()
            viewModel.pick("a", TransactionAction.DELETE)
            repo.stored.remove("a")

            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertEquals(listOf(closeDetail("a"), error(TransactionMenuError.DELETE)), effects)
        }

    @Test
    fun `a split asks, then splits`() =
        runTest {
            paired()
            val viewModel = open()

            viewModel.pick("t", TransactionAction.UNPAIR)
            assertEquals(MenuConfirm("t", MenuConfirmKind.UNPAIR), viewModel.state.value.confirm)
            assertEquals(0, pairs.unpairs)

            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertNotNull(repo.stored.getValue("t").deletedAt)
            assertNull(repo.stored.getValue("out").deletedAt)
            assertNull(repo.stored.getValue("in").deletedAt)
            assertEquals(listOf(closeDetail("t")), effects)
        }

    @Test
    fun `a split on an archived account has its own message`() =
        runTest {
            // Retyped to an expense on a usable account, while one original sits on an archived one.
            put(
                spend("t"),
                spend("out").copy(deletedAt = 1, pairedIntoId = "t"),
                spend("in").copy(accountId = ARCHIVED, deletedAt = 1, pairedIntoId = "t"),
            )
            val viewModel = open()

            viewModel.pick("t", TransactionAction.UNPAIR)
            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertEquals(0, pairs.unpairs)
            assertEquals(
                listOf(closeDetail("t"), error(TransactionMenuError.ACCOUNT_UNUSABLE)),
                effects,
            )
        }

    @Test
    fun `a failed split says so`() =
        runTest {
            paired()
            val viewModel = open()
            viewModel.pick("t", TransactionAction.UNPAIR)
            pairs.failWrite = StorageException(RuntimeException())

            viewModel.send(TransactionMenuIntent.ConfirmAccepted)

            assertEquals(listOf(closeDetail("t"), error(TransactionMenuError.UNPAIR)), effects)
        }

    @Test
    fun `a null request keeps an open confirm`() =
        runTest {
            put(spend("a"))
            val viewModel = open()
            viewModel.pick("a", TransactionAction.DELETE)

            viewModel.send(TransactionMenuIntent.MenuDismissed)

            assertEquals(MenuConfirm("a", MenuConfirmKind.DELETE), viewModel.state.value.confirm)
        }

    private fun spend(id: String) = tx(TransactionType.EXPENSE, 100_000).copy(id = id)

    private fun put(vararg rows: Transaction) = rows.forEach { repo.stored[it.id] = it }

    /** An auto-paired transfer "t" from A to B with its two hidden originals. */
    private fun paired() =
        put(
            tx(TransactionType.TRANSFER, 100_000, to = B).copy(id = "t"),
            spend("out").copy(deletedAt = 1, pairedIntoId = "t"),
            tx(TransactionType.INCOME, 100_000, account = B).copy(id = "in", deletedAt = 1, pairedIntoId = "t"),
        )

    private fun closeDetail(id: String) = TransactionMenuEffect.CloseDetail(id)

    private fun error(error: TransactionMenuError) = TransactionMenuEffect.ShowError(error)

    private fun TestScope.open(): TransactionMenuViewModel {
        val viewModel =
            TransactionMenuViewModel(
                getOpened = GetOpenedTransactionUseCase(gatedRepo, pairs),
                deleteTransaction = DeleteTransactionUseCase(repo, FakeTransactionRunner(), Clock.systemUTC()),
                unpairTransfer = UnpairTransferUseCase(repo, pairs, FakeTransactionRunner(), Clock.systemUTC()),
                isDebuggable = true,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.toList(effects) }
        return viewModel
    }

    private fun TransactionMenuViewModel.send(intent: TransactionMenuIntent) {
        onIntent(intent)
        mainRule.dispatcher.scheduler.runCurrent()
    }

    private fun TransactionMenuViewModel.pick(
        id: String,
        action: TransactionAction,
    ) {
        send(TransactionMenuIntent.MenuRequested(id))
        send(TransactionMenuIntent.ActionPicked(action))
    }

    private fun TransactionMenuViewModel.menuId() =
        state.value.menu
            ?.transaction
            ?.id

    private companion object {
        const val ARCHIVED = "archived-account"
    }
}
