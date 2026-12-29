# Overview and Reports, Stage 2 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reports gains an Income section, and a category's page shows its budget, its last months and its subcategories above its transactions.

**Architecture:** Two branches, each squashed into `dev` before the next starts. `ReportCalculator` stays the one place that decides what counts: it gains income by source. One new use case reads a category once and gives its rows, months and subcategories, so they agree by construction. Both features draw their months with one new shared block. The category page is the existing `ReportList` screen with blocks above its day list; a budget that cannot be read leaves the page without its bar, never without its list.

**Tech Stack:** Kotlin, coroutines, Hilt, Compose Material 3, Navigation3, Room (no schema change), JUnit4 + Robolectric, Turbine, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-25-overview-and-reports-design.md`, section 9, with sections 2, 7.3 and 10. The spec holds the rules, this plan holds names, order and tests.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`, `S/` = `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/`.

## Global Constraints

- No schema change and no new dependency. If one seems needed, stop and ask.
- Money is `Long` VND with exact math (`Math.addExact`, `subtractExact`); a percent goes through `BigDecimal`.
- No amount, merchant or account number in a `toString()`, a log or a crash report. Every new type that holds one overrides `toString()`.
- Amounts are drawn by `MoneyText`, or by `moneyString` with `spokenWhenHidden`, so hiding amounts covers every new figure.
- Limits: 400 lines a file, 80 a composable (`*Screen` 120), 60 a function, 6 parameters (composables exempt; else `@Suppress("LongParameterList") // why: ...`). Add no function to `NavBackStack.kt`.
- A file in `component/` has one non-private composable, named like the file. A file in `logic/` has no Compose. `ui.common` imports no feature.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN`. The plan gives vi and en; `coder` writes ja and zh in the wording of the strings beside them. Delete a string nothing uses, in all four.
- Fake data in tests. Run only the affected classes while working; end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill. No screenshot task and no PNG review inside a task: the branch end does it.
- `coder` never commits and never touches git. The controller commits each finished task, a risky one after its review. No AI attribution in a commit. Squash into `dev` needs the user's yes each time.
- Skills: every task `ponytail:ponytail`; every UI task `compose-state-and-effects` and `ui-ux-pro-max:ui-ux-pro-max` with its `references/pro-rules.md` checklist; ViewModel and use case tasks `kotlin-concurrency-and-flow`, `testing-coroutines-with-runtest`, `testing-flows-with-turbine`; Compose tests `using-robolectric-correctly`.
- Risky tasks, reviewed one by one (`reviewer`, mode `task`): **F1** (money math) and **G2** (data flow of a live page). The branch review covers the rest.

## Calls made here

The spec leaves these open. Each is Claude's call, shown to the user before the work started:

1. "Thu nhập" shows the six-month chart also for a month with no row, as "Dòng tiền" does (spec 7.3).
2. A month picked in one chart stays picked in the other section's chart; changing the viewed month clears it, as today.
3. **Confirmed by the user on a mock:** "Trong nhóm này" lists the subcategories that have an entry that month, not the empty ones. It is hidden when only the parent itself has entries.
4. A category page with no transaction that month still shows its budget and its months, then the "nothing here" text.
5. The six-month block is hidden when fewer than two months have rows (the rule of the cash flow chart), or when every month is 0.

## Review Focus

1. **An income row that carries a fee:** the income list shows the income, not the fee, and still adds up to "Đã thu". F1, `an income row with a fee counts its amount as income and its fee as spending`.
2. **A category with a refund larger than its spending:** a negative month and a negative total draw and read without a crash, and the average stays exact. F2, `a negative month lowers the average`; G3, `a net refund page reads the same in its total and its months`.
3. **A category moved under another parent, or deleted, while its page is open:** the page becomes empty and does not crash. G1, `a category that became a child has no rows, no parts and only zero months`.
4. **The budget cannot be read, before or after it answered:** the bar goes away, the transactions stay, no error screen. G2, `a failing budget leaves the list and takes its bar away`.
5. **Three section labels at font scale 2 on 360dp:** each is readable and not cut. F3, `three sections at font 2 on 360dp show their whole label`.

---

# Branch F: `feature/income-report` (spec 9.1)

### Task F0: Branch (controller)

- [ ] `git status --short` lists only this plan. Anything else: stop and ask.
- [ ] `git switch -c feature/income-report dev`; stage this plan by name; commit `docs: add stage 2 plan for reports`.

### Task F1: Income by source (risky)

**Files:**
- Modify: `B/domain/report/model/ReportFilter.kt`, `MonthReport.kt`, `B/domain/report/service/ReportCalculator.kt`, and what an exhaustive `when` then asks for: `B/ui/navigation/NavKeys.kt` (`ReportListKind`), `B/ui/report/logic/ReportListKey.kt`, `B/ui/report/ReportListScreen.kt`, `B/ui/common/format/BucketLook.kt`
- Test: `T/domain/report/service/ReportIncomeTest.kt` (new; `ReportCalculatorTest` is over 400 lines already), `T/ui/report/logic/ReportListKeyTest.kt`, `T/ui/report/ReportListScreenTest.kt`, `T/ui/common/format/BucketLookTest.kt`

**Interfaces (produces):**

```kotlin
// ReportFilter.kt
data class IncomeByCategory(val categoryId: String) : ReportFilter   // top-level id, children roll into it
data object UncategorizedIncome : ReportFilter
val ReportFilter.isIncome: Boolean                                   // true for the two above

