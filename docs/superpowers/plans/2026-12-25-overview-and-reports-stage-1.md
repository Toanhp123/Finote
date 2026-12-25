# Overview and Reports, Stage 1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Overview says what can still be spent today and what needs action; a new Reports tab holds the analysis; ordinary spending is no longer red; one tap hides every amount.

**Architecture:** Five branches, each squashed into `dev` before the next starts. A new feature `ui/analysis` takes the month switcher and the analysis blocks from `ui/overview`. One pure domain function sums the bills still due, read through one use case by both Overview and the Budget tab. Color and masking change in `MoneyText.kt`, the one place that draws money.

**Tech Stack:** Kotlin, coroutines, Hilt, Compose Material 3, Navigation3, Room (no schema change), JUnit4 + Robolectric, Turbine, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-25-overview-and-reports-design.md`. Read the sections a task names before it: the spec holds the rules, this plan holds names, order and tests. Stage 2 (section 9) is not in this plan.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`, `S/` = `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/`.

## Global Constraints

- No schema change and no new dependency. If one seems needed, stop and ask.
- Money is `Long` VND with exact math (`Math.addExact`, `subtractExact`); a percent goes through `BigDecimal`, as `share()` does.
- No amount, plan name, merchant or account number in a `toString()`, a log or a crash report. Every new type that holds one overrides `toString()`.
- Limits: 400 lines a file, 80 a composable (`*Screen` 120), 60 a function, 6 parameters (composables exempt; else `@Suppress("LongParameterList") // why: ...`). `NavBackStack.kt` is at the detekt function limit: add no function there.
- A file in `component/` has one non-private composable, named like the file. A file in `logic/` has no Compose. `ui.common` imports no feature.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN`. The plan gives vi and en; `coder` writes ja and zh in the wording of the strings beside them. Delete a string nothing uses, in all four.
- Fake data in tests. Run only the affected classes while working; end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill.
- A moved test keeps its cases. If a case no longer applies, the report names it and says why.
- `coder` never commits. The controller commits each finished task, a risky one after its review. No AI attribution in a commit. Squash into `dev` needs the user's yes each time.
- Skills: every task `ponytail:ponytail`; every UI task `compose-state-and-effects` and `ui-ux-pro-max:ui-ux-pro-max` with its `references/pro-rules.md` checklist; ViewModel and use case tasks `kotlin-concurrency-and-flow`, `testing-coroutines-with-runtest`, `testing-flows-with-turbine`; Compose tests `using-robolectric-correctly`.
- Risky tasks, reviewed one by one (`reviewer`, mode `task`): **A2** (cross-month state), **A3** (removes working code), **B1** (money math), **B3** (data flow of the hero), **E1** and **E2** (big UI rule). The branch review covers the rest.

## Review Focus

1. **The day or month changes while the app is open:** Overview moves to the new month, figures recompute, and Reports stays on the month the user picked. A3 and B3, `a new month moves Overview`; A2, `a new month leaves the picked month`.
2. **A bill is paid early, late last month, or twice in the ledger:** each payment clears one due date only. B1.
3. **The bills cannot be read, or answer last:** no "Còn tiêu được" and no per-day amount appears first and then drops. B2 and B3.
4. **An entry sheet is opened while amounts are hidden:** the typed amount is readable, although sheets are drawn at the window root. E2, `a sheet in the modal host stays readable`.
5. **Cold start while hidden:** the first frame already shows the mask. E1, `the first read is the stored choice`.

---

# Branch A: `feature/analysis-tab` (spec 7)

### Task A0: Branch (controller)

- [ ] `git status --short` lists only the spec and this plan. Anything else: stop and ask.
- [ ] `git switch -c feature/analysis-tab dev`; stage both files by name; commit `docs: add overview and reports design and plan`.

### Task A1: A fifth tab that fits

**Files:**
- Create: `B/ui/analysis/AnalysisScreen.kt` (title only for now), `B/ui/navigation/AnalysisEntry.kt`, `app/src/main/res/drawable/ic_bar_chart.xml` (Material Symbols `bar_chart`, in the format of `ic_pie_chart.xml`)
- Modify: `B/ui/navigation/NavKeys.kt`, `NavBackStack.kt` (`TopLevelTabs` only), `FinoteNavHost.kt` (icon, label, entry), `B/ui/common/component/layout/FinoteNavBar.kt` (`previewNavItems`), `T/architecture/DesignSystemKonsistTest.kt`, `docs/design-system.md` rule 8 and the tab roots line, four `strings.xml`
- Test: `T/ui/navigation/TopLevelTabTest.kt`, `T/ui/common/component/layout/FinoteNavBarTest.kt`, `S/ui/common/component/FrameScreenshots.kt`

**Interfaces (produces):** `@Serializable data object Analysis : NavKey`; `TopLevelTabs = listOf(Overview, Transactions, Analysis, Budget, Settings)`; `internal fun EntryProviderScope<NavKey>.analysisEntry(...)`; `R.string.tab_analysis` = "Báo cáo" / "Reports" / "レポート" / "报表".

- [ ] **Step 1: Tests.** `TopLevelTabTest`: the tab order is the list above; `picking reports replaces the tab on top` (`[Overview, Analysis]`); `back from reports returns to overview`. `FinoteNavBarTest`: `five tabs at font 2 on 360dp each show their whole label` (no visual overflow in `TextLayoutResult`), once per locale.
- [ ] **Step 2:** Run both. Expected: does not compile.
- [ ] **Step 3:** Implement. If a label does not fit, shorten that locale's word (spec 10.2) and say so in the report. Do not drop labels and do not change `LabelFit.kt`.
- [ ] **Step 4:** Run both classes, `DesignSystemKonsistTest`, then `testDebugUnitTest`. The controller renders the five-tab bar at font 2 in the four locales and looks at it before A2 starts.
- [ ] **Step 5:** Commit `feat(ui): add the reports tab`.

### Task A2: Reports state (risky)

**Files:**
- Create: `B/ui/analysis/AnalysisContract.kt`, `AnalysisViewModel.kt`, `B/ui/analysis/logic/SpendingSummary.kt`, `CashFlowNote.kt`, `B/ui/common/format/SpentChange.kt`, `B/ui/common/format/NetWorthCardUi.kt`
- Modify: `B/ui/overview/OverviewContract.kt`, `OverviewViewModel.kt` (use the moved `NetWorthCardUi`)
- Test: `T/ui/analysis/AnalysisViewModelTestBase.kt`, `AnalysisViewModelTest.kt`, `AnalysisViewModelLoadFailureTest.kt`, `T/ui/analysis/logic/SpendingSummaryTest.kt`, `CashFlowNoteTest.kt`, `T/ui/common/format/SpentChangeTest.kt`

**Interfaces (produces):**

```kotlin
enum class AnalysisSection { SPENDING, CASH_FLOW }

