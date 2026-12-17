# Overview redesign and eight design-system additions

Date 2026-12-16. Base: `dev` @ `7f6a1b86`. Input: [brief](../../briefs/2026-12-11-overview-redesign-brief.md) (written at `566a1ad`), a reviewer check of the brief against code, and 13 answers from Toàn on 2026-12-16 (marked **[T]**). Claude's own calls are marked **[C]**. Brief section 9 answers are marked **[Q1]…[Q9]**.

## 1. Intent

Overview should answer in three seconds: "how much can I still spend this month, and is anything wrong?" Analysis comes after. Today the screen reads no budget, the pace card has no budget line and no day labels, there is no multi-month trend, bucket and merchant lists show 5 rows each, and the add actions sit in a top-bar `+` and a two-button row.

Who it serves (role play, not user data):

- Minh, has a budget: wants "còn tiêu được" as the biggest number on top.
- Lan, cash, no budget: wants the add button near the thumb and a screen that still makes sense without a budget.
- Tuấn, irregular income: wants to see which months spent more than they earned, and which groups grew by how much.

## 2. Goals, non-goals, anti-goals

Goals:

- G1. A budget-aware hero card that says exactly what the Budget tab's total card says for the same month: same word, same color, same number, same per-day line, same bar, same small print **[T: Q5 "theo wordOf như màn Ngân sách"]**.
- G2. A "Cần chú ý" block for categories near or over their budget, plus uncategorized rows.
- G3. A pace card with a budget line, a two-figure comparison, and day labels.
- G4. Top 3 buckets with a share bar and same-period change chips; top 3 merchants.
- G5. Recent transactions (when viewing the current month) and a 6-month income-minus-expense chart with a reading line.
- G6. One floating "Ghi chi tiêu" button on Overview. The top-bar `+` and the `ActionButtons` row go away.
- G7. Eight design-system pieces (section 6), each documented in `docs/design-system.md`.

Non-goals:

- No change to the Budget, Transactions, or Net worth screens except moving shared budget code to common (branch 3). Transactions keeps its top-bar `+` **[T]**.
- No Room schema change. One new DAO query, no new column. If a column turns out to be needed, stop and ask.
- No widget, notification, or onboarding change.
- No "x lần trong tháng" on merchants; `MerchantTotal` stays as it is **[Q7]**.
- No daily net-worth series. The sparkline uses monthly points.

Anti-goals (a failure even if it builds):

- Overview and the Budget tab show two different words, colors, or numbers for one budget state.
- Any amount drawn inside a chart.
- Color as the only signal (a chip without an arrow, a state color without its word).
- A money amount, merchant name, or account number in `toString()`, a log, or a crash report.
- The hero card changing path (A ↔ B) or showing one month's report next to another month's budget.

## 3. Approaches

Floating button:

- **Picked [T]: `OverviewScreen` draws `FinoteFab` in its own `Box`, aligned bottom-end over the list.** No change to `FinoteScaffold`.
- Rejected: a `floatingAction` slot on `FinoteScaffold` (brief 5 H). That scaffold is the single nav-host scaffold for every tab (`FinoteNavHost.kt:73-84`); the slot would need to know which page is on top, fade with the page transition, and hide under pushed pages and sheets.

Six-month totals:

- **Picked [T]: a new use case over `ObserveReportInputUseCase(month−5, month)` and `BudgetReports.between(...)`.** Each column is a real `MonthReport`, so the viewed month matches the hero by construction.
- Rejected: `ReportCalculator.totals(rows, accountId)`. It applies no month rule and no ignored-account rule.

Budget wording:

- **Picked [T]: reuse the Budget tab's code.** `ui/budget/logic/BudgetWording.kt` moves to `ui/common/format/`; `BudgetSmallPrint`, `BudgetRow`, and the per-day line move to `ui/common/component/finance/`. The brief's own formulas (per-day floored to thousands, marker at today/days, "Đã dùng P% ngân sách Y") are dropped.

Branches:

- **Picked [T]: the six branches of brief section 7, with branch 3 changed** (no scaffold slot; moves the budget code to common). Fewer, larger branches were rejected for review size.

**[T 2026-12-17]** Toàn merged branches 2–6 (section 8) into one branch, `feature/overview-redesign`, to save tokens. Plan: [2026-12-17-overview-redesign](../plans/2026-12-17-overview-redesign.md).

