# Future-dated rows leave the current balance — design

Date: 2026-12-22. Branch (planned): `fix/future-balance` from `dev`. Source: `docs/roadmap.md` debt T2, decision D11. Related: step 24 (`recurring-plan`), step 30 (N8, partial rebuild), `2026-11-04-reconciliation-design.md` (its rule "reconcile against `currentBalance`, future rows included" is replaced here), `2026-11-28-net-worth-design.md` L52.

## Intent

A user who records next month's rent today sees the balance drop today, while the bank still shows the full amount. If they then reconcile, the app books an adjustment that is wrong once the rent is really paid.

Example: 10,000,000 in the bank on Dec 22; rent of 3,000,000 dated Jan 1.

| | Dec 22 | Jan 1 |
|---|---|---|
| Today | 7,000,000 | 7,000,000 |
| After this branch | 10,000,000 | 7,000,000 |

## Decided with the user (2026-12-22)

- D11: a future-dated transaction does not count in the current balance.
- Approach 1 below: keep storing the balance, and recompute it when the day changes. The old number may show for a moment when the app opens on a new day.
- The balance updates by itself while the app is open; the user does not have to leave it.

## Approaches

1. **Store the balance through today; recompute on a new day (picked).** One filter in `AccountBalanceRebuilder`. Every reader of `currentBalance` and of the snapshots stays as it is. Cost: something must run when the day changes.
2. **Store everything; subtract future rows on read.** No recompute on a new day. Cost: accounts, reconcile and net worth each have to subtract; one missed reader shows wrong money.

## Rules