// MonthReport.kt
val incomeReport: IncomeReport = IncomeReport()                      // new last field of MonthReport
/** [sources] add up to `MonthReport.income`. [lastMonth] is the income of the same days of last month. */
data class IncomeReport(
    val sources: List<BucketTotal> = emptyList(),
    val lastMonth: Long = 0,
    val percent: Int? = null,
)

// NavKeys.kt
enum class ReportListKind { CATEGORY, UNCATEGORIZED, TRANSFER_FEES, MERCHANT, ALL_SPENDING, INCOME_CATEGORY, UNCATEGORIZED_INCOME }
```

Decisions:
- An income entry is an `INCOME` row's `amount`. A refund is never one, and a fee stays a `TransferFees` spending entry of the same row.
- Sources sort like buckets: amount, then a category before uncategorized, then id. `bucketsOf` serves both.
- `lastMonth` uses the day cutoff of `bucketsSamePeriodLastMonth` (`lastDaysOf`) while the month runs; from its last day on it compares with all of the one before it (found in review: the cap dropped a salary paid on the 31st). `percent` follows the pace rule (half up, null for a baseline of 0 or below, null beyond `Int`): move that computation out of `paceOf` into one private function both call.
- Three spots compile without a change and are wrong: the cast in `bucketLook` (every source would read "Chưa phân loại"), the `else` branch of `ReportCalculator.rows`, and the id tie-break in `bucketsOf`, which casts to `ByCategory`. Change all three.
- New kinds go last in `ReportListKind`: the back stack is saved.
- `ReportListScreen` draws the total and the rows of an income filter with `MoneyKind.Income`, a total of 0 with `Neutral`; every other filter keeps `moneyOf`. Titles: the category's name, or "Chưa phân loại".

- [ ] **Step 1: Write the failing tests.**

```kotlin
// ReportIncomeTest
fun `sources add up to the income`()            // salary child 10_000_000 + parent 500_000, uncategorized 200_000 -> 10_500_000, 200_000
fun `a refund is not income`()
fun `an income row with a fee counts its amount as income and its fee as spending`()
fun `deleted, excluded and ignored rows are not income`()
fun `an unknown category is uncategorized income`()
fun `the rows of each source total its amount`()                 // rows(IncomeByCategory), rows(UncategorizedIncome)
fun `income rows are in no spending list and spending rows in no income list`()
fun `last month counts the same days`()         // today the 15th: income of the 15th counts, of the 16th does not
fun `the percent is null without a baseline`()
fun `two equal sources are ordered by id`()
// ReportListKeyTest: both filters join `every filter round trips through the nav key` and the wrong-key cases
// ReportListScreenTest
fun `an income list draws income with a plus`() // "+10.000.000", total and row
fun `an empty income list shows a neutral zero`()
// BucketLookTest (new, T/ui/common/format/)
fun `an income source has its category's name and icon`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, `ReportCalculatorTest`, `ReportPaceTest`, `BudgetMathTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat: report income by source`.