data class AnalysisState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val month: YearMonth,
    val currentMonth: YearMonth,
    val today: LocalDate,
    val section: AnalysisSection = AnalysisSection.SPENDING,
    val report: MonthReport? = null,
    val categoriesById: Map<String, Category> = emptyMap(),
    val budget: MonthBudget? = null,
    val trend: List<TrendColumn> = emptyList(),
    val selectedMonth: YearMonth? = null,
    val isBucketListExpanded: Boolean = false,
    val isMerchantListExpanded: Boolean = false,
    val netWorth: NetWorthCardUi = NetWorthCardUi.Loading,
)
/** The total budget of [month]; the pace chart uses it only when the report is of the same month. */
data class MonthBudget(val month: YearMonth, val total: BudgetStatus?)

// AnalysisIntent: Resumed, PreviousMonth, NextMonth, SectionSelected(section), ToggleBuckets, ToggleMerchants,
//   ColumnSelected(month), BucketClicked(filter), MerchantClicked(name), NetWorthClicked, RetryClicked
// AnalysisEffect: OpenReport(month, filter), OpenNetWorth, LoadFailed

// logic/SpendingSummary.kt
data class BucketRise(val filter: ReportFilter, val amount: Long)
fun biggestRise(report: MonthReport): BucketRise?
fun averagePerDay(pace: Pace): Long?

// logic/CashFlowNote.kt
sealed interface CashFlowNote { data class Kept(val percent: Int); data class Overspent(val by: Long) }
fun cashFlowNoteOf(report: MonthReport): CashFlowNote?

// ui/common/format/SpentChange.kt: the change against the same period, null without a last month or with future rows
data class SpentChange(val amount: Long, val percent: Int?)
fun spentChangeOf(report: MonthReport): SpentChange?

// ui/common/format/NetWorthCardUi.kt: the type as it is today, and the ViewModel's private cardOf made public
fun netWorthCardOf(series: List<NetWorthMonth>, hasTransactions: Boolean): NetWorthCardUi
```

Decisions:
- `AnalysisViewModel` starts as a copy of `OverviewViewModel` without hero, recent and accounts: same `LoadRetry`, same-key rule, silent trend, budget and net worth. Month and section live in `SavedStateHandle` (`"month"`, `"section"`).
- The budget never holds the report back. `PaceCard` gets `budget?.takeIf { it.month == report.month }?.total?.available`.
- A month move resets both folds and the selected column, and keeps the section.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// SpendingSummaryTest
fun `the biggest rise is the largest positive change, the first on a tie`()
fun `no rise without a baseline, with only falls, or with future rows`()
fun `the average floors spending over the days covered`()        // 1_000_000 over 15 days -> 66_666
fun `no average when spending is zero or negative, or no day is covered`()

// CashFlowNoteTest
fun `the kept share floors`()                                    // income 3_000_000, expense 1_000_000 -> Kept(66)
fun `net zero keeps 0 percent`()
fun `spending above income says by how much, also with no income`()
fun `no note without income, or when refunds pass spending`()
fun `a large net does not overflow`()                            // Long.MAX_VALUE / 2

// SpentChangeTest
fun `change is this period minus last`()
fun `no change without last month or with future rows`()

// AnalysisViewModelTest (the matching Overview cases, plus)
fun `section and month survive process death`()
fun `a month move keeps the section and resets folds and the column`()
fun `a new month leaves the picked month`()                      // on October, the clock passes into December: month October, currentMonth December
fun `the budget of another month is not used for this report`()
fun `a budget error is silent and leaves total null`()
fun `state, intent and effect strings carry no amount or merchant name`()
```

