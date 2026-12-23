# Future Balance Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `currentBalance` and this month's snapshot count live rows through today only, and update by themselves when the day changes, also while the app is open.

**Architecture:** One cutoff (start of tomorrow) filters the rows in `AccountBalanceRebuilder`, so every write and every reader follows the new rule. `RefreshBalancesUseCase` rebuilds the accounts that have a row between the last cutoff and the new one. Two callers: a one-minute loop while `MainActivity` is started, and `SettleWorker` before it settles. Overview and Net worth re-read today when the day changes on screen.

**Tech Stack:** Kotlin, coroutines, Room 3, Hilt, WorkManager, SharedPreferences, JUnit4 + Robolectric, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-22-future-balance-design.md` (read it first).

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`.

## Global Constraints

- Money is `Long` VND. A balance and its snapshots change in one write transaction (`storageWrite`).
- No balance, amount or account number in Logcat or `toString`.
- No new dependency, no schema change: `DATABASE_VERSION` stays 17.
- Cutoff: start of tomorrow in `clock.zone`, epoch ms, exclusive. Nothing stored means `Long.MAX_VALUE`.
- Layers and names: `docs/architecture.md`. `work` calls use cases, never a repository.
- Tests use fake data. While working, run only the affected classes (`testDebugUnitTest --tests '*Name'`); end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill.
- `coder` never commits. The controller commits each finished task.
- Skills: every task `ponytail:ponytail`; Tasks 1 and 2 `using-robolectric-correctly`; Tasks 2 and 3 `kotlin-concurrency-and-flow` and `testing-coroutines-with-runtest`; Task 4 `kotlin-concurrency-and-flow`, `testing-coroutines-with-runtest`.

## Review Focus

1. **The app stays open past midnight:** the balance changes without leaving the app. Task 3, `the day changes while the loop runs`; on the first of a month Task 4, `a new day shows without Resumed`.
2. **The phone date is moved ahead, then back:** the balance returns to the right number. Task 2, `a clock set back takes the row out again`.
3. **First start after the update with a future row already counted:** the balance is repaired. Task 2, `nothing stored repairs an account that counted a future row`.
4. **A reconcile with zero difference on a provisional account with a stale balance:** the fresh balance stays. Task 1, `zero difference on a stale provisional account keeps the fresh balance`.
5. **A due transfer:** both accounts change. Task 2, `a due transfer moves both accounts`.

---

### Task 0: Branch (controller)

- [ ] **Step 1:** `git status --short` in `D:\dev\Finote` lists only the spec and this plan. Anything else belongs to the user: stop and ask.
- [ ] **Step 2:** `git switch -c fix/future-balance dev`.
- [ ] **Step 3:** Stage the spec and this plan by name; commit `docs: add future balance design and plan`.

---

### Task 1: Count rows through today (risky: review)

**Files:**
- Create: `B/domain/common/DayCutoff.kt`
- Modify: `B/data/account/repository/AccountBalanceRebuilder.kt`, `B/data/transaction/repository/TransactionRepositoryImpl.kt` (`reconcile`), `B/domain/transaction/usecase/ObserveRecentTransactionsUseCase.kt`
- Modify (KDoc only): `B/domain/account/model/Account.kt` (`currentBalance`), `B/domain/transaction/repository/TransactionRepository.kt` (`reconcile`): the balance goes through today
- Test: `T/data/transaction/repository/TransactionRepositoryImplTest.kt`, `T/data/transaction/repository/TransactionRepositoryReconcileTest.kt`, `T/domain/networth/service/NetWorthCalculatorTest.kt` stays unchanged

**Interfaces:**
- Produces: `fun endOfDayExclusive(day: LocalDate, zone: ZoneId): Long` (start of the next day, epoch ms) and `fun Clock.balanceCutoff(): Long` (that value for today: `instant().atZone(zone).toLocalDate()` with the zone read once; not `LocalDate.ofInstant`, which needs API 34).

