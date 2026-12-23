# Net worth (roadmap step 19): design

Date: 2026-11-28. Status: implemented on feature/net-worth (2026-11-28). Revised the same day after a builder check and an outside review (Gemini) checked it against the code.
Branch (planned): `feature/net-worth` from `dev`. Source: `docs/roadmap.md` section 4 (rules "Snapshot only serves balance and net worth", "The snapshot reader must carry last month's balance"), section 5 step 19; spec 3.1 `excludeFromNetWorth` (L77), spec 3.9 `AccountBalanceSnapshot` (L208–218), spec 4 "Theo dõi Tài sản ròng" (L344–345), acceptance L419 (chart under 16 ms with 50,000 transactions). Related: step 17 (Overview, `FinoteLineChart`), step 28 (masking through `MoneyText`), debt T2 / decision D11 (future-dated rows).

## Why

The user wants to see their total assets go up or down month by month ("xem tổng tài sản tăng giảm theo tháng"). Overview today answers "how much did I spend this month"; nothing answers "am I richer or poorer than last month".

## What exists today (checked in code)

- `AccountBalanceRebuilder` (inside every balance write) writes one `account_balance_snapshots` row per month for an account, from its first live transaction month through the current month at write time. It never deletes rows: a stored month outside the computed range goes flat (before the first transaction: `initialBalance`; after the last: the last closing). So after all transactions are deleted, old flat rows stay.
- An account with no transaction ever has no snapshot row.
- A month with no write yet (e.g. the 1st of a new month) has no row: the last row is last month's.
- A future-dated transaction (debt T2) makes rows for months after now.
- `AccountRepository.setInitialBalance` rebuilds `currentBalance` and the snapshots in the same write.
- `AccountBalanceSnapshotDao` only reads per account. No reader across accounts exists.
- `Account.isExcludedFromNetWorth` is edited in the account form (`AccountFormSection`) but read nowhere.
- A credit card's balance is negative while it carries debt, so summing balances already subtracts card debt.
- `AccountRepository.observeAccounts()` returns live accounts (not soft-deleted), archived included. A merged source account is soft-deleted and its snapshot rows are deleted by the merge.
- A fresh install seeds `sys_cash` (balance 0, counted).
- Overview: `FinoteTopBar` and `MonthSwitcher` sit fixed above a `LazyColumn`; the ViewModel re-reads its clock on `OverviewIntent.Resumed` (`LifecycleResumeEffect`). `BalanceHeroCard` owns the one hero gradient per screen.
- `formatMoney`: a negative amount always gets `−`; a positive one gets `+` only with `MoneyKind.Income` (`−` with `Expense`). `BalanceHeroCard` puts a decorative arrow next to `MoneyText` with `clearAndSetSemantics {}`.
- Charts: `FinoteLineChart` (Vico 3) is per-day, no axes, no labels. There is no column chart. Every `DateTimeFormatter` lives in `ui/common/format/DateFormat.kt`.

## Goals

1. **Net worth card** on Overview, first item of the scrolling content:
   - "Tài sản ròng" and the current total (`MoneyText`, neutral).
   - Change against last month on its own line (see "Change line" below). Hidden when there is no previous month.
   - The whole card is tappable and opens the net worth screen.
   - A plain `FinoteCard`, not `BalanceHeroCard` (the hero gradient stays once per screen).
2. **Net worth screen**: its own route (like `ReportList`: back button, no tab bar). Everything below the top bar scrolls as one list, so the chart never squeezes the month list at 200% font. No counted account left (e.g. all excluded meanwhile): `FinoteEmptyState`.
   - The same total and change line on top.
   - A column chart, one column per month, oldest left (see "Chart" below).
   - Range toggle "12 tháng" (default) / "Tất cả", shown only when there are more than 12 months.
   - Below the chart: a list of months in the chosen range, newest first, each with its total and its change against the month before (the change without "so với tháng trước"). It gives the exact numbers the chart has no labels for, and it is what TalkBack reads.
3. **One pure calculator** in the domain that turns accounts and snapshot rows into a month series. It is the only place with the net worth rules.

## Rules (the calculator)

Inputs: the live accounts, every snapshot row of those accounts, the current month.