### Task F2: One block for an amount per month

**Files:**
- Create: `B/domain/report/model/MonthAmount.kt`, `B/ui/common/format/MonthAmounts.kt`, `B/ui/common/component/finance/MonthChartSection.kt`, `B/ui/common/component/finance/MonthAmountBlock.kt`
- Modify: `B/ui/analysis/component/TrendBlock.kt`, four `strings.xml`
- Test: `T/ui/common/format/MonthAmountsTest.kt`, `T/ui/common/component/finance/MonthAmountBlockTest.kt`, `T/ui/analysis/component/TrendBlockTest.kt` (unchanged, must pass)

**Interfaces (produces):**

```kotlin
/** One month's amount in VND, negative for a net refund. [hasRows] is false for a month with no row at all. */
data class MonthAmount(val month: YearMonth, val amount: Long, val hasRows: Boolean)

// MonthAmounts.kt
/** Mean of the months with rows before [viewed], floored; null without one. */
fun earlierAverageOf(months: List<MonthAmount>, viewed: YearMonth): Long?
fun isMonthsShown(months: List<MonthAmount>): Boolean   // two months with rows, and one amount that is not 0

/** The frame `TrendBlock` has today: title, sentence, column chart, reading. Null [columns] draw its placeholder. */
@Composable
fun MonthChartSection(
    title: String,
    chartDescription: String,
    columns: List<ChartColumn>?,
    selection: ColumnSelection?,
    modifier: Modifier = Modifier,
    readingLines: Int = 1,                   // caption lines the placeholder keeps for the reading
    sentence: @Composable () -> Unit = {},
    reading: @Composable () -> Unit = {},
)

/** A null [months] has not answered: the placeholder. Draws nothing unless [isMonthsShown]. */
@Composable
fun MonthAmountBlock(
    title: String,
    chartDescription: String,
    months: List<MonthAmount>?,
    viewedMonth: YearMonth,
    selectedMonth: YearMonth?,
    isIncome: Boolean,
    onSelect: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
)
```

