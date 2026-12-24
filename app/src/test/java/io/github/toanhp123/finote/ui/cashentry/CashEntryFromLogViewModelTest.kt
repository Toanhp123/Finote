package io.github.toanhp123.finote.ui.cashentry

import app.cash.turbine.test
import io.github.toanhp123.finote.domain.account.model.AccountIdentifier
import io.github.toanhp123.finote.domain.account.model.IdentifierKind
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.category.model.KeywordMatchType
import io.github.toanhp123.finote.domain.category.model.KeywordRule
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.category.usecase.FakeKeywordRuleRepository
import io.github.toanhp123.finote.domain.common.MutableClock
import io.github.toanhp123.finote.domain.common.normalizeKeyword
import io.github.toanhp123.finote.domain.notification.model.AdjustmentToken
import io.github.toanhp123.finote.domain.notification.model.BookInboxResult
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.model.InboxBooking
import io.github.toanhp123.finote.domain.notification.model.ParsedFields
import io.github.toanhp123.finote.domain.notification.repository.FailedInboxRepository
import io.github.toanhp123.finote.domain.tag.usecase.FakeTagRepository
import io.github.toanhp123.finote.domain.tag.usecase.testTag
import io.github.toanhp123.finote.domain.transaction.error.TransactionError
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.ui.cashentry.logic.AmountResult
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private const val PKG = "fake.bank"
private const val CASH_ID = "sys_cash"
private const val BANK_ID = "acc_bank"
private const val ITEM_ID = "log-2"
private const val POST_TIME = "2026-11-03T01:30:00Z" // 08:30 in Ho Chi Minh City

/** Answers the reads of one item and records every booking and dismiss; the real rules are tested in the data layer. */
private class InboxFake : FailedInboxRepository {
    var item: FailedInboxItem? = null
    val identifiers = mutableListOf<AccountIdentifier>()
    val bookAnswers = ArrayDeque<BookInboxResult>()
    val bookCalls = mutableListOf<Pair<InboxBooking, AdjustmentToken?>>()
    val dismissCalls = mutableListOf<Pair<String, List<String>>>()
    var dismissResult = true

    override fun observeInbox(): Flow<List<FailedInboxItem>> = emptyFlow()

    override suspend fun getItem(id: String): FailedInboxItem? = item?.takeIf { it.id == id }

    override suspend fun getIdentifiers(packageName: String): List<AccountIdentifier> = identifiers

    override suspend fun book(
        booking: InboxBooking,
        confirmation: AdjustmentToken?,
        transactionId: String,
        now: Long,
    ): BookInboxResult {
        bookCalls += booking to confirmation
        return bookAnswers.removeFirst()
    }

    override suspend fun dismiss(
        itemId: String,
        logIds: List<String>,
    ): Boolean {
        dismissCalls += itemId to logIds
        return dismissResult
    }
}

private fun inboxItem(
    mask: String = "1234",
    reason: String = "settle_error",
    type: TransactionType = TransactionType.EXPENSE,
) = FailedInboxItem(
    id = ITEM_ID,
    logIds = listOf("log-1", ITEM_ID),
    packageName = PKG,
    title = "Card spend",
    content = "A made-up text",
    postTime = Instant.parse(POST_TIME).toEpochMilli(),
    receivedAt = Instant.parse(POST_TIME).toEpochMilli(),
    reason = reason,
    parsed = ParsedFields(150_000L, type, mask, null, "Cafe", null),
    isHidden = false,
    isKeywordHidden = false,
)

/** The from-log mode of the cash entry sheet: prefill, the exact time, and how each booking result shows. */
@OptIn(ExperimentalCoroutinesApi::class)
class CashEntryFromLogViewModelTest {
    @get:Rule
    val mainRule = MainDispatcherRule()

