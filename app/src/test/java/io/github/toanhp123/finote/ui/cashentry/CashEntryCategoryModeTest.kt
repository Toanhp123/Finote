package io.github.toanhp123.finote.ui.cashentry

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.StorageException
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.model.ReimbursementStatus
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

private const val CASH = "sys_cash"
private const val ROW_ID = "t1"

private val clock = Clock.fixed(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))

// An earlier day, at 01:30:12.345 local, which is the day before in UTC: a rebuilt timestamp would differ.
private val rowTime = Instant.parse("2026-10-30T18:30:12.345Z").toEpochMilli()

private fun expense() =
    Transaction(
        id = ROW_ID,
        amount = 50_000L,
        feeAmount = 0L,
        type = TransactionType.EXPENSE,
        adjustmentDirection = null,
        accountId = CASH,
        toAccountId = null,
        timestamp = rowTime,
        deletedAt = null,
        createdAt = 1L,
        updatedAt = 1L,
        categoryId = "c1",
        note = "lunch",
    )

private fun repository() =
    FakeTransactionRepository(
        activeAccounts = setOf(CASH),
        categories = mapOf("c1" to CategoryType.EXPENSE, "c2" to CategoryType.EXPENSE),
    )

private fun accountsSeed() = FakeAccountRepository().apply { stored[CASH] = testAccount(CASH) }

private fun categoriesSeed() =
    FakeCategoryRepository().apply {
        listOf(testCategory("c1"), testCategory("c2")).forEach { stored[it.id] = it }
    }

/** [clock] with a zone that can change, as the app clock does when the phone moves to another one. */
private class TravellingClock : Clock() {
    var current: ZoneId = clock.zone

    override fun getZone(): ZoneId = current

    override fun instant(): Instant = clock.instant()

    override fun withZone(zone: ZoneId): Clock = fixed(instant(), zone)
}

/** Holds every update until [gate] completes, so a test can look at the sheet while the save runs. */
private class GatedRepository(
    val fake: FakeTransactionRepository,
) : TransactionRepository by fake {
    val gate = CompletableDeferred<Unit>()
    var updates = 0

    override suspend fun update(transaction: Transaction) {
        updates++
        gate.await()
        fake.update(transaction)
    }
}

