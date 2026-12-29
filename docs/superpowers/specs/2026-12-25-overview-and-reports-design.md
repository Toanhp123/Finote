# Overview for today, a Reports tab for analysis

Date 2026-12-25. Base: `dev` @ `e7e4bf37`. Decisions by Toàn in the conversation of 2026-12-25 are marked **[T]**. Claude's own calls are marked **[C]**.

## 1. Intent

Toàn's words: the app "cứ thiếu thông tin dù rất nhiều chức năng", yet Overview "trình bày nhiều như vậy"; each tab should fit its role, "tối ưu nhất ở nơi cần và chi tiết nhất ở nơi cần".

- **Overview** answers "how much can I still spend today, and is there something I must do?" at a glance. It is always about now.
- **Reports** ("Báo cáo") answers "where did the money go, and how does it compare?" for any month.

The largest problem found is a misleading figure. "Còn tiêu được" ignores recurring bills due before the month ends. In the mock: 3.550.000 is left of the budget, 3.480.000 is still due, so 70.000 is free.

The personas and situations used for this design are role play, not user research.

## 2. Goals, non-goals, anti-goals

Goals, stage 1:

- G1. A fifth tab, Reports, holds the month switcher and every analysis block. **[T]**
- G2. Overview's big figure subtracts the bills still due this month. The Budget tab's per-day line uses the same rule. **[T]**
- G3. Overview shows accounts as horizontal cards **[T: option B]**, recent transactions above them, and one "Cần chú ý" block that also covers late recurring bills and lost notification access.
- G4. One tap hides every amount in the app.

Goals, stage 2: **[T: two stages]**

- G5. An Income section in Reports.
- G6. A category's page shows its trend, sub-categories and budget, not only its transactions.

Non-goals:

- Year view, custom ranges, account filter, Sankey, treemap, saved reports.
- App lock, biometrics, `FLAG_SECURE` (roadmap step 28 keeps them).
- A forecast of income or of spending outside recurring plans.
- Reminders for card payments. A card's due date shows on its account card only.
- Any Room schema change. If one is needed, stop and ask.

Anti-goals (a failure even if it builds):

- Overview and the Budget tab give two different per-day amounts for the same day.
- The big figure silently leaves out bills because they could not be read.
- An amount drawn inside a chart, or color as the only signal.
- An amount, merchant, plan name or account number in `toString()`, a log or a crash report.
- A number in Reports that differs from the total of the list it opens.

## 3. What this replaces

- `2026-12-16-overview-redesign-design.md` G1 ("the hero says exactly what the Budget tab's total card says"). The two cards now answer two questions; section 5.2 keeps them consistent. Its rules for the blocks that move stay in force unless this spec changes them.
- `2026-12-23-recurring-plan-design.md` line 30, which made "Upcoming bills on Overview" a non-goal.

## 4. Approaches

Bills in the big figure:

- **Picked [T]: subtract them from Overview's figure and from both per-day lines.** The Budget tab keeps "Còn lại" as limit minus spent.
- Rejected: keep the old figure and add a small line. The largest number on screen would still overstate what can be spent.
- Rejected: change "Còn lại" on the Budget tab too. It would stop matching limit minus spent, which that tab is about.

Analysis blocks:

- **Picked [T]: a tab of their own.** Five tabs is the most the bar should hold.
- Rejected: a "see report" page pushed from Overview. Analysis would stay hidden behind the screen it is separated from.

New tab's name in code: **`Analysis`** in `ui/analysis/` **[C]**. `ui/report/` already holds the transaction list of one filter (`ReportList`), so `Reports` would be confused with it. The visible label is "Báo cáo".

Category page (stage 2): **extend the existing `ReportList` screen for `ByCategory`** **[C]**, with blocks above its day list. A second page would repeat its loading, rows, swipe and menu code.

## 5. Stage 1: shared rule for bills due

### 5.1 What counts

A pure function in `domain/recurring/service/` computes `MonthDues(month, bills)`; a bill is a plan, its unpaid due dates and their amount. `total` and `count` come from `bills`; **`count` is the number of plans, not of dates** **[C]**, so a daily plan reads "1 khoản".