`AnalysisViewModelLoadFailureTest` takes the cases of `OverviewViewModelLoadFailureTest` that move months or reload.

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the new classes and the Overview ViewModel classes, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): load the reports of a month`.

### Task A3: The blocks move; Overview is always this month (risky)

**Files:**
- Move to `B/ui/analysis/component/`: `BucketList.kt`, `PaceCard.kt`, `TrendBlock.kt`, `MerchantList.kt`, `FoldingSection.kt`; to `B/ui/analysis/logic/`: `BudgetPace.kt`, `OverviewMoney.kt` (as `AnalysisMoney.kt`); to `B/ui/common/component/finance/`: `NetWorthFooter.kt`. Their tests move with them.
- Modify: `AnalysisScreen.kt`, `AnalysisEntry.kt`, `OverviewEntries.kt`, `B/ui/overview/` (`OverviewScreen.kt`, `OverviewContract.kt`, `OverviewViewModel.kt`, `component/OverviewHero.kt`, `component/HeroSkeleton.kt`, `logic/OverviewHeroRules.kt`)
- Test: `T/ui/analysis/AnalysisScreenTest.kt`, all Overview screen and ViewModel tests, `S/ui/overview/OverviewScreenshots.kt`

**Decisions:**
- `BucketList` and `MerchantList` take `(AnalysisIntent) -> Unit`. `PaceCard` takes its change from `SpentChange`.
- Reports in this task: the pinned `MonthSwitcher`, `FinoteSegmented` as the first list item, then by section the moved blocks (Spending: buckets, pace, merchants; Cash flow: trend, net worth). Lists use `overview_*` strings under their old names: do not rename them.
- Navigation from Reports: the same guarded pushes Overview has for `ReportList` and `NetWorth`.
- Overview loses `SavedStateHandle`, `PreviousMonth`, `NextMonth`, `ToggleBuckets`, `ToggleMerchants`, `ColumnSelected`, `MerchantClicked`, the trend and its fields, and `currentMonth`. `month` is the month of `CurrentDay`. The hero loses its past-month branches and the dimming. Attention, recent, income, net and the net worth footer stay as they are in this branch.
- A new month acts as `moveTo` does today. The day collector owns a private `MutableStateFlow<LocalDate>`, the key of the report, the budget and (from B3) the bills; checks such as `shown.month != ...` compare with it. Inside `retry.restartAfter` the collector sets the state first (`month`, `today`, `isLoading = true`, `hasError = false`, `report = null`, `hero = null`) and the key last. The other order can hang: a report that lands before the state would be covered by the loading, and nothing would clear it. A new day in the same month only updates `today`, then the key.
- `isHeroStale` goes. With no report `contentOf` gives `Loading` by itself, so no block needs a month guard and the old month's figures are never divided by the new month's days.
- `pairedHero` and `HeroUi.month` stay: the report and the budget still answer apart. `budgetForBlocks` loses its month check.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// AnalysisScreenTest
fun `spending opens first with groups, pace and merchants in that order`()
fun `cash flow shows the trend and net worth`()
fun `the month switcher stays while loading and on an error`()
fun `a month without rows keeps the switcher and the sections, with the empty text`()
fun `an empty month still shows the trend and net worth in cash flow`()
fun `error shows Retry and sends RetryClicked`()
fun `a budget failure leaves the pace card without its budget line`()

// OverviewViewModelTest / OverviewScreenTest
fun `a new month moves Overview`()          // the clock passes into December: month, report, budget and hero are December's
fun `a failed read of the new month shows the error, not last month`()
fun `a new month loads after the old one ended on an error`()
fun `the old hero is not drawn on the new month's first day`()
fun `there is no month switcher`()
```

Overview tests about other months are deleted only when A2 or `AnalysisScreenTest` holds the same case.

- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. New strings `analysis_section_spending` "Chi tiêu" / "Spending", `analysis_section_cash_flow` "Dòng tiền" / "Cash flow", `analysis_empty` "Tháng này chưa có giao dịch." / "No transactions this month."
- [ ] **Step 4:** Run the affected classes, then `testDebugUnitTest`, then compile the screenshot sources. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `refactor(ui): move the analysis blocks to the reports tab`.

### Task A4: Summary cards

**Files:**
- Create: `B/ui/analysis/component/SpendingSummaryCard.kt`, `CashFlowSummaryCard.kt`, `B/ui/common/component/finance/SpentChangeChip.kt`, `B/ui/common/format/BucketLook.kt` (`BucketLook` and `bucketLook`, taken out of `BucketList.kt`, so the rise reads the same name and icon; a `component/` file may hold only a composable named like it)
- Modify: `AnalysisScreen.kt`, `PaceCard.kt` (uses `SpentChangeChip`), four `strings.xml`
- Test: `T/ui/analysis/component/SpendingSummaryCardTest.kt`, `CashFlowSummaryCardTest.kt`

**Interfaces (produces):** `@Composable fun SpentChangeChip(change: SpentChange, modifier: Modifier = Modifier)`: more spending `Bad`, less `Good`, none `Neutral`.

Strings: `analysis_biggest_rise` "Tăng nhiều nhất" / "Biggest rise"; `analysis_average` "Trung bình mỗi ngày" / "Average per day"; `analysis_net_so_far` "Ròng đến nay" / "Net so far"; `analysis_kept` "Giữ lại %1$d%% số tiền thu được" / "Kept %1$d%% of income"; `analysis_overspent` "Chi nhiều hơn thu %1$s" / "Spent %1$s more than earned". Income, spending and "Ròng" (`balance_net`) reuse existing strings.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// SpendingSummaryCardTest
fun `shows spent, its change, the biggest rise and the average`()
fun `the rise opens its group`()                 // BucketClicked(filter)
fun `the rise and the average are hidden when there is none`()
fun `refunds above spending read in their own words`()

// CashFlowSummaryCardTest
fun `the current month says so far, a past month and a month with future rows do not`()
fun `kept share, overspent and no line`()        // one state each
fun `net keeps its minus sign`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement: the card is the first block of its section.
- [ ] **Step 4:** Run the two classes, `PaceCardTest`, `AnalysisScreenTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): sum up a month at the top of the reports`.

### Task A5: Close the branch (controller)

- [ ] `S/ui/analysis/AnalysisScreenshots.kt`: both sections, an empty month, an error, light, dark, font 2. Update the Overview screenshots. Render once, look at every image, send fixes to `coder`.
- [ ] `docs/design-system.md` (rule 8, tab roots, reload table, moved components), `docs/roadmap.md` (section 5: a row for each of the five branches, this one done; step 28 says that hiding amounts moves to branch E; section 1). Commit `docs: record the reports tab`.
- [ ] Branch review, `qualityGate`, then ask the user for the squash.

---

# Branch B: `feature/free-to-spend` (spec 5 and 6.1)

Start with `git switch -c feature/free-to-spend dev` after A is in `dev`. The same holds for C, D and E.

### Task B1: Bills still due (risky)

**Files:**
- Create: `B/domain/recurring/model/MonthDues.kt`, `RecurringMonth.kt`, `B/domain/recurring/service/MonthDuesRules.kt`, `RecurringQuestions.kt`, `B/domain/recurring/usecase/ObserveRecurringMonthUseCase.kt`
- Modify: `B/domain/recurring/usecase/ObserveRecurringUseCase.kt` (uses `recurringQuestions`)
- Test: `T/domain/recurring/service/MonthDuesTest.kt`, `T/domain/recurring/usecase/ObserveRecurringMonthUseCaseTest.kt`

**Interfaces (produces):**

```kotlin
/** One plan with unpaid [dates] this month, in order. */
data class DueBill(val plan: RecurringPlan, val dates: List<LocalDate>) { val amount: Long } // exact: plan.amount × dates
/** The bills still due in [month]. [count] is plans, not dates. */
data class MonthDues(val month: YearMonth, val bills: List<DueBill>) { val total: Long; val count: Int }
data class RecurringMonth(val questions: List<PeriodItem>, val dues: MonthDues)