1. **Cutoff.** A row counts when `timestamp` is before the start of tomorrow in the clock's zone. The day is the boundary, not the instant: `manualTimestamp` stores a picked day at 12:00, so a row must count from the morning of its day. A paired transfer uses `timestamp` for both sides, as the balance math does now.
2. **`currentBalance`** = `initialBalance` + the net of live rows that count.
3. **Snapshots** use the same rows, so the closing balance of the current month equals `currentBalance`. A month after the current one gets no new row. A stored one goes flat at the current balance (the rebuilder's existing rule for a month outside the range) and is recomputed later.
4. **Overflow is still refused on write.** The rebuild also runs `balance` and `monthlySnapshots` over all live rows, future ones included, and drops both results: the same two checks a save runs today. It throws at the moment the user saves the row, as today, and not weeks later when the row falls due. One alone is not enough: each refuses rows the other accepts.
5. **Reconcile** works on a fresh balance, all in its one transaction, in this order: rebuild the account; read the account row; lock it (`isInitialized = true`) if it is provisional; take the difference from the `currentBalance` just read. Reading the row before the rebuild would write the old balance back through the full-row update. The adjustment is then correct even if the sheet was opened before midnight.

## Recompute on a new day

Only an account with a row that crossed the cutoff can be stale, so only those are rebuilt. A normal day rebuilds nothing.

- `RefreshBalancesUseCase` (domain/account) computes the new cutoff (start of tomorrow, epoch ms) **once**, at the start, and reads the stored cutoff. Equal: it does nothing. Else it rebuilds each live account (archived and ignored ones included) that has a live row, as source or as transfer destination, with `timestamp` in `[min(old, new), max(old, new))`. Then it stores the cutoff it computed at the start, never a second reading of the clock: midnight can pass during the run.
- With nothing stored, `old = Long.MAX_VALUE`: until this branch every row was counted. So the first start after the update repairs exactly the accounts that hold future rows. No migration is needed; `DATABASE_VERSION` stays 17.
- The same range covers a clock set back and a time zone change.
- Accepted limit: a cash entry saved from the Quick Settings tile while the phone clock was wrongly ahead, then corrected before the app opens, can count a row a few days early. The next write to that account, or the due day, heals it.
- One run at a time in the whole process: a `Mutex` in the use case, like `SettlePendingLogsUseCase`. A waiting run then checks the cutoff again; it is not dropped.
- A soft-deleted account is skipped: there is nothing to show for it.
- Each account is rebuilt in its own write transaction. A write that lands in between uses its own fresh cutoff. An `ArithmeticException` or `IllegalArgumentException` (month cap) in one account skips that account only.
- The cutoff is stored after the writes. A crash in between only repeats the work: a rebuild gives the same result each time.
- The cutoff lives in SharedPreferences behind a repository interface, like `drift_ack`. It holds no money. Its file is excluded from backup in `backup_rules.xml` and `data_extraction_rules.xml` (both sections), because it describes a database that is not backed up either.
- The start of tomorrow is one shared helper. `ObserveRecentTransactionsUseCase` already computes it; it, the rebuilder and the refresh use the same one.

There are two triggers.

**While the app is on screen (added at the user's request, 2026-12-22: no need to leave the app).** While `MainActivity` is started (`repeatOnLifecycle(STARTED)`), a small class in `work/` refreshes at once and then once a minute.

- The balance changes by itself within about a minute after midnight, or after the user changes the date, time or zone of the phone. No broadcast receiver is needed for either.
- The same loop moves the shared day that the screens show, see "One source for today".
- A tick on the same day only reads the clock and one preference, so it costs next to nothing. It stops when the app leaves the screen.
- `onStart` runs on a cold start and on each return to the foreground; `onCreate` alone would miss an app that stays in Recents for days.
- The loop runs in the activity's lifecycle scope; the balance work runs on the default dispatcher. It takes the use case as a `Provider` and resolves it there, like `BudgetAlertWatcher`: a direct injection would open the database on the main thread. `onStop` cancels it; a rebuild cut off in the middle rolls back, the cutoff is not stored, and the next start repeats it.
- The class catches `StorageException` around each round, reads included: an uncaught one would crash the app. The cutoff is then not stored, and the next round tries again.

**In `SettleWorker`, before it settles.** A background booking then never runs with a later cutoff than the stored one, so a clock that was ahead and is set back later is noticed. A failure here must not stop the settling, like the reparse step in the same worker.

There is no periodic worker: nothing shows a balance while the app is closed.

## One source for today (added at the user's request, 2026-12-22)

Each ViewModel read the clock on its own and kept a copy, so each screen could stay on an old day. A screen that did not re-read on resume still said "Today" over yesterday's rows after the user came back.

- `CurrentDay` (`domain/common`, singleton) holds the day as a `StateFlow<LocalDate>`. Its `refresh()` reads the clock. The loop above calls it first in every round, on the main thread and before it switches to the default dispatcher for the balances. So on a return to the app the day has moved inside `onStart`, before a screen is built or resumed, and a storage error never holds it back.
- The ViewModels of Overview, Budget, Net worth, Transactions, Report list, Search, the account list and account edit take today and the current month from `CurrentDay` only. A new value updates the state, and resubscribes the use cases that read the clock when they compute (month report, trend, budget month, search with a time chip).
- `Resumed` no longer reads the clock: the loop runs at once on every `onStart`.
- The month the user is looking at does not jump.
- A Konsist rule forbids `LocalDate.now` and `YearMonth.now` in `ui`, except the entry sheet and previews, so a new screen cannot bring the problem back.
- **Entry sheet.** It also runs in `CashEntryActivity` (Quick Settings tile), where the loop does not run, so it reads the clock itself. On a new entry or a new refund whose date the user has not picked, the day is taken at Save: the sheet says "Today", and it is today that is stored. A picked date, a row being edited and a sheet opened from a notification keep their date.
- Accepted limit: a new month whose first read fails shows the error state on Net worth, never the old series (its rule from step 19).
- Accepted limit: a budget sheet left open past the end of a month closes on Save without a message (debt N-57, older than this branch).
- Accepted limit: a date page already open at midnight keeps the day it preselected.
- Accepted limit: a date the user picked as today keeps the word "Today" if the sheet stays open past midnight; it is stored on the picked day.

## Known effect: adjustments booked under the old rule

If the user reconciled an account while it held a future-dated row, the ledger has an adjustment that offsets that row early. After the update such an account shows a wrong balance (in the example: 13,000,000 until Jan 1, then 10,000,000 against 7,000,000 in the bank), and the drift banner stays silent because an adjustment counts as settled. The app cannot tell this adjustment from a good one, so nothing is fixed automatically. Remedy: reconcile the account again right after the update (future rows no longer count, so the result is right both now and on the due day). Deleting the adjustment also works if it only offset the future row.

## What does not change

- Reports, budgets and budget alerts: a row belongs to its month, future or not. The Overview note about future rows stays.
- The transaction list still shows future rows.
- Balance drift, `provisionalStart` and `anchoredInitialBalance`: none of them reads `currentBalance`, and an adjustment is never future-dated (it is stamped now and cannot be edited).
- `MAX_FUTURE_DAYS` (366).
- A credit card's debt comes from `currentBalance`, so a future card spend is not debt yet. No code change.

## Non-goals

- No "upcoming" label or section in the list.
- No network or GPS time. The app trusts the phone clock: it already stamps every row with it, phones set it automatically by default, and the app must work offline without contacting a server.
- No partial rebuild (step 30).

## Tests

- `TransactionRepositoryImplTest`:
  - a row dated tomorrow leaves `currentBalance` and this month's closing balance unchanged; a row dated later today counts;
  - the cutoff follows the clock's zone, not UTC;
  - a future transfer moves neither account;
  - a future row that would overflow is refused and nothing is written, also when only a month on the way overflows;
  - update `deleting a transaction months ahead...`: the months after the current one are no longer created. `a far future stored snapshot...` must pass unchanged.
- Reconcile, in `TransactionRepositoryReconcileTest`: future rows are ignored (replaces `reconcile counts future dated transactions in the current balance`); a stale balance is rebuilt before the difference is taken; a provisional account with a stale balance and a zero difference ends with the fresh balance and no adjustment.
- Refresh: a row counts after the clock moves to its day; both accounts of a due transfer are rebuilt; an account with no row in the range is not written; a second call on the same day writes nothing; a clock set back recomputes; nothing stored repairs an account that counted a future row; midnight during the run stores the cutoff taken at the start; an overflowing account does not stop the others; a storage error leaves the stored cutoff as it was.
- The `work/` class: a `StorageException` does not end the loop; the next round tries again.
- On screen: the balance changes when the clock passes midnight with no new `onStart`; no round runs after the loop is cancelled.
- `CurrentDay` moves with the clock in both directions; the loop moves it even when the balance refresh fails. Each screen's ViewModel shows the new day with no `Resumed` and no data change. The entry sheet saves an untouched date as the day of Save, and keeps a picked one.
- `SettleWorker`: it refreshes before it settles; a refresh failure still settles; a booking made with the clock ahead is repaired after the clock is set back.
- Net worth: with a row later this month, the current total equals the sum of `currentBalance`.

## Docs in this branch

- `docs/roadmap.md`: remove T2; move D11 to the decided list; add this branch as step 23b, before step 24; correct step 21 to done (tag `v0.3.0`, 2026-12-20).
- D11 wording: "through today", not "chỉ tính tới bây giờ".
- One line pointing here in `2026-11-04-reconciliation-design.md`, `2026-11-23-ledger-order-design.md` (L112) and `2026-11-28-net-worth-design.md` (L52).
- KDoc of `Account.currentBalance`, `TransactionRepository.reconcile` and `AccountBalanceRebuilder`: the balance goes through today.

## Left to the builder

Names of the repository and of the class that `MainActivity` calls, following `drift_ack` and `BudgetAlertWatcher`.
