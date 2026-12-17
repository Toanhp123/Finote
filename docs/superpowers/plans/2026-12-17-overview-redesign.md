# Overview redesign (spec branches 2–6 in one branch) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the redesigned Overview: a budget-aware hero, "Cần chú ý", an extended pace card, top-3 buckets with a share bar and change chips, recent transactions, a 6-month trend with column selection, top-3 merchants, and one floating "Ghi chi tiêu" button.

**Architecture:** First the remaining design-system pieces (chart labels, dotted line, column selection, FAB, section action, hero slots) and the move of the shared budget UI to `ui/common`. Then the data: three `MonthReport` fields, a recent-rows query, a trend use case. Then the ViewModel. Then the screen, block by block.

**Tech Stack:** Kotlin, Compose with Material 3, Vico 3.3.1, Room, Hilt, JUnit 4, Robolectric, Turbine, AGP screenshot tests.

**Spec:** `docs/superpowers/specs/2026-12-16-overview-redesign-design.md`. Branch 1 (DeltaChip, ShareBar, Sparkline, StatPair) is on `dev` (`f0bce9b6`). **[T 2026-12-17]** Toàn merged spec branches 2–6 into one branch, `feature/overview-redesign`, to save tokens. Task 12 records this in the spec and the roadmap.

## Global Constraints

- Money is `Long` VND. Use exact math (`Math.addExact`, `multiplyExact`, `subtractExact`) or `BigDecimal`. No `Double` in a local whose name contains a money word (Konsist `MONEY_WORDS`). Layout fractions may be Float/Double.
- Every amount on screen goes through `MoneyText`, or `moneyString` inside a sentence. No amount is drawn inside a chart.
- Every new type that holds an amount, a merchant name or an account name overrides `toString()` to hide them. A test pins each override.
- Never log amounts, merchant names or account numbers.
- Every new string exists in `values`, `values-en`, `values-ja`, `values-zh-rCN`. A `%d` followed by words is a `<plurals>` (lint `PluralsCandidate`). A string orphaned by this work is deleted in all 4 locales in the same task. Lint runs with `warningsAsErrors`.
- No `Color(` outside the theme package. ARGB Int → `toComposeColor()`. Only tokens from `FinoteTheme`.
- Production files ≤ 400 lines, composables ≤ 80, `*Screen` composables ≤ 120 (Konsist). Test classes ≤ 600 lines (detekt `LargeClass`). Functions ≤ 60 lines (detekt `LongMethod`).
- `ui.common` never imports a feature package. A shared component file carries `@FinotePreviews` (`DesignSystemKonsistTest.kt:61-67`).
- A feature `component/` file declares exactly one public composable, named like the file; feature composables are not `internal` (`FeatureTemplateKonsistTest.kt:47-72`). `LazyListScope` builders stay private in the Screen file.
- `modifier: Modifier = Modifier` is the first optional parameter of every composable.
- Robolectric test classes: `@RunWith(AndroidJUnit4::class)`, `@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")`, `@GraphicsMode(GraphicsMode.Mode.NATIVE)`. Expected strings with U+00A0 or U+2212 are written as ` ` / `−` escapes, never as raw characters.
- New design-system pieces get `@FinotePreviews` previews and a `@PreviewTest` function in the matching `app/src/screenshotTest/.../*Screenshots.kt`. Reference PNGs are made only in Task 12.
- Storage errors in tests are `StorageException`: debug `catchStorage` rethrows other exceptions (`BaseViewModel.kt:65-72`).
- Run Gradle through the `gradle-run` skill. Each task ends green on its focused tests plus `*KonsistTest`, then full `testDebugUnitTest`, `detektDebug`, `detektDebugUnitTest`, `spotlessCheck`, and `compileDebugScreenshotTestKotlin` when a screenshot file or a type it builds changed. Tasks that touch strings also run `lintDebug`. Task 12 runs `qualityGate`.
- Room schema stays unchanged. One new DAO query, no new column. If a column seems needed, stop and ask.
- Vietnamese copy below is exact. en/ja/zh copy is the default; the builder may adjust wording but not meaning.

## Review Focus

1. A month change while the new budget has not answered: the hero shows the old month, dimmed, and blocks 2 and 3 show no budget, never the new report next to the old budget. Pinned in Tasks 6 and 9.
2. The budget flow fails on a new month: Path B, no "Đặt ngân sách tháng", no snackbar. Same month: the last budget stays. Pinned in Task 6.
3. Midnight with the app open: on `Resumed` after a day change, recent re-subscribes with the new `endExclusive`, so a row dated "tomorrow" appears once it is today. Pinned in Task 7.
4. Font 200%: the last list row is fully above the FAB. Pinned in Task 9.
5. Huge budgets and spending: `paceAt` and the top-3 share percent never overflow or divide by zero. Pinned in Tasks 10 and 11.

---

### Task 1: Chart additions: day labels, dotted line, column selection

**Files:**
- Modify: `ui/common/component/display/FinoteLineChart.kt`, `ui/common/component/display/FinoteColumnChart.kt`, `ui/common/theme/FinoteSizes.kt`
- Test: `.../ui/common/component/display/FinoteLineChartTest.kt`, `FinoteColumnChartTest.kt` (create or extend)
- Modify: `app/src/screenshotTest/kotlin/.../ui/common/component/DisplayScreenshots.kt` (a line chart with labels and a dotted line; a 6-column and a 2-column chart with a selection)