    private val clock = MutableClock(Instant.parse("2026-11-04T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))
    private val accounts = FakeAccountRepository()
    private val transactions = FakeTransactionRepository(activeAccounts = setOf(CASH_ID, BANK_ID))
    private val inbox = InboxFake()
    private val tags = FakeTagRepository(listOf(testTag("tag1"), testTag("tag2", "Other")))
    private val tokenA = AdjustmentToken(CASH_ID, 1L, 2L)
    private val tokenB = AdjustmentToken(BANK_ID, 1L, 2L)

    private fun TestScope.open(
        item: FailedInboxItem? = inboxItem(),
        categories: FakeCategoryRepository = FakeCategoryRepository(),
        rules: FakeKeywordRuleRepository = FakeKeywordRuleRepository(),
        startType: TransactionType? = null,
    ): CashEntryViewModel {
        accounts.stored[CASH_ID] = testAccount(CASH_ID).copy(bankPackageName = PKG)
        accounts.stored[BANK_ID] = testAccount(BANK_ID).copy(sortOrder = 1)
        inbox.identifiers += AccountIdentifier(PKG, IdentifierKind.ACCOUNT, "1234", CASH_ID)
        inbox.item = item
        return fromLogViewModel(ITEM_ID, inbox, accounts, categories, transactions, clock, rules, tags, startType)
            .also { runCurrent() }
    }

    private val CashEntryViewModel.current get() = state.value

    private fun CashEntryViewModel.send(intent: CashEntryIntent) {
        onIntent(intent)
        mainRule.dispatcher.scheduler.runCurrent()
    }

    private fun CashEntryViewModel.save() = send(CashEntryIntent.SaveClicked)

    @Test
    fun `a from-log refund hides the refund actions and not refund keeps the type`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open(inboxItem(type = TransactionType.REFUND))

            assertEquals(TransactionType.REFUND, viewModel.current.type)
            assertFalse(viewModel.current.shouldShowRefundActions)
            assertFalse(viewModel.current.shouldShowRefundLink)
            assertFalse(viewModel.current.shouldShowTypeSwitch)
            viewModel.send(CashEntryIntent.NotRefundClicked)
            viewModel.send(CashEntryIntent.RefundLinkClicked)
            viewModel.send(CashEntryIntent.ChangeRefundLinkClicked)

            assertEquals(TransactionType.REFUND, viewModel.current.type)
            assertEquals(CashEntryPage.KEYPAD, viewModel.current.page)
        }

    @Test
    fun `from-log mode fills amount note and empty account`() =
        runTest(mainRule.dispatcher) {
            val s = open(inboxItem(mask = "9999")).current

            assertFalse(s.isLoading)
            assertFalse(s.isEditing)
            assertEquals(AmountResult.Ok(150_000L), s.result)
            assertEquals("150000", s.expression)
            assertEquals("Cafe", s.note)
            assertEquals(TransactionType.EXPENSE, s.type)
            assertNull(s.selectedAccountId)
            assertEquals(LocalDate.of(2026, 11, 3), s.date)
            assertEquals(SourceText("Card spend", "A made-up text"), s.sourceText)
            assertFalse(s.isDateMissing)
        }

    @Test
    fun `a booking saved past midnight keeps the day of the log`() =
        runTest(mainRule.dispatcher) {
            clock.now = Instant.parse("2026-11-03T16:59:00Z") // 23:59 on the day of the log
            val viewModel = open()
            inbox.bookAnswers += BookInboxResult.Booked

            clock.now = Instant.parse("2026-11-03T17:01:00Z") // 00:01 the next day
            viewModel.save()

            assertEquals(
                Instant.parse(POST_TIME).toEpochMilli(),
                inbox.bookCalls
                    .single()
                    .first.timestamp,
            )
        }

    @Test
    fun `an untouched date keeps the time of the log after a time zone change`() =
        runTest(mainRule.dispatcher) {
            val viewModel = open()
            inbox.bookAnswers += BookInboxResult.Booked

            clock.currentZone = ZoneId.of("Pacific/Honolulu") // the log is of the day before there
            viewModel.save()

            assertEquals(
                Instant.parse(POST_TIME).toEpochMilli(),
                inbox.bookCalls
                    .single()
                    .first.timestamp,
            )
        }

    @Test
    fun `the date page opened past midnight keeps the date of the log`() =
        runTest(mainRule.dispatcher) {
            clock.now = Instant.parse("2026-11-03T16:59:00Z")
            val viewModel = open()

            clock.now = Instant.parse("2026-11-03T17:01:00Z")
            viewModel.send(CashEntryIntent.PageOpened(CashEntryPage.DATE))

            assertEquals(LocalDate.of(2026, 11, 3), viewModel.current.date)
        }

    @Test
    fun `start type is ignored in from-log mode`() =
        runTest(mainRule.dispatcher) {
            val s = open(startType = TransactionType.TRANSFER).current

            assertEquals(TransactionType.EXPENSE, s.type)
        }

    private fun cafeRule() =
        KeywordRule(
            id = "r1",
            keyword = "cafe",
            normalizedKeyword = normalizeKeyword("cafe"),
            matchType = KeywordMatchType.CONTAINS,
            merchantName = "Cong Ca Phe",
            categoryId = "food",
            priority = 0,
            isUserDefined = false,
            isActive = true,
            version = 0,
            createdAt = 0,
            updatedAt = 0,
        )

    @Test
    fun `inbox mode books with selected tags`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.Booked
            vm.send(CashEntryIntent.TagToggled("tag1"))
            vm.send(CashEntryIntent.TagToggled("tag2"))
            vm.send(CashEntryIntent.TagToggled("tag2"))

            vm.save()

            assertEquals(
                setOf("tag1"),
                inbox.bookCalls
                    .single()
                    .first.tagIds,
            )
        }