One new use case returns the budget month, the recurring questions and the dues of one day together. The plans, the periods, the accounts and the transactions come from one database read, and the budget is computed from the same transactions, so a payment is never subtracted twice or not at all, not even for a moment. Overview and the Budget tab both use it, so the two cannot disagree. It shares its grouping with `ObserveRecurringUseCase`; the recurring page keeps that one and reads no transactions.

A plan counts when it is active, its type is `EXPENSE`, and every account it uses is usable (`isUsable`: live, not archived, not ignored). A `TRANSFER` (a card repayment, for example) is not spending, and an ignored account is outside the budget.

Its unpaid due dates are the union, by date, of:

- `OPEN` periods due in the current month, late or not;
- `OPEN` periods of an earlier month that are not asked about yet (`questionDate` is after today; null means the app writes the row itself, dated in that earlier month, so it does not count), such as a bank-fed bill of the 30th on the 2nd. Once asked, "Cần chú ý" carries it and it stops counting **[C]**: old unanswered ones are more often paid but not recorded, and they pile up;
- schedule dates from `max(nextDueDate, first day of the month)` to the end of the month that have no period of any status. `nextDueDate` can be stale until a sync runs, so both guards are needed.

A `PAID` period whose linked transaction is no longer live counts as `OPEN` here at once: deleting a payment lowers `spent` right away, while the period itself reopens only at the next sync. **[C]**

**Already in the ledger.** A date is left out when the ledger holds a live transaction in that date's window that is not linked to a period, has the plan's route (`hasSameRoute`) and exact amount, and was not rejected for that period. The window runs from half an interval before the due date (31 days at most) to the day before the next due date, so a payment late last month clears a bill of the 5th, and last period's payment does not clear a new plan's first date. Each transaction clears one date, earliest date first. This covers a bill paid early and a payment entered with a future date, which are both in `spent` already. **[C]**

Known limits **[C]**:

- A payment whose amount differs from the plan is counted twice until its period is answered. On a bank-fed account the question comes 4 days after the due date for a monthly bill.
- An unrelated expense with the same account and exact amount clears a bill by mistake.
- A linked payment that the user re-dates to, or records with, a date more than 34 days before the month is outside the rows read, so its bill counts as unpaid.

The amount of a date is `plan.amount`. Sums are exact (`Math.addExact`). The use case takes the day from its caller; both ViewModels key it on `CurrentDay`.

### 5.2 Figures

With `remaining = available − spent` from `BudgetStatus`, `dues` from 5.1, in the current month:

- `free = remaining − dues.total`
- `perDay = free / (days left including today)`, only when `free > 0`

One function next to `headlineOf` in `ui/common/format/BudgetWording.kt` computes both. `perDayOf` takes nullable dues: null means not read yet or failed, and gives no per-day amount.

Rows are read top to bottom; the first match wins (current month, total budget set):

| # | Case | Overview label | Overview figure |
|---|---|---|---|
| 1 | dues unknown (read failed) | "Còn lại" | as `headlineOf` today |
| 2 | `available <= 0` | "Còn lại" | as `headlineOf` today |
| 3 | `remaining < 0` | "Đã vượt ngân sách" | `remaining`, a minus amount, alert color; the bills keep their own line |
| 4 | `free < 0` | "Dự kiến vượt ngân sách" | `free`, a minus amount, alert color |
| 5 | else | "Còn tiêu được đến hết tháng 11" | `free`; alert color when `remaining` is 0 |

In row 1 there is no per-day line and no bills line: "Còn tiêu được" never shows without the bills. **[C]** A per-day amount needs `available > 0` and `free > 0`.

### 5.3 Budget tab

Only the per-day line of the total card changes. Limit, spent, "Còn lại", the bar, the small print and category rows stay.

All of these need the dues to be known and `available > 0`; until the dues answer, the line is absent.

- No bills: "Khoảng X mỗi ngày", as today.
- Bills, `free > 0`: "Khoảng X mỗi ngày, sau Y sắp đến hạn".
- Bills, `remaining >= 0`, `free <= 0`: "Y sắp đến hạn, không còn dư để chi thêm".
- A month other than the current one: no line, as today.