**Interfaces:**
- Produces:
  - `enum class ChartLine { Primary, Muted, Dotted }`.
  - `FinoteLineChart(series, dayCount, contentDescription, modifier = Modifier, today: Int? = null, xLabels: List<Int> = emptyList())`.
  - `FinoteSizes.chartDotGap: Dp = 5.dp` (one-line KDoc: "Gap between dots of a dotted chart line, twice the chart stroke.").
  - `data class ColumnSelection(val onSelect: (Int) -> Unit, val description: (Int) -> String)`. `FinoteColumnChart(columns, contentDescription, modifier = Modifier, selection: ColumnSelection? = null)`. `ChartColumn.isCurrent` stays the selected flag.

- [ ] **Step 1: Write the failing tests**
  - Line chart:
    - `x labels show under the chart`: `xLabels = listOf(1, 15, 30)`, `dayCount = 30` → nodes "1", "15", "30" (unmerged tree). The chart box keeps `sizes.chartHeight`, and every label's top ≥ the box's bottom.
    - `labels follow the plot x mapping`: label "1" center x = box left + `chartDot / 2` (±1px); label "15" center x = box left + `chartDot / 2` + 14/29 × (width − `chartDot`) (±1px).
    - `the last label stays inside the box`: label "30" right ≤ box right.
    - `no labels by default`, and `no labels when dayCount is 1`.
    - `a dotted series composes`.
  - Column chart (6 columns, width 328dp):
    - `no selection adds no click targets`: no node with `Role.Button`.
    - `each column is a button`: 6 `Role.Button` nodes, each with `description(i)`, each at least 48dp wide and as tall as the chart box.
    - `selected follows isCurrent`.
    - `click selects`: click node 2 → `onSelect(2)` once.
    - `two column slots are centered`: with 2 columns, node 0's left = box left + W × (4/2) / 6 (±1px), W = box width. Vico's own alignment is checked on the 2-column selected screenshot in Task 12.
- [ ] **Step 2: Run** `--tests "*FinoteLineChartTest" --tests "*FinoteColumnChartTest"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - `Dotted`: `colors.warning.color`, `LineStroke.Dashed(thickness = chartStroke, cap = StrokeCap.Round, dashLength = 0.1.dp, gapLength = chartDotGap)`, no area fill.   - Labels: a `Column` holds the existing 160dp box and a label row under it. The row is a `Layout` that centers each label at `inset + (day − 1) / (dayCount − 1) × (width − 2 × inset)`, `inset = chartDot / 2`, clamped inside the width. Drawn only when `dayCount > 1`. Style `typography.material.labelSmall`, color `onSurfaceVariant`, `clearAndSetSemantics {}`. No Vico axis. Update the KDoc: day labels may sit under the chart; amounts never do.
  - Selection: wrap the `CartesianChartHost` in a `Box`. When `selection != null`, overlay a `Row`: `Spacer(Modifier.weight(empty / 2f))` (only when `empty > 0`), then one `Box(Modifier.weight(1f).fillMaxHeight())` per column with `selectable(selected = isCurrent, role = Role.Button, onClick = { onSelect(i) })` and `semantics { contentDescription = description(i) }`, then the trailing spacer; `empty = (MIN_SLOTS − n).coerceAtLeast(0)`. Weights, not dp: `Zoom.Content` scales Vico's layer padding. No Vico marker API. `shortcut: more columns than fit at 48dp get narrower slots; Overview passes at most 6`.
- [ ] **Step 4: Run** the focused tests and `*KonsistTest`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): add chart day labels, a dotted line and column selection`.

### Task 2: `FinoteFab`, `fabHeight`, and the `FinoteSection` action

**Files:**
- Create: `ui/common/component/control/FinoteFab.kt`
- Modify: `ui/common/theme/FinoteSizes.kt` (`fabHeight = 56.dp`, one-line KDoc), `ui/common/component/display/FinoteSection.kt`
- Test: `.../ui/common/component/control/FinoteFabTest.kt`, `.../ui/common/component/display/FinoteSectionTest.kt` (create or extend)
- Modify: `InputScreenshots.kt` (a FAB) and `DisplayScreenshots.kt` (a section with an action)

**Interfaces:**
- Produces: `FinoteFab(text: String, @DrawableRes iconRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier)`. `data class SectionAction(val label: String, val onClick: () -> Unit)`. `FinoteSection(title, modifier = Modifier, action: SectionAction? = null, content)`.