/** "Đổi danh mục" from the row menu: the sheet opens on the category page and a pick saves only the category. */
@OptIn(ExperimentalCoroutinesApi::class)
class CashEntryCategoryModeTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val accounts = accountsSeed()
    private val categories = categoriesSeed()
    private val transactions = repository()
    private val tags = FakeTagRepository(listOf(testTag("tag1", "Trip"), testTag("tag2", "Work")))

    private fun create(
        repo: TransactionRepository = transactions,
        time: Clock = clock,
    ) = cashEntryViewModel(
        ROW_ID,
        accounts,
        categories,
        repo,
        time,
        tags = tags,
        shouldStartOnCategory = true,
    )

    private fun TestScope.open(
        row: Transaction = expense(),
        repo: TransactionRepository = transactions,
    ): CashEntryViewModel {
        transactions.stored[row.id] = row
        return create(repo).also { runCurrent() }
    }

    private fun CashEntryViewModel.send(intent: CashEntryIntent) {
        onIntent(intent)
        mainRule.dispatcher.scheduler.runCurrent()
    }

    private fun CashEntryViewModel.pick(id: String?) = send(CashEntryIntent.CategoryPicked(id))

    private val CashEntryViewModel.current get() = state.value

    private val CashEntryViewModel.picked get() = current.selectedCategoryIds[current.type]

    private val stored get() = transactions.stored.getValue(ROW_ID)

    @Test
    fun `category mode opens on the category page`() =
        runTest(mainRule.dispatcher) {
            transactions.stored[ROW_ID] = expense()
            val viewModel = create()

            // Before the first read ends the page is the category one already, so the keypad never flashes.
            assertTrue(viewModel.current.isLoading)
            assertEquals(CashEntryPage.CATEGORY, viewModel.current.page)
            runCurrent()

            assertFalse(viewModel.current.isLoading)
            assertTrue(viewModel.current.isCategoryMode)
            assertEquals(CashEntryPage.CATEGORY, viewModel.current.page)
            assertEquals("c1", viewModel.picked)
        }

    @Test
    fun `category mode changes the category and nothing else`() =
        runTest(mainRule.dispatcher) {
            val row =
                expense().copy(
                    isExcludedFromAnalytics = true,
                    reimbursementStatus = ReimbursementStatus.PENDING,
                    postBalance = 900_000L,
                )
            tags.replaceTransactionTags(ROW_ID, setOf("tag1"))
            val viewModel = open(row)
            // The tags are left alone, not written back as the sheet read them.
            tags.replaceTransactionTags(ROW_ID, setOf("tag2"))

            viewModel.pick("c2")

            assertEquals(row.copy(categoryId = "c2", updatedAt = clock.millis()), stored)
            assertEquals(setOf("tag2"), tags.refsOf(ROW_ID))
            assertFalse(viewModel.current.isVisible)
        }

    @Test
    fun `a zone change while the page is open keeps the day and the bank balance`() =
        runTest(mainRule.dispatcher) {
            // 23:00 on the 30th in the zone the sheet loads in, 01:00 on the 31st in the one it saves in.
            val lateEvening = Instant.parse("2026-10-30T16:00:00Z").toEpochMilli()
            val row = expense().copy(timestamp = lateEvening, postBalance = 900_000L)
            transactions.stored[ROW_ID] = row
            val travelling = TravellingClock()
            val viewModel = create(time = travelling)
            runCurrent()
            travelling.current = ZoneId.of("Asia/Tokyo")

            viewModel.pick("c2")

            assertEquals(row.copy(categoryId = "c2", updatedAt = clock.millis()), stored)
        }

    @Test
    fun `an excluded row without a status stays excluded`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open(expense().copy(isExcludedFromAnalytics = true))

            viewModel.pick("c2")

            assertEquals("c2", stored.categoryId)
            assertTrue(stored.isExcludedFromAnalytics)
            assertEquals(ReimbursementStatus.NONE, stored.reimbursementStatus)
        }

    @Test
    fun `an excluded refund whose link was cleared stays excluded`() =
        runTest(mainRule.dispatcher) {
            val row = expense().copy(type = TransactionType.REFUND, isExcludedFromAnalytics = true)
            val viewModel = open(row)

            viewModel.pick("c2")

            assertEquals(row.copy(categoryId = "c2", updatedAt = clock.millis()), stored)
        }

    @Test
    fun `a refund whose original was deleted keeps its link`() =
        runTest(mainRule.dispatcher) {
            transactions.stored["gone"] = expense().copy(id = "gone", deletedAt = 2L)
            val row =
                expense().copy(
                    type = TransactionType.REFUND,
                    refundForTransactionId = "gone",
                    isExcludedFromAnalytics = true,
                )
            val viewModel = open(row)

            viewModel.pick("c2")

            assertEquals(row.copy(categoryId = "c2", updatedAt = clock.millis()), stored)
        }

    @Test
    fun `picking none clears the category`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()

            viewModel.pick(null)

            assertNull(stored.categoryId)
            assertFalse(viewModel.current.isVisible)
        }

    @Test
    fun `the same category writes nothing and leaves`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()

            viewModel.pick("c1")

            assertEquals(0, transactions.writes)
            assertEquals(expense(), stored)
            assertFalse(viewModel.current.isVisible)
        }

    @Test
    fun `a pick while the sheet leaves writes nothing`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()

            viewModel.send(CashEntryIntent.Dismissed)
            viewModel.pick("c2")

            assertEquals(0, transactions.writes)
            assertEquals(expense(), stored)
        }

    @Test
    fun `a second pick while saving does nothing`() =
        runTest(mainRule.dispatcher) {
            val repo = GatedRepository(transactions)
            val viewModel = open(repo = repo)

            viewModel.pick("c2")
            viewModel.pick(null)
            viewModel.pick("c1")

            assertEquals("c2", viewModel.picked)
            assertTrue(viewModel.current.isVisible)
            repo.gate.complete(Unit)
            runCurrent()
            assertEquals(1, repo.updates)
            assertEquals("c2", stored.categoryId)
        }

    @Test
    fun `the page stays until the save ends`() =
        runTest(mainRule.dispatcher) {
            val repo = GatedRepository(transactions)
            val viewModel = open(repo = repo)

            viewModel.pick("c2")

            assertTrue(viewModel.current.isSaving)
            assertEquals(CashEntryPage.CATEGORY, viewModel.current.page)
            assertEquals("c2", viewModel.picked)
            repo.gate.complete(Unit)
            runCurrent()
            assertEquals(CashEntryPage.CATEGORY, viewModel.current.page)
            assertFalse(viewModel.current.isVisible)
        }

    @Test
    fun `a failed save shows the form and a later pick waits for save`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()
            transactions.failUpdate = StorageException(RuntimeException())

            viewModel.pick("c2")

            assertFalse(viewModel.current.isCategoryMode)
            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
            assertEquals(CashEntrySaveError.GENERIC, viewModel.current.saveError)
            assertEquals("c2", viewModel.picked)
            assertTrue(viewModel.current.isSaveEnabled)

            transactions.failUpdate = null
            viewModel.send(CashEntryIntent.PageOpened(CashEntryPage.CATEGORY))
            viewModel.pick(null)

            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
            assertTrue(viewModel.current.isVisible)
            assertEquals(0, transactions.writes)
            assertEquals(expense(), stored)
        }

    @Test
    fun `a notification row offers the rule`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open(expense().copy(merchantName = "Highlands", notificationLogId = "log-1"))

            viewModel.pick("c2")

            assertEquals("c2", viewModel.current.ruleOffer?.categoryId)
            assertTrue(viewModel.current.isVisible)
            assertEquals("c2", stored.categoryId)
        }

    @Test
    fun `new lists do not turn the page or end the mode`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()

            categories.setHidden("c2", hidden = true, updatedAt = 2L)
            runCurrent()

            assertTrue(viewModel.current.isCategoryMode)
            assertEquals(CashEntryPage.CATEGORY, viewModel.current.page)
            assertTrue(viewModel.current.isVisible)
        }
}

/** The same mode drawn: Back and the header arrow leave the whole sheet, not only the page. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class CashEntryCategoryModeBackTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val transactions = repository().apply { stored[ROW_ID] = expense() }
    private var closeCount = 0

    private fun show() {
        val viewModel =
            cashEntryViewModel(
                ROW_ID,
                accountsSeed(),
                categoriesSeed(),
                transactions,
                clock,
                shouldStartOnCategory = true,
            )
        rule.setContent {
            FinoteTheme {
                FinoteModalHost {
                    CashEntryRoute(viewModel = viewModel, onClose = { closeCount++ })
                }
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText(rule.activity.getString(R.string.cash_entry_category)).assertExists()
    }

    private fun assertClosedUnchanged() {
        rule.waitForIdle()
        assertEquals(1, closeCount)
        assertEquals(0, transactions.writes)
        assertEquals(expense(), transactions.stored.getValue(ROW_ID))
    }

    @Test
    fun `back closes the sheet`() {
        show()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

        assertClosedUnchanged()
    }

    @Test
    fun `the header arrow closes the sheet`() {
        show()

        rule.onNodeWithContentDescription(rule.activity.getString(R.string.cd_back)).performClick()

        assertClosedUnchanged()
    }
}