- [ ] **Step 1: Write the failing tests.** The clock in both classes is fixed at `2026-11-15T00:00:00Z`; accounts start at 1,000,000; `domainTx()` is an expense of 200,000.

In `TransactionRepositoryImplTest`:

| Test | Rows | Assertions |
|---|---|---|
| `a row dated tomorrow is not in the balance yet` | expense at `2026-11-16T00:00:00Z` | `balanceOf("acc-1") == 1_000_000L`; `snapshotsOf("acc-1")` is empty |
| `a row later today counts` | expense at `2026-11-15T23:59:59Z` | balance 800,000; the 2026-11 snapshot closes at 800,000 |
| `a row later this month stays out of the closing balance` | expense at `2026-11-10`, expense at `2026-11-20` | balance and 2026-11 closing 800,000 (net worth reads this closing) |
| `the balance cutoff follows the clock zone` | repository with the same instant in `Asia/Ho_Chi_Minh` (07:00 on Nov 15); rows at `2026-11-15T16:59:59Z` and `2026-11-15T17:00:00Z` | only the first counts: 800,000 |
| `a future transfer moves neither account` | transfer acc-1 → acc-2 at `2026-11-16` | both 1,000,000 |
| `a future row that overflows is refused` | income `Long.MAX_VALUE` at `2026-12-01` | `ArithmeticException`; the row is not stored; balance 1,000,000 |
| `a future month that overflows on the way is refused` | account at `Long.MAX_VALUE - 100`; expense 200 at `2027-03-01`, then income 200 at `2027-02-01` | the second add throws `ArithmeticException` and is not stored |

Change `deleting a transaction months ahead keeps the future rows flat and chained`: rename it to `a transaction months ahead creates no future months`; after the add and after the delete the months are 2026-09, 2026-10, 2026-11 and the balance is 800,000. `a far future stored snapshot no longer blocks writes` must pass unchanged.

In `TransactionRepositoryReconcileTest` (move `reconcile counts future dated transactions in the current balance` here from the other class and replace it):

| Test | Setup | Assertions |
|---|---|---|
| `reconcile ignores future rows` | expense at `2027-01-10`; reconcile to 1,000,000 | returns null; balance 1,000,000 |
| `reconcile rebuilds a stale balance first` | expense at `2026-11-10`, then write `currentBalance = 1_000_000L` through the DAO; reconcile to 900,000 | adjustment IN 100,000; balance 900,000 |
| `zero difference on a stale provisional account keeps the fresh balance` | same stale setup, `isInitialized = false`; reconcile to 800,000 | returns null; balance 800,000; `isInitialized` true |

- [ ] **Step 2:** Run both classes. Expected: the new tests fail (balance includes the future row; stale balance used), `a row later today counts` and the overflow tests may already pass.
- [ ] **Step 3: `DayCutoff.kt`** with the two functions above. `ObserveRecentTransactionsUseCase` calls `endOfDayExclusive(today, clock.zone)`.
- [ ] **Step 4: `AccountBalanceRebuilder.rebuildAccount`.** Take `clock.balanceCutoff()` once per account. `counted = live.filter { it.timestamp < cutoff }` feeds `balance` and `writeSnapshots`. Before that, and only when `counted.size < live.size`, run `BalanceCalculator.balance` and `BalanceCalculator.monthlySnapshots` over all of `live` and drop both results, with a comment that says why: a future row that would overflow is refused when it is saved, not on its due day. Update the class KDoc.
- [ ] **Step 5: `reconcile`.** Order inside the transaction: `ledger.rebuild(setOf(accountId))`; read the account; lock it if provisional; `writeAdjustment` from the `currentBalance` just read.
- [ ] **Step 6:** Run `*TransactionRepositoryImplTest`, `*TransactionRepositoryReconcileTest`, `*LedgerWriterColdStartTest`, `*TransferPairRepositoryImplTest`, `*AccountRepositoryImplTest`, `*AccountCreditLimitTest`, `*AccountMergeTest`, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `fix(balance): count rows through today only`.