- [ ] **Step 1: Write the failing tests**
  - FAB: `height is at least fabHeight`; `click calls onClick`; `one button node with the text` (`Role.Button`; the icon has no description); `at font 2 the text is not cut` (`fontScale = 2f`, width 200dp: the text's `TextLayoutResult.hasVisualOverflow` is false).
  - Section: `no action keeps the heading only`; `action shows the label and clicks` (text "Ngân sách", `Role.Button`, one call); `the title row height is unchanged by the action`.
- [ ] **Step 2: Run** the focused tests. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - FAB: a `Row` with `defaultMinSize(minHeight = fabHeight)`, `clip(shapes.md)`, background `scheme.primaryContainer`, `hairlineBorder(shapes.md)`, no shadow; icon then text (`labelLarge`, `onPrimaryContainer`), horizontal padding `lg`, gap `sm`; press state and indication as `FinoteButton`. The text may wrap; no `maxLines = 1`.
  - Section: the title row becomes a `Row` with the title (weight 1) and, with an action, the label (`primary`, `sectionLabel`) plus `ic_chevron_right` sized to the label, `clickable(role = Role.Button)` with no minimum-size modifier, as `FinoteChip.kt:25-26` does.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): add a floating button and a section action`.

### Task 3: `BalanceHeroCard` slots and the shared budget UI moved to common

**Files:**
- Modify: `ui/common/component/finance/BalanceHeroCard.kt`
- Move with `git mv`: `ui/budget/logic/BudgetWording.kt` → `ui/common/format/BudgetWording.kt` (package `...ui.common.format`) and its test; `ui/budget/component/BudgetRow.kt`, `BudgetSmallPrint.kt` → `ui/common/component/finance/`, and `BudgetRow`'s test.
- Create: `ui/common/component/finance/BudgetPerDayLine.kt`: the private `PerDayLine` of `BudgetTotalCard.kt:132`, public as `BudgetPerDayLine(perDay: Long, modifier: Modifier = Modifier)`.
- Modify: `ui/budget/component/BudgetTotalCard.kt` and every Budget-tab caller (imports). Find them with `codegraph_explore "wordOf BudgetRow BudgetSmallPrint PerDayLine"`.
- Modify: `DisplayScreenshots.kt`: `@PreviewTest` for `BudgetRow`, `BudgetSmallPrint`, `BudgetPerDayLine`; `FrameScreenshots.kt` (where the hero lives) or `DisplayScreenshots.kt`: a hero with a body and a state color.
- Test: `.../ui/common/component/finance/BalanceHeroCardTest.kt` (create or extend)

**Interfaces:**
- Produces: `BalanceHeroCard(label, amount, income, net, modifier = Modifier, month = null, footer = null, labelColor: Color = scheme.onSurface, amountColor: Color = scheme.onSurface, body: (@Composable () -> Unit)? = null)`. The 7 wording functions in `io.github.toanhp123.finote.ui.common.format`. `BudgetRow`, `BudgetSmallPrint`, `BudgetPerDayLine` in `...ui.common.component.finance`, each with `@FinotePreviews` previews (new: none exist today).

- [ ] **Step 1: Write the failing tests**
  - `body sits between the figure and the income line`: a body `Text("B")` has its top below the big amount's bottom and its bottom above the "Thu" label's top.
  - `defaults keep today's label color`: read the label's `SemanticsProperties.TextLayoutResult` → `layoutInput.style.color == scheme.onSurface`.
  - `labelColor and amountColor color the label and the figure` (same read).
- [ ] **Step 2: Run** the focused tests. Expected: FAIL.
- [ ] **Step 3: Implement** the three parameters (`amountColor` reaches `SlidingAmount` through the style; kind stays Neutral). Then move the files, change packages and imports, add the previews. Moved tests change only their package.
- [ ] **Step 4: Run** `--tests "*BalanceHeroCardTest" --tests "*BudgetWording*" --tests "*BudgetRow*" --tests "*Budget*" --tests "*KonsistTest"`, then the full checks and `compileDebugScreenshotTestKotlin`. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `refactor(ui): add hero slots and move shared budget ui to common`.

### Task 4: `MonthReport` fields for buckets, uncategorized and trend

**Files:**
- Modify: `domain/report/model/MonthReport.kt`, `domain/report/service/ReportCalculator.kt`
- Create test: `.../domain/report/service/ReportCalculatorOverviewTest.kt`

**Interfaces:**
- Produces: `MonthReport` gains, at the end with defaults, `bucketsSamePeriodLastMonth: Map<ReportFilter, Long> = emptyMap()`, `uncategorizedCount: Int = 0`, `hasRows: Boolean = false`. The 3 existing fixtures (`BudgetMathTest.kt:33`, `OverviewScreenTest.kt:385`, `OverviewScreenshots.kt:246`) keep compiling. `toString()` unchanged.

- [ ] **Step 1: Write the failing tests**
  - `same period sums last month up to today's day`: today 2026-11-15, October entries on the 10th, 15th, 20th in one category → that bucket = the first two.
  - `a refund lowers its bucket in the same period`.
  - `31-day current month against a 30-day previous one`: viewing 2026-12, today Dec 31 → every November entry counts.
  - `February cutoff`: viewing 2026-03, today Mar 30 → February entries up to Feb 28.
  - `past month uses the whole previous month`: viewing November 2026 with today in December, an entry on October 31 counts.
  - `uncategorized count equals rows`: `uncategorizedCount == rows(input, month, ReportFilter.Uncategorized).rows.size`, with an unknown category id, a null one, and a REFUND.
  - `hasRows true for a fee-less transfer only`; `false for an empty month`; `false when every row is excluded from analytics`.
- [ ] **Step 2: Run** `--tests "*ReportCalculatorOverviewTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** in `monthReport`. Same period: `lastDay = if (month < YearMonth.from(today)) previous.lengthOfMonth() else minOf(today.dayOfMonth, previous.lengthOfMonth())`; previous month's entries (computed once and passed to `paceOf` too) with local day ≤ `lastDay`, grouped by bucket with `sumExact`. Leave the pace cutoff as it is. Uncategorized: count principal entries with `bucket == Uncategorized`. `hasRows = kept.isNotEmpty()`.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat: add same-period buckets, uncategorized count and hasRows to the month report`.

### Task 5: Data sources: recent rows and the six-month trend

**Files:**
- Modify: `data/transaction/local/dao/TransactionDao.kt`, `data/transaction/repository/TransactionRepositoryImpl.kt`, `domain/transaction/repository/TransactionRepository.kt`, test `FakeTransactionRepository.kt`
- Create: `domain/transaction/usecase/ObserveRecentTransactionsUseCase.kt`, `domain/report/model/TrendColumn.kt`, `domain/report/usecase/ObserveMonthTrendUseCase.kt`
- Test: create `.../data/transaction/local/dao/TransactionDaoRecentTest.kt`, `.../domain/transaction/usecase/ObserveRecentTransactionsUseCaseTest.kt`, `.../domain/report/usecase/ObserveMonthTrendUseCaseTest.kt`