A failure of the recurring read is silent here and never blocks the budget list.

## 6. Stage 1: Overview

Always the current month. The month switcher and the saved month go away; a new day or month updates the screen through `CurrentDay`.

```
┌ Tổng quan                (eye) ┐
│ 1 Hero                         │
│ 2 Cần chú ý                    │
│ 3 Giao dịch gần đây   Xem tất cả │
│ 4 Tài khoản           Xem tất cả │
│   [card][card][card →          │
│   Tài sản ròng   12.450.000 ›  │
│                 [+ Ghi chi tiêu] │
└────────────────────────────────┘
```

### 6.1 Hero

With a total budget:

- Label and figure per 5.2, then "Khoảng X mỗi ngày, còn N ngày" when `perDay` exists.
- One bar in two parts, spent then bills due; what is left is the empty track. `FinoteProgressBar` gains an optional reserved part **[C]**; the today marker stays. The two parts together never pass the full width.
- Lines: "Đã chi", then "N khoản sắp đến hạn" with a chevron, then "Ngân sách tháng" (`available`). The state word (`wordOf`: "Sắp hết", "Vượt hạn mức", "Hết hạn mức") sits on the last line in its state color. A rolling budget keeps its carry line.
- The bills line opens a small bottom sheet that explains the number **[C]**: one row per counted bill (name, its due date or "N kỳ" when it has several, "quá hạn" when a date has passed, amount), their total, and a link to the recurring page. That page alone cannot explain it: it mixes in income, transfers and paused plans, and shows only each plan's next date. The line is hidden when nothing is due.
- Swatches on the first two lines match the bar.

Without a total budget: "Đã chi trong tháng 11", the change against the same period of last month (as `PaceCard` computes it), the bills line, and "Đặt ngân sách tháng". When the budget read failed, the last action is hidden, as today. The change chip is hidden when `hasFutureRows`, because the figure then covers more days than its baseline.

Income, net and the pace sentence leave the hero for Reports. The net worth footer moves to 6.4; it stays in the hero until that branch. `BalanceHeroCard` has no other caller, so it is changed to this shape rather than joined by a second card.

The hero waits until the report, the budget and the bills of the current month have each answered (a value or an error), then shows them together. The existing `HeroUi` pairing extends to the bills.

### 6.2 Cần chú ý

At most 4 rows, in this order. No row: the block is hidden.

1. **Notification access is off**: shown only when the listener is off and at least one usable account (`isUsable`) has a `bankPackageName` **[C]**, so a cash-only user is not nagged. Opens the existing setup flow.
2. **Recurring bills that need an answer** (`RecurringOverview.questions`), always one row. One question: its name, amount and "Quá hạn N ngày", the recurring page's own words ("Đến hạn hôm nay" at 0). Several: "N khoản định kỳ cần xác nhận". Opens the recurring list.
3. **Category budgets** near or over the limit, worst first, as today. They take the slots the other rows leave.
4. **Uncategorized transactions** of the month, as today. **Changed 2026-12-29:** up to two rows, spending ("N khoản chi chưa phân loại") then income ("N khoản thu chưa phân loại"), each opening its own list. Both keep their slot, so the budgets may get none.

Rows 1, 2 and 4 always keep their slot when they apply. The header keeps no action **[C]**: the block is no longer only about budgets. A budget row still opens that category's transactions.

A failed recurring read hides row 2 only.

### 6.3 Giao dịch gần đây

The existing `RecentBlock` with 3 rows, its swipe and its menu, moved up.

### 6.4 Tài khoản

A horizontal row of cards in `sortOrder`, scrolling past the screen edge.