---

### Task 2: Refresh when the cutoff moves (risky: review)

**Files:**
- Create: `B/domain/account/repository/BalanceCutoffRepository.kt`, `B/data/account/repository/BalanceCutoffRepositoryImpl.kt`, `B/domain/account/usecase/RefreshBalancesUseCase.kt`
- Modify: `B/domain/account/repository/AccountRepository.kt`, `B/data/account/repository/AccountRepositoryImpl.kt`, `B/data/account/local/dao/AccountDao.kt`, `B/di/RepositoryModule.kt`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- Test: create `T/domain/account/usecase/RefreshBalancesUseCaseTest.kt` (Robolectric, real repositories over `InMemoryDatabaseRule`, `MutableClock`), `T/domain/account/usecase/FakeBalanceCutoffRepository.kt`, `T/data/account/repository/BalanceCutoffRepositoryImplTest.kt`; modify `T/domain/account/usecase/FakeAccountRepository.kt`

**Interfaces:**
- Consumes: `Clock.balanceCutoff()` from Task 1.
- Produces:
  - `interface BalanceCutoffRepository { suspend fun getCutoff(): Long?; suspend fun setCutoff(cutoff: Long) }`
  - `AccountRepository.getAccountIdsWithRowsBetween(from: Long, until: Long): List<String>`: live accounts with a live row, as source or transfer destination, `from <= timestamp < until`
  - `AccountRepository.rebuildBalance(id: String)`: rebuilds in one write transaction
  - `class RefreshBalancesUseCase @Inject constructor(accounts: AccountRepository, cutoffs: BalanceCutoffRepository, clock: Clock)` with `suspend operator fun invoke()`; throws `StorageException`
  - `FakeBalanceCutoffRepository(var stored: Long? = null)`; `FakeAccountRepository` returns an empty id list from a settable `accountIdsWithRows` and records rebuilt ids in `rebuilt`

- [ ] **Step 1: Write the failing tests** in `RefreshBalancesUseCaseTest`. Start: clock `2026-11-15T00:00:00Z`, UTC, two accounts at 1,000,000, a first `invoke()` so a cutoff is stored, then the row.

| Test | Steps | Assertions |
|---|---|---|
| `a row counts once its day comes` | expense 200,000 at `2026-11-16T12:00:00Z`; clock to `2026-11-16T00:00:00Z`; invoke | 800,000; the stored cutoff is `2026-11-17T00:00:00Z` |
| `a due transfer moves both accounts` | transfer 300,000 acc-1 → acc-2 at `2026-11-16`; clock to Nov 16; invoke | 700,000 and 1,300,000 |
| `an account with no row in the range is not written` | same as the first test | acc-2 `updatedAt` unchanged |
| `the same day writes nothing` | invoke twice on Nov 16 | acc-1 `updatedAt` unchanged by the second call (move the clock one hour in between) |
| `a clock set back takes the row out again` | first test, then clock back to Nov 15; invoke | 1,000,000 |
| `nothing stored repairs an account that counted a future row` | no stored cutoff; row at `2026-12-01` inserted through the DAO, `currentBalance = 800_000L` through the DAO; invoke | 1,000,000 |
| `midnight during the run stores the cutoff taken at the start` | an `AccountRepository by real` whose `rebuildBalance` moves the clock past midnight | the stored cutoff is the one before the move |
| `an account that throws does not stop the others` | `rebuildBalance` throws `ArithmeticException` for acc-1; both have a due row | acc-2 is rebuilt; the cutoff is stored |
| `a storage error keeps the old cutoff` | `rebuildBalance` throws `StorageException` | `invoke` throws it; the stored cutoff is unchanged |
| `a deleted account is skipped` | acc-2 has `deletedAt` set and a due row | its `updatedAt` is unchanged |
| `a background booking made with the clock ahead is repaired` | clock to Nov 18, invoke (what the worker does before it books), expense 200,000 at `2026-11-18` (balance 800,000), clock back to Nov 15, invoke | 1,000,000 |