**Interfaces:**
- Produces:
  - DAO `fun observeRecent(limit: Int, endExclusive: Long): Flow<List<TransactionEntity>>`: `deletedAt IS NULL AND timestamp < :endExclusive ORDER BY timestamp DESC, createdAt DESC, id DESC LIMIT :limit`. Repository `fun observeRecent(limit: Int, endExclusive: Long): Flow<List<Transaction>>` (same mapper as `observeTransactions`).
  - `FakeTransactionRepository.observeRecent` filters, sorts and takes from its list, and counts subscriptions in `recentSubscriptions: Int` (`onStart { recentSubscriptions++ }`).
  - `class ObserveRecentTransactionsUseCase @Inject constructor(transactions: TransactionRepository, clock: Clock) { operator fun invoke(limit: Int, today: LocalDate): Flow<List<Transaction>> }`; `endExclusive` = `today.plusDays(1).atStartOfDay(clock.zone)` in epoch millis.
  - `data class TrendColumn(val month: YearMonth, val income: Long, val expense: Long, val hasRows: Boolean) { val net get() = Math.subtractExact(income, expense); override fun toString() = "TrendColumn(month=$month)" }`.
  - `class ObserveMonthTrendUseCase @Inject constructor(input: ObserveReportInputUseCase, clock: Clock) { operator fun invoke(month: YearMonth): Flow<List<TrendColumn>> }`: `input(month − 5, month)` mapped through `BudgetReports.between(it, month − 5, month, LocalDate.now(clock))`, oldest first, leading months with `hasRows == false` dropped.

- [ ] **Step 1: Write the failing tests**
  - DAO (Robolectric): `limit caps the rows`; `order is timestamp, createdAt, id descending`; `a deleted row is skipped`; `a row at or after endExclusive is skipped`; `an excluded-from-analytics row shows`; `a row inserted after subscribing is emitted` (Turbine).
  - Recent use case: `end is the start of tomorrow in the clock zone` (zone `Asia/Ho_Chi_Minh`, today 2026-11-15 → `2026-11-16T00:00+07:00`).
  - Trend: `the viewed month equals the month report` (last column's income and expense = `ObserveMonthReportUseCase(november)`'s); `leading empty months dropped, inner ones kept` (rows in Aug and Nov → Aug, Sep, Oct, Nov; Sep and Oct `hasRows == false`); `no rows gives an empty list`; `toString hides amounts`.
- [ ] **Step 2: Run** `--tests "*TransactionDaoRecentTest" --tests "*ObserveRecentTransactions*" --tests "*ObserveMonthTrend*"`. Expected: FAIL.
- [ ] **Step 3: Implement** the interfaces above.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(db): add recent transactions and a six-month trend source`.

### Task 6: Overview contract and hero pairing

**Files:**
- Modify: `ui/overview/OverviewContract.kt`, `ui/overview/OverviewViewModel.kt`, `OverviewViewModelTestBase.kt`, `OverviewViewModelTest.kt` (the no-amount test at ~216), `OverviewScreenTest.kt` and `app/src/screenshotTest/.../ui/overview/OverviewScreenshots.kt` (new required `today`)
- Test: create `.../ui/overview/OverviewViewModelHeroTest.kt` (extends the base)

**Interfaces:**
- Produces, in `OverviewState`: `today: LocalDate` (required), `hero: HeroUi? = null`, `recent: List<Transaction> = emptyList()`, `accounts: List<Account> = emptyList()`, `trend: List<TrendColumn> = emptyList()`, `selectedMonth: YearMonth? = null`, `isMerchantListExpanded: Boolean = false`.
  - `data class HeroUi(val month: YearMonth, val report: MonthReport?, val budget: BudgetUi)`, `toString() = "HeroUi(month=$month)"`.
  - `sealed interface BudgetUi { data object Failed; data class Loaded(val total: BudgetStatus?, val attention: List<BudgetStatus>) }`; `Loaded.toString()` shows `hasTotal` and the count only. `attention` = `BudgetMonth.categories` with `state != NORMAL`, in that order.
  - `NetWorthCardUi.Shown(total, change, points: List<Long> = emptyList())`; `points = series.takeLast(6).map { it.total }` in `cardOf`.
  - **[C]** Spec 7's `RecentRowUi` is replaced by `recent: List<Transaction>` plus `accounts: List<Account>`: account names need `Resources` (`displayName(name, nameKey)`), which the ViewModel cannot use. `Transaction.toString` and `Account.toString` already hide amounts and names (`Transaction.kt:53`, `Account.kt:43`).
  - Intents: `SetBudgetClicked`, `BudgetLinkClicked`, `RecentClicked(id: String)`, `RecentViewAllClicked`, `ColumnSelected(month: YearMonth)`, `ToggleMerchants`. Effects: `OpenBudgetEditor`, `OpenBudgetTab`, `OpenTransaction(id: String)`, `OpenTransactionsTab`. **[C]** `RecentViewAllClicked` / `OpenTransactionsTab` serve spec 5.5's "Xem tất cả" row.
  - Constructor gains `observeBudgetMonth: ObserveBudgetMonthUseCase` only (Task 7 adds the rest). Keep the existing `@Suppress("LongParameterList")`.

- [ ] **Step 1: Write the failing tests**
  - Extend the no-amount test with populated `HeroUi`, `BudgetUi.Loaded`, `TrendColumn`, `NetWorthCardUi.Shown(points = …)`, a `recent` transaction, and every new intent and effect.
  - Hero (`runTest`, Turbine where order matters):
    - `with a total budget the hero carries it` (`hero.month == november`, `Loaded(total != null)`).
    - `category budgets only`: `Loaded(total = null, attention = [the WARNING and OVER categories, in order])`.
    - `month change keeps the old hero until both answers arrive`: the base's budget source is a delegating fake whose `observeUpTo(october)` waits on a `CompletableDeferred`. Move to October: `state.month == october`, `state.report?.month == october`, `!state.isLoading`, `hero.month == november` (the report arrives first); complete it → `hero.month == october` with October's report. No emission has `hero.report?.month != hero.month`.
    - `budget error on a new month`: a `StorageException` → `hero.budget == BudgetUi.Failed`, no effect (`expectNoEvents`).
    - `budget error on the same month keeps the last Loaded`.
    - `set budget click → OpenBudgetEditor`; `budget link → OpenBudgetTab`; `recent click → OpenTransaction(id)`; `recent view all → OpenTransactionsTab`.
    - `merchant toggle flips`; `month change resets merchants and buckets` (both expanded flags false after `PreviousMonth`).
    - `net worth points are the last 6 totals` (8-month series).
- [ ] **Step 2: Run** `--tests "*OverviewViewModelHeroTest" --tests "*OverviewViewModelTest"`. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - `today = LocalDate.now(clock)` in the initial state and on `Resumed`.
  - The budget flow lives in the existing `(month, today)` `flatMapLatest` (`OverviewViewModel.kt:64`) inside `retry.collectRuns`, next to the report, so a day change refreshes the per-day line; `ensure` is idempotent. `catchStorage` → `BudgetUi.Failed`, silent; on the same month the last `Loaded` stays.
  - `hero` is set only when the report and the budget both answered for the same month (a `combine` keyed on month, or guarded updates: builder's choice).
  - `moveTo` resets `isBucketListExpanded`, `isMerchantListExpanded` and `selectedMonth`.
  - Keep `onIntent` under 60 lines: the effect-only intents go through a private `effectOf(intent): OverviewEffect?`.
  - Add `// shortcut: five transaction flows on Overview, merge with N8 (roadmap step 30)`.
  - Fixtures in `OverviewScreenTest` and `OverviewScreenshots` pass `today`.