- Accounts that are deleted, archived or ignored are left out.
- Accounts of one bank that are not credit cards share a card: bank name, "N tài khoản", their total. `groupAccounts` already does this; it is called with the credit cards taken out.
- **Every credit card has its own card** **[C]**, never hidden in its bank: name, balance as stored (a debt is negative), and "Đến hạn dd/MM" when it has a due day.
- Tap a single account: the Transactions tab filtered by it (`openAccountTransactions`). Tap a bank group, or "Xem tất cả": the accounts page, pushed over Overview.
- Card width is one size token and grows with the font scale. An amount shrinks to fit, it is never cut.
- Under the cards, one row "Tài sản ròng" with today's total and a chevron opens the net worth screen. It shows under the same condition as today's footer. No sparkline here.
- No account to show: the cards are hidden. A failed account read hides the cards and the recent block, as the recent block does today.

### 6.5 States

| State | Behavior |
|---|---|
| Loading | Hero skeleton, then list skeleton, as today |
| No transaction ever | Hero, "Cần chú ý" with its recurring row only (a late bill can exist; the button below already says that access is off), the empty text and "Bật bắt thông báo" as today, then the accounts |
| Load error | `FinoteErrorState`; the month cannot be changed to escape it, so Retry is the way out |
| Reload error | Data stays, snackbar with Retry |
| One block's own source fails | That block hides or falls back as its section says; the others stay |

The floating button, its placement and its rule do not change.

## 7. Stage 1: Reports tab

Tab order: Overview, Transactions, **Reports**, Budget, Settings. Labels: "Báo cáo", "Reports", "レポート", "报表". A new chart icon.

Frame: `FinoteLargeTopBar` with the `MonthSwitcher` pinned, then `FinoteSegmented` with "Chi tiêu" and "Dòng tiền". Spending opens first. The month and the section survive process death and a visit to another tab **[T]**. Changing the month keeps the section, and resets folded lists and the selected column, as Overview does today.

### 7.1 Chi tiêu

1. **Summary card**: "Đã chi" with the change against the same period of last month; "Tăng nhiều nhất"; "Trung bình mỗi ngày". The change chip is hidden when `hasFutureRows`; the existing future-rows note explains why.
   - "Tăng nhiều nhất" is the bucket with the largest positive change in `bucketsSamePeriodLastMonth`, by the rule of the existing change chips: only buckets with a baseline, and none when `hasFutureRows`. A tie takes the first in bucket order. It opens that bucket's list. Hidden when nothing rose.
   - The average is `pace.thisMonth.last()` over the days it covers, floored. Hidden when it is not positive.
2. **Chi theo nhóm**: the existing `BucketList`.
3. **Nhịp chi**: the existing `PaceCard` with the budget line of the viewed month.
4. **Nơi chi nhiều nhất**: the existing `MerchantList`.

### 7.2 Dòng tiền

1. **Summary card**: "Ròng" of the month with income and spending under it. The line below:
   - First match: net < 0, "Chi nhiều hơn thu X"; else income > 0 and spending >= 0, "Giữ lại P% số tiền thu được", `P = net × 100 / income`, floored, exact math; else no line (no income, or refunds above spending).
   - The label is "Ròng đến nay" in the current month, and plain "Ròng" when `hasFutureRows` or in a past month.
2. **Thu trừ chi 6 tháng**: the existing `TrendBlock`.
3. **Tài sản ròng hôm nay**: today's total, change chip and sparkline (today's hero footer), opening the net worth screen. It does not follow the month switcher; its label says so.

### 7.3 States

- Loading and errors follow the same-key rule Overview uses today: a failed month shows the error state and another month retries; a failed reload keeps the data.
- A month with no row (`hasRows` false): the switcher and section control stay, with an empty text. In Dòng tiền the trend and net worth still show when they have data.
- A budget failure removes the pace chart's budget line only.

The analysis blocks move from `ui/overview/component/` to `ui/analysis/component/` with their logic and tests, and take `AnalysisIntent`. What both tabs draw (the net worth UI model, the change chip) goes to `ui/common/`. Overview calls `groupAccounts` where it is; no rule forbids it. Lists opened from Reports are pushed over it, and Back returns to Reports.

## 8. Stage 1: hide amounts