Decisions:
- `TrendBlock` keeps its signature and its look; its frame and placeholder move to `MonthChartSection`, which both blocks use. It passes `readingLines = 2`, as its placeholder has today. Each new component file has a `@FinotePreviews` preview.
- The sentence is the average, left out when it is null. The reading is the month and its amount.
- Signs match the page's own figures: with [isIncome] an amount is `MoneyKind.Income`, else it goes through `moneyOf`, so spending reads "−600.000" and a net refund "+50.000", on screen and spoken. Zero is `Neutral`. The columns hold the raw amount. Known limit: the chart paints a current column below zero red, so a net refund month is red beside its "+50.000".
- Strings: `months_average` "Trung bình các tháng trước: %1$s" / "Average of earlier months: %1$s"; `months_reading` "%1$s · %2$s", for the reading and for a column's description.
- Sum with `addExact`, divide with `floorDiv`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// MonthAmountsTest
fun `the average leaves out the viewed month and months without rows`() // 300, none, 100, viewed 900 -> 200
fun `a month with rows and no amount counts as zero`()                  // 300, 0, viewed -> 150
fun `a negative month lowers the average`()                             // 100, -201, viewed -> -51
fun `no average without an earlier month`()
fun `not shown under two months with rows, or when every amount is zero`()
// MonthAmountBlockTest
fun `the reading follows the picked month and falls back to the viewed one`()
fun `spending reads with a minus, a net refund and income with a plus`()
fun `no average line without an earlier month`()
fun `a null answer holds the place of the block`()                      // the placeholder's height is the loaded block's at font 1
fun `hidden amounts show no digit and are spoken as hidden`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, `TrendBlockTest`, `AnalysisScreenTest` (it checks the trend placeholder's height), the Konsist tests, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): add a block for one amount per month`.

### Task F3: The Income section

**Files:**
- Create: `B/ui/analysis/component/IncomeSummaryCard.kt`, `B/ui/analysis/logic/IncomeChange.kt`
- Rename: `SpentChange` to `PeriodChange` in `B/ui/common/format/` (file `PeriodChange.kt`, with `spentChangeOf`) and its callers and test
- Modify: `B/ui/analysis/AnalysisContract.kt`, `AnalysisViewModel.kt`, `AnalysisScreen.kt`, `B/ui/analysis/component/BucketList.kt`, four `strings.xml`
- Test: `T/ui/analysis/component/IncomeSummaryCardTest.kt`, `BucketListTest.kt`, `T/ui/analysis/logic/IncomeChangeTest.kt`, `T/ui/analysis/AnalysisScreenTest.kt`, `AnalysisViewModelTest.kt`, `T/ui/HiddenAmountsTest.kt`, `S/ui/analysis/AnalysisScreenshots.kt`

**Interfaces:**
- Consumes: `IncomeReport`, the two income filters (F1); `MonthAmountBlock`, `MonthAmount` (F2).
- Produces:

```kotlin
enum class AnalysisSection { SPENDING, INCOME, CASH_FLOW }   // saved by name, so the order may change
// AnalysisState gains `isSourceListExpanded: Boolean = false`; AnalysisIntent gains `ToggleSources`

/** Income against the same days of last month. Null with a baseline of 0 or with future rows. */
fun incomeChangeOf(report: MonthReport): PeriodChange?

@Composable
fun BucketList(
    title: String,
    shareBarDescription: String,
    buckets: List<BucketTotal>,
    categoriesById: Map<String, Category>,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onBucketClick: (ReportFilter) -> Unit,
    modifier: Modifier = Modifier,
    samePeriodLastMonth: Map<ReportFilter, Long> = emptyMap(),   // empty: no row compares
)
```

Decisions:
- Order in the section: summary card, "Nguồn thu" (`BucketList`), "Thu 6 tháng" (`MonthAmountBlock` over `state.trend` mapped to its income).
- The summary is "Đã thu" in `MoneyKind.Neutral`, as its two sibling cards, with the change chip: a rise is `Good`, a fall `Bad`. Without a source it shows 0 ₫ and the list is left out.
- `BucketList` serves both sections; the caller passes `bucketsSamePeriodLastMonth` only without future rows, so the rule stays where it is said today. A row of an income filter draws `MoneyKind.Income`. Income rows show no change chip: the spec asks for one on the summary only.
- `movedTo` folds the source list too. A source opens through `BucketClicked`.
- Strings: `analysis_section_income` "Thu nhập" / "Income"; `analysis_received` "Đã thu" / "Received"; `analysis_sources` "Nguồn thu" / "Sources"; `analysis_income_months` "Thu 6 tháng" / "Income, 6 months"; `analysis_income_months_cd` "Biểu đồ thu theo tháng" / "Monthly income chart"; `analysis_sources_bar_cd` "Tỉ lệ thu theo nguồn" / "Income share by source" (`overview_share_bar_cd` names spending).

- [ ] **Step 1: Write the failing tests.**

```kotlin
// IncomeChangeTest
fun `change is this month minus the same days of last month`()
fun `no change with a zero baseline or with future rows`()
// IncomeSummaryCardTest
fun `a rise is good and a fall is bad`()
fun `a month without income shows zero and no chip`()
// BucketListTest: today's cases with the new parameters, plus
fun `income rows draw a plus and no change chip`()
// AnalysisScreenTest
fun `income shows its summary, sources and months in order`()
fun `a source opens its list`()                                 // BucketClicked(IncomeByCategory("salary"))
fun `a month with no row keeps the income months`()
fun `three sections at font 2 on 360dp show their whole label`() // no visual overflow, once per locale
// AnalysisViewModelTest
fun `the income section survives process death`()
fun `a month move folds the sources`()
// HiddenAmountsTest
fun `no amount shows on reports, income`()   // two months with income at least, or the months are not drawn
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement. If a label does not fit, shorten that locale's word and say so in the report.
- [ ] **Step 4:** Add previews, light and dark: Income full, without income, hidden; font 2 for the full one. Run the classes above, the Konsist tests, `compileDebugScreenshotTestKotlin`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): add the income section to reports`.

### Task F4: Close the branch (controller)

- [ ] Render the screenshots once and look at every changed one.
- [ ] `docs/design-system.md`: `MonthChartSection` and `MonthAmountBlock`, and the row on the reading line under a chart, which names only `TrendBlock`. `docs/roadmap.md`: row 26k. Commit `docs: record the income report`.
- [ ] Branch review, `qualityGate`, ask for the squash.

---

# Branch G: `feature/category-report` (spec 9.2)

### Task G0: Branch (controller)

- [ ] Branch F is in `dev`. `git switch -c feature/category-report dev`.

### Task G1: A category in one read

**Files:**
- Create: `B/domain/report/model/CategoryReport.kt`, `B/domain/report/service/CategoryReports.kt`, `B/domain/report/usecase/ObserveCategoryReportUseCase.kt`
- Test: `T/domain/report/service/CategoryReportsTest.kt`, `T/domain/report/usecase/ObserveCategoryReportUseCaseTest.kt`

**Interfaces (produces):**

```kotlin
/**
 * [rows] are the category's rows of the viewed month. [months] end at that month, oldest first. [parts] add up to
 * `rows.total`; empty without a subcategory entry.
 */
data class CategoryReport(val rows: ReportRows, val months: List<MonthAmount>, val parts: List<CategoryPart>)
/** What sits on [categoryId] itself: a subcategory, or the page's own category. */
data class CategoryPart(val categoryId: String, val amount: Long)

object CategoryReports {
    /** [input] reaches back five months before [month]. */
    fun of(input: ReportInput, categoryId: String, month: YearMonth, today: LocalDate): CategoryReport
}

class ObserveCategoryReportUseCase { operator fun invoke(month: YearMonth, categoryId: String): Flow<CategoryReport> }
```

Decisions:
- One emission carries the rows, the months and the parts, so the page never shows two answers. The cost is that the rows wait for a six-month read.
- Rows come from `ReportCalculator.rows(input, month, ByCategory(categoryId))`. A month's amount is its `ByCategory(categoryId)` bucket, 0 without one. Six months, leading months without rows dropped, as `ObserveMonthTrendUseCase` does. The month reports come from `ReportCalculator.monthReport` per month.
- Parts come from `expenseByCategory` of the viewed month: the category itself and the categories whose parent it is. Sorted by amount, then id; the parent takes its place by amount.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// CategoryReportsTest
fun `rows, parts and the last month have one total`()   // parent 100_000, coffee 300_000, lunch 200_000 -> 600_000
fun `a refund lowers its own part`()
fun `no parts when only the parent has entries`()
fun `a month without the category is zero and keeps its rows flag`()
fun `a category that became a child has no rows, no parts and only zero months`()
// ObserveCategoryReportUseCaseTest
fun `six months end at the month and leading empty ones are dropped`()
fun `a new row updates the rows, the months and the parts together`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat: report a category by month and subcategory`.

### Task G2: The category page's state (risky)

**Files:**
- Modify: `B/ui/report/ReportListContract.kt`, `ReportListViewModel.kt`
- Test: `T/ui/report/ReportListViewModelTestBase.kt`, `ReportListCategoryViewModelTest.kt` (new), `ReportListViewModelLoadFailureTest.kt`; move the private `GatedBudgets` of `T/ui/analysis/AnalysisViewModelTest.kt` beside `FakeBudgetRepository` and share it

**Interfaces:**
- Consumes: `ObserveCategoryReportUseCase` (G1), `ObserveBudgetMonthUseCase(month): Flow<BudgetMonth>`.
- Produces:

```kotlin
/** The blocks above a category's rows. [budget] is null without one that month, and when it cannot be read. */
data class CategoryBlocks(val months: List<MonthAmount>, val parts: List<CategoryPart>, val budget: BudgetStatus?)
// ReportListState gains `category: CategoryBlocks? = null` (null while loading and for every other filter)
//   and `selectedMonth: YearMonth? = null`
// ReportListIntent gains `ColumnSelected(month: YearMonth)`
```

Decisions:
- A `ByCategory` page reads `ObserveCategoryReportUseCase` instead of `ObserveReportRowsUseCase`; every other filter keeps the latter and has no blocks.
- The budget joins the same `combine`, so rows, blocks and bar appear at once and nothing slides in above a row. Its flow catches its own storage error: `retry.failedSilently()`, then `emit(null)`, also after an answer, so a failed read never leaves an old "X / Y" under a newer total. The catch sits on the budget flow, before the `combine`. After a row changes the bar can trail the total for the moment the budget read takes; that is accepted. The next resume loads it again.
- `isLoading`, `hasError` and the same-key rule keep their code.
- The budget is the status whose `budget.categoryId` is the page's id.
- A `shortcut:` comment says that the page adds a six-month read and the budget read to the tab under it (debt N-67), and that the first row waits for both.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// ReportListCategoryViewModelTest
fun `a category page carries its months, parts and budget`()
fun `the page stays loading until the budget answers`()
fun `the parts add up to the list total, also after a row changes`()
fun `a category without a budget has none`()
fun `another list loads no blocks`()              // merchant, uncategorized, income: category is null
fun `the picked month is kept through a reload`()
fun `state strings carry no amount`()
// ReportListViewModelLoadFailureTest
fun `a failing budget leaves the list and takes its bar away`()  // on the first load and after an answer; no LoadFailed
fun `resuming loads a failed budget again`()
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run them, `ReportListViewModelTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): load a category's budget and months`.