- [ ] **Step 4: Run** `--tests "*Overview*" --tests "*KonsistTest"`, the full checks and `compileDebugScreenshotTestKotlin`. Expected: PASS, every existing Overview test too.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): pair the overview report with its budget`.

### Task 7: ViewModel: trend, recent, accounts, selection

**Files:**
- Modify: `ui/overview/OverviewViewModel.kt`, `OverviewViewModelTestBase.kt` (build the three use cases over the fakes)
- Test: create `.../ui/overview/OverviewViewModelTrendTest.kt`

**Interfaces:**
- Constructor gains `observeMonthTrend: ObserveMonthTrendUseCase`, `observeRecent: ObserveRecentTransactionsUseCase`, `observeAccounts: ObserveAccountsUseCase`.

- [ ] **Step 1: Write the failing tests**
  - `trend follows the viewed month`; `a trend error hides the block silently` (`trend` empty, no effect).
  - `recent only in the current month`: viewing October → `recent` empty and `transactions.recentSubscriptions` does not grow.
  - `recent re-subscribes on a day change`: a row dated 2026-11-16 is not in `recent` on Nov 15; move the clock to Nov 16 and send `Resumed` → it is.
  - `a recent error hides the block silently`.
  - `column select and reset`: `ColumnSelected(september)` → `selectedMonth == september`; `PreviousMonth` → null.
  - `retry restarts trend and recent`: after a storage error and `RetryClicked`, both flows answer again.
- [ ] **Step 2: Run** `--tests "*OverviewViewModelTrendTest"`. Expected: FAIL.
- [ ] **Step 3: Implement.** All three inside `retry.collectRuns`. Trend keyed on month. Recent keyed on (`today`, `month == currentMonth`), `limit = 3`, an empty list outside the current month. Accounts collected once. Errors are silent: the block's list becomes empty.
- [ ] **Step 4: Run** `--tests "*Overview*" --tests "*KonsistTest"`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): load the overview trend and recent rows`.

### Task 8: Split `OverviewScreen` (no visible change)

**Files:**
- Modify: `ui/overview/OverviewScreen.kt`, `ui/overview/component/BucketList.kt`
- Create: `ui/overview/component/OverviewHero.kt` (public `OverviewHero`, the current private `HeroCard`), `ui/overview/component/ViewAllRow.kt` (public `ViewAllRow`, moved from `BucketList.kt`)

- [ ] **Step 1:** Move code only. The `LazyListScope` builders (`retryItem`, `loadingItems`, `emptyItems`, `reportItems`) stay private in `OverviewScreen.kt`. No logic, string or layout change.
- [ ] **Step 2: Run** `--tests "*Overview*" --tests "*KonsistTest"` and `compileDebugScreenshotTestKotlin`. Expected: PASS.
- [ ] **Step 3 (controller, after review): Commit** `refactor(ui): split the overview hero and view-all row into their own files`.

### Task 9: Hero, FAB, removals, empty state, navigation

**Files:**
- Modify: `ui/overview/component/OverviewHero.kt`, `ui/overview/OverviewScreen.kt`, `ui/overview/component/NetWorthFooter.kt`, `ui/navigation/OverviewEntries.kt`, `ui/navigation/NavKeys.kt` (the `EditBudget` KDoc at ~108: it now also opens over Overview), the 4 `strings.xml`
- Create: `ui/overview/logic/OverviewHeroRules.kt` (pure functions below)
- Test: `.../ui/overview/OverviewScreenTest.kt` (extend; a new `OverviewHeroScreenTest.kt` if it nears 600 lines), `.../ui/overview/logic/OverviewHeroRulesTest.kt`, `.../ui/navigation/BudgetNavigationTest.kt` (create or extend)

