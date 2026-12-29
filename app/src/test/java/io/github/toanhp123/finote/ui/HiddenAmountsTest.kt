package io.github.toanhp123.finote.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.toanhp123.finote.R
import io.github.toanhp123.finote.domain.account.model.AccountType
import io.github.toanhp123.finote.domain.account.testAccount
import io.github.toanhp123.finote.domain.account.usecase.FakeAccountRepository
import io.github.toanhp123.finote.domain.budget.model.BudgetState
import io.github.toanhp123.finote.domain.budget.model.BudgetStatus
import io.github.toanhp123.finote.domain.budget.testBudget
import io.github.toanhp123.finote.domain.category.model.CategoryType
import io.github.toanhp123.finote.domain.category.testCategory
import io.github.toanhp123.finote.domain.category.usecase.FakeCategoryRepository
import io.github.toanhp123.finote.domain.networth.model.NetWorthMonth
import io.github.toanhp123.finote.domain.notification.model.FailedInboxItem
import io.github.toanhp123.finote.domain.notification.service.FAIL_NO_RULE_MATCHED
import io.github.toanhp123.finote.domain.recurring.model.CandidateAction
import io.github.toanhp123.finote.domain.recurring.model.DueBill
import io.github.toanhp123.finote.domain.recurring.model.MonthDues
import io.github.toanhp123.finote.domain.recurring.model.PeriodCandidate
import io.github.toanhp123.finote.domain.recurring.model.PeriodItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItem
import io.github.toanhp123.finote.domain.recurring.model.PlanItemState
import io.github.toanhp123.finote.domain.recurring.model.RecurringOverview
import io.github.toanhp123.finote.domain.recurring.testPeriod
import io.github.toanhp123.finote.domain.recurring.testPlan
import io.github.toanhp123.finote.domain.recurring.testRow
import io.github.toanhp123.finote.domain.report.model.BucketTotal
import io.github.toanhp123.finote.domain.report.model.CategoryPart
import io.github.toanhp123.finote.domain.report.model.IncomeExpense
import io.github.toanhp123.finote.domain.report.model.IncomeReport
import io.github.toanhp123.finote.domain.report.model.MerchantTotal
import io.github.toanhp123.finote.domain.report.model.MonthAmount
import io.github.toanhp123.finote.domain.report.model.MonthReport
import io.github.toanhp123.finote.domain.report.model.Pace
import io.github.toanhp123.finote.domain.report.model.ReportFilter
import io.github.toanhp123.finote.domain.report.model.ReportRow
import io.github.toanhp123.finote.domain.report.model.TrendColumn
import io.github.toanhp123.finote.domain.search.model.SearchFilter
import io.github.toanhp123.finote.domain.search.model.SearchResult
import io.github.toanhp123.finote.domain.transaction.model.OpenedTransaction
import io.github.toanhp123.finote.domain.transaction.model.Transaction
import io.github.toanhp123.finote.domain.transaction.model.TransactionAction
import io.github.toanhp123.finote.domain.transaction.model.TransactionType
import io.github.toanhp123.finote.domain.transaction.model.groupByDay
import io.github.toanhp123.finote.domain.transaction.usecase.FakeTransactionRepository
import io.github.toanhp123.finote.domain.trash.model.Trash
import io.github.toanhp123.finote.domain.trash.model.TrashItem
import io.github.toanhp123.finote.ui.analysis.AnalysisScreen
import io.github.toanhp123.finote.ui.analysis.AnalysisSection
import io.github.toanhp123.finote.ui.analysis.AnalysisState
import io.github.toanhp123.finote.ui.analysis.MonthBudget
import io.github.toanhp123.finote.ui.budget.BudgetRowUi
import io.github.toanhp123.finote.ui.budget.BudgetScreen
import io.github.toanhp123.finote.ui.budgetedit.BudgetEditScreen
import io.github.toanhp123.finote.ui.budgetedit.BudgetEditState
import io.github.toanhp123.finote.ui.cashentry.CashEntryRoute
import io.github.toanhp123.finote.ui.cashentry.SourceText
import io.github.toanhp123.finote.ui.cashentry.cashEntryViewModel
import io.github.toanhp123.finote.ui.common.LocalAmountsHidden
import io.github.toanhp123.finote.ui.common.MainDispatcherRule
import io.github.toanhp123.finote.ui.common.component.overlay.FinoteModalHost
import io.github.toanhp123.finote.ui.common.format.NetWorthCardUi
import io.github.toanhp123.finote.ui.common.format.groupAccounts
import io.github.toanhp123.finote.ui.common.theme.FinoteTheme
import io.github.toanhp123.finote.ui.networth.NetWorthScreen
import io.github.toanhp123.finote.ui.networth.NetWorthState
import io.github.toanhp123.finote.ui.overview.BudgetUi
import io.github.toanhp123.finote.ui.overview.HeroUi
import io.github.toanhp123.finote.ui.overview.OverviewScreen
import io.github.toanhp123.finote.ui.overview.OverviewState
import io.github.toanhp123.finote.ui.report.CategoryBlocks
import io.github.toanhp123.finote.ui.report.ReportListScreen
import io.github.toanhp123.finote.ui.report.ReportListState
import io.github.toanhp123.finote.ui.report.logic.byDay
import io.github.toanhp123.finote.ui.search.SearchScreen
import io.github.toanhp123.finote.ui.search.SearchState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsScreen
import io.github.toanhp123.finote.ui.settings.accountactions.AccountActionsState
import io.github.toanhp123.finote.ui.settings.accountactions.AccountQuestion
import io.github.toanhp123.finote.ui.settings.accountactions.component.MergeTargetSheet
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditDialog
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditScreen
import io.github.toanhp123.finote.ui.settings.accountedit.AccountEditState
import io.github.toanhp123.finote.ui.settings.accountedit.MergeQuestion
import io.github.toanhp123.finote.ui.settings.accountedit.logic.NewAccountDraft
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsScreen
import io.github.toanhp123.finote.ui.settings.accounts.AccountsSettingsState
import io.github.toanhp123.finote.ui.settings.inbox.FailedInboxScreen
import io.github.toanhp123.finote.ui.settings.inbox.FailedInboxState
import io.github.toanhp123.finote.ui.settings.recurring.RecurringScreen
import io.github.toanhp123.finote.ui.settings.recurring.RecurringState
import io.github.toanhp123.finote.ui.settings.recurring.component.PeriodAnswerSheet
import io.github.toanhp123.finote.ui.settings.recurring.logic.AnswerSheetState
import io.github.toanhp123.finote.ui.settings.recurring.logic.DatedCandidate
import io.github.toanhp123.finote.ui.settings.recurringedit.RecurringEditScreen
import io.github.toanhp123.finote.ui.settings.recurringedit.RecurringEditState
import io.github.toanhp123.finote.ui.settings.recurringedit.logic.RecurringEditDraft
import io.github.toanhp123.finote.ui.settings.trash.TrashScreen
import io.github.toanhp123.finote.ui.settings.trash.TrashState
import io.github.toanhp123.finote.ui.settings.trash.logic.trashDays
import io.github.toanhp123.finote.ui.transactiondetail.TransactionDetailScreen
import io.github.toanhp123.finote.ui.transactiondetail.TransactionDetailState
import io.github.toanhp123.finote.ui.transactions.TransactionListScreen
import io.github.toanhp123.finote.ui.transactions.TransactionListState
import io.github.toanhp123.finote.ui.transactions.component.ReconcileSheet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import io.github.toanhp123.finote.ui.budget.BudgetState as BudgetUiState