### Task G3: The category page

**Files:**
- Create: `B/ui/report/component/CategoryBudgetBar.kt`, `CategoryPartList.kt`
- Modify: `B/ui/report/ReportListScreen.kt`, four `strings.xml`
- Test: `T/ui/report/ReportListCategoryScreenTest.kt` (new), `ReportListScreenTest.kt`, `T/ui/HiddenAmountsTest.kt`, `S/ui/report/ReportListScreenshots.kt`

Decisions:
- Order in the list: month and total; the budget's bar with `BudgetSmallPrint` and the today marker (`todayMarkerOf`, current month only); "6 tháng gần đây"; "Trong nhóm này"; the days. The blocks are items of the one `LazyColumn`, so they scroll away with the rows.
- The bar is `FinoteProgressBar(fractionOf(status), toneOf(status.state), marker)` over `BudgetSmallPrint(status)`: what `BudgetRow` draws under its title. `BudgetRow` does not change.
- The months are a `MonthAmountBlock` with `isIncome = false`. The column being picked changes the reading line only, never the page's month.
- A category page without rows shows the blocks and then the empty text, as items. Every other filter keeps today's empty screen. Loading and the error state do not change.
- A part row is a `FinoteListRow` with the category's icon and name and its amount through `moneyOf`, no click. The parent's own row is titled `category_part_own` "Không thuộc danh mục con" / "No subcategory".
- Strings: `category_months` "6 tháng gần đây" / "Last 6 months"; `category_months_cd` "Biểu đồ chi theo tháng" / "Monthly spending chart"; `category_parts` "Trong nhóm này" / "In this group".