**Interfaces:**
- `fun isHeroStale(state: OverviewState): Boolean = state.hero != null && state.hero.month != state.month`.
- `fun budgetForBlocks(state: OverviewState): BudgetUi.Loaded? = (state.hero?.budget as? BudgetUi.Loaded)?.takeIf { state.hero.month == state.month }`. Blocks 2 and 3 read only this, so they never show another month's budget.
- `OverviewRoute` gains `onOpenBudgetEditor: () -> Unit`, `onOpenBudgetTab: () -> Unit`, `onOpenTransaction: (String) -> Unit`, `onOpenTransactionsTab: () -> Unit`, wired in `overviewEntry` to `openBudgetEditor(backStack)`, `selectTab(backStack, Budget)`, `openEditor(backStack, id)`, `selectTab(backStack, Transactions)`.

Strings (vi / en / ja / zh-rCN):
- `overview_can_spend`: Còn tiêu được / Left to spend / 使える残り / 还可花费
- `overview_set_budget`: Đặt ngân sách tháng / Set a monthly budget / 月の予算を設定 / 设置月度预算
- `overview_net_worth_today`: Tài sản ròng hôm nay / Net worth today / 今日の純資産 / 今日净资产 (replaces the footer's title key; delete the old key if orphaned)
- `overview_net_worth_trend_cd`: Tài sản ròng 6 tháng gần nhất / Net worth, last 6 months / 直近6か月の純資産 / 最近6个月净资产
- `overview_empty`: Chưa có giao dịch nào. Bấm Ghi chi tiêu để ghi khoản đầu tiên. / No transactions yet. Tap Add expense to record your first one. / まだ取引がありません。「支出を記録」で最初の1件を記録しましょう。 / 还没有交易。点击“记一笔支出”记录第一笔。 **[C]** It names the FAB instead of "the button below", because with the listener off a different button sits right under the text. The en/ja/zh button name must match `overview_add_expense` in that locale.
- Delete in all 4 locales: `overview_transfer`, `overview_add_cd`, and any other key this task orphans (lint tells).

- [ ] **Step 1: Write the failing tests**
  - Rules: `isHeroStale` true only when `hero.month != month`; `budgetForBlocks` null while stale or `Failed`.
  - Path A (total budget, current month, NORMAL): label "Còn tiêu được", figure = `leftOf`, per-day line, bar, small print "Đã chi … / …". OVER: label "Vượt" with `scheme.error`, figure = `overByOf`. Past month NORMAL: "Còn lại", no per-day line, no marker.
  - Path B current month: "Đã chi" and the "Đặt ngân sách tháng" action; click → `SetBudgetClicked`. Path B past month, or `BudgetUi.Failed`: no action.
  - No transaction ever with a total budget: the Empty state's hero is Path A with spent 0.
  - First load with `report` set and `hero == null`: the hero slot is the skeleton.
  - Footer: title "Tài sản ròng hôm nay"; a delta chip for `change`, none when null; a sparkline with its description when `points.size >= 2`.
  - FAB in every state (body unknown, Loading, Empty, Report, Retry); click → `onAddTransaction(EXPENSE)`. No top-bar "+" node. No "Chuyển tiền" button.
  - `last row clears the FAB at font 2`: `fontScale = 2f`, scroll to the end; the last item's bottom ≤ the FAB's top + 1px.
  - Empty: text `overview_empty`, no add button; listener off → "Bật bắt thông báo" stays.
  - Nav (pure back-stack): `[Overview]` → `openBudgetEditor` → `[Overview, EditBudget(null)]` → `closeBudgetEditor` → `[Overview]`.
- [ ] **Step 2: Run** the focused tests. Expected: FAIL.
- [ ] **Step 3: Implement** per spec 5.1, 5.8, 5.9. The hero reads `state.hero` (`populated()` fixtures set it). It dims by `isHeroStale`, not `isLoading`. The FAB sits in a `Box` around the existing `Column`, `Alignment.BottomEnd`, padding end `lg`, bottom `lg + contentPadding.bottom`; its height comes from `onSizeChanged`, and the `LazyColumn` bottom padding adds it plus `lg`. The skeleton measures the Path B card, as today.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, `lintDebug`, then the full checks and `compileDebugScreenshotTestKotlin`. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): budget-aware overview hero and floating add button`.

### Task 10: Budget pace math, "Cần chú ý", and the pace card

**Files:**
- Create: `ui/overview/logic/BudgetPace.kt`, `ui/overview/component/AttentionBlock.kt`
- Modify: `ui/overview/component/PaceCard.kt`, `ui/overview/OverviewScreen.kt`, the 4 `strings.xml`
- Test: `.../ui/overview/logic/BudgetPaceTest.kt`, `.../ui/overview/component/AttentionBlockTest.kt`, `.../ui/overview/component/PaceCardTest.kt` (create or extend)

**Interfaces:**
- `fun paceAt(available: Long, day: Int, length: Int): Long` = `Math.multiplyExact(available, day.toLong()) / length`. `fun pacePoints(available: Long, length: Int): List<Long>` for d = 1..length.
- `sealed interface PaceVerdict { data object OnPace; data class Faster(val by: Long); data class Slower(val by: Long) }`, `toString()` hides `by`. `fun paceVerdictOf(spentSoFar: Long, available: Long, today: LocalDate): PaceVerdict?`: null when `available <= 0`; D = `spentSoFar − paceAt(available, today.dayOfMonth, today.lengthOfMonth())`; `|D| × 100 < available` (exact; overflow means "not on pace") → `OnPace`; D > 0 → `Faster(D)`; else `Slower(−D)`.
- `AttentionBlock(attention: List<BudgetStatus>, uncategorizedCount: Int, categoriesById: Map<String, Category>, onCategoryClick: (String) -> Unit, onUncategorizedClick: () -> Unit, onBudgetLink: () -> Unit, modifier: Modifier = Modifier)`.
- `PaceCard(pace, dayCount, hasFutureRows, isCurrentMonth, today: LocalDate, budgetAvailable: Long?, modifier = Modifier)`. `budgetAvailable` = the total's `available` from `budgetForBlocks(state)`, else null. The legend's `isDashed` becomes `enum class LegendStyle { Solid, Dashed, Dotted }`; the Dotted sample uses round caps, dash 0.1dp and `chartDotGap`, like the chart.

Strings:
- `overview_attention`: Cần chú ý / Needs attention / 要確認 / 需要注意. The action label reuses `tab_budget`.
- `overview_uncategorized` (plurals): %d giao dịch chưa phân loại / one: %d uncategorized transaction, other: %d uncategorized transactions / 未分類の取引 %d 件 / %d 笔未分类交易
- `overview_pace_on`: Đúng nhịp ngân sách / On budget pace / 予算ペース通り / 符合预算节奏
- `overview_pace_faster`: Chi nhanh hơn nhịp ngân sách %1$s / %1$s ahead of budget pace / 予算ペースより %1$s 速い / 比预算节奏快 %1$s
- `overview_pace_slower`: Chi chậm hơn nhịp ngân sách %1$s / %1$s behind budget pace / 予算ペースより %1$s 遅い / 比预算节奏慢 %1$s
- `overview_same_period_last_month`: Cùng kỳ tháng trước / Same period last month / 先月の同時期 / 上月同期. "Tháng này" reuses `overview_pace_legend_this`.
- `overview_pace_legend_budget`: Nhịp ngân sách / Budget pace / 予算ペース / 预算节奏

- [ ] **Step 1: Write the failing tests**
  - Pace math: `paceAt day 1 and the last day` (3_000_000, 30 days → 100_000 and 3_000_000); `faster`; `slower`; `on pace under 1%` (D = 29_999 with 3_000_000 → OnPace; D = 30_000 → Faster); `no verdict when available <= 0`; `large available does not overflow` (`Long.MAX_VALUE / 31`, day 31 of 31 → equals available); `toString hides the amount`.
  - Attention: `at most 3 rows`; `categories before uncategorized` and no uncategorized row with 3 categories; uncategorized click → `BucketClicked(ReportFilter.Uncategorized)`; category click → `BucketClicked(ByCategory(id))`; `hidden when empty` (no header); action click → `BudgetLinkClicked`; `no rows while the hero is stale` (screen test with `hero.month != month`).
  - Pace card: the Faster / Slower / OnPace sentence in the current month with a total budget; the old % sentence in a past month and with no total budget; the stat pair values; "—" and no chip when `lastMonth` is empty; the "Nhịp ngân sách" legend only with `budgetAvailable > 0`; day labels "1", "15" and the last day.
- [ ] **Step 2: Run** the focused tests. Expected: FAIL.
- [ ] **Step 3: Implement** per spec 5.2 and 5.3. `BudgetRow` without a marker. The dotted series is `ChartSeries(pacePoints(available, length), ChartLine.Dotted)`.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, `lintDebug`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): add the attention block and the budget pace line`.