fun monthDues(
    plans: List<RecurringPlan>,
    periods: List<RecurringPeriod>,   // every status: a paid or skipped one takes its date
    rows: List<Transaction>,
    accounts: Map<String, Account>,
    today: LocalDate,
    zone: ZoneId,
): MonthDues

/** The open periods that need an answer on [today], by due date then name. Moved out of ObserveRecurringUseCase. */
fun recurringQuestions(plans: List<RecurringPlan>, open: List<RecurringPeriod>, accounts: Map<String, Account>, today: LocalDate): List<PeriodItem>

class ObserveRecurringMonthUseCase { operator fun invoke(today: LocalDate): Flow<RecurringMonth> }
```

Algorithm of `monthDues` (spec 5.1):
1. Plans: active, `EXPENSE`, `isUsable(accounts)`.
2. Dates of a plan: open periods in the month; open periods before the month with `questionDate(...)` after `today` (null does not count); `dueDatesBetween(maxOf(nextDueDate, first), last)` without the dates that have any period. Distinct.
3. Window of date `d`, with `next = plan.firstDueFrom(d.plusDays(1))`: from `d − min(31, days(d, next) / 2)` to `next − 1`, by the row's local date in `zone`.
4. All (date, plan) pairs in the order due date, `plan.createdAt`, `plan.id`. Each takes the earliest free row (then `createdAt`, `id`) that is live, not linked by any period, has `plan.hasSameRoute(row)` and `row.amount == plan.amount`, lies in the window and is not in `rejectedTransactionIds` of that date's period. A taken row is not free for another pair, also of another plan. A pair with a row is not due.
5. Bills in the order of their first date, then name.

The use case reads rows with `observeTransactionsBetween(start of (first of month − 34 days), Long.MAX_VALUE)`. An asked period starts at most `matchWindow + 1` = 4 days after its due date, so the earliest counted date is 3 days before the month, and its window 31 days earlier. No upper bound: a payment entered with a future date must be seen.

- [ ] **Step 1: Write the failing tests** (`testPlan`, `testPeriod`, `testRow`; today is 2026-11-15 unless said):

| Test | Expected |
|---|---|
| the mock: open late period 3.000.000 of 13/11, plans 220.000 on 18/11 and 260.000 on 20/11 | total 3.480.000, count 3 |
| weekly plan, next 16/11 | 16, 23, 30/11: one bill, three dates |
| due today; due on 30/11 | both count |
| a date with an open period and also in the schedule | once |
| a date with a PAID or a SKIPPED period, `nextDueDate` before it | not counted |
| `nextDueDate` 10/09, no period | only November dates |
| income, transfer, paused, ignored, archived and deleted account | none |
| due 01/12 | not counted |
| bank account, open period of 30/11, today 02/12, then 04/12 | counted, then not |
| cash account that writes by itself, open period of 30/11, today 01/12 | not counted |
| due 20/11, unlinked row of the same amount on 10/11 | cleared |
| due 05/12 on 01/12, row of 28/11 | cleared |
| open period of 30/11 on a bank account, today 02/12, row of 20/11 | cleared |
| plan created 10/11, first due 28/11, row of 02/11 | counted |
| row dated 25/11 for a bill of 20/11 | cleared |
| weekly plan, next 16/11, one row of 21/11 | 16/11 cleared; 23 and 30/11 left |
| two plans of one account and amount, one row | one bill left |
| row linked to another period, rejected, deleted, or 1 VND off | counted |
| monthly due 20/11: row of 05/11, row of 04/11 | cleared, counted |
| daily plan, one row of today | only today cleared |
| weekly plan, next 16/11, rows of 14 and 21/11 | only 30/11 left |
| yearly plan, bank account, open period of 28/11, today 01/12: row of 28/10, row of 27/10 | cleared, counted |
| amounts near `Long.MAX_VALUE` | throws `ArithmeticException`, never wraps |

`ObserveRecurringMonthUseCaseTest`: `questions equal those of the recurring page`; `a yearly bill of 28/11 paid on 28/10 is cleared on 01/12`; `a new row clears its bill while observed`; `strings carry no name or amount`.

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run both classes and `ObserveRecurringUseCaseTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat: sum the bills still due this month`.

### Task B2: The figures, and the Budget tab's line

**Files:**
- Modify: `B/ui/common/format/BudgetWording.kt`, `DateFormat.kt`, `B/ui/common/component/finance/BudgetCardBody.kt`, `BudgetPerDayLine.kt`, `B/ui/budget/BudgetContract.kt`, `BudgetViewModel.kt`, `BudgetScreen.kt`, `component/BudgetTotalCard.kt`, `B/ui/overview/component/OverviewHero.kt` (passes null dues until B3), four `strings.xml`
- Test: `T/ui/overview/OverviewHeroScreenTest.kt` (`budget in the current month says what is left, per day, and what is spent` drops its per-day assertion until B3), `S/ui/common/component/DisplayScreenshots.kt` (calls `BudgetCardBody`), `T/ui/common/format/BudgetWordingTest.kt` (its `perDayOf` cases take the new signature), `T/ui/budget/BudgetViewModelTest.kt`, `T/ui/budget/component/BudgetTotalCardTest.kt`

**Interfaces (produces):**

```kotlin
/** What is left after the bills; null while the dues are unknown or nothing is available. */
fun freeOf(status: BudgetStatus, dues: MonthDues?): Long?
/** [freeOf] over the days left including [today]; null when it is not above zero. */
fun perDayOf(status: BudgetStatus, dues: MonthDues?, today: LocalDate): Long?