/** A digit group such as 1,234 or 1.234.000: how an amount reads on screen and aloud. */
private val AMOUNT = Regex("""\d{1,3}([.,]\d{3})+""")

private val ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
private val MONTH: YearMonth = YearMonth.of(2026, 11)
private val TODAY: LocalDate = MONTH.atDay(15)
private val NOON =
    TODAY
        .atTime(12, 0)
        .atZone(ZONE)
        .toInstant()
        .toEpochMilli()

/** While amounts are hidden no screen puts an amount or the mask in a text or a description; forms keep theirs. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// Tall, so the lazy lists compose every row.
@Config(sdk = [37], qualifiers = "w360dp-h4000dp")
class HiddenAmountsTest {
    @get:Rule(order = 0)
    val mainRule = MainDispatcherRule()

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private var isHidden by mutableStateOf(false)

    private fun text(id: Int) = context.getString(id)

    private val mask get() = text(R.string.amount_mask)

    private fun show(content: @Composable () -> Unit) {
        rule.setContent {
            FinoteTheme {
                CompositionLocalProvider(LocalAmountsHidden provides isHidden) {
                    FinoteModalHost { content() }
                }
            }
        }
        settle()
    }

    private fun settle() {
        rule.waitForIdle()
        mainRule.dispatcher.scheduler.advanceUntilIdle()
        rule.waitForIdle()
    }

    /** Draws [content] with amounts shown, so the fixture proves it has some, then hides them. */
    private fun assertHidesAmounts(content: @Composable () -> Unit) {
        show(content)
        assertTrue("the fixture shows no amount", amountsOnScreen().isNotEmpty())

        isHidden = true
        settle()

        assertEquals(emptyList<String>(), amountsOnScreen())
        // A screen reader hears "amount hidden", never the row of dots.
        assertEquals(emptyList<String>(), stringsOnScreen().filter { mask in it })
    }

    /** Draws [content] with amounts hidden around it; a form still shows its own. */
    private fun assertStaysReadable(content: @Composable () -> Unit) {
        isHidden = true
        show(content)

        assertTrue("no amount shows", amountsOnScreen().isNotEmpty())
        assertEquals(emptyList<String>(), stringsOnScreen().filter { mask in it })
    }

    private fun amountsOnScreen() = stringsOnScreen().filter { AMOUNT.containsMatchIn(it) }

    private fun stringsOnScreen(): List<String> =
        rule
            .onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.strings() }

    private fun SemanticsNode.strings(): List<String> =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            listOfNotNull(
                config.getOrNull(SemanticsProperties.EditableText)?.text,
                config.getOrNull(SemanticsProperties.StateDescription),
                config.getOrNull(SemanticsProperties.PaneTitle),
            )

    private val wallet =
        testAccount(id = "cash", name = "Wallet", initialBalance = 1_234_000, type = AccountType.CASH)
            .copy(isInitialized = true)
    private val card =
        testAccount(id = "card", name = "Card", initialBalance = -2_345_000, type = AccountType.CREDIT_CARD)
            .copy(isInitialized = true, creditLimit = 20_000_000, dueDay = 5)
    private val accounts = listOf(wallet, card)
    private val accountsById = accounts.associateBy { it.id }
    private val food = testCategory("food", "Food")

    private fun row(
        id: String,
        amount: Long,
        type: TransactionType = TransactionType.EXPENSE,
    ) = testRow(TODAY, id = id, amount = amount, type = type, at = NOON)
        .copy(categoryId = "food", merchantName = "Shop $id")

    private val rows: List<Transaction> =
        listOf(row("a", 45_000), row("b", 15_000_000, TransactionType.INCOME))

    private fun report() =
        MonthReport(
            month = MONTH,
            income = 15_000_000,
            expense = 8_450_000,
            net = 6_550_000,
            buckets = listOf(BucketTotal(ReportFilter.ByCategory("food"), 3_200_000)),
            merchants = listOf(MerchantTotal("Shop", 450_000)),
            expenseByCategory = emptyMap(),
            pace = Pace(percent = 12, thisMonth = listOf(1_000_000, 8_450_000), lastMonth = listOf(0, 7_530_000)),
            hasFutureRows = false,
            bucketsSamePeriodLastMonth = mapOf(ReportFilter.ByCategory("food") to 2_350_000L),
            hasRows = true,
        )

    private fun status(
        categoryId: String?,
        limit: Long,
        spent: Long,
        state: BudgetState = BudgetState.WARNING,
    ) = BudgetStatus(
        budget = testBudget("b-$categoryId", MONTH, categoryId, limit),
        spent = spent,
        carry = 100_000,
        available = limit,
        state = state,
        percent = (spent * 100 / limit).toInt(),
    )

    private val dues = MonthDues(MONTH, listOf(DueBill(testPlan(amount = 220_000), listOf(MONTH.atDay(20)))))

    @Test
    fun `no amount shows on overview`() {
        val state =
            OverviewState(
                isLoading = false,
                month = MONTH,
                hasTransactions = true,
                today = TODAY,
                report = report(),
                hero =
                    HeroUi(
                        MONTH,
                        report(),
                        BudgetUi.Loaded(
                            total = status(null, 12_000_000, 8_450_000, BudgetState.NORMAL),
                            attention = listOf(status("food", 3_500_000, 3_200_000)),
                        ),
                        dues,
                    ),
                categoriesById = mapOf("food" to food),
                netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = 850_000, points = listOf(1, 2)),
                recent = rows,
                accounts = accounts,
                bankNames = emptyMap(),
                questions = listOf(PeriodItem(testPlan(amount = 330_000), testPeriod(TODAY), daysLate = 1)),
            )

        assertHidesAmounts { OverviewScreen(state = state, onIntent = {}) }
    }

    private fun analysis(section: AnalysisSection) =
        AnalysisState(
            isLoading = false,
            month = MONTH,
            currentMonth = MONTH,
            today = TODAY,
            report = report(),
            categoriesById = mapOf("food" to food),
            budget = MonthBudget(MONTH, status(null, 12_000_000, 8_450_000)),
            trend = listOf(TrendColumn(MONTH, 15_000_000, 8_450_000, hasRows = true)),
            netWorth = NetWorthCardUi.Shown(total = 12_450_000, change = 850_000),
            section = section,
        )

    @Test
    fun `no amount shows on reports, spending`() =
        assertHidesAmounts { AnalysisScreen(state = analysis(AnalysisSection.SPENDING), onIntent = {}) }

    @Test
    fun `no amount shows on reports, income`() {
        val source = BucketTotal(ReportFilter.IncomeByCategory("food"), 15_000_000)
        val income = IncomeReport(listOf(source), lastMonth = 14_000_000, percent = 7)
        // Two months, or the months block is not drawn.
        val trend =
            listOf(
                TrendColumn(MONTH.minusMonths(1), 14_000_000, 7_530_000, hasRows = true),
                TrendColumn(MONTH, 15_000_000, 8_450_000, hasRows = true),
            )
        val state =
            analysis(AnalysisSection.INCOME).copy(report = report().copy(incomeReport = income), trend = trend)

        assertHidesAmounts { AnalysisScreen(state = state, onIntent = {}) }
    }

    @Test
    fun `no amount shows on reports, cash flow`() =
        assertHidesAmounts { AnalysisScreen(state = analysis(AnalysisSection.CASH_FLOW), onIntent = {}) }

    @Test
    fun `no amount shows on a category page`() {
        val row = ReportRow(rows[0], 45_000)
        val state =
            ReportListState(
                isLoading = false,
                month = MONTH,
                filter = ReportFilter.ByCategory("food"),
                today = TODAY,
                rows = listOf(row),
                days = listOf(row).byDay(ZONE),
                total = 45_000,
                categoriesById = mapOf("food" to food),
                category =
                    CategoryBlocks(
                        months =
                            listOf(
                                MonthAmount(MONTH.minusMonths(1), 1_200_000, hasRows = true),
                                MonthAmount(MONTH, 45_000, hasRows = true),
                            ),
                        parts = listOf(CategoryPart("food", 45_000)),
                        budget = status("food", 3_500_000, 3_200_000),
                    ),
            )

        assertHidesAmounts { ReportListScreen(state = state, onIntent = {}, onBack = {}) }
    }

    private fun list() =
        TransactionListState(
            isLoading = false,
            today = TODAY,
            accounts = accounts,
            days = groupByDay(rows, ZONE, null),
            accountsById = accountsById,
            categoriesById = mapOf("food" to food),
        )

    @Test
    fun `no amount shows on transactions`() =
        assertHidesAmounts { TransactionListScreen(state = list(), onIntent = {}) }

    @Test
    fun `a transaction row still reads its merchant`() {
        isHidden = true
        show { TransactionListScreen(state = list(), onIntent = {}) }

        rule.onNodeWithText("Shop a").assert(hasText(text(R.string.amount_hidden_cd), substring = true))
    }

    private val source = SourceText("Card spend 1,234,000 VND", "You spent 1,234,000 VND at Cafe")

    private fun detail() =
        TransactionDetailState(
            opened = OpenedTransaction(rows[0], listOf(TransactionAction.EDIT), 20_000, rows[1], isPaired = false),
            categoriesById = mapOf("food" to food),
            source = source,
        )

    @Test
    fun `no amount shows on detail`() =
        assertHidesAmounts {
            TransactionDetailScreen(
                state = detail(),
                onIntent = {},
                onDismissComplete = {},
                onOpenMenu = { _, _ -> },
            )
        }

    @Test
    fun `no amount shows on search`() {
        val state =
            SearchState(
                filter = SearchFilter(text = "shop"),
                isLoading = false,
                today = TODAY,
                result = SearchResult(groupByDay(rows, ZONE, null), IncomeExpense(15_000_000, 45_000)),
                accounts = accounts,
                categories = listOf(food),
                tags = emptyList(),
                openableAccountIds = setOf("cash"),
            )

        assertHidesAmounts { SearchScreen(state = state, onIntent = {}, onBack = {}) }
    }

    @Test
    fun `no amount shows on trash`() {
        val items = listOf(TrashItem.DeletedTransaction(rows[0].copy(deletedAt = NOON)))
        val state =
            TrashState(
                today = TODAY,
                isLoading = false,
                trash = Trash(items, startedAt = NOON),
                days = trashDays(items, ZONE),
                accountsById = accountsById,
            )

        assertHidesAmounts { TrashScreen(state = state, onIntent = {}, onBack = {}) }
    }

    private fun inbox() =
        FailedInboxState(
            items =
                listOf(
                    FailedInboxItem(
                        id = "i",
                        logIds = listOf("i"),
                        packageName = "bank",
                        title = "Card spend 1,234,000 VND",
                        content = "You spent 1,234,000 VND at Cafe",
                        postTime = NOON,
                        receivedAt = NOON,
                        reason = FAIL_NO_RULE_MATCHED,
                        parsed = null,
                        isHidden = false,
                        isKeywordHidden = false,
                    ),
                ),
            isLoading = false,
        )

    @Test
    fun `no amount shows on inbox`() = assertHidesAmounts { FailedInboxScreen(state = inbox(), onIntent = {}) }

    @Test
    fun `raw bank text is hidden in the detail and the inbox`() {
        var isInbox by mutableStateOf(false)
        isHidden = true
        show {
            if (isInbox) {
                FailedInboxScreen(state = inbox(), onIntent = {})
            } else {
                TransactionDetailScreen(
                    state = detail(),
                    onIntent = {},
                    onDismissComplete = {},
                    onOpenMenu = { _, _ -> },
                )
            }
        }

        rule.onNodeWithText(source.content, substring = true).assertDoesNotExist()
        rule.onNodeWithText(source.title, substring = true).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.notification_text_hidden), substring = true).assertExists()

        isInbox = true
        settle()

        rule.onNodeWithText(source.title, substring = true).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.notification_text_hidden), substring = true).assertExists()
    }

    @Test
    fun `no amount shows on budget`() {
        val state =
            BudgetUiState(
                month = MONTH,
                currentMonth = MONTH,
                today = TODAY,
                total = status(null, 12_000_000, 8_450_000, BudgetState.NORMAL),
                rows = listOf(BudgetRowUi(status("food", 3_500_000, 3_600_000, BudgetState.OVER), food)),
                isLoading = false,
                dues = dues,
            )

        assertHidesAmounts { BudgetScreen(state = state, onIntent = {}) }
    }

    @Test
    fun `no amount shows on accounts`() {
        val state =
            AccountsSettingsState(
                isLoading = false,
                items = groupAccounts(accounts, emptyMap()),
                nextDue = emptyMap(),
            )

        assertHidesAmounts {
            AccountsSettingsScreen(state = state, onIntent = {}, onOpenMenu = { _, _ -> }, onBack = {})
        }
    }

    @Test
    fun `no amount shows on an account sheet`() {
        val state = AccountActionsState(today = TODAY, accounts = accounts, openedId = "card")

        assertHidesAmounts { AccountActionsScreen(state = state, menu = null, onMenuChange = {}, onIntent = {}) }
    }

    @Test
    fun `no amount shows on recurring`() {
        val plan = testPlan(amount = 1_500_000)
        val state =
            RecurringState(
                isLoading = false,
                overview =
                    RecurringOverview(
                        questions = listOf(PeriodItem(plan, testPeriod(TODAY), daysLate = 1)),
                        upcoming = listOf(PlanItem(plan, MONTH.atDay(20), PlanItemState.WILL_ASK)),
                    ),
            )

        assertHidesAmounts { RecurringScreen(state = state, onIntent = {}, onBack = {}) }
    }

    @Test
    fun `no amount shows on net worth`() {
        val months =
            listOf(
                NetWorthMonth(MONTH.minusMonths(1), 11_600_000, null),
                NetWorthMonth(MONTH, 12_450_000, 850_000),
            )

        assertHidesAmounts {
            NetWorthScreen(state = NetWorthState(isLoading = false, months = months), onIntent = {})
        }
    }

    @Test
    fun `the entry form shows its amount`() {
        val transactions =
            FakeTransactionRepository(
                activeAccounts = setOf("cash"),
                categories = mapOf("food" to CategoryType.EXPENSE),
            )
        transactions.stored["t"] = row("t", 1_234_000)
        val viewModel =
            cashEntryViewModel(
                "t",
                FakeAccountRepository().apply { stored["cash"] = wallet },
                FakeCategoryRepository().apply { stored["food"] = food },
                transactions,
                Clock.fixed(Instant.ofEpochMilli(NOON), ZONE),
            )

        assertStaysReadable { CashEntryRoute(viewModel, onClose = {}) }
    }

    @Test
    fun `the budget form shows its amount`() =
        assertStaysReadable {
            BudgetEditScreen(state = BudgetEditState(isLoading = false, limitText = "12000000"), onIntent = {})
        }

    @Test
    fun `the account form shows its amounts, and so does its merge question`() {
        val state =
            AccountEditState(
                draft = NewAccountDraft.copy(type = AccountType.CREDIT_CARD, creditLimit = 20_000_000),
                dialog = AccountEditDialog.Merge(MergeQuestion(wallet, card, count = 2, droppedStart = 9_012_000)),
            )

        assertStaysReadable { AccountEditScreen(state = state, onIntent = {}, onBack = {}) }
    }

    @Test
    fun `the recurring form shows its amount`() {
        val draft = RecurringEditDraft(TODAY).copy(name = "Rent", amountText = "1234000", accountId = "cash")
        val state = RecurringEditState(today = TODAY, draft = draft, accounts = accounts)

        assertStaysReadable { RecurringEditScreen(state = state, onIntent = {}, onBack = {}) }
    }

    @Test
    fun `the reconcile sheet shows the app balance`() =
        assertStaysReadable { ReconcileSheet(account = wallet, onSubmit = {}, onDismiss = {}) }

    @Test
    fun `the merge target sheet shows the balances`() =
        assertStaysReadable {
            MergeTargetSheet(picker = AccountQuestion.MergeTarget("cash", listOf(card)), onIntent = {})
        }

    @Test
    fun `the period answer sheet shows the amounts`() {
        val sheet =
            AnswerSheetState(
                plan = testPlan(amount = 1_500_000),
                period = testPeriod(TODAY),
                today = TODAY,
                candidates = listOf(DatedCandidate(PeriodCandidate(rows[0], CandidateAction.LINK), TODAY)),
                accounts = accountsById,
                isRecordable = true,
            )

        assertStaysReadable { PeriodAnswerSheet(state = sheet, onIntent = {}) }
    }
}