## 4. Constraints from the code

- `OverviewScreen.kt` is 397 lines; the limit is 400 (`ResponsibilityKonsistTest.kt:66-95`). Composables cap at 80 lines, `*Screen` composables at 120. Every block lives in its own file under `ui/overview/component/` before anything is added.
- `ui.common` must not import a feature package (`LayerDependencyKonsistTest.kt:82`). `BudgetRow` imports `ui.budget.logic` and calls `BudgetSmallPrint` (`BudgetRow.kt:90`), so `BudgetWording`, `BudgetSmallPrint`, `BudgetRow`, and `PerDayLine` (private in `BudgetTotalCard.kt:132`, made public as `BudgetPerDayLine`) move together. The Budget tab then imports them from common.
- Lint runs with `warningsAsErrors` and UnusedResources. Strings orphaned by this work are deleted in all 4 locales in the same branch: `overview_transfer`, `overview_buckets_empty` if nothing else uses it, and the empty-state add label if nothing else uses it.
- Every new string exists in all 4 `strings.xml`. Every amount goes through `MoneyText`.
- Money is `Long` VND, exact math (`Math.addExact`, `multiplyExact`). No `Double` for amounts.
- `ObserveBudgetMonthUseCase(month)` runs `EnsureBudgetMonthUseCase` for the current month. Ensure is idempotent (checks `isSetUp` before and inside a `BEGIN IMMEDIATE` write; unique index on `(monthYear, categoryId)`), so a second caller is safe. If ensure throws, the whole flow fails: Overview treats it as a budget error (5.9).
- `BudgetMonth.categories` is already sorted: no-percent first, then percent down, spent down, category order (`ObserveBudgetMonthUseCase.kt:59-64`).
- No feature-to-feature import rule exists; Search already imports `ui.transactions.logic`.

## 5. The screen

Frame unchanged: `FinoteLargeTopBar` (now with no actions), `MonthSwitcher` pinned under it, `LazyColumn` with `xl` between blocks and `lg` side margin drawn once. The nav bar is drawn by `FinoteNavHost`.

```
┌ Tổng quan ───────────────────┐
│ ‹  Tháng 12, 2026  ›         │
│ ┌ 1 Hero ──────────────────┐ │
│ │ Còn tiêu được            │ │
│ │ 3.240.000 đ              │ │
│ │ Khoảng 202.000 đ mỗi ngày│ │
│ │ ▓▓▓▓▓▓▓░░|░░░░  (marker) │ │
│ │ Đã chi 4.760.000 / 8.000.000 │
│ │ ↑ Thu …   Ròng …         │ │
│ │ Tài sản ròng hôm nay  ▲chip ~spark │
│ └──────────────────────────┘ │
│ 2 Cần chú ý      Ngân sách › │
│ 3 Nhịp chi                    │
│ 4 Chi theo nhóm (top 3)      │
│ 5 Giao dịch gần đây          │
│ 6 Thu trừ chi 6 tháng        │
│ 7 Nơi chi nhiều nhất (top 3) │
│                 [+ Ghi chi tiêu] │
└──────────────────────────────┘
```

Block order and visibility:

| # | Block | Shown when |
|---|---|---|
| 1 | Hero | Always (skeleton while loading) |
| 2 | Cần chú ý | At least one item (5.2) |
| 3 | Nhịp chi | As today: in `Content.Report` |
| 4 | Chi theo nhóm | `report.buckets` has an entry with amount > 0 |
| 5 | Giao dịch gần đây | Viewing the current month **[Q4]** and at least one row |
| 6 | Thu trừ chi 6 tháng | At least 2 of `month−5..month` have `hasRows` **[Q6]** (5.6) |
| 7 | Nơi chi nhiều nhất | `report.merchants` not empty |
| — | Floating button | Always: every month, every state; does not hide on scroll **[Q5]** |

Words in quotes are Vietnamese strings; each new one gets a key in all 4 locales.

### 5.1 Hero