    @Test
    fun `from-log sheet preselects the suggested category and books it with the merchant`() =
        runTest(mainRule.dispatcher) {
            val categories = FakeCategoryRepository().apply { stored["food"] = testCategory("food") }
            val vm = open(categories = categories, rules = FakeKeywordRuleRepository(listOf(cafeRule())))
            inbox.bookAnswers += BookInboxResult.Booked

            assertEquals("food", vm.current.selectedCategoryIds[TransactionType.EXPENSE])
            vm.save()

            val booking = inbox.bookCalls.single().first
            assertEquals("food", booking.categoryId)
            assertEquals("Cong Ca Phe", booking.merchantName)
        }

    @Test
    fun `from-log refund save books an unlinked refund`() =
        runTest(mainRule.dispatcher) {
            val categories = FakeCategoryRepository().apply { stored["food"] = testCategory("food") }
            val vm =
                open(
                    inboxItem(type = TransactionType.REFUND),
                    categories,
                    FakeKeywordRuleRepository(listOf(cafeRule())),
                )
            inbox.bookAnswers += BookInboxResult.Booked
            assertEquals(TransactionType.REFUND, vm.current.type)
            assertTrue(vm.current.isSaveEnabled)

            vm.save()

            val booking = inbox.bookCalls.single().first
            assertEquals(TransactionType.REFUND, booking.type)
            assertEquals("food", booking.categoryId)
            assertEquals(150_000L, booking.amount)
            assertTrue(transactions.stored.isEmpty())
        }

    @Test
    fun `booking another category than the suggestion shows the rule step`() =
        runTest(mainRule.dispatcher) {
            val categories =
                FakeCategoryRepository().apply {
                    stored["food"] = testCategory("food")
                    stored["drink"] = testCategory("drink")
                }
            val vm = open(categories = categories, rules = FakeKeywordRuleRepository(listOf(cafeRule())))
            inbox.bookAnswers += BookInboxResult.Booked

            vm.send(CashEntryIntent.CategoryPicked("drink"))
            vm.save()

            val offer = vm.current.ruleOffer
            // The keyword is the raw parsed merchant, not the rule's short name the row is booked with.
            assertEquals("Cafe", offer?.keyword)
            assertEquals("drink", offer?.categoryId)
            assertTrue(vm.current.isVisible)
            vm.send(CashEntryIntent.RuleSkipped)
            assertFalse(vm.current.isVisible)
        }

    @Test
    fun `booking the suggested category leaves without the rule step`() =
        runTest(mainRule.dispatcher) {
            val categories = FakeCategoryRepository().apply { stored["food"] = testCategory("food") }
            val vm = open(categories = categories, rules = FakeKeywordRuleRepository(listOf(cafeRule())))
            inbox.bookAnswers += BookInboxResult.Booked

            vm.save()

            assertNull(vm.current.ruleOffer)
            assertFalse(vm.current.isVisible)
        }

    @Test
    fun `from-log sheet has no category when no rule matches`() =
        runTest(mainRule.dispatcher) {
            val vm = open()

            assertTrue(vm.current.selectedCategoryIds.isEmpty())
        }

    @Test
    fun `the owner of the card mask is preselected`() =
        runTest(mainRule.dispatcher) {
            assertEquals(CASH_ID, open().current.selectedAccountId)
        }

    @Test
    fun `save is disabled without an account`() =
        runTest(mainRule.dispatcher) {
            val vm = open(inboxItem(mask = "9999"))
            assertFalse(vm.current.isSaveEnabled)

            vm.send(CashEntryIntent.AccountPicked(BANK_ID))

            assertTrue(vm.current.isSaveEnabled)
        }

    @Test
    fun `untouched date keeps the post time`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.Booked

            vm.save()