`BalanceCutoffRepositoryImplTest`: `nothing stored is null`; `set then get returns the value in a new instance`.

- [ ] **Step 2:** Run the two classes. Expected: compile failure (types missing).
- [ ] **Step 3: DAO query** `AccountDao.getIdsWithRowsBetween(from: Long, until: Long): List<String>`: `accounts` with `deletedAt IS NULL` and `EXISTS` a live transaction in the range, with the same touch rule as `TransactionDao.getActiveByAccount`.
- [ ] **Step 4: Repositories.** `getAccountIdsWithRowsBetween` through `storage { }`, `rebuildBalance` through `db.storageWrite { rebuilder.rebuild(setOf(id)) }`. `BalanceCutoffRepositoryImpl` uses SharedPreferences file `balance_cutoff`, one `Long` key, in the style of `DriftAcknowledgementRepositoryImpl`. Bind it in `RepositoryModule`.
- [ ] **Step 5: `RefreshBalancesUseCase`.** Under a process-wide `Mutex` (companion, like `SettlePendingLogsUseCase`): take `new = clock.balanceCutoff()` once; `old = cutoffs.getCutoff() ?: Long.MAX_VALUE`; equal returns; rebuild each id in `[minOf(old, new), maxOf(old, new))`, skipping an account on `ArithmeticException` or `IllegalArgumentException`; `cutoffs.setCutoff(new)`.
- [ ] **Step 6: Backup.** Exclude `balance_cutoff.xml` (domain `sharedpref`) in `backup_rules.xml` and in both sections of `data_extraction_rules.xml`; add one comment line in the latter: it describes a database that is not backed up.
- [ ] **Step 7:** Run `*RefreshBalancesUseCaseTest`, `*BalanceCutoffRepositoryImplTest`, `*AccountRepositoryImplTest`, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 8: Commit** `fix(balance): rebuild accounts when a dated row falls due`.

---

### Task 3: Run it while the app is open and before settling (risky: review)

**Files:**
- Create: `B/work/BalanceRefresher.kt`
- Modify: `B/MainActivity.kt`, `B/work/SettleWorker.kt`
- Test: create `T/work/BalanceRefresherTest.kt`; modify `T/work/SettleWorkerTest.kt`

**Interfaces:**
- Consumes: `RefreshBalancesUseCase` (Task 2), `FakeAccountRepository`, `FakeBalanceCutoffRepository`.
- Produces: `class BalanceRefresher @Inject constructor(refresh: Provider<RefreshBalancesUseCase>, @DefaultDispatcher dispatcher: CoroutineDispatcher)` with `suspend fun run()`: refreshes at once, then every 60 seconds, until its caller cancels it.