1. Keep the counted accounts: `deletedAt == null`, not `isIgnored`, not `isExcludedFromNetWorth`. Archived accounts count: their money still exists.
2. Keep only rows of counted accounts with `monthYear <= currentMonth`. Rows after the current month (T2) are dropped here, before anything else.
3. Months: from the earliest kept row through the current month. No kept row: one month, the current one. The range is clamped to the last `BalanceCalculator.MAX_SNAPSHOT_MONTHS` months; rows before the clamp fold into the first month. A `monthYear` that does not parse also throws.
4. An account's balance in month M: the `closingBalance` of its latest kept row with `monthYear <= M`; with no such row, its `initialBalance`. This covers a gap anywhere in the chain, an account with no row, and an account added later with money in it: the months before its first row show its opening balance, so adding it is not a jump. (The rule for older months was proposed by Claude and accepted by the user.)
5. Month total = sum over counted accounts with `Math.addExact`. Change of month M = `Math.subtractExact(total(M), total(M−1))`; the first month has no change (null, never 0). Money is `Long` VND; overflow throws.

The rules read the account flags at read time, so the whole history follows them: turning `isExcludedFromNetWorth` or `isIgnored` on removes that account from every month, not only from now on. A transfer from a counted account to an excluded one reads as a fall, which is true for the counted set. (Claude's call; freezing history would need the flag stored per snapshot.)

The current total is the current month's value, so it can differ from the sum of `currentBalance` in the account list while a future-dated row exists. This stays until D11 is decided (step 24). Superseded 2026-12-22: both go through today, see `2026-12-22-future-balance-design.md`.

After every transaction is deleted, the old flat rows keep the history starting at that old month, flat. Accepted: it is true (the balance was that), and it needs no change to the rebuilder.

## Reading the data

- New DAO query on `account_balance_snapshots` joined with `accounts`, rows of live accounts (`deletedAt IS NULL`) only, as a `Flow`. The DAO does not apply the other net worth rules; the calculator does, so the rules live in one place.
- Exposed through `AccountRepository` as `observeBalanceSnapshots()` (the repository already owns the snapshot table through the rebuilder). Its fake in `app/src/test` gets the method.
- A use case combines `observeAccounts()` with it and runs the calculator. The two Room flows can emit one frame apart after a write; the next emission is consistent, nothing is written from it, so this is accepted.
- `currentMonth` comes from the injected `Clock`. Both the Overview card and the net worth screen re-read it on resume (`LifecycleResumeEffect` → a `Resumed` intent, as Overview does), so a new month or a new zone shows when the user comes back.

## Change line

`"▲ +4.200.000 ₫ so với tháng trước"` / `"▼ −4.200.000 ₫ so với tháng trước"` / `"Không đổi so với tháng trước"`.
- The amount is `MoneyText` with `MoneyKind.Income` for a rise and `MoneyKind.Expense` for a fall, so the sign is in the text and TalkBack reads it; color comes from the kind. The arrow is decorative (`clearAndSetSemantics {}`), as in `BalanceHeroCard`.
- Laid out with `FlowRow` so it wraps at 200% font.

## Chart

A new generic `display/` component, `FinoteColumnChart`, next to `FinoteLineChart` (Vico column layer). Generic: it takes values and labels, no finance meaning.
- Columns at or above zero: `scheme.primary`. Below zero: the expense color. A horizontal zero line is always drawn.
- No Y-axis labels and no value labels: no amount is drawn in the chart (masking in step 28 goes through `MoneyText` only).
- X labels: short month ("T11" in `vi`, locale pattern in others), formatted by a new function in `DateFormat.kt`. When the months do not fit, labels thin out to every Nth month; the chart fits all columns in its width (no scroll).
- Fewer months than 12: fewer columns, never padded with zero months (padding would fake a rise).
- All values zero (fresh install): the chart draws the zero line and empty columns without crashing.
- Content description summarises the range (first and last month), not every value; the month list carries the values.
- First plan task is a spike: a Vico column layer with X labels, negative values and an all-zero series renders in the layoutlib screenshot test at 100% and 200% font. If it does not, stop and come back before building the screens.

## Overview layout

- `MonthSwitcher` moves into the `LazyColumn` as a sticky header, after the net worth card: the card scrolls away, the month header stays. The card always shows now, not the selected month, so it sits above the switcher. The sticky header has the opaque screen background, so content scrolling under it never shows through.
- No transaction at all: the card shows above `FinoteEmptyState`, in a scrolling column, only once it has loaded and the counted total is not zero. No skeleton in this branch, so a fresh install (`sys_cash` = 0, nothing else) never flashes one: it shows only the empty state, as today.
- Loading (with transactions): a skeleton in the card's place. No counted account: no card.
- Errors are independent: a storage error in net worth hides the card and leaves the report; a report error leaves the card. The net worth screen has its own error state (`FinoteEmptyState`, as Overview).

## Privacy

Every new model, UI state and chart data class overrides `toString()` without amounts or month values, as `MonthlyBalance` and `MonthReport` do.

## Non-goals

- Per-account or per-type breakdown (assets vs debts), and tapping a column or a month to drill in.
- A percentage change (the base can be zero or negative).
- Writing snapshot rows for every month or every account (would change the balance write path, N1).
- A net worth widget, year view, custom ranges, chart scrolling.
- Masking button: step 28.

## Anti-goals

- The current total on the card differs from the total on the screen, or from the newest month in the list.
- Adding an existing account, or the start of a new month, shows as a rise or fall that did not happen.
- An ignored or excluded account moves the total.
- Opening the screen scans transactions.
- A fresh install greets the user with "Tài sản ròng 0 ₫".

## Approaches considered

1. **Read snapshots, fold in the domain** (chosen by the user). One query returns the snapshot rows of live accounts; a pure function walks the months and carries each account's last balance. Rows are few (10 accounts × 120 months = 1,200), no transaction scan, so the 16 ms target is easy. No schema change, no migration, plain JVM tests.
2. **SQL `SUM(closingBalance) GROUP BY monthYear`.** Shorter, but wrong: missing rows (new month, accounts without transactions) make totals short. Making it right means writing a row for every account every month, which changes the balance write path. Dropped.
3. **Recompute from transactions on open.** Ignores the snapshot table the spec built for this, slow at 50,000 rows. Dropped.

## Decided

- Placement: card on Overview, tap opens a detail screen (user chose option A over a fifth tab and over Settings → Accounts).
- Approach 1 (user).
- Claude's calls, stated to the user: archived count, ignored and excluded do not; months before an account's first row use its opening balance; flags apply to the whole history; change is an amount, not a percent; column chart, 12 months default plus "Tất cả"; month list under the chart; range toggle filters chart and list and hides at 12 months or fewer; no zero padding; skeleton while loading; card hidden on a fresh install with total 0.
- After the outside review (Claude's calls): the single "latest row ≤ M, else `initialBalance`" rule; filter before computing the range; `subtractExact` and the month cap; refresh on resume; snapshots through `AccountRepository`; sticky month header; change line through `MoneyText` kinds; chart colors, zero line, thinned labels; spike first; `toString()` without amounts.

## Left to the builder

- Names and packages, within `docs/architecture.md` (expected: a model and service under `domain/account` or a new `domain/networth`, `ui/networth`). Konsist rules apply: no `Double`/`Float` in money-named values (feed Vico through neutral names, as `FinoteLineChart` does), no raw `.dp`/`.sp`/`Color(` in `display/` (new sizes become tokens), `@FinotePreviews` on the component, `observe*` names for `Flow` functions, one `invoke` per use case.
- Update the component table in `docs/design-system.md`.
- The Vico API details of the column layer, label spacing and the zero line.
- Strings in all four locales (`vi`, `en`, `zh-rCN`, `ja`).

## Testing

- Calculator unit tests: gap in the middle of a chain; account with no rows; account added later (no jump); ignored, excluded, archived; excluding an account changes past months too; future rows dropped before the range is computed (an account with only a future row counts at `initialBalance`); first month has no change; negative card balance; `addExact` / `subtractExact` overflow; month cap.
- DAO test (Robolectric, in `testDebugUnitTest`): the query returns rows of live accounts only, and emits again after a snapshot write.
- ViewModel tests with Turbine: range toggle and its visibility; change values; refresh on resume across a month boundary (fake clock); card hidden on a fresh install; independent error.
- Screenshot previews for the card, the screen and `FinoteColumnChart` (light, dark, 200% font; negative values; all zero).
- Performance: the 16 ms target is measured on a real device by the user (D7); the design keeps the work to the snapshot rows.