- An eye button in Overview's top bar shows or hides amounts for the whole app. The choice is kept across restarts in `SharedPreferences`, with a domain repository and use cases; `RuleUpdateSettingsRepositoryImpl` is the pattern to observe it. The first value is read before the first frame, so a cold start never flashes an amount.
- The root sets a CompositionLocal in `ui/common/`. `MoneyText` and `moneyString` read it: `MoneyText.kt` is the one place that formats money.
- A hidden amount reads "••••• ₫", the same length for every amount, without a sign and in `onSurfaceVariant`, whatever its kind or `style` color. `FinoteDeltaChip` is not drawn: its arrow, sign and spoken phrase would all give the direction.
- Spoken text: a new function next to `moneyString` gives "số tiền đã ẩn" while hidden, and the usual text otherwise. Every content description that holds an amount uses it. While hidden, `MoneyText` and any visible sentence holding an amount replace their semantics `text` with it (as `BudgetSmallPrint` does), never a content description: that would silence the rest of a merged row. While amounts are visible nothing changes.
- **Raw bank text** does not pass through `MoneyText`. While hidden, the transaction detail and the failed inbox show "Nội dung đã ẩn" in its place. The debug log screen is exempt: it exists only in debug and dogfood builds.
- The local's default is visible. These stay visible because the user types or confirms an amount there **[C]**: the cash entry (with all its pages, and `CashEntryActivity`, which has its own root), budget edit, account edit and recurring edit screens; and `ReconcileSheet`, `MergeTargetSheet`, `MergeDialog`, `PeriodAnswerSheet` and `AdKeywordSheet` wherever they open. Everything else follows the switch.
- Bars and shares of a whole stay visible. Notifications do not change. **[C]**
- Step 28 later builds the lock on this switch.

## 9. Stage 2

### 9.1 Thu nhập

A section between Chi tiêu and Dòng tiền.

- Summary: "Đã thu" and the change against the same period of last month; no chip when that baseline is 0.
- "Nguồn thu": income by top-level category plus uncategorized, with shares, summing to `MonthReport.income`. `ReportCalculator` computes it under the rules it already uses for `income`; refunds never count as income.
- A source opens its transactions. This needs income filters for a category and for uncategorized, income rows in `ReportCalculator.rows` (today it reads spending only), and a list that draws income as income (today `ReportListScreen` draws every positive amount as an expense). The stage 2 plan sets their shape. The list total equals the source's amount.
- "Thu 6 tháng": a `FinoteColumnChart` over the trend data, with the average of the earlier months shown. The average leaves out the viewed month and months without rows, and needs at least one month.

### 9.2 Category page

`ReportList` for `ByCategory` gains, above its transactions:

- The month's spending. When the category has a budget that month, its bar and small print, the same as on the Budget tab.
- "6 tháng gần đây": columns of this bucket, with the average of the earlier months by the rule of 9.1.
- "Trong nhóm này": each sub-category and what sits on the parent itself, summing to the page's total. Hidden without sub-categories. Rows do not open anything in this stage.

Every caller of the category list (Overview, Reports, the Budget tab) gets the same page. Other filters keep today's list.

## 10. Constraints, branches, acceptance

### 10.1 Constraints

- Files stay under 400 lines, composables under 80, screens under 120. `OverviewScreen.kt` (394) and `OverviewViewModel.kt` (375) are near the limit, so the blocks leave before new ones arrive. `NavBackStack.kt` is at the detekt function limit; the tab's entry gets its own file.
- Rule 8 of `docs/design-system.md` lists who may call `FinoteLargeTopBar`; the rule and its Konsist test gain `AnalysisScreen`. The same doc changes, each in the branch that causes it: the tab roots, `BalanceHeroCard` and its fixed label rule, `FinoteProgressBar`, `MoneyText`, `FinoteDeltaChip`, and the reload table.
- `ui.common` never imports a feature. `domain` holds the bills rule.
- Every string exists in all 4 locales; strings left unused are deleted in the same branch (lint fails on them).
- Money is `Long` VND with exact math.
- Overview drops the trend subscription and gains the recurring one. The existing `shortcut:` note about N8 is updated in both ViewModels.

### 10.2 Branches