- [ ] **Step 1: Write the failing tests.** `BalanceRefresherTest` (plain JVM, `runTest`, the test scheduler's dispatcher, `MutableClock`, fakes; launch `run()` in `backgroundScope`):

| Test | Assertions |
|---|---|
| `refreshes at once` | after `runCurrent()` the fake cutoff is stored |
| `the day changes while the loop runs` | move the clock past midnight, `advanceTimeBy(60_001)`: the stored cutoff is the new one |
| `a storage error does not end the loop` | the first rebuild throws `StorageException`; the next minute stores the cutoff |
| `no refresh after cancel` | cancel the job, move the clock past midnight, advance 5 minutes: the stored cutoff is the old one |

In `SettleWorkerTest` (pass a `RefreshBalancesUseCase` over fakes to the worker; existing tests keep passing):

| Test | Assertions |
|---|---|
| `refreshes balances before it settles` | the recorded order is `refresh`, `settle` |
| `a refresh failure still settles` | the cutoff repository throws `StorageException`; the result is `success` and `settle` ran |
| `a cancelled refresh is rethrown and does not settle` | like the existing test of the reparse step |

- [ ] **Step 2:** Run the two classes. Expected: compile failure for `BalanceRefresher` and the new worker parameter.
- [ ] **Step 3: `BalanceRefresher.run`.** `withContext(dispatcher)` around the loop, the `Provider` resolved inside it: building the use case opens the database, which must not happen on the main thread. Catch `StorageException` per round; the next round tries again. `CancellationException` passes through.
- [ ] **Step 4: `MainActivity`.** Inject `BalanceRefresher`. In `onCreate`: `lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { balanceRefresher.run() } }`. `onStop` cancels the loop; a rebuild cut off in the middle rolls back, the cutoff is not stored, and the next start repeats it.
- [ ] **Step 5: `SettleWorker`.** New constructor parameter `refreshBalances: RefreshBalancesUseCase`, called first in `doWork`, with the same `CancellationException` / `Exception` handling as the reparse step. Update the class KDoc.
- [ ] **Step 6:** Run `*BalanceRefresherTest`, `*SettleWorkerTest`, then the full `testDebugUnitTest` and `assembleDebug` (checks the Hilt graph). Expected: PASS.
- [ ] **Step 7: Commit** `fix(balance): refresh balances while the app is open`.

---

### Task 4: One source for today (risky: review)

Replaces the first version of this task (`NewDayEffect` on two screens, never committed) after the user asked for a root-cause fix. See the spec, "One source for today".

**Files:**
- Delete: `B/ui/common/NewDayEffect.kt`, `T/ui/common/NewDayEffectTest.kt`, and their two calls in `OverviewScreen.kt` and `NetWorthScreen.kt`
- Create: `B/domain/common/CurrentDay.kt`, `T/domain/common/CurrentDayTest.kt`
- Modify: `B/work/BalanceRefresher.kt`, `B/work/SettleWorker.kt` (KDoc only)
- Modify the ViewModels: `ui/overview/OverviewViewModel.kt`, `ui/budget/BudgetViewModel.kt`, `ui/networth/NetWorthViewModel.kt`, `ui/transactions/TransactionListViewModel.kt`, `ui/report/ReportListViewModel.kt`, `ui/search/SearchViewModel.kt`, `ui/settings/accounts/AccountsSettingsViewModel.kt`, `ui/settings/accountedit/AccountEditViewModel.kt`
- Modify the entry sheet: `ui/cashentry/CashEntryContract.kt`, `CashEntryViewModel.kt`, and `logic/` where the date is set
- Test: the existing test class or base of each of them, `T/work/BalanceRefresherTest.kt`, `T/architecture/ProjectRulesKonsistTest.kt`
- Docs: `docs/architecture.md` (the `domain/common/` line and the new rule)

**Interfaces:**
- Produces: `@Singleton class CurrentDay @Inject constructor(clock: Clock)` with `val date: StateFlow<LocalDate>` and `fun refresh()`.
- `BalanceRefresher(day: CurrentDay, refresh: Provider<RefreshBalancesUseCase>, dispatcher)`: every round calls `day.refresh()` first. The first call comes before `refresh.get()`.

- [ ] **Step 1: Failing tests.**
  - `CurrentDayTest`: `refresh moves to the new day`; `refresh follows a clock set back`; `the day follows the clock zone`.
  - `BalanceRefresherTest`: `the day moves although the balance refresh fails`; `the database is not built on the caller's thread` (the provider is not called before `runCurrent()`, called after it; finding T3-1).
  - One test per ViewModel: `a new day shows without Resumed`. Move the clock, call `day.refresh()`, change no data, send no intent; `today` (or the current month, or the due dates) in the state is the new one. Search: with a "this month" style time chip, the result is computed for the new day.
  - Overview and Budget: `the month on screen does not jump on a new day`.
  - Entry sheet: `an untouched date is saved as the day of save` (open 23:59, save 00:01: the row is dated the new day); `a picked date is kept past midnight`; `an edited row keeps its date past midnight`; the first one also for a new refund.
- [ ] **Step 2:** Run the affected classes. Expected: compile failure or FAIL.
- [ ] **Step 3: Implement.** In each ViewModel, `CurrentDay.date` replaces the private copy of today and every `LocalDate.now` / `YearMonth.now`; drop `Clock` where nothing else uses it. `Resumed` keeps only its retry part. In the entry sheet, one flag in the state says that the date was never picked; the save path resolves the date once.
- [ ] **Step 4: Konsist rule** in `ProjectRulesKonsistTest`: no `LocalDate.now(` or `YearMonth.now(` in `ui`, except `ui/cashentry` and `@Preview` functions. See it fail once with a temporary call.
- [ ] **Step 5:** `SettleWorker` KDoc: a booking normally runs with the stored cutoff; a failed refresh is left to the next run (finding T3-2).
- [ ] **Step 6:** Run the affected classes, then `testDebugUnitTest assembleDebug spotlessCheck detekt` in one invocation. Expected: PASS.
- [ ] **Step 7: Commit** `fix(ui): take today from one source on every screen`.

---

### Task 5: Docs, gate, branch review (controller)

**Files:** `docs/roadmap.md`, `docs/architecture.md`, `docs/superpowers/specs/2026-11-04-reconciliation-design.md`, `docs/superpowers/specs/2026-11-23-ledger-order-design.md`, `docs/superpowers/specs/2026-11-28-net-worth-design.md`

- [ ] **Step 1: Roadmap.** Remove T2. Move D11 to the decided list: "Giao dịch ngày tương lai không tính vào số dư hiện tại; số dư tính tới hết hôm nay" with the spec's name. Add step 23b `fix/future-balance` ✅ before step 24, and remove "Chốt D11 trước" from step 24. Mark step 21 ✅ with tag `v0.3.0` (2026-12-20); keep the note that the 20b measurements on a device are still open. Append to the Đoạn C sentence in section 1: "Bước 23b (`fix/future-balance`) xong: số dư chỉ tính giao dịch tới hết hôm nay, tự tính lại khi sang ngày mới."
- [ ] **Step 2: `docs/architecture.md`, "Callers outside `ui`":** `SettleWorker`: a refresh failure is ignored, like the reparse failure, and the next run tries again. New row `BalanceRefresher`: `Outcome.Err` none; `StorageException` the next round (one minute) tries again; other exceptions not caught.
- [ ] **Step 3:** One line in each of the three specs that points to the new spec.
- [ ] **Step 4:** Commit `docs: record the future balance rule`.
- [ ] **Step 5:** Run `qualityGate` and read its summary (it includes the full unit tests).
- [ ] **Step 6:** Dispatch `reviewer` (mode `branch`) with the gate result. `coder` fixes the findings. Run the gate again only if code changed.
- [ ] **Step 7:** Ask the user before the squash into `dev`.

**Not covered by automated tests:** the `repeatOnLifecycle` wiring in `MainActivity`. Phone checks for the user:

1. Balance: add an expense dated tomorrow, set the phone time to 23:58 today, return to the app and leave it open on the account list, untouched. The balance must change within about a minute after midnight. Then turn automatic time back on and return to the app: the balance goes back.
2. Month change: set the phone to the last day of a month, 23:58, add an expense dated the next day, and leave the app open on Net worth, then repeat on Overview. The new month's total must appear within about two minutes.
3. Labels: leave the app open on Transactions past midnight. Yesterday's rows must stop saying "Today" within about a minute. Then open the entry sheet at 23:59 and save at 00:01: the row is dated the new day.