enum class SpendCase { UNKNOWN, NOTHING_AVAILABLE, OVER, BILLS_OVER, FREE }
data class SpendHeadline(val case: SpendCase, val amount: Long, val isAlert: Boolean)
/** The table of spec 5.2, first match wins. */
fun spendHeadlineOf(status: BudgetStatus, dues: MonthDues?): SpendHeadline

/** The month as a word: "tháng 11" in Vietnamese, the locale's full name elsewhere. */
fun formatMonthName(month: YearMonth, locale: Locale): String

// BudgetState gains: val dues: MonthDues? = null
```

Strings: `budget_per_day_after_bills` "Khoảng %1$s mỗi ngày, sau %2$s sắp đến hạn" / "About %1$s per day, after %2$s in upcoming bills"; `budget_bills_take_all` "%1$s sắp đến hạn, không còn dư để chi thêm" / "%1$s in upcoming bills, nothing left to spend".

Decisions: the ViewModel collects `ObserveRecurringMonthUseCase` in its own launch per `CurrentDay` inside `retry.collectRuns`; a storage error sets `dues = null` and sends nothing. The dues are used only when `dues.month` is the month shown. The ViewModel gets a `shortcut:` note: its bills read the transactions again, merge with N8. `BudgetCardBody` takes `dues: MonthDues?` and picks the line of spec 5.3.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// BudgetWordingTest: available, spent, dues -> case, amount, alert, per day on 15/11
//  12_000_000, 8_450_000, 3_480_000 -> FREE, 70_000, false, 4_375
//  the same, dues null              -> UNKNOWN, 3_550_000, false, null
//  the same, dues 0                 -> FREE, 3_550_000, false, 221_875
//  12_000_000, 8_450_000, 4_000_000 -> BILLS_OVER, -450_000, true, null
//  12_000_000, 12_000_000, 500_000  -> BILLS_OVER, -500_000, true, null
//  12_000_000, 12_000_000, 0        -> FREE, 0, true, null
//  12_000_000, 12_500_000, 500_000  -> OVER, -500_000, true, null
//  0, -200_000, 0                   -> NOTHING_AVAILABLE, 0, true, null
fun `month names`()   // vi "tháng 11", en "November"

// BudgetTotalCardTest
fun `bills due are named after the per day amount`()
fun `bills that take everything say so`()
fun `no line until the bills are known`()
fun `no line in another month`()

// BudgetViewModelTest
fun `the bills reach the state`()
fun `a bills error is silent and the list stays`()
fun `a new day reads the bills again`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the three classes and the Overview screen classes, then `testDebugUnitTest`, then compile the screenshot sources. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): count upcoming bills in the daily budget`.

### Task B3: The hero (risky)

**Files:**
- Create: `B/ui/overview/component/DuesSheet.kt`, `B/ui/common/component/finance/BudgetCarryLine.kt` (taken out of `BudgetSmallPrint.kt`)
- Modify: `B/ui/overview/` (`OverviewContract.kt`, `OverviewViewModel.kt`, `OverviewScreen.kt`, `component/OverviewHero.kt`), `B/ui/common/component/finance/BalanceHeroCard.kt`, `B/ui/common/component/display/FinoteProgressBar.kt`, `B/ui/navigation/OverviewEntries.kt`, four `strings.xml`
- Callers of the changed hero card: `T/ui/common/component/finance/BalanceHeroCardTest.kt`, `T/ui/common/theme/MonthSlideTest.kt`, `S/ui/common/component/DisplayScreenshots.kt`, `FrameScreenshots.kt`. The month slide cases of the two tests move to a test of `MonthSlideContent`, which `BudgetTotalCard` still uses.
- Test: `T/ui/overview/OverviewViewModelHeroTest.kt`, `OverviewViewModelTestBase.kt`, `OverviewHeroScreenTest.kt`, `T/ui/overview/component/DuesSheetTest.kt`

**Interfaces (produces):**

```kotlin
data class HeroUi(val month: YearMonth, val report: MonthReport, val budget: BudgetUi, val dues: MonthDues?) // null: the read failed
// OverviewState gains: questions: List<PeriodItem> = emptyList(), isDuesOpen: Boolean = false
// OverviewIntent gains DuesClicked, DuesDismissed, RecurringClicked; OverviewEffect gains OpenRecurring
@Composable fun BalanceHeroCard(label: String, amount: Long, modifier: Modifier, amountColor: Color, footer: (@Composable () -> Unit)?, body: (@Composable () -> Unit)?)
@Composable fun FinoteProgressBar(fraction: Float, tone: ProgressTone, modifier: Modifier, marker: Float? = null, reserved: Float = 0f)
@Composable fun DuesSheet(dues: MonthDues?, isVisible: Boolean, today: LocalDate, onRecurring: () -> Unit, onDismiss: () -> Unit)
```

Strings: `overview_can_spend_until` "Còn tiêu được đến hết %1$s" / "Left to spend through %1$s"; `overview_bills_over` "Dự kiến vượt ngân sách" / "Heading over budget"; `overview_over` "Đã vượt ngân sách" / "Over budget"; `overview_per_day_days_left` plural on days "Khoảng %2$s mỗi ngày, còn %1$d ngày" / "About %2$s per day, %1$d days left"; `overview_dues` plural "%1$d khoản sắp đến hạn" / "%1$d upcoming bills"; `overview_budget_month` "Ngân sách tháng" / "Monthly budget"; `overview_dues_title` "Sắp đến hạn trong tháng" / "Due this month"; `overview_dues_times` plural "%1$d kỳ" / "%1$d payments"; `overview_dues_late` "quá hạn" / "late", drawn as a `caption` in `colors.expense` under the amount in the row's `trailing` slot (`FinoteListRow` has no subtitle color; `BucketList` stacks a line there too); `overview_dues_total` "Tổng" / "Total"; `overview_open_recurring` "Mở khoản định kỳ" / "Open recurring". `overview_spent_in` "Đã chi trong %1$s" / "Spent in %1$s" is the label of the no-budget hero (`overview_spent` stays for Reports).