            val (booking, token) = inbox.bookCalls.single()
            assertEquals(Instant.parse(POST_TIME).toEpochMilli(), booking.timestamp)
            assertEquals(listOf("log-1", ITEM_ID), booking.logIds)
            assertEquals(CASH_ID, booking.resolvedAccountId)
            assertEquals(150_000L, booking.amount)
            assertNull(token)
            assertTrue(transactions.stored.isEmpty())
        }

    @Test
    fun `picked date keeps the time of day`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.Booked

            vm.send(CashEntryIntent.DatePicked(LocalDate.of(2026, 11, 1)))
            vm.save()

            assertEquals(
                Instant.parse("2026-11-01T01:30:00Z").toEpochMilli(),
                inbox.bookCalls
                    .single()
                    .first.timestamp,
            )
        }

    @Test
    fun `a missing time needs a picked date and books at noon`() =
        runTest(mainRule.dispatcher) {
            val vm = open(inboxItem(reason = "invalid_time").copy(postTime = 0L))
            assertTrue(vm.current.isDateMissing)
            assertFalse(vm.current.isSaveEnabled)
            inbox.bookAnswers += BookInboxResult.Booked

            vm.send(CashEntryIntent.DatePicked(LocalDate.of(2026, 11, 1)))
            vm.save()

            assertEquals(
                Instant.parse("2026-11-01T05:00:00Z").toEpochMilli(),
                inbox.bookCalls
                    .single()
                    .first.timestamp,
            )
        }

    @Test
    fun `confirmation dialog then booked closes`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.NeedsAdjustmentConfirmation(tokenA)
            inbox.bookAnswers += BookInboxResult.Booked

            vm.save()
            assertEquals(tokenA, vm.current.pendingConfirmation)
            assertFalse(vm.current.isSaving)
            assertTrue(vm.current.isVisible)

            vm.send(CashEntryIntent.AdjustmentConfirmed)

            assertEquals(listOf(null, tokenA), inbox.bookCalls.map { it.second })
            assertNull(vm.current.pendingConfirmation)
            assertFalse(vm.current.isVisible)
        }

    @Test
    fun `changing account after the dialog asks again`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.NeedsAdjustmentConfirmation(tokenA)
            inbox.bookAnswers += BookInboxResult.NeedsAdjustmentConfirmation(tokenB)
            vm.save()

            vm.send(CashEntryIntent.AccountPicked(BANK_ID))
            vm.send(CashEntryIntent.AdjustmentConfirmed)

            val (booking, token) = inbox.bookCalls.last()
            assertEquals(BANK_ID, booking.accountId)
            assertEquals(tokenA, token)
            assertEquals(tokenB, vm.current.pendingConfirmation)
            assertTrue(vm.current.isVisible)
        }

    @Test
    fun `cancelling the dialog drops the token so the next save sends none`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.NeedsAdjustmentConfirmation(tokenA)
            inbox.bookAnswers += BookInboxResult.NeedsAdjustmentConfirmation(tokenA)
            vm.save()

            vm.send(CashEntryIntent.AdjustmentDismissed)
            assertNull(vm.current.pendingConfirmation)
            vm.save()

            assertEquals(listOf(null, null), inbox.bookCalls.map { it.second })
            assertEquals(tokenA, vm.current.pendingConfirmation)
        }

    @Test
    fun `covered shows the notice and dismiss`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.CoveredByAdjustment

            vm.save()
            assertTrue(vm.current.isCoveredNotice)
            assertTrue(vm.current.isVisible)
            assertFalse(vm.current.isSaving)

            vm.send(CashEntryIntent.DismissFromCovered)

            assertEquals(listOf(ITEM_ID to listOf("log-1", ITEM_ID)), inbox.dismissCalls)
            assertFalse(vm.current.isVisible)
        }

    @Test
    fun `already handled closes with a message`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.AlreadyHandled

            vm.effects.test {
                vm.save()

                assertEquals(CashEntryEffect.ShowAlreadyHandled, awaitItem())
                assertFalse(vm.current.isVisible)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `an item that is gone closes with a message`() =
        runTest(mainRule.dispatcher) {
            val vm = open(item = null)

            vm.effects.test {
                assertEquals(CashEntryEffect.ShowAlreadyHandled, awaitItem())
                assertEquals(CashEntryEffect.Close, awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            assertFalse(vm.current.isVisible)
        }

    @Test
    fun `a refused booking shows the save error`() =
        runTest(mainRule.dispatcher) {
            val vm = open()
            inbox.bookAnswers += BookInboxResult.Refused(TransactionError.InvalidAmount)

            vm.save()

            assertEquals(CashEntrySaveError.GENERIC, vm.current.saveError)
            assertFalse(vm.current.isSaving)
            assertTrue(vm.current.isVisible)
        }
}