`BalanceHeroCard` gains three optional parameters **[C]**: `labelColor: Color = onSurface` (today's label color, `BalanceHeroCard.kt:60`), `amountColor: Color = onSurface`, and `body: (@Composable () -> Unit)? = null`, drawn between the big figure and the Thu/Ròng lines. Defaults keep every current caller unchanged. The figure keeps its `MonthSlideContent` slide.

**Path A, the month has a total budget** (`budget.total != null`). Same logic as `BudgetTotalCard.kt:51-63` **[T]**:

- `word = wordOf(total)`. Label: `word` if not null ("Hết", "Vượt", "Sắp hết": existing keys), else "Còn tiêu được" (new key) in the current month and "Còn lại" (`budget_left_label`) in a past month **[T]**.
- Label color: `scheme.error` for Hết and Vượt, `colors.warning.color` for Sắp hết, else default. **[T: Q1 says "giống chữ Vượt của màn Ngân sách"; Q5 says follow the Budget tab. The Budget tab uses `scheme.error`, so the hero does too.]**
- Figure: `overByOf(total)` when Vượt, else `leftOf(total) ?: 0`. `MoneyKind.Neutral`; color `scheme.error` when Hết or Vượt, else default (via `amountColor`).
- `body`: `BudgetPerDayLine(perDayOf(total, today))` in the current month when not null; `FinoteProgressBar(fraction = fractionOf(total), tone = toneOf(total.state), marker = todayMarkerOf(today, isCurrentMonth))`; `BudgetSmallPrint(total)` ("Đã chi X / Y", plus the carry line).
- Thu and Ròng stay **[T]**.

**Path B, no total budget** (including "category budgets but no total" **[T]**):

- Label "Đã chi", figure `report.expense`, Thu and Ròng: as today.
- Current month only **[T]**: `body` is a text action "Đặt ngân sách tháng" (new key, `primary`, chevron, the FinoteChip touch approach of 6 G). Intent `SetBudgetClicked` → effect `OpenBudgetEditor` → route callback `onOpenBudgetEditor` → push `EditBudget()` over Overview **[C]**. Not shown when the budget flow failed (5.9).

**No transaction ever** but a total budget set: Path A with spent 0; Thu and Ròng 0 **[C]**.

**Footer** (both paths): today's footer text becomes "Tài sản ròng hôm nay" (new key). It shows the total, `FinoteDeltaChip(amount = change, percent = null)` with tone Good for change > 0, Bad for < 0, Neutral for 0, no chip when `change == null`, and `FinoteSparkline(points)` in the same tone. The chip replaces the existing change line. `NetWorthCardUi.Shown` gains `points = series.takeLast(6).map { it.total }`, built in `cardOf` (`OverviewViewModel.kt:192`); no use case change. Footer hidden and tap behavior as today.

**Loading and month change [C]:**

- The ViewModel exposes the hero as one value, `hero: HeroUi?` = (report, budget) for one month. It is set only when both the report and the budget flow have answered for that month (budget: value or error).
- First load: skeleton until `hero` is set. The skeleton keeps today's approach: the real card is measured invisibly under it, here the Path B card.
- Month change: the previous `hero` stays on screen, dimmed with today's dim treatment (`OverviewScreen.kt:188-194`), until the new pair is complete; then it swaps in one frame. The hero dims while `hero.month != state.month`, not while `isLoading` (which turns false as soon as the report alone arrives). A test covers "report arrived, budget not yet": the hero is still the old month, dimmed. A report and a budget from two different months are never on screen together.

### 5.2 Cần chú ý

- Header `FinoteSection(title = "Cần chú ý", action = SectionAction("Ngân sách", onClick))`. Intent `BudgetLinkClicked` → effect `OpenBudgetTab` → callback `onOpenBudgetTab` → the existing `selectTab(Budget)`. The Budget tab shows its own month (the current one), not the viewed one **[C]**.
- Rows, at most 3, in one card built with `FinoteRowList` / `finoteRowItems` (Screen checklist):
  1. Category budgets with `state != NORMAL`, in `BudgetMonth.categories` order **[C]**. The total budget is not a row (it is the hero). Each row is `BudgetRow` (moved to common) without the marker. Tap: the existing `BucketClicked(ReportFilter.ByCategory(categoryId))`.
  2. "N giao dịch chưa phân loại" when N > 0 (plural string), `FinoteListRow` with a chevron. N = `MonthReport.uncategorizedCount`, the number of EXPENSE and REFUND rows of the month whose category is unknown (the `bucketOf` rule), counted in `monthReport` **[C]**. Tap: `OpenReport(month, ReportFilter.Uncategorized)`.
- Category rows first; if three exist, the uncategorized row is dropped **[C]**.
- No items: the block, header included, is hidden.
- Applies with or without a total budget **[T]**. A past month uses that month's `BudgetMonth`.

### 5.3 Nhịp chi

Existing `PaceCard`, extended.

- Budget pace for day d: `paceAt(d) = available × d / len` (exact multiply, then floor division), d = 1..len, len = days in the month. The sentence and the chart line use this one function **[C]**.
- Main sentence:
  - Total budget, `available > 0`, current month **[T]**: D = `pace.thisMonth.last() − paceAt(today.dayOfMonth)`. If `|D| × 100 < available` (under 1% of available) → "Đúng nhịp ngân sách". D > 0 → "Chi nhanh hơn nhịp ngân sách X"; D < 0 → "Chi chậm hơn nhịp ngân sách X"; X = `|D|`. Three new keys.
  - Past month, or no total budget, or `available <= 0`: today's % sentence, unchanged **[Q2]**. (In a past month the hero already says Hết, Vượt, or Còn lại.)
- `FinoteStatPair`: first "Tháng này" = `pace.thisMonth.last()` with `FinoteDeltaChip(amount = thisMonth.last − lastMonth.last, percent = pace.percent)`, tone Bad when up, Good when down, Neutral at 0. Second "Cùng kỳ tháng trước" = `pace.lastMonth.last()`. When `lastMonth` is empty: second shows "—" and there is no chip **[C]**.
- Chart: a third line `ChartLine.Dotted` (`colors.warning.color`, dotted) with points `paceAt(1..len)`, only with a total budget and `available > 0`. The legend gains "Nhịp ngân sách"; `LegendEntry` gains a dotted style **[C]**.
- Day labels 1, 15, and the last day under the chart (6 D). The future-rows note stays.

### 5.4 Chi theo nhóm

- `TOP_BUCKETS` 5 → 3. Expand and collapse in place stays (`ToggleBuckets`).
- `FinoteShareBar` above the rows: one segment per bucket with amount > 0, in bucket order, in each row's swatch color. Uncategorized and Fees share the muted swatch; the 2dp gap separates them **[C]**. Caption "N nhóm, 3 nhóm đầu chiếm P%": N = buckets with amount > 0, P = top-3 positive sum × 100 / `positiveTotal`, floored. When N ≤ 3 the caption is "N nhóm".
- Each row: amount, "P%", and `FinoteDeltaChip(amount = this − samePeriodLast, percent = null)`. Tone Bad when up, Good when down, Neutral at 0 **[C]**. No chip when the bucket had no entry in last month's same period, and no chip in any row when `report.hasFutureRows` (unequal periods) **[C]**.
- Same period: `MonthReport.bucketsSamePeriodLastMonth: Map<ReportFilter, Long>`, built in `monthReport` from the previous month's entries. One rule serves the chips and the pace line ("Cùng kỳ tháng trước"): the last `lastDays` days, `lastDays = min(cutoff, length of the previous month)`, where `cutoff` is today's day of month in the current month and the viewed month's length in a past month. So a bucket baseline and the pace baseline are the same days of the same month. The input already holds month−1, so there is no new query. **[T 2026-12-17]** one baseline for chips and pace.
- "Xem tất cả (N)": N = hidden count, as today (`BucketList.kt:70`).
- No bucket with amount > 0: block hidden.

### 5.5 Giao dịch gần đây

- Shown only when viewing the current month **[Q4]**. It is "recent", not "this month": on the 1st it may show last month's rows **[C]**.
- Source **[T]**: `ObserveRecentTransactionsUseCase(limit = 3)` on a new DAO query `observeRecent(limit: Int, endExclusive: Long)`: `deletedAt IS NULL AND timestamp < :endExclusive`, ordered like `observeTransactions` (`timestamp DESC, createdAt DESC, id DESC`), `LIMIT :limit`. `endExclusive` = start of tomorrow in the report zone. The ViewModel re-subscribes when `today` changes, so a row added after subscribing still shows, and a row dated tomorrow or later is skipped. Excluded-from-analytics rows show, as on the Transactions tab.
- Header `FinoteSection("Giao dịch gần đây")`. Rows are `TransactionRow` in `FinoteRowList` / `finoteRowItems`, built with the existing `ui/transactions/logic` helpers (`moneyKindOf`, `rowSubtitle`, fallbacks), the way `SearchScreen.kt:209-230` does. No move of the mapping **[C]**. Account names for the subtitle come from the accounts flow Search uses.
- Tap a row: intent `RecentClicked(id)` → effect `OpenTransaction(id)` → callback `onOpenTransaction` → push `EditTransaction(id)` **[T]**.
- A last row "Xem tất cả" (no count) opens the Transactions tab **[C]**.
- No row: block hidden.

### 5.6 Thu trừ chi 6 tháng

- `MonthReport` gains `hasRows: Boolean`: the month has at least one kept row (`keptRows` rules). This holds for a month with only fee-less transfers, even though its income and expense are 0.
- Columns: months `month−5..month`, oldest left, viewed month last. Each column's net is `income − expense` of that month's `MonthReport`. Leading months with `hasRows == false` are dropped. The block is hidden when fewer than 2 of the six months have `hasRows` **[Q6]**. This is the one visibility rule.
- Sentence **[T]**: K = shown columns with net < 0, N = shown columns. The unfinished current month counts **[C]**. K > 0: "K trong N tháng chi nhiều hơn thu". K = 0: "Không tháng nào chi nhiều hơn thu" (true even when a column nets 0) **[C]**.
- Selection: state `selectedMonth: YearMonth?`, intent `ColumnSelected(month)`. Null means the viewed month. It resets to null on month change. The selected column is drawn with the existing `ChartColumn.isCurrent` (primary, or expense when negative).
- Reading line under the chart (not inside it): "Tháng 10, 2026 · Ròng −1.200.000 đ · Thu 9.000.000 đ · Chi 10.200.000 đ". Month via `formatMonthYear`, amounts via `MoneyText`. X labels under the columns keep `formatShortMonth`.
- TalkBack per column: "Tháng 10, 2026, ròng âm 1.200.000 đồng", role Button, `selected` state.

### 5.7 Nơi chi nhiều nhất

- 3 rows collapsed, up to 5 (`TOP_MERCHANTS`) expanded. New intent `ToggleMerchants` and state `isMerchantListExpanded`; both reset on month change like buckets.
- `ViewAllRow` moves from `BucketList.kt` (private) to its own file in `ui/overview/component/`.
- No secondary "x lần" line **[Q7]**.

### 5.8 Floating button and removals

- `FinoteFab(text = stringResource(overview_add_expense), iconRes = ic_add, onClick = { onAddTransaction(EXPENSE) })` **[C]**. Placed bottom-end in the `Box`, `lg` from the end and `lg` above `contentPadding.bottom`.
- `contentPadding.bottom` includes the snackbar reserve (`FinoteScaffold.kt:63-67`). So when a snackbar shows, the FAB moves up above it, the same way the list's bottom space moves. It follows the padding value with no animation of its own **[C]**.
- The FAB's height is measured (`onSizeChanged`). The `LazyColumn` bottom padding adds measured height + `2 * lg` (the FAB's margin under it and the same again as a gap above it), so the last row clears the FAB at every font size.
- At 200% font the FAB grows to fit; its text may wrap to two lines but is never cut.
- Removed: the top-bar `+` and `ActionButtons`. "Chuyển tiền" stays reachable through cash entry's `TypeRow` (TRANSFER) **[Q9]**.
- Empty state **[T]**: drop only the add button. The listener-off "Bật bắt thông báo" button stays (with `onOpenSetup` and `isListenerOff`). The text becomes a new Overview key that points to the button below; `transactions_empty` stays for the Transactions tab.