Decisions:
- The ViewModel keeps a `duesAnswer` beside `budgetAnswer`: null = not answered; else month and `MonthDues?`. `pairedHero` waits for report, budget and dues of one month. Any bills error sets the bills to null and `questions` to empty, also after a good answer: kept bills would be subtracted from a `remaining` that goes on moving. The Budget tab does the same.
- `reserved` draws from the end of `fraction`, in `scheme.onSurfaceVariant` (the warning color is already a tone), clamped to `1 − fraction`. It is `dues.total / available` through `BigDecimal`, and 0 without a division when `available <= 0` (a rolling budget can carry out all of its limit). The bar still has no semantics; the lines under it say the figures, with swatches in the two colors.
- The sheet stays drawn from the live hero: when a bill is paid while it is open, its row leaves. When the bills reach zero or are lost, the ViewModel sets `isDuesOpen = false`, so the sheet cannot come back by itself.
- `RecurringClicked` closes the sheet, then opens `openPage(backStack, RecurringSettings)`.
- The net worth footer stays in the hero in this branch.
- The `shortcut:` note about N8 in `OverviewViewModel` counts the flows as they are now: the trend left, the bills came.
- Delete `overview_can_spend`, and `balance_income` when nothing else uses it.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// OverviewViewModelHeroTest
fun `the hero waits for the report, the budget and the bills`()
fun `bills that cannot be read give a hero without them`()
fun `a bills error after an answer falls back to what is left and clears the questions`()
fun `a new month moves Overview`()               // extended: the bills too
fun `paying a bill leaves the free amount the same`()   // report +X, bills -X
fun `skipping a bill raises the free amount`()
fun `the sheet closes with the last bill and stays closed when a new one appears`()

// OverviewHeroScreenTest: one test per row of the 5.2 table (label, figure), plus
fun `the mock figures`()                         // "Còn tiêu được đến hết tháng 11", 70.000, 4.375, còn 16 ngày, 3 khoản
fun `the bills line is hidden with none and opens the sheet`()
fun `nothing available with a bill due draws, and says what is left`() // limit 2_000_000, carry -2_000_000, one bill
fun `a rolling budget keeps its carry line`()
fun `no budget shows spent, the change, the bills and the action`()
fun `income and net are not on Overview`()