| Stage | Branch | Content |
|---|---|---|
| 1 | `feature/analysis-tab` | The tab, sections 7.1–7.3; the moved blocks leave Overview, which stops switching months |
| 1 | `feature/free-to-spend` | Section 5, the new hero (6.1), the Budget tab line |
| 1 | `feature/overview-today` | Sections 6.2–6.5; the net worth footer leaves the hero here |
| 1 | `feature/neutral-expense` | Section 11 |
| 1 | `feature/hide-amounts` | Section 8 |
| 2 | `feature/income-report` | Section 9.1 |
| 2 | `feature/category-report` | Section 9.2 |

Each branch leaves the app usable: after the first, Overview keeps its hero (with income, net and footer), attention and recent blocks. `docs/roadmap.md` gains the rows, and step 28 notes that hiding amounts is done.

The first branch renders the five-tab bar first, at font scale 2 on 360dp in all 4 locales. If a label does not fit at the smallest size `LabelFit.kt` allows, that locale gets a shorter word; icons without labels are not an option.

Each stage has its own plan. Stage 2 is planned after stage 1 is in `dev`.

### 10.3 Acceptance

Bills and figures (unit tests):

- The mock: available 12.000.000, spent 8.450.000, bills 3.000.000 (late), 220.000 and 260.000, day 15 of 30: free 70.000, per day 4.375, on both screens.
- Counted: a late open period of this month, a weekly plan with several dates left, a date on the last day of the month, a bill due today.
- Counted: an open bank-fed period of the 30th on the 2nd, until its question starts.
- Not counted: income, transfers, paused plans, unusable or ignored accounts, paid and skipped periods, next month's dates, asked periods of earlier months, schedule dates before this month when `nextDueDate` is stale.
- Cleared by the ledger: a bill paid 10 days early, one of the 5th paid at the end of last month, an open period of last month paid last month, one entered with a future date; one transaction clears one of two dates; a linked, rejected or different-amount transaction clears none, nor does last period's payment for a new plan's first date.
- A due date that has an open period is counted once.
- Every row of the 5.2 table, `remaining` 0 with and without bills, `available` 0 with a refund, and dues not answered yet on the Budget tab.
- The bills sheet's rows add up to the line and to the amount subtracted.
- A new day and a new month recompute the figures while the app is open.

Overview:

- Attention: each row alone, all four kinds with three budgets waiting (4 rows, one budget), and none.
- A bank with two accounts and a card gives two cards; the group total leaves the card out.
- An ignored account shows nowhere. Access off with only cash accounts gives no row.

Reports:

- The five tabs select, restore and go back as the four do today; an alert still opens Budget and Recurring.
- The largest rise matches the chip on its row. The kept share at net 0, net < 0, income 0 and negative spending. A month with a future row shows no change chip.
- Each tapped number equals the total of the list it opens.

Hide amounts: no digit of an amount on Overview, Reports, Transactions, the transaction detail, search, trash, the failed inbox, Budget, Accounts, Recurring and Net worth, in text or in what TalkBack reads, while a transaction row still reads its merchant; a cold start while hidden shows none in its first frame; forms stay readable; the choice survives a restart.

Every state type keeps money and names out of `toString()`.

Screens: light, dark and font scale 2 for Overview (budget, no budget, over, bills over, empty) and Reports (both sections, empty month), rendered once at each branch's end. The five tab labels at font scale 2 on a 360dp screen in all 4 locales are readable and not cut. `qualityGate` is green before each squash.

## 11. Stage 1: ordinary spending is not red

**[T]** Every expense amount is red today, so a real warning does not stand out. In a branch of its own (`feature/neutral-expense`), on every screen:

- `MoneyKind.Expense` keeps its minus sign and takes the text color: the color of its `style`, or `onSurface`, exactly like `Neutral`.
- Red stays for a problem or a bad change: a late bill on Overview, over the budget, spending that rises, net worth that falls, a month's net below zero in a chart, errors, delete. Income stays green, a transfer keeps its color. **[C]**
- The money color rule and the text color table in `docs/design-system.md` say so.

## 12. Left to the builder

- Layout inside each block, within the tokens.
- Private names, test names, and content descriptions beyond the ones given.
- How the ViewModels combine their sources, as long as 6.1 and the state tables hold.