### Task 11: Buckets, recent, trend, merchants

**Files:**
- Modify: `ui/overview/component/BucketList.kt`, `MerchantList.kt`, `ui/overview/logic/OverviewMoney.kt`, `ui/overview/OverviewScreen.kt`, `ui/budgetedit/component/ThresholdChips.kt:36`, the 4 `strings.xml`
- Create: `ui/overview/component/RecentBlock.kt`, `ui/overview/component/TrendBlock.kt`
- Test: `.../ui/overview/logic/OverviewMoneyTest.kt`, `.../ui/overview/component/BucketListTest.kt`, `RecentBlockTest.kt`, `TrendBlockTest.kt`, `MerchantListTest.kt` (create or extend)

**Interfaces:**
- `fun topShareOf(buckets: List<BucketTotal>): Int?` in `OverviewMoney.kt`: null when the positive total is 0; else top-3 positive sum × 100 / positive total with `BigDecimal` and `RoundingMode.DOWN`.
- `RecentBlock(recent: List<Transaction>, accounts: List<Account>, onRowClick: (String) -> Unit, onViewAll: () -> Unit, modifier: Modifier = Modifier)`. A row is clickable only when `isOpenableFromSearch(usableIds)` (`ui/search/logic/SearchOpenRule.kt`), `usableIds` = ids of `accounts.filter(Account::isUsable)`, as Search does.
- `TrendBlock(trend: List<TrendColumn>, viewedMonth: YearMonth, selectedMonth: YearMonth?, onSelect: (YearMonth) -> Unit, modifier: Modifier = Modifier)`. The reading line shows `selectedMonth` if it is in `trend`, else `viewedMonth`.