// DuesSheetTest
fun `rows add up to the total`()
fun `one date shows it, several show a count, a late one says so`()
fun `the link opens the recurring page`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement. `HeroSkeleton` must stay as tall as the card it stands for.
- [ ] **Step 4:** Run the Overview classes, then `testDebugUnitTest`, then compile the screenshot sources. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): show what is free to spend after upcoming bills`.

### Task B4: Close the branch (controller)

- [ ] Screenshots: hero with a budget, bills over, over, used up, no budget, bills unreadable; the sheet; the Budget tab's card. Light, dark, font 2. Render once and look.
- [ ] `docs/design-system.md` (`BalanceHeroCard` and its fixed-label rule, `FinoteProgressBar`), roadmap row. Commit `docs: record free to spend`. Branch review, `qualityGate`, ask for the squash.

---

# Branch C: `feature/overview-today` (spec 6.2–6.5)

### Task C1: Cần chú ý

**Files:** Modify `B/ui/overview/logic/AttentionRow.kt`, `component/AttentionBlock.kt`, `OverviewScreen.kt`, `OverviewContract.kt` and `OverviewViewModel.kt` (`BudgetLinkClicked` and `OpenBudgetTab` go), `OverviewEntries.kt`, four `strings.xml`. Test: `AttentionRowTest.kt`, `AttentionBlockTest.kt`, `OverviewAttentionScreenTest.kt`.

**Interfaces (produces):**

```kotlin
// AttentionRow gains: data object CaptureOff; data class Recurring(val questions: List<PeriodItem>) // toString: the count
fun isCaptureOff(isListenerOff: Boolean, accounts: List<Account>?): Boolean // a usable account with a bank app
fun attentionRows(isCaptureOff: Boolean, questions: List<PeriodItem>, attention: List<BudgetStatus>, uncategorizedCount: Int, categoriesById: Map<String, Category>): List<AttentionRow>
```

Strings: `overview_capture_off` "Chưa bật bắt thông báo" / "Notification capture is off"; `overview_capture_off_hint` "Giao dịch ngân hàng không được ghi tự động" / "Bank transactions are not recorded"; `overview_questions` plural "%1$d khoản định kỳ cần xác nhận" / "%1$d recurring bills to confirm". One question reuses `recurring_days_late` ("Quá hạn %1$d ngày", a `caption` in `colors.expense` under the amount in `trailing`, as in `DuesSheet`) and `recurring_due_today`.

In the empty state the block shows only its recurring row **[C]**: the "Bật bắt thông báo" button there already says the other.

- [ ] **Step 1: Tests.** `AttentionRowTest`: each row alone; all four kinds with three budgets → `[CaptureOff, Recurring, Budget, Uncategorized]`; four budgets alone → four rows; none → empty; `isCaptureOff` for no accounts, only cash, an ignored bank, a usable bank, null accounts. `AttentionBlockTest`: one question shows name, amount and days late; 0 days says today; several show the count; no header action. `OverviewAttentionScreenTest`: capture opens setup, a question sends `RecurringClicked`; a late bill shows in the empty state.
- [ ] **Step 2:** Run them (fail). **Step 3:** Implement. **Step 4:** Run them, then `testDebugUnitTest` (PASS).
- [ ] **Step 5:** Commit `feat(ui): list late bills and lost capture under attention`.

### Task C2: Accounts on Overview

**Files:**
- Create: `B/ui/overview/logic/AccountTiles.kt`, `B/ui/overview/component/AccountsBlock.kt`, `AccountTileCard.kt`, `NetWorthRow.kt`
- Move: `NetWorthFooter.kt` from `B/ui/common/component/finance/` to `B/ui/analysis/component/`: only Reports draws it now, and its test moves with it
- Modify: `OverviewContract.kt`, `OverviewViewModel.kt` (`ObserveBankAppsUseCase`, combined with the accounts), `OverviewScreen.kt`, `OverviewHero.kt` (footer goes), `BalanceHeroCard.kt` (footer parameter goes if unused), `OverviewEntries.kt`, `FinoteNavHost.kt` (hands `requestedAccount` over), `B/ui/common/theme/FinoteSizes.kt` (`accountTile` 160dp). No new string: `settings_accounts_title`, `accounts_group_count`, `accounts_due_date`, `net_worth_title` and the "Xem tất cả" of the recent block exist
- Test: `T/ui/overview/logic/AccountTilesTest.kt`, `T/ui/overview/component/AccountsBlockTest.kt`, `OverviewScreenTest.kt`, `OverviewViewModelTest.kt`

**Interfaces (produces):**

```kotlin
sealed interface AccountTile {
    data class Single(val account: Account, val dueDate: LocalDate?) : AccountTile   // toString: the id
    data class Bank(val packageName: String, val bankName: String, val count: Int, val total: Long) : AccountTile
}
/** Usable accounts in sortOrder; a credit card never joins its bank's tile. Uses groupAccounts and nextDueDates. */
fun accountTiles(accounts: List<Account>, bankNames: Map<String, String>, today: LocalDate): List<AccountTile>
// OverviewState gains bankNames: Map<String, String>; OverviewIntent gains AccountClicked(id), AccountsClicked
// OverviewEffect gains OpenAccount(id) -> openAccountTransactions(...), OpenAccounts -> openPage(backStack, AccountsSettings)
```

Decisions: tile width is `sizes.accountTile × fontScale`, at most the screen less both side margins. The row is a `LazyRow` whose content padding is `lg`, so cards scroll past the edge. One tile is as tall as the tallest: every tile keeps a second line. A failed bank-name read falls back to an empty map; the package name then shows, as on the accounts page. Order on the page: hero, attention, recent, accounts, net worth row.

- [ ] **Step 1: Tests.** `AccountTilesTest`: two accounts and a card of one bank → `Bank(count 2)` and `Single(card, due)`; the total leaves the card out; one account and one card → two singles; ignored, archived and deleted are absent; a group of one usable and one ignored account is a `Single`; order follows `sortOrder`. `AccountsBlockTest`: a tap sends its intent; a card shows its minus balance and "Đến hạn 05/12"; no tile hides the block but keeps the net worth row; a long amount at font 2 has no overflow. `OverviewScreenTest`: block order; accounts show in the empty state; a failed account read hides cards and recent.
- [ ] **Step 2:** Run them (fail). **Step 3:** Implement. **Step 4:** Run them, then `testDebugUnitTest` and compile the screenshot sources (PASS).
- [ ] **Step 5:** Commit `feat(ui): show accounts and net worth on overview`.

### Task C3: Close the branch (controller)

- [ ] Screenshots of the whole Overview: with a budget, without, over, empty, all attention rows, light, dark, font 2. Render once and look.
- [ ] Design system, roadmap; commit `docs: record the new overview`. Branch review, `qualityGate`, ask for the squash.

---

# Branch D: `feature/neutral-expense` (spec 11)

### Task D1: Ordinary spending takes the text color

**Files:** Modify `B/ui/common/component/finance/MoneyText.kt`, `NetWorthChangeLine.kt`, `docs/design-system.md` (money color rule, Text colors table, `NetWorthChangeLine`). Test: `T/ui/common/component/finance/MoneyTextTest.kt`, `T/ui/common/component/finance/NetWorthChangeLineTest.kt`.

**Decisions:** in `MoneyText`, `Expense` takes the branch of `Neutral` (style color, else `onSurface`). `NetWorthChangeLine` passes its red in the `style` so a fall stays red. Every other use of `colors.expense` (delete, errors, `Bad` chips, faster pace, a chart column below zero) stays. `BudgetCarryLine`, `DayHeader` and list rows become neutral by themselves: that is wanted.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// MoneyTextTest
fun `an expense keeps its minus sign and takes the text color`()
fun `an expense takes the color of its style`()
fun `income and transfer keep their colors`()
// NetWorthChangeLineTest
fun `a fall stays red with its minus sign`()
```

- [ ] **Step 2:** Run them. Expected: the first two and none other FAIL.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): draw ordinary spending in the text color`.

### Task D2: Close the branch (controller)

- [ ] Update every changed reference screenshot and look at each: an expense must still be told from income by its sign, and red must appear only for a problem. Roadmap row. Branch review, `qualityGate`, ask for the squash.

---

# Branch E: `feature/hide-amounts` (spec 8)

### Task E1: The switch and the mask (risky)

**Files:**
- Create: `B/domain/setup/repository/AmountPrivacyRepository.kt`, `B/domain/setup/usecase/ObserveAmountsHiddenUseCase.kt`, `SetAmountsHiddenUseCase.kt`, `B/data/setup/repository/AmountPrivacyRepositoryImpl.kt`, `B/ui/common/AmountVisibility.kt`
- Modify: `B/di/RepositoryModule.kt`, `B/MainActivity.kt`, `B/ui/common/component/finance/MoneyText.kt`, `NetWorthChangeLine.kt`, `B/ui/common/component/display/FinoteDeltaChip.kt`, `B/ui/overview/` (contract, ViewModel, screen), four `strings.xml`
- Test: `T/data/setup/repository/AmountPrivacyRepositoryImplTest.kt`, `MoneyTextTest.kt`, `FinoteDeltaChipTest.kt`, `OverviewViewModelTest.kt`, `OverviewScreenTest.kt`

**Interfaces (produces):**

```kotlin
interface AmountPrivacyRepository {
    /** The stored choice, known from the first read. */
    val isHidden: StateFlow<Boolean>
    fun setHidden(isHidden: Boolean)
}
class ObserveAmountsHiddenUseCase { operator fun invoke(): StateFlow<Boolean> }
class SetAmountsHiddenUseCase { operator fun invoke(isHidden: Boolean) }
// AmountPrivacyRepositoryImpl: @Singleton, SharedPreferences "amount_privacy", key "is_hidden", default false