### 5.9 States

| State | Behavior |
|---|---|
| Loading | Hero skeleton (5.1), then `FinoteSkeletonList` 3 rows. FAB shown |
| No transaction ever | `emptyItems` without the add button; capture button stays; FAB shown |
| No total budget | Path B; block 2 keeps category rows and uncategorized; no budget line |
| Past month | Label per 5.1 ("Còn lại" when there is no state word); no per-day; no marker; no "Đặt ngân sách tháng"; no block 5 |
| Error loading a new month | `FinoteErrorState`, unchanged; FAB shown |
| Reload error, same month | Keep data, snackbar, unchanged |
| Budget flow error | Silent: no snackbar, no `LoadFailed`. Same month: keep the last budget (the net worth card's same-key rule). New month: Path B **without** "Đặt ngân sách tháng" **[C]** |
| Trend or recent flow error | That block is hidden, silently **[C]** |
| Dark, font 200% | Screenshots; no amount cut off |

## 6. Design-system additions

Each follows "Add a token or a component" in `docs/design-system.md`: one file in the right group, tokens only, `@FinotePreviews` and `@PreviewTest`, strings from resources.

New size tokens in `FinoteSizes` **[C]**: `chipHeight` 24, `shareBarHeight` 12 **[T]**, `sparklineWidth` 56, `sparklineHeight` 24, `fabHeight` 56. The sparkline stroke uses the existing chart stroke token. The FAB corner uses `shapes.md` (16), as `FinoteButton` does.

| Piece | Group | API | Rules |
|---|---|---|---|
| A. `FinoteDeltaChip` | `display/` | `(amount: Long?, percent: Int?, tone: DeltaTone, modifier)`; `DeltaTone { Good, Bad, Neutral }` | Pill `full`, height `chipHeight`. Good = income role, Bad = expense role: background `container`, text `onContainer`. Neutral: background `fill`, text `onSurfaceVariant`. Arrow glyph ▲ (up), ▼ (down), – (0), then a sign glyph. At zero the chip shows "–" and the word "Không đổi" in place of the amount and percent **[T]**. The amount is passed to `MoneyText(kind = Neutral)` as its **absolute value**, so the formatter adds no second minus **[T, C]**. Percent shown as "12%", also absolute. At least one of amount and percent is non-null. Not clickable. One semantics node, e.g. "tăng 120.000 đồng, 12 phần trăm" |
| B. `FinoteStatPair` | `finance/` | `(first: StatItem, second: StatItem, modifier)`; `StatItem(label: String, amount: Long?, badge: (@Composable () -> Unit)? = null)` | Two equal columns; amount `amountMedium` via `MoneyText(Neutral)`; a null amount shows "—". At font scale ≥ 1.5 the columns stack. No swatch (the legend carries color) **[C]** |
| C. `FinoteShareBar` | `display/` | `(segments: List<ShareSegment>, contentDescription: String, modifier)`; `ShareSegment(value: Long, colorArgb: Int)` | Height `shareBarHeight`, 2dp gaps, segments with value ≤ 0 dropped, widths by share of the positive sum. One semantics node |
| D. `FinoteLineChart` | `display/` | add `xLabels: List<Int> = emptyList()` (day numbers) and `ChartLine.Dotted` | Labels in `labelSmall`, drawn in Compose under the 160dp chart box, placed with the x mapping the Today overlay already uses. No Vico axis: it would shrink the plot and break the overlay **[C]**. `Dotted` takes `colors.warning.color` |
| E. `FinoteColumnChart` | `display/` | add `onSelect: ((Int) -> Unit)? = null`; selection stays `ChartColumn.isCurrent` | A Compose overlay with one selectable box per column slot, at least 48dp wide, matching the `MIN_SLOTS` padding; `Role.Button`, `selected`, a description per column. Vico marker APIs are not used **[C]**. The reading line is not part of the chart |
| F. `FinoteSparkline` | `display/` | `(points: List<Long>, tone: DeltaTone, contentDescription: String, modifier)` | `sparklineWidth × sparklineHeight`, no axes, Compose `Canvas`. Fewer than 2 points: draws nothing and takes no space |
| G. `FinoteSection` | `display/` | add `action: SectionAction? = null`; `SectionAction(label: String, onClick: () -> Unit)` | Label in `primary` plus a chevron at the end of the title row. Laid out at its visual size and made clickable, with no minimum-size modifier, relying on Compose's touch-target expansion the way `FinoteChip.kt:25-26` does. The row keeps its height, and the D3 gap under the heading is unchanged **[C]** |
| H. `FinoteFab` | `control/` | `(text: String, @DrawableRes iconRes: Int, onClick: () -> Unit, modifier)` | Minimum height `fabHeight`, `shapes.md`, `primaryContainer`, hairline border, no shadow. Press state like the other controls |

`docs/design-system.md` updates, in the branch that adds the piece:

- "Components" table: the 8 rows, plus the moved `BudgetRow`, `BudgetSmallPrint`, `BudgetPerDayLine`.
- `BalanceHeroCard` row (~80, "every amount is neutral"): the hero may take a state color for its label and figure through `labelColor` and `amountColor`, always with the state word; kind stays Neutral.
- Money color rule (~187): the same exception for state amounts and for chips.
- Line chart rule (~104, "no axes"): day labels under the chart are allowed; no Vico axis.
- `FinoteSection` row (~84): the action slot.
- New rule: a floating button is only for the primary action of Overview; other screens keep top-bar actions **[T]**. Edit `docs/superpowers/specs/2026-11-27-budget-design.md:33,159` ("no FAB in this design system") to point to this rule.
- D3 gap rows: FAB to list end, chip inside a row, sparkline in the footer, reading line under the chart.

## 7. Data and ViewModel

New or changed state **[C]**:

```kotlin
val today: LocalDate                       // from the ViewModel clock, like BudgetState
val hero: HeroUi? = null                   // report + budget of one month (5.1)
val recent: List<RecentRowUi> = emptyList()
val trend: List<TrendColumn> = emptyList() // TrendColumn(month, income, expense)
val selectedMonth: YearMonth? = null
val isMerchantListExpanded: Boolean = false
// HeroUi(month, report: MonthReport?, budget: BudgetUi); BudgetUi = Failed | Loaded(total: BudgetStatus?, attention: List<BudgetStatus>)
```

`report` stays for the other blocks. `NetWorthCardUi.Shown` gains `points: List<Long>`. Every new type overrides `toString()` to hide amounts and names. The test "state, intent and chart strings carry no amount or merchant name" (`OverviewViewModelTest.kt:216`) gets populated `HeroUi`, `BudgetUi.Loaded`, `RecentRowUi`, `TrendColumn`, and `NetWorthCardUi.Shown` instances.

New intents: `SetBudgetClicked`, `BudgetLinkClicked`, `RecentClicked(id)`, `ColumnSelected(month)`, `ToggleMerchants`. New effects: `OpenBudgetEditor`, `OpenBudgetTab`, `OpenTransaction(id)`. New route callbacks: `onOpenBudgetEditor`, `onOpenBudgetTab`, `onOpenTransaction`, wired in `overviewEntry`.

### 7.1 Sources

Kept as separate use cases, under the existing `@Suppress("LongParameterList")` **[Q8]**:

| Source | Use | Notes |
|---|---|---|
| `ObserveMonthReportUseCase(month)` | report, hero | `MonthReport` gains `bucketsSamePeriodLastMonth`, `uncategorizedCount`, `hasRows` |
| `ObserveBudgetMonthUseCase(month)` | hero, block 2, pace line | catch → `BudgetUi.Failed`; same-month reload keeps the last `Loaded` |
| new `ObserveMonthTrendUseCase(month)` | block 6 | `ObserveReportInputUseCase(month−5, month)` + `BudgetReports.between`, mapped to `TrendColumn` with `hasRows` |
| new `ObserveRecentTransactionsUseCase(limit)` | block 5 | new DAO query; collected only while viewing the current month; keyed on `today` |
| accounts flow (as Search) | block 5 subtitles | |
| `ObserveNetWorthUseCase` | footer | unchanged; points from its series |

Month-keyed flows restart on month change through the existing same-key rule.

### 7.2 Load

Overview would hold five transaction subscriptions: report, budget (from the first budget month), trend, recent, and has-transactions. Every Room write re-runs them. Load assumed: one user, a few thousand rows, so this is acceptable now. Mark it in the ViewModel with `shortcut: five transaction flows on Overview, merge with N8 (roadmap step 30)` **[C]**.

## 8. Branches

Per `docs/git-workflow.md`. Each branch passes `qualityGate` and has its new or changed screenshots opened and checked against the [mock](https://claude.ai/artifact/Um5x89WMUKsWbEeiWfT2iK).

**[T 2026-12-17]** Toàn merged branches 2–6 (section 8) into one branch, `feature/overview-redesign`, to save tokens. Plan: [2026-12-17-overview-redesign](../plans/2026-12-17-overview-redesign.md).

1. `chore/ds-display-additions`: DeltaChip, StatPair, ShareBar, Sparkline, size tokens, previews, screenshots, doc rows. Roadmap row "20f overview redesign (6 branches)" in `docs/roadmap.md` section 5, before 21 **[T]**.
2. `chore/ds-chart-additions`: `xLabels`, `ChartLine.Dotted`, dotted legend entry, column selection overlay.
3. `chore/ds-fab-section-action`: `FinoteFab`; `FinoteSection` action; `BalanceHeroCard` `labelColor`, `amountColor`, `body`; move `BudgetWording` (+ test) to `ui/common/format/` and `BudgetRow`, `BudgetSmallPrint`, `BudgetPerDayLine` (+ tests) to `ui/common/component/finance/`; the design-system FAB rule and the budget-spec edit.
4. `feature/overview-data`: `MonthReport` fields, `ObserveMonthTrendUseCase`, DAO `observeRecent` + use case, net-worth points, `HeroUi` pairing, the new state, intents, and effects. JVM tests first; no UI change.
5. `feature/overview-redesign`: split `OverviewScreen` into block files first; then blocks 1–3, FAB, removal of `ActionButtons` and the top-bar `+`, empty state, top 3 buckets, orphaned strings, navigation callbacks.
6. `feature/overview-trend`: block 4 (share bar, chips), 5, 6, 7, sparkline in the footer.

## 9. Acceptance

Behavior:

- With a total budget, the hero's label, label color, figure, figure color, per-day line, bar, marker, and small print equal `BudgetTotalCard`'s for the same month. The only difference is the label "Còn tiêu được" where the Budget tab says "Còn lại" in the current month.
- No total budget: hero "Đã chi"; the current month shows "Đặt ngân sách tháng", which opens the budget editor over Overview; a past month does not.
- On a month change, the hero never shows a report and a budget of two different months.
- "Cần chú ý": at most 3 rows, categories before uncategorized, in `BudgetMonth.categories` order; hidden when empty.
- Buckets and merchants show exactly 3 rows collapsed; "Xem tất cả (N)" N = hidden count.
- Recent: only when viewing the current month; no row dated tomorrow or later; a row added through the FAB shows on return; tap opens the edit sheet.
- Tapping a column changes the reading line; TalkBack reads month and net; selection resets on month change.
- No `+` in the top bar and no two-button row; the FAB opens cash entry for an expense in every state; the last list row is never hidden under it.
- No amount drawn inside any chart.

Tests (evidence: the `gradle-run` JSON summary):

- `ReportCalculator`: `bucketsSamePeriodLastMonth` with a refund, 31-day vs 30-day month, February, past month = whole month; `uncategorizedCount == rows(input, month, Uncategorized).rows.size`; `hasRows` true for a month with only a fee-less transfer.
- `ObserveMonthTrendUseCase`: the viewed month's column equals `MonthReport` income and expense; leading empty months dropped.
- DAO `observeRecent` (Robolectric): limit, order, no deleted row, no row at or after `endExclusive`, a row inserted after subscribing is emitted.
- Pace: `paceAt` on day 1 and the last day; faster, slower, on pace (under 1%), `available <= 0`, past month; overflow-safe with a large `available`.
- ViewModel (`runTest`, Turbine): with and without a total budget; category-only budget; budget error on a new month and the same month; month change keeps the old hero until both new answers arrive; column select and reset; merchant toggle; recent click, set-budget click, and budget-link effects; recent re-subscribes on a day change; retry.
- Navigation: `EditBudget()` pushed over Overview opens and closes back to Overview.
- Moved `BudgetWording`, `BudgetRow`, `BudgetSmallPrint` tests stay green.
- Screenshots light, dark, font 2 for each new component, and Overview in: loading, empty, populated with budget, populated without budget, past month.
- Every new or changed PNG opened and checked against the mock.
- `qualityGate` green before each squash into `dev`.
- The "Screen checklist" in `docs/design-system.md` all checked.

## 10. Left to the builder

- Compose layout inside each block file, within the tokens and rules above.
- Names of private helpers and test cases.
- Wording of content descriptions beyond the patterns given, in all 4 locales.
- How `HeroUi` pairing is written in the ViewModel (a `combine` keyed on month, or state updates guarded by month), as long as the 5.1 rule and its test hold.
