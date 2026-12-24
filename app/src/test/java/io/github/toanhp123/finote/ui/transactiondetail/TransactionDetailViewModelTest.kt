package io.github.toanhp123.finote.ui.transactiondetail

import io.github.toanhp123.finote.domain.account.A
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.tx
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.account.usecase.ObserveAccountsUseCase
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.ObserveCategoriesUseCase
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.notification.model.NotificationLog
import io.github.toanhp123.finote.domain.notification.model.NotificationStatus
import io.github.toanhp123.finote.domain.notification.usecase.FakeUserKeywordRepository
import io.github.toanhp123.finote.domain.notification.usecase.GetNotificationLogUseCase
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.GetTransactionTagIdsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.ObserveTagsUseCase
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransferPairRepository
import io.github.toanhp123.finote.domain.transaction.usecase.GetOpenedTransactionUseCase
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionDetailViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repo = FakeTransactionRepository(activeAccounts = setOf(A))
    private val accounts = FakeAccountRepository()
    private val categories = FakeCategoryRepository()
    private val tags = FakeTagRepository(listOf(testTag(id = "on", name = "Trip"), testTag(id = "off", name = "Home")))
    private val logs = FakeUserKeywordRepository()
    private val effects = mutableListOf<TransactionDetailEffect>()
    private var readFailure: StorageException? = null
    private val failingRepo =
        object : TransactionRepository by repo {
            override suspend fun getTransaction(id: String): Transaction? {
                readFailure?.let { throw it }
                return repo.getTransaction(id)
            }
        }

    @Test
    fun `a row shows with its tags, account and category`() =
        runTest {
            put(spend().copy(categoryId = "food"))
            accounts.stored[A] = testAccount(id = A)
            categories.stored["food"] = testCategory(id = "food")
            tags.replaceTransactionTags("a", setOf("on"))

            val state = open().state.value

            assertFalse(state.hasError)
            assertEquals("a", state.opened?.transaction?.id)
            assertEquals(listOf("on"), state.tags.map { it.id })
            assertEquals(setOf(A), state.accountsById.keys)
            assertEquals(setOf("food"), state.categoriesById.keys)
        }

    @Test
    fun `a row that is gone closes the sheet`() =
        runTest {
            open()

            assertEquals(listOf(TransactionDetailEffect.Close), effects)
        }

    @Test
    fun `a storage failure shows the error and retry loads`() =
        runTest {
            put(spend())
            readFailure = StorageException(RuntimeException())
            val viewModel = open()

            assertTrue(viewModel.state.value.hasError)

            readFailure = null
            viewModel.send(TransactionDetailIntent.RetryClicked)

            assertFalse(viewModel.state.value.hasError)
            assertEquals(
                "a",
                viewModel.state.value.opened
                    ?.transaction
                    ?.id,
            )
            assertEquals(emptyList<TransactionDetailEffect>(), effects)
        }

    @Test
    fun `the notification text comes from the row's log`() =
        runTest {
            put(spend().copy(notificationLogId = "log"))
            logs.logs += log("Bank alert", "Paid at a shop")

            val state = open().state.value

            assertEquals(SourceText("Bank alert", "Paid at a shop"), state.source)
            assertFalse("Bank alert" in state.toString())
            assertFalse("Paid at a shop" in state.toString())
        }

    @Test
    fun `a missing or empty log shows no notification`() =
        runTest {
            put(spend().copy(notificationLogId = "log"))
            assertNull(open().state.value.source)

            logs.logs += log("", "")

            assertNull(open().state.value.source)
        }

    @Test
    fun `edit opens the form`() =
        runTest {
            put(spend())
            val viewModel = open()

            viewModel.send(TransactionDetailIntent.EditClicked)

            assertEquals(listOf(TransactionDetailEffect.OpenEditor(EditTransaction("a"))), effects)
        }

    @Test
    fun `a dismiss hides the sheet`() =
        runTest {
            put(spend())
            val viewModel = open()

            viewModel.send(TransactionDetailIntent.Dismissed)

            assertFalse(viewModel.state.value.isVisible)
        }

    private fun spend() = tx(TransactionType.EXPENSE, 100_000).copy(id = "a")

    private fun put(row: Transaction) {
        repo.stored[row.id] = row
    }

    private fun log(
        title: String,
        content: String,
    ) = NotificationLog(
        id = "log",
        packageName = "com.example.bank",
        channelId = null,
        title = title,
        content = content,
        contentHash = "hash",
        postTime = 0,
        receivedAt = 0,
        status = NotificationStatus.CONFIRMED,
        failureReason = null,
    )

    private fun TestScope.open(): TransactionDetailViewModel {
        val viewModel =
            TransactionDetailViewModel(
                id = "a",
                getOpened = GetOpenedTransactionUseCase(failingRepo, FakeTransferPairRepository(repo)),
                observeAccounts = ObserveAccountsUseCase(accounts),
                observeCategories = ObserveCategoriesUseCase(categories),
                observeTags = ObserveTagsUseCase(tags),
                getTagIds = GetTransactionTagIdsUseCase(tags),
                getNotificationLog = GetNotificationLogUseCase(logs),
                isDebuggable = true,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.toList(effects) }
        runCurrent()
        return viewModel
    }

    private fun TransactionDetailViewModel.send(intent: TransactionDetailIntent) {
        onIntent(intent)
        mainRule.dispatcher.scheduler.runCurrent()
    }
}