- [ ] **Step 1: Write the failing tests.**

```kotlin
// ReportListCategoryScreenTest
fun `the blocks come above the days in order`()
fun `the budget shows its bar and small print, with a marker only in the current month`()
fun `no budget block without a budget and no parts block without parts`()
fun `the parent's own part has its own title`()
fun `a part row is not clickable`()
fun `a category without rows shows its blocks and the empty text`()
fun `a net refund page reads the same in its total and its months`()   // -50_000 reads +50.000 in both
fun `picking a column sends its month`()
// ReportListScreenTest: today's cases pass unchanged
// HiddenAmountsTest
fun `no amount shows on a category page`()       // budget, two months and parts present
```

- [ ] **Step 2:** Run them. Expected: does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Add previews, light and dark: a full page, no budget and no parts, no rows, hidden; font 2 for the full one. Run the classes above, the Konsist tests, `compileDebugScreenshotTestKotlin`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): show a category's budget, months and parts`.

### Task G4: Close the branch (controller)

- [ ] Render the screenshots once and look at every changed one.
- [ ] `docs/design-system.md`: the rows on the report summary to the first day header, and on the reload of screens with silent blocks. `docs/roadmap.md`: row 26l, and debt N-67 counts this page's reads. Commit `docs: record the category page`.
- [ ] Branch review, `qualityGate`, ask for the squash. Then ask the user to check on a real device: a category opened from Overview, Reports and Budget; the three sections with a large font; both pages with amounts hidden; how fast a category page opens with real data (if slow: `flowOn` the default dispatcher).