// AmountVisibility.kt
val LocalAmountsHidden = staticCompositionLocalOf { false }
/** For what the user types or confirms: amounts in [content] always show. */
@Composable fun AmountsAlwaysShown(content: @Composable () -> Unit)
/** Replaces the spoken text of a sentence that holds an amount, only while amounts are hidden. */
@Composable fun Modifier.spokenWhenHidden(spoken: String): Modifier

// MoneyText.kt: MoneyText and moneyString return the mask; spokenMoneyString(amount, kind): String gives
// R.string.amount_hidden_cd while hidden, else the same text as moneyString
```

Strings: `amount_mask` "••••• ₫" (`translatable="false"`); `amount_hidden_cd` "số tiền đã ẩn" / "amount hidden"; `amounts_hide_cd` "Ẩn số tiền" / "Hide amounts"; `amounts_show_cd` "Hiện số tiền" / "Show amounts".

Decisions:
- `MainActivity` injects the use case and collects its `StateFlow` with no initial value of its own, so the first frame has the stored choice. It provides `LocalAmountsHidden` **outside** `FinoteModalHost`: sheets, dialogs and the lifted menu row compose at the host, so a provider under it would not reach them. The default is `false`, so `CashEntryActivity` and tests show amounts.
- Masked `MoneyText`: `onSurfaceVariant` whatever the kind or style, and `clearAndSetSemantics { text = … }`, never a content description: a description would silence the rest of a merged row.
- `FinoteDeltaChip` and `NetWorthChangeLine` draw nothing while hidden.
- The eye is a `FinoteIconButton` in Overview's top bar (`ic_visibility`, `ic_visibility_off`), shown in every body state. State `isAmountsHidden`, which starts from the flow's `.value`; intent `AmountsToggled`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// AmountPrivacyRepositoryImplTest
fun `the first read is the stored choice`()      // a new instance over the same prefs, .value with no collector
fun `setting it changes the flow and the store`()
// MoneyTextTest
fun `hidden amounts of any size, sign and kind draw the same mask in one color`()
fun `a merged row still reads its title and says the amount is hidden`()
fun `moneyString follows the mask and spokenMoneyString says it`()
// FinoteDeltaChipTest
fun `no chip while hidden`()
// Overview
fun `the eye toggles and is stored`()
fun `the eye says what a tap does`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): hide every amount with one tap`.

### Task E2: What stays readable, what else must hide (risky)

**Files:**
- Modify: `ModalSheet` (in `FinoteBottomSheet.kt`) and `FinoteDialog.kt` read `LocalAmountsHidden.current` where they are called and provide it again around what they draw at the host, so a sheet follows the place it is opened from
- Modify, wrapped once from outside in `AmountsAlwaysShown`, with the sentences built for them inside the wrap: the cash entry and budget edit sheets, `ReconcileSheet`, `MergeTargetSheet`, `MergeDialog` (its `mergeText` formats an amount before the dialog draws), `PeriodAnswerSheet`, `AccountEditScreen`, `RecurringEditScreen`
- Modify, raw bank text: `B/ui/cashentry/component/SourceNotificationBlock.kt`, `B/ui/settings/inbox/component/InboxItemRow.kt` (while `LocalAmountsHidden` is true they show `R.string.notification_text_hidden` "Nội dung đã ẩn" / "Content hidden")
- Modify, spoken text: every caller of `moneyString` that builds a content description or semantics text uses `spokenMoneyString`; every visible sentence with an amount gets `spokenWhenHidden`. Callers today: `BudgetPerDayLine`, `BudgetSmallPrint`, `PaceCard`, `TrendBlock`, `TransactionLines`, and the hero, sheet and summary cards of branches A–C. Search again: the list may have grown. The snackbar message in `TransactionMenuScreen` is a plain string: it uses `spokenMoneyString`, so it reads "số tiền đã ẩn" on screen and aloud.
- Test: `T/ui/common/component/finance/AmountVisibilityTest.kt`, `T/ui/HiddenAmountsTest.kt`, `SourceNotificationBlock` and `InboxItemRow` tests

- [ ] **Step 1: Write the failing tests.**

```kotlin
// AmountVisibilityTest, with FinoteModalHost under a hidden provider
fun `a sheet in the modal host stays readable`()       // AmountsAlwaysShown { FinoteBottomSheet { MoneyText(...) } }; the same for FinoteDialog
fun `a sheet without the exemption is masked`()        // DuesSheet
fun `the merge question from the accounts page shows its amount`()
// HiddenAmountsTest: each screen with amounts from a fixed set, under a hidden provider; no text and no content
// description holds a digit group of an amount ("\d{1,3}([.,]\d{3})+")
fun `no amount shows on overview, reports, transactions, detail, search, trash, inbox, budget, accounts, recurring, net worth`() // one test per screen
fun `the entry, budget, account, recurring and reconcile forms show theirs`() // one test per surface
fun `a transaction row still reads its merchant`()
fun `raw bank text is hidden in the detail and the inbox`()
```

- [ ] **Step 2:** Run them. Expected: FAIL.
- [ ] **Step 3:** Implement. A chart's axis or marker that shows an amount is a finding: report it, do not redesign the chart.
- [ ] **Step 4:** Run them, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): keep forms readable and bank text hidden`.

### Task E3: Close the branch (controller)

- [ ] Screenshots hidden: Overview, Reports (both sections), Transactions, Budget, Accounts; light, dark. Render once and look.
- [ ] `docs/design-system.md` (`MoneyText`, `FinoteDeltaChip`, the exempt list), roadmap (step 28 builds on `AmountPrivacyRepository`). Commit `docs: record hidden amounts`.
- [ ] Branch review, `qualityGate`, ask for the squash. Then ask the user to check on a real device: the five tabs with a large font, TalkBack with amounts hidden, a cold start while hidden, and a sheet opened over a masked screen.
