package io.github.toanhp123.finote.ui.cashentry

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.repository.TransactionRepository
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.cashentry.logic.CalcKey
import io.github.toanhp123.finote.ui.cashentry.logic.saveErrorOf
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.navigation.EditTransaction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The refund features of the cash entry sheet: refund mode (way A), the income to refund (way B), links and pages. */
@OptIn(ExperimentalCoroutinesApi::class)
class CashEntryViewModelRefundTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val accounts =
        FakeAccountRepository().apply {
            stored[CASH] = testAccount(CASH)
            stored[BANK] = testAccount(BANK).copy(sortOrder = 1)
        }
    private val categories =
        FakeCategoryRepository().apply {
            listOf(testCategory("c1"), testCategory("c2"), testCategory("i1", type = CategoryType.INCOME))
                .forEach { stored[it.id] = it }
        }
    private val transactions =
        FakeTransactionRepository(
            activeAccounts = setOf(CASH, BANK),
            categories = mapOf("c1" to CategoryType.EXPENSE, "c2" to CategoryType.EXPENSE, "i1" to CategoryType.INCOME),
        )

    private val CashEntryViewModel.current get() = state.value

    @Suppress("LongParameterList") // why: a fixture builder, one optional parameter per field a test row varies
    private fun row(
        id: String,
        type: TransactionType,
        amount: Long,
        account: String = BANK,
        categoryId: String? = null,
        link: String? = null,
        deleted: Boolean = false,
        merchant: String? = null,
        daysAgo: Long = 0,
    ) = Transaction(
        id = id,
        amount = amount,
        feeAmount = 0L,
        type = type,
        adjustmentDirection = null,
        accountId = account,
        toAccountId = null,
        timestamp = clock.millis() - daysAgo * DAY,
        deletedAt = if (deleted) 5L else null,
        createdAt = 1L,
        updatedAt = 1L,
        categoryId = categoryId,
        merchantName = merchant,
        refundForTransactionId = link,
    ).also { transactions.stored[id] = it }

    private fun spend(deleted: Boolean = false) =
        row(
            SPEND,
            TransactionType.EXPENSE,
            300_000L,
            categoryId = "c1",
            merchant = "Shopee",
            daysAgo = 2,
            deleted = deleted,
        )

    private fun refund(
        id: String,
        amount: Long,
        link: String? = SPEND,
        deleted: Boolean = false,
    ) = row(id, TransactionType.REFUND, amount, categoryId = "c1", link = link, deleted = deleted)

    private fun TestScope.open(
        id: String? = null,
        refundOf: String? = null,
    ): CashEntryViewModel =
        cashEntryViewModel(id, accounts, categories, transactions, clock, refundOriginalId = refundOf)
            .also { runCurrent() }

    private fun CashEntryViewModel.send(intent: CashEntryIntent) {
        onIntent(intent)
        mainRule.dispatcher.scheduler.runCurrent()
    }

    private suspend fun CashEntryViewModel.assertClosed() {
        effects.test {
            assertEquals(CashEntryEffect.Close, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun CashEntryViewModel.assertNoEffect(act: () -> Unit) {
        effects.test {
            act()
            mainRule.dispatcher.scheduler.runCurrent()
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    // ---- refund mode (way A)

    @Test
    fun `refund mode prefills room left, original account and category`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)

            val s = open(refundOf = SPEND).current

            assertTrue(s.isRefundMode)
            assertFalse(s.isLoading)
            assertEquals(TransactionType.REFUND, s.type)
            assertEquals(AmountResult.Ok(200_000L), s.result)
            assertEquals(BANK, s.selectedAccountId)
            assertEquals("c1", s.selectedCategoryIds[TransactionType.REFUND])
            assertEquals(SPEND, s.refundLink?.id)
            assertEquals(SPEND, s.refundLinkId)
            assertTrue(s.isToday)
            assertEquals("", s.note)
            assertFalse(s.isDirty)
            assertTrue("read-only link line", s.shouldShowRefundLink)
            assertFalse("no actions in refund mode", s.shouldShowRefundActions)
        }

    @Test
    fun `refund mode keeps the prefill when lists emit again`() =
        runTest(mainRule.dispatcher) {
            spend()
            val viewModel = open(refundOf = SPEND)
            viewModel.send(CashEntryIntent.KeyPressed(CalcKey.BACKSPACE))

            accounts.setArchived(CASH, archived = true, updatedAt = 2L)
            mainRule.dispatcher.scheduler.runCurrent()
            val s = viewModel.current

            assertEquals("30000", s.expression)
            assertEquals(BANK, s.selectedAccountId)
            assertEquals("c1", s.selectedCategoryIds[TransactionType.REFUND])
            assertTrue(s.isVisible)
        }

    @Test
    fun `refund mode with an archived original account leaves the account empty`() =
        runTest(mainRule.dispatcher) {
            spend()
            accounts.setArchived(BANK, archived = true, updatedAt = 2L)

            val viewModel = open(refundOf = SPEND)
            accounts.setArchived(CASH, archived = true, updatedAt = 3L)
            mainRule.dispatcher.scheduler.runCurrent()

            assertNull(viewModel.current.selectedAccountId)
            assertEquals(AmountResult.Ok(300_000L), viewModel.current.result)
            assertTrue("a later list never closes an empty account", viewModel.current.isVisible)
        }

    @Test
    fun `refund mode with a deleted original closes`() =
        runTest(mainRule.dispatcher) {
            spend(deleted = true)

            val viewModel = open(refundOf = SPEND)

            viewModel.assertClosed()
            assertTrue(viewModel.current.isLoading)
        }

    @Test
    fun `refund mode with no room left closes`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 300_000L)

            open(refundOf = SPEND).assertClosed()
        }

    @Test
    fun `refund mode with an original that is not an expense closes`() =
        runTest(mainRule.dispatcher) {
            row(SPEND, TransactionType.INCOME, 300_000L)

            open(refundOf = SPEND).assertClosed()
        }

    @Test
    fun `refund mode hides the type switch`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)

            assertFalse(open(refundOf = SPEND).current.shouldShowTypeSwitch)
            assertFalse(open(id = INCOME).current.isRefundMode)
            assertTrue(open(id = INCOME).current.shouldShowTypeSwitch)
            assertTrue(open().current.shouldShowTypeSwitch)
        }

    @Test
    fun `save in refund mode calls record refund`() =
        runTest(mainRule.dispatcher) {
            spend()
            val viewModel = open(refundOf = SPEND)
            viewModel.send(CashEntryIntent.NoteChanged("cash back"))

            viewModel.send(CashEntryIntent.SaveClicked)

            val saved = transactions.stored.values.single { it.type == TransactionType.REFUND }
            assertEquals(SPEND, saved.refundForTransactionId)
            assertEquals(300_000L, saved.amount)
            assertEquals("c1", saved.categoryId)
            assertEquals("cash back", saved.note)
            assertEquals(BANK, saved.accountId)
            assertFalse(viewModel.current.isVisible)
            assertNull(viewModel.current.ruleOffer)
        }

    @Test
    fun `RefundExceedsOriginal shows the room`() =
        runTest(mainRule.dispatcher) {
            spend()
            val viewModel = open(refundOf = SPEND)
            // Another refund lands after the sheet opened, so its 300000 is more than the 200000 left.
            refund("r2", 100_000L)

            viewModel.send(CashEntryIntent.SaveClicked)

            assertEquals(CashEntrySaveError.REFUND_ROOM, viewModel.current.saveError)
            assertEquals(200_000L, viewModel.current.saveErrorRoom)
            assertFalse(viewModel.current.isSaving)
            viewModel.send(CashEntryIntent.KeyPressed(CalcKey.BACKSPACE))
            assertNull(viewModel.current.saveErrorRoom)
        }

    @Test
    fun `the four refund errors have their own message`() {
        assertEquals(CashEntrySaveError.REFUND_ROOM, saveErrorOf(TransactionError.RefundExceedsOriginal(1L)))
        assertEquals(CashEntrySaveError.REFUND_BELOW, saveErrorOf(TransactionError.RefundsExceedAmount))
        assertEquals(CashEntrySaveError.REFUND_TYPE, saveErrorOf(TransactionError.SpendHasRefunds))
        assertEquals(CashEntrySaveError.REFUND_LINK, saveErrorOf(TransactionError.InvalidRefundLink))
        assertEquals(CashEntrySaveError.GENERIC, saveErrorOf(TransactionError.NotFound))
    }

    // ---- edit of a refund

    @Test
    fun `edit of a refund keeps its type`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")

            assertTrue(viewModel.current.isEditing)
            assertEquals(TransactionType.REFUND, viewModel.current.type)
            assertFalse(viewModel.current.shouldShowTypeSwitch)
        }

    @Test
    fun `refund with a deleted original opens clean`() =
        runTest(mainRule.dispatcher) {
            spend(deleted = true)
            refund("r1", 100_000L)

            val s = open(id = "r1").current

            assertNull(s.refundLink)
            assertEquals(SPEND, s.refundLinkId)
            assertFalse(s.isDirty)
            assertTrue(s.shouldShowRefundLink)
        }

    @Test
    fun `refund with a deleted original hides unlink and a pick replaces the link`() =
        runTest(mainRule.dispatcher) {
            spend(deleted = true)
            refund("r1", 100_000L)
            row("other", TransactionType.EXPENSE, 200_000L, categoryId = "c2", daysAgo = 1)
            val viewModel = open(id = "r1")

            viewModel.send(CashEntryIntent.UnlinkRefundClicked)
            assertEquals(SPEND, viewModel.current.refundLinkId)

            viewModel.send(CashEntryIntent.RefundLinkClicked)
            assertEquals(CashEntryPage.REFUND_PICKER, viewModel.current.page)
            assertEquals(listOf("other"), viewModel.current.refundCandidates?.map { it.id })
            viewModel.send(CashEntryIntent.RefundOriginalPicked("other"))

            assertEquals("other", viewModel.current.refundLinkId)
            assertEquals("other", viewModel.current.refundLink?.id)
            assertEquals("c2", viewModel.current.selectedCategoryIds[TransactionType.REFUND])
            assertTrue(viewModel.current.isDirty)
        }

    @Test
    fun `a changed amount makes the form dirty and the same amount clean again`() =
        runTest(mainRule.dispatcher) {
            spend()
            val viewModel = open(id = SPEND)
            assertFalse(viewModel.current.isDirty)

            viewModel.send(CashEntryIntent.KeyPressed(CalcKey.BACKSPACE))
            assertTrue(viewModel.current.isDirty)
            viewModel.send(CashEntryIntent.KeyPressed(CalcKey.D0))
            assertFalse(viewModel.current.isDirty)
            repeat(6) { viewModel.send(CashEntryIntent.KeyPressed(CalcKey.BACKSPACE)) }
            assertTrue("no amount counts as dirty", viewModel.current.isDirty)
        }

    // ---- way B

    @Test
    fun `this is refund then pick sets type and link, nothing is written before save`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L, categoryId = "i1")
            val viewModel = open(id = INCOME)

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            assertEquals(CashEntryPage.REFUND_PICKER, viewModel.current.page)
            assertEquals(listOf(SPEND), viewModel.current.refundCandidates?.map { it.id })
            viewModel.send(CashEntryIntent.RefundOriginalPicked(SPEND))
            val s = viewModel.current

            assertEquals(TransactionType.REFUND, s.type)
            assertEquals(SPEND, s.refundLinkId)
            assertEquals(SPEND, s.refundLink?.id)
            assertEquals("c1", s.selectedCategoryIds[TransactionType.REFUND])
            assertEquals(CashEntryPage.KEYPAD, s.page)
            assertTrue(s.isDirty)
            assertEquals(TransactionType.INCOME, transactions.stored.getValue(INCOME).type)
            assertEquals(0, transactions.writes)

            viewModel.send(CashEntryIntent.SaveClicked)

            val saved = transactions.stored.getValue(INCOME)
            assertEquals(TransactionType.REFUND, saved.type)
            assertEquals(SPEND, saved.refundForTransactionId)
            assertEquals("c1", saved.categoryId)
        }

    @Test
    fun `the picker lists a spend just before the refund after a time zone change`() =
        runTest(mainRule.dispatcher) {
            // The refund is at 23:00 on the 3rd here, 01:00 on the 4th in Tokyo; the spend is three hours earlier.
            val refundTime = Instant.parse("2026-11-03T16:00:00Z")
            transactions.stored[SPEND] = spend().copy(timestamp = refundTime.minusSeconds(3 * 3_600).toEpochMilli())
            transactions.stored[INCOME] =
                row(INCOME, TransactionType.INCOME, 100_000L).copy(timestamp = refundTime.toEpochMilli())
            val viewModel = open(id = INCOME)

            clock.currentZone = ZoneId.of("Asia/Tokyo")
            viewModel.send(CashEntryIntent.ThisIsRefundClicked)

            assertEquals(listOf(SPEND), viewModel.current.refundCandidates?.map { it.id })
        }

    @Test
    fun `the picker measures from the time a picked date is saved with`() =
        runTest(mainRule.dispatcher) {
            // The income keeps its 20:00 on the picked 3rd; the spend is at 15:00 that day.
            val viewModel = openMovedIncome(LocalDate.of(2026, 11, 3), spendTime = "2026-11-03T08:00:00Z")

            assertEquals(listOf(SPEND), viewModel.current.refundCandidates?.map { it.id })

            viewModel.send(CashEntryIntent.RefundOriginalPicked(SPEND))
            viewModel.send(CashEntryIntent.SaveClicked)

            val saved = transactions.stored.getValue(INCOME)
            assertEquals(SPEND, saved.refundForTransactionId)
            assertEquals(Instant.parse("2026-11-03T13:00:00Z").toEpochMilli(), saved.timestamp)
        }

    @Test
    fun `the picker lists no spend ahead of now when today is picked`() =
        runTest(mainRule.dispatcher) {
            // Now is 10:00 on the 4th, before the income's 20:00; the spend is at 15:00.
            val viewModel = openMovedIncome(LocalDate.of(2026, 11, 4), spendTime = "2026-11-04T08:00:00Z")

            assertEquals(emptyList<String>(), viewModel.current.refundCandidates?.map { it.id })
        }

    /** The picker of an income of 20:00 on the 1st, after the user picked [date]. */
    private fun TestScope.openMovedIncome(
        date: LocalDate,
        spendTime: String,
    ): CashEntryViewModel {
        transactions.stored[SPEND] = spend().copy(timestamp = Instant.parse(spendTime).toEpochMilli())
        transactions.stored[INCOME] =
            row(INCOME, TransactionType.INCOME, 100_000L)
                .copy(timestamp = Instant.parse("2026-11-01T13:00:00Z").toEpochMilli())
        val viewModel = open(id = INCOME)
        viewModel.send(CashEntryIntent.DatePicked(date))
        viewModel.send(CashEntryIntent.ThisIsRefundClicked)
        return viewModel
    }

    @Test
    fun `the picker with no original makes an unlinked refund with no category`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L, categoryId = "i1")
            val viewModel = open(id = INCOME)

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.RefundOriginalPicked(null))

            assertEquals(TransactionType.REFUND, viewModel.current.type)
            assertNull(viewModel.current.refundLinkId)
            assertNull(viewModel.current.selectedCategoryIds[TransactionType.REFUND])
        }

    @Test
    fun `a pick of a spend the picker did not list changes nothing`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)
            val viewModel = open(id = INCOME)

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.RefundOriginalPicked("nope"))

            assertEquals(TransactionType.INCOME, viewModel.current.type)
            assertEquals(CashEntryPage.REFUND_PICKER, viewModel.current.page)
        }

    @Test
    fun `change link on a refund opens the picker and a pick relinks it`() =
        runTest(mainRule.dispatcher) {
            spend()
            row("other", TransactionType.EXPENSE, 200_000L, categoryId = "c2", daysAgo = 1)
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            assertEquals("a refund is not an income to mark", CashEntryPage.KEYPAD, viewModel.current.page)
            viewModel.send(CashEntryIntent.ChangeRefundLinkClicked)
            assertEquals(CashEntryPage.REFUND_PICKER, viewModel.current.page)
            viewModel.send(CashEntryIntent.RefundOriginalPicked("other"))

            assertEquals("other", viewModel.current.refundLinkId)
            assertEquals(TransactionType.REFUND, viewModel.current.type)
        }

    @Test
    fun `a stale picker load never overwrites a newer one`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)
            val gate = CompletableDeferred<Unit>()
            var calls = 0
            val gated =
                object : TransactionRepository by transactions {
                    override suspend fun getRefundCandidates(
                        refundId: String,
                        amount: Long,
                        from: Long,
                        to: Long,
                    ): List<Transaction> {
                        // The call number is read before waiting: the held first call must return its own answer.
                        val n = ++calls
                        if (n == 1) {
                            gate.await()
                            return emptyList()
                        }
                        return transactions.getRefundCandidates(refundId, amount, from, to)
                    }
                }
            val viewModel =
                cashEntryViewModel(INCOME, accounts, categories, gated, clock).also { runCurrent() }

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.PageClosed)
            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            assertEquals(listOf(SPEND), viewModel.current.refundCandidates?.map { it.id })
            gate.complete(Unit)
            runCurrent()

            assertEquals(listOf(SPEND), viewModel.current.refundCandidates?.map { it.id })
        }

    @Test
    fun `not refund sets type income and clears the link`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")

            viewModel.send(CashEntryIntent.NotRefundClicked)
            val s = viewModel.current

            assertEquals(TransactionType.INCOME, s.type)
            assertNull(s.refundLinkId)
            assertNull(s.refundLink)
            assertNull(s.selectedCategoryIds[TransactionType.INCOME])
            assertTrue(s.shouldShowTypeSwitch)

            viewModel.send(CashEntryIntent.SaveClicked)

            val saved = transactions.stored.getValue("r1")
            assertEquals(TransactionType.INCOME, saved.type)
            assertNull(saved.refundForTransactionId)
            assertNull(saved.categoryId)
        }

    @Test
    fun `not refund after a pick on a stored income gives its own category back`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L, categoryId = "i1")
            val viewModel = open(id = INCOME)

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.RefundOriginalPicked(SPEND))
            viewModel.send(CashEntryIntent.NotRefundClicked)
            val s = viewModel.current

            assertEquals(TransactionType.INCOME, s.type)
            assertEquals("i1", s.selectedCategoryIds[TransactionType.INCOME])
            assertFalse(s.isDirty)
        }

    @Test
    fun `unlink keeps the category and the refund`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")

            viewModel.send(CashEntryIntent.UnlinkRefundClicked)
            viewModel.send(CashEntryIntent.SaveClicked)

            val saved = transactions.stored.getValue("r1")
            assertEquals(TransactionType.REFUND, saved.type)
            assertNull(saved.refundForTransactionId)
            assertEquals("c1", saved.categoryId)
        }

    @Test
    fun `saving a linked refund offers no keyword rule`() =
        runTest(mainRule.dispatcher) {
            spend()
            transactions.stored[INCOME] =
                row(INCOME, TransactionType.INCOME, 100_000L, merchant = "Shopee").copy(notificationLogId = "log")
            val viewModel = open(id = INCOME)

            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.RefundOriginalPicked(SPEND))
            viewModel.send(CashEntryIntent.SaveClicked)

            assertEquals("c1", transactions.stored.getValue(INCOME).categoryId)
            assertNull(viewModel.current.ruleOffer)
            assertFalse(viewModel.current.isVisible)
        }

    // ---- links between editors

    @Test
    fun `link line opens the original`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")

            viewModel.effects.test {
                viewModel.send(CashEntryIntent.RefundLinkClicked)
                assertEquals(CashEntryEffect.OpenEditor(EditTransaction(SPEND)), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
        }

    @Test
    fun `link line does nothing while dirty`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = "r1")
            viewModel.send(CashEntryIntent.NoteChanged("x"))

            viewModel.assertNoEffect { viewModel.onIntent(CashEntryIntent.RefundLinkClicked) }
            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
        }

    @Test
    fun `refunded row opens the refund`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = SPEND)

            viewModel.send(CashEntryIntent.RefundedTotalClicked)
            assertEquals(CashEntryPage.REFUND_LIST, viewModel.current.page)
            viewModel.effects.test {
                viewModel.send(CashEntryIntent.LinkedRefundClicked("r1"))
                assertEquals(CashEntryEffect.OpenEditor(EditTransaction("r1")), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `refunded row of another id does nothing`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 100_000L)
            val viewModel = open(id = SPEND)

            viewModel.assertNoEffect { viewModel.onIntent(CashEntryIntent.LinkedRefundClicked("nope")) }
        }

    @Test
    fun `link line does not open an original on an unusable account`() =
        runTest(mainRule.dispatcher) {
            spend()
            row("r1", TransactionType.REFUND, 100_000L, account = CASH, categoryId = "c1", link = SPEND)
            accounts.stored[BANK] = testAccount(BANK).copy(isArchived = true)
            val viewModel = open(id = "r1")

            assertNotNull(viewModel.current.refundLink)
            assertFalse(viewModel.current.canOpen(viewModel.current.refundLink!!))
            viewModel.assertNoEffect { viewModel.onIntent(CashEntryIntent.RefundLinkClicked) }
            assertTrue(viewModel.current.isVisible)
        }

    @Test
    fun `refunded row does not open a refund on an unusable account`() =
        runTest(mainRule.dispatcher) {
            row(SPEND, TransactionType.EXPENSE, 300_000L, account = CASH, categoryId = "c1")
            refund("r1", 100_000L)
            accounts.stored[BANK] = testAccount(BANK).copy(isArchived = true)
            val viewModel = open(id = SPEND)

            viewModel.send(CashEntryIntent.RefundedTotalClicked)

            assertFalse(viewModel.current.canOpen(viewModel.current.linkedRefunds.single()))
            viewModel.assertNoEffect { viewModel.onIntent(CashEntryIntent.LinkedRefundClicked("r1")) }
            assertEquals(CashEntryPage.REFUND_LIST, viewModel.current.page)
        }

    @Test
    fun `refunded total sums live refunds only`() =
        runTest(mainRule.dispatcher) {
            spend()
            refund("r1", 50_000L)
            refund("r2", 70_000L)
            refund("r3", 20_000L, deleted = true)

            val s = open(id = SPEND).current

            assertEquals(120_000L, s.refundedTotal)
            assertEquals(setOf("r1", "r2"), s.linkedRefunds.map { it.id }.toSet())
        }

    // ---- visibility rules

    @Test
    fun `this is refund shows only on a stored income with unchanged type`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)

            val viewModel = open(id = INCOME)
            assertTrue(viewModel.current.shouldShowMarkRefund)
            viewModel.send(CashEntryIntent.TypeChanged(TransactionType.EXPENSE))
            assertFalse(viewModel.current.shouldShowMarkRefund)
            assertFalse(open(id = SPEND).current.shouldShowMarkRefund)
            assertFalse(open().current.shouldShowMarkRefund)
        }

    @Test
    fun `refund actions show only while type is refund`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)
            refund("r1", 100_000L)

            assertTrue(open(id = "r1").current.shouldShowRefundActions)
            assertFalse(open(id = SPEND).current.shouldShowRefundActions)
            val viewModel = open(id = INCOME)
            assertFalse(viewModel.current.shouldShowRefundActions)
            viewModel.send(CashEntryIntent.ThisIsRefundClicked)
            viewModel.send(CashEntryIntent.RefundOriginalPicked(null))
            assertTrue(viewModel.current.shouldShowRefundActions)
        }

    @Test
    fun `refunded total row shows only on a spend with refunds`() =
        runTest(mainRule.dispatcher) {
            spend()
            row(INCOME, TransactionType.INCOME, 100_000L)

            assertFalse(open(id = SPEND).current.shouldShowRefundedTotal)
            refund("r1", 100_000L)
            assertTrue(open(id = SPEND).current.shouldShowRefundedTotal)
            assertFalse(open(id = INCOME).current.shouldShowRefundedTotal)
            assertFalse(open(id = "r1").current.shouldShowRefundedTotal)
        }

    @Test
    fun `hoan cho line does nothing in refund mode`() =
        runTest(mainRule.dispatcher) {
            spend()
            val viewModel = open(refundOf = SPEND)

            viewModel.assertNoEffect {
                viewModel.onIntent(CashEntryIntent.RefundLinkClicked)
                viewModel.onIntent(CashEntryIntent.ThisIsRefundClicked)
                viewModel.onIntent(CashEntryIntent.ChangeRefundLinkClicked)
                viewModel.onIntent(CashEntryIntent.UnlinkRefundClicked)
                viewModel.onIntent(CashEntryIntent.NotRefundClicked)
            }

            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
            assertEquals(TransactionType.REFUND, viewModel.current.type)
            assertEquals(SPEND, viewModel.current.refundLinkId)
        }

    private companion object {
        const val CASH = "sys_cash"
        const val BANK = "acc-1"
        const val SPEND = "spend"
        const val INCOME = "income"
        const val DAY = 24L * 60 * 60 * 1000
    }
}