Strings:
- `overview_bucket_count` (plurals): %d nhóm / one: %d group, other: %d groups / %d グループ / %d 个分组
- `overview_bucket_top_share` (plurals on N): %1$d nhóm, 3 nhóm đầu chiếm %2$d%% / other: %1$d groups, top 3 take %2$d%% / %1$d グループ、上位3つで %2$d%% / %1$d 个分组，前 3 个占 %2$d%%
- `overview_share_bar_cd`: Tỉ lệ chi theo nhóm / Spending share by group / グループ別の支出割合 / 按分组的支出占比
- `overview_recent`: Giao dịch gần đây / Recent transactions / 最近の取引 / 最近交易
- `overview_view_all`: Xem tất cả / View all / すべて表示 / 查看全部
- `overview_trend_title`: Thu trừ chi 6 tháng / Income minus spending, 6 months / 6か月の収支 / 6 个月收支
- `overview_trend_over` (plurals on N): %1$d trong %2$d tháng chi nhiều hơn thu / other: Spent more than earned in %1$d of %2$d months / %2$d か月中 %1$d か月で支出が収入を超過 / %2$d 个月中有 %1$d 个月支出多于收入
- `overview_trend_none`: Không tháng nào chi nhiều hơn thu / No month spent more than it earned / 支出が収入を超えた月はありません / 没有支出多于收入的月份
- `overview_trend_reading`: %1$s · Ròng %2$s · Thu %3$s · Chi %4$s / %1$s · Net %2$s · Income %3$s · Spent %4$s / %1$s · 純額 %2$s · 収入 %3$s · 支出 %4$s / %1$s · 净额 %2$s · 收入 %3$s · 支出 %4$s
- `overview_trend_column_cd`: %1$s, ròng %2$s / %1$s, net %2$s / %1$s、純額 %2$s / %1$s，净额 %2$s
- `overview_trend_column_negative_cd`: %1$s, ròng âm %2$s / %1$s, net minus %2$s / %1$s、純額マイナス %2$s / %1$s，净额负 %2$s. **[C]** Spec 5.6 wants "ròng âm 1.200.000 đồng": a negative net passes its absolute value with this key, so TalkBack never reads a bare minus sign.
- Move `overview_share` callers (Overview buckets, `ThresholdChips.kt:36`) to `percent`, then delete `overview_share` (branch-1 review B-2). Delete `overview_buckets_empty` if orphaned.

- [ ] **Step 1: Write the failing tests**
  - `topShareOf`: 5 buckets → floored percent; all ≤ 0 → null; a positive total near `Long.MAX_VALUE` does not overflow the × 100.
  - Buckets: 3 rows collapsed and "Xem tất cả (2)" with 5; one share-bar segment per positive bucket; caption "5 nhóm, 3 nhóm đầu chiếm 82%" and "2 nhóm"; a chip per row from `bucketsSamePeriodLastMonth`, none when the bucket is missing there, none at all with `hasFutureRows`; hidden with no positive bucket.
  - Recent: 3 rows with account subtitles; tap → `RecentClicked(id)`; an ADJUSTMENT row is not clickable; "Xem tất cả" → `RecentViewAllClicked`; hidden in a past month or with no row.
  - Trend: hidden with fewer than 2 `hasRows`; K of N sentence and the K = 0 sentence; the reading line for the viewed month, then for a tapped column; a stale `selectedMonth` falls back to the viewed month; per-column description (negative uses `overview_trend_column_negative_cd`), role Button, `selected`; no amount node inside the chart box.
  - Merchants: 3 rows collapsed, up to 5 expanded via `ToggleMerchants`.
- [ ] **Step 2: Run** the focused tests. Expected: FAIL.
- [ ] **Step 3: Implement** per spec 5.4–5.7. `TOP_BUCKETS` 5 → 3. Recent rows map like `SearchScreen.kt:179-230` (`moneyKindOf`, `rowSubtitle`, account `displayName`). Trend: `ChartColumn(net, formatShortMonth(month), isCurrent = month == shownMonth)` with `ColumnSelection`; reading line via `formatMonthYear` and `moneyString` in the sentence.
- [ ] **Step 4: Run** the focused tests, `*KonsistTest`, `lintDebug`, then the full checks. Expected: PASS.
- [ ] **Step 5 (controller, after review): Commit** `feat(ui): add top buckets, recent rows, the six-month trend and top merchants`.

### Task 12: Docs, screenshots, gate

**Files:**
- Modify: `docs/design-system.md` per spec 6 "docs updates": rows for the chart additions, `ColumnSelection`, `FinoteSection` action, `FinoteFab`, the moved `BudgetRow`, `BudgetSmallPrint`, `BudgetPerDayLine`; the `BalanceHeroCard` row; the money color rule; the line chart rule; the FAB rule; the D3 gap rows (FAB to list end, chip in a row, sparkline in the footer, reading line under the chart); the `chartDotGap` and `fabHeight` sizes.
- Modify: `docs/superpowers/specs/2026-11-27-budget-design.md:33,159` (point to the FAB rule).
- Modify: `docs/superpowers/specs/2026-12-16-overview-redesign-design.md` sections 3 "Branches" and 8: one line each that on 2026-12-17 Toàn merged branches 2–6 into `feature/overview-redesign`, with this plan's path.
- Modify: `docs/roadmap.md:162` row 20f: branch column → `chore/ds-display-additions`, `feature/overview-redesign`; note "6 nhánh" → "2 nhánh (nhánh 2–6 gộp ngày 2026-12-17)", add a link `[plan 2](superpowers/plans/2026-12-17-overview-redesign.md)`.
- Modify: `app/src/screenshotTest/kotlin/.../ui/overview/OverviewScreenshots.kt`: Overview in loading, empty, populated with a budget, populated without one, past month.

- [ ] **Step 1:** Edit the docs. Every row matches the real signature.
- [ ] **Step 2:** Add the Overview screenshot cases, run `updateDebugScreenshotTestDefaultTestSuite`, list every new or changed PNG with `git status`.
- [ ] **Step 3 (controller):** Open every new or changed PNG and check it against the [mock](https://claude.ai/artifact/Um5x89WMUKsWbEeiWfT2iK) and the Screen checklist in `docs/design-system.md`. Existing `BalanceHeroCard` references must not change.
- [ ] **Step 4:** Run `qualityGate`. Expected: `exit_status` 0.
- [ ] **Step 5 (controller, after review): Commit** `docs: document overview redesign components` and `test(ui): add overview redesign screenshots`.
