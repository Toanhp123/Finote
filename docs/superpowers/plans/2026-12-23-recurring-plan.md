# Recurring Plans Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** The user declares repeating bills; the app reminds, writes the row on untracked accounts, waits for the bank notification on tracked ones, and never books one payment twice.

**Architecture:** Two tables, `recurring_plans` and `recurring_periods` (one row per plan and due date). Pure services compute due dates, matches and period states. One idempotent `SyncRecurringUseCase` opens, reopens, matches and writes; every trigger (worker, app start, new day, save, answer) calls it. The booking path of notifications does not change.

**Tech Stack:** Kotlin, coroutines, Room 3, Hilt, WorkManager, Compose, Navigation3, JUnit4 + Robolectric, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-23-recurring-plan-design.md`. Read it before any task: it holds the rules, this plan holds names, order and tests.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`.

## Global Constraints

- Money is `Long` VND. Every ledger write goes through `AddTransactionUseCase` or `UpdateTransactionUseCase` inside `TransactionRunner.write`.
- Due dates are `LocalDate` in the domain and ISO `yyyy-MM-dd` text in the database.
- No name, amount or merchant in Logcat, `toString()` or notification logs. Notification text holds the plan name and the day, never an amount.
- No new dependency. `DATABASE_VERSION` 17 → 18.
- Layers, names and limits: `docs/architecture.md`. `work` calls use cases only. No `LocalDate.now` in `ui`: use `CurrentDay`.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN` (use the folders that exist).
- Fake data in tests. While working run only the affected classes; end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill.
- After an inner `tx.write` returned `Err`, the outer block returns `Err` too. If it went on to `Ok`, everything it wrote would be lost without an error (`RoomTransactionRunner`).
- A use case with more than 6 collaborators takes `@Suppress("LongParameterList") // why: ...` like `SaveBudgetUseCase`. The controller runs `detektDebug` once after Task 8: the commit hook does not check this rule.
- `coder` never commits. The controller commits each finished task; a risky one after its review.
- Skills: every task `ponytail:ponytail`; Tasks 2, 4, 5, 6, 7, 8 `using-robolectric-correctly`; Tasks 2 and 4–10 `testing-coroutines-with-runtest`; Tasks 4 and 8 `kotlin-concurrency-and-flow`; Tasks 9 and 10 `compose-state-and-effects` and `ui-ux-pro-max:ui-ux-pro-max` (with `references/pro-rules.md` before done).

## Review Focus

1. **The bank charges two days early:** the period turns paid and nothing is asked on the due date. Task 4, `an early bank row pays the period`.
2. **The user records a payment in the cash sheet, then opens Recurring:** the period is already paid. Task 9, `opening the screen runs the sync`.
3. **The phone is off over several due dates:** each row has its real date, and one notification per plan is sent, not one per period. Task 4, `three missed periods are written on their dates`; Task 4, `three late periods of an ask-first plan send one question`.
4. **The clock is set back after a write:** nothing is written again. Task 4, `a clock set back writes nothing new`.
5. **The first save of a plan due today on cash:** the row appears at once, once. Task 7, `a plan due today is written on save`.

---

### Task 0: Branch (controller)

- [ ] **Step 1:** `git status --short` lists only the spec and this plan. Anything else belongs to the user: stop and ask.
- [ ] **Step 2:** `git switch -c feature/recurring-plan dev`.
- [ ] **Step 3:** Stage both files by name; commit `docs: add recurring plan design and plan`.

---

### Task 1: Models and schedule

**Files:**
- Create in `B/domain/recurring/model/`: `RecurringPlan.kt`, `RecurrenceFrequency.kt`, `RecurringPeriod.kt`, `PeriodStatus.kt`
- Create: `B/domain/recurring/service/RecurrenceSchedule.kt`
- Test: `T/domain/recurring/TestRecurring.kt` (builders `testPlan(...)`, `testPeriod(...)`), `T/domain/recurring/service/RecurrenceScheduleTest.kt`

**Interfaces (produces):**
- `enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY, YEARLY }`, `enum class PeriodStatus { OPEN, PAID, SKIPPED }`
- `data class RecurringPlan(id, name, amount: Long, type: TransactionType, accountId, toAccountId: String?, categoryId: String?, merchantName: String?, frequency, intervalCount: Int, startDate: LocalDate, nextDueDate: LocalDate, shouldAutoCreate: Boolean, autoWriteFrom: LocalDate, remindDaysBefore: Int, isActive: Boolean, createdAt: Long, updatedAt: Long)`; `val accountIds: Set<String>`
- `data class RecurringPeriod(id, planId, dueDate: LocalDate, status, transactionId: String?, isWriteBlocked: Boolean, rejectedTransactionIds: Set<String>, remindedAt: Long?, askedAt: Long?, createdAt: Long, updatedAt: Long)`
- `toString()` of both shows ids, dates, type and status only.
- In `RecurrenceSchedule.kt`: `fun RecurringPlan.dueDateAt(n: Int): LocalDate`, `fun RecurringPlan.firstDueFrom(from: LocalDate): LocalDate`, `fun RecurringPlan.dueDatesBetween(from: LocalDate, until: LocalDate): List<LocalDate>` (both inclusive), `val RecurringPlan.matchWindow: Int`, `fun RecurringPlan.restartDate(today: LocalDate, periods: List<RecurringPeriod>): LocalDate`

- [ ] **Step 1: Write the failing tests** in `RecurrenceScheduleTest`:

| Test | Input | Expected |
|---|---|---|
| `the 31st falls back and returns` | monthly from 2027-01-31, n = 0..3 | 01-31, 02-28, 03-31, 04-30 |
| `a leap February keeps the 29th` | monthly from 2028-01-31, n = 1 | 2028-02-29 |
| `yearly on Feb 29` | yearly from 2028-02-29, n = 1, 4 | 2029-02-28, 2032-02-29 |
| `every three months` | monthly, interval 3, from 2026-11-30, n = 1, 2 | 2027-02-28, 2027-05-30 |
| `no drift over 24 months` | monthly from 2026-12-31 | n = 24 is 2028-12-31 |
| `first due from a date` | monthly from 2026-12-31, from 2027-02-28 / 2027-03-01 | 2027-02-28 / 2027-03-31 |
| `window by frequency` | daily 1, 2, 3, 7; weekly 1; monthly 1; yearly 1 | 0, 0, 1, 3; 3; 3; 3 |
| `restart includes today` | monthly from today, no periods | today |
| `restart skips a date that has a period` | open period today | next month |
| `restart keeps away from a paid early period` | paid period 2026-12-05, plan now from 2026-12-06, today 2026-12-03 | 2027-01-06 |
| `restart of a daily plan` | paid period today | tomorrow |
| `a write-blocked period counts like a paid one` | blocked open 2026-12-05, plan from 2026-12-06 | 2027-01-06 |

- [ ] **Step 2:** Run `*RecurrenceScheduleTest`. Expected: compile failure.
- [ ] **Step 3: Implement.** Due date n: spec "Schedule". `matchWindow = min(3, (d - 1) / 2)` with d = interval × 1, 7, 28 or 365. `firstDueFrom` estimates n from the distance and steps to the first match; it must not walk from 0 for a daily plan years old. `restartDate`: spec "Restart".
- [ ] **Step 4:** Run the class, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(db): add recurring plan models and schedule`.

---

### Task 2: Tables and repository

**Files:**
- Create: `B/data/recurring/local/entity/RecurringPlanEntity.kt`, `RecurringPeriodEntity.kt`; `B/data/recurring/local/dao/RecurringDao.kt`; `B/data/recurring/mapper/RecurringMapper.kt`; `B/data/recurring/repository/RecurringRepositoryImpl.kt`; `B/domain/recurring/repository/RecurringRepository.kt`; `app/schemas/.../18.json` (generated)
- Modify: `B/data/database/FinoteDatabase.kt`, `B/di/RepositoryModule.kt`
- Test: `T/data/recurring/repository/RecurringRepositoryImplTest.kt`, `T/data/database/migration/MigrationPolicyTest.kt`, `T/data/database/MoneyToStringTest.kt`, `T/domain/recurring/FakeRecurringRepository.kt`

**Interfaces (produces):** `interface RecurringRepository`:
- `fun observePlans(): Flow<List<RecurringPlan>>`, `fun observePeriods(): Flow<List<RecurringPeriod>>`
- `suspend fun getPlans(): List<RecurringPlan>`, `getPlan(id): RecurringPlan?`, `insertPlan(plan)`, `updatePlan(plan)`, `deletePlan(id)`
- `suspend fun getPeriods(planId: String): List<RecurringPeriod>`, `getPeriod(id): RecurringPeriod?`, `getOpenPeriods(): List<RecurringPeriod>`, `getPeriodOfTransaction(transactionId): RecurringPeriod?`, `insertPeriods(periods)`, `updatePeriod(period)`, `deletePeriods(ids: Set<String>)`
- `suspend fun getLostPeriods(): List<LostPeriod>`: `PAID` periods whose `transactionId` is null or whose row has `deletedAt`; `data class LostPeriod(val period: RecurringPeriod, val isHiddenByPairing: Boolean)` in `domain/recurring/model`, `isHiddenByPairing` = the row has `pairedIntoId`
- `suspend fun getUnlinkedRows(accountIds: Set<String>, from: Long, until: Long): List<Transaction>`: live, not `ADJUSTMENT`, linked to no period, source or destination in `accountIds`, `from <= timestamp < until`
- `suspend fun hasAdjustmentAfter(accountIds: Set<String>, time: Long): Boolean` (live rows), `suspend fun hasPendingNotifications(): Boolean`

- [ ] **Step 1: Write the failing tests.**
  - Migration: `migration 17 to 18 adds empty recurring tables and keeps rows`; `v8 rows survive every migration and the reopen` must pass.
  - Repository (`InMemoryDatabaseRule`): `plan and period round trip` (dates and two rejected ids); `a second period on the same date is refused`; `one row cannot pay two periods`; `deleting a plan drops its periods and keeps the transaction`; `purging a row clears the link` (delete through raw SQL); `lost periods tell a paired row from a deleted one`; `unlinked rows leave out linked, deleted and adjustment rows and include the destination side`; `adjustment after a time` (before, after, deleted); `pending notifications`.
  - `MoneyToStringTest`: add both entities and both models in the style of the existing cases.
- [ ] **Step 2:** Run the classes. Expected: compile failure.
- [ ] **Step 3: Entities** as in the spec's Data section. Columns `autoCreate` through `@ColumnInfo(name = "autoCreate")` on `shouldAutoCreate`; ids of rejected rows joined with `,`. Index `accountId`, `toAccountId`, `categoryId`, `nextDueDate`; unique `(planId, dueDate)` and `transactionId`.
- [ ] **Step 4: Migration.** `@AutoMigration(from = 17, to = 18)` on `FinoteDatabase`. If the project's `MigrationTestHelper` setup cannot run it, write `Migration17To18.kt` like `Migration13To14.kt`, add it to `FINOTE_MIGRATIONS`, and report it.
- [ ] **Step 5: DAO, mapper, repository** with `storage { }`, `db.storageWrite { }` and `mapStorageErrors()` like `BudgetRepositoryImpl`. Bind it. `FakeRecurringRepository` keeps lists in memory for ViewModel tests.
- [ ] **Step 6:** Run the classes, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `feat(db): add recurring tables`.

---

### Task 3: Matching, states and candidates (risky: review)

**Files:**
- Create in `B/domain/recurring/service/`: `RecurringMatcher.kt`, `PeriodStates.kt`, `PeriodCandidates.kt`
- Create in `B/domain/recurring/model/`: `PeriodCandidate.kt`
- Test: one test class per service file in `T/domain/recurring/service/`

**Interfaces (produces):**
- `fun matchPeriods(plans: List<RecurringPlan>, open: List<RecurringPeriod>, rows: List<Transaction>, zone: ZoneId): Map<String, String>` (period id to transaction id)
- `fun RecurringPlan.isTracked(accounts: Map<String, Account>): Boolean`, `fun RecurringPlan.isUsable(accounts: Map<String, Account>): Boolean`
- `fun willWrite(plan: RecurringPlan, period: RecurringPeriod, accounts: Map<String, Account>): Boolean`: the conditions of "Automatic writing" without the date bounds against today: active, usable, untracked, `shouldAutoCreate`, not blocked, `autoWriteFrom <= dueDate`
- `fun questionDate(plan, period, accounts): LocalDate?`: null when `willWrite`; the due date when untracked; `dueDate + matchWindow + 1` when tracked
- `fun canRecord(plan, period, accounts, today): Boolean`: untracked, or `today >= dueDate + matchWindow + 1`
- `enum class CandidateAction { LINK, CONVERT, NOTE }`, `data class PeriodCandidate(val transaction: Transaction, val action: CandidateAction)`
- `fun periodCandidates(plan, period, periods: List<RecurringPeriod>, rows: List<Transaction>, accounts, zone): List<PeriodCandidate>`; `rows` are all live rows of the plan's accounts within `CANDIDATE_MARGIN_DAYS` (34) of the due date, `periods` are all periods of the plan plus the period of each linked row, of any plan (a linked row or one past 31 days is not offered, but counts as the other half of a transfer)

- [ ] **Step 1: Write the failing tests.**

`RecurringMatcherTest` (zone `Asia/Ho_Chi_Minh`, monthly plan due 2026-12-10, 260,000 expense):

| Test | Expected |
|---|---|
| `three days away matches, four does not` | 12-07 and 12-13 match; 12-06 and 12-14 do not |
| `the local date decides` | a row at 2026-12-13T16:59Z matches, 17:00Z does not |
| `a daily plan matches the same day only` | |
| `amount, type, account and destination must be equal` | one case each, no match |
| `adjustment and rejected rows never match` | |
| `a RECURRING row matches` | |
| `one row goes to the nearer plan, then the older` | |
| `one row pays one period` | two weekly periods, one row between |

`PeriodStatesTest`: tracked by source, by destination, and neither; `an automatic plan on a linked account is a question` (window + 1); `an untracked ask-first plan asks on the due date`; `a period before autoWriteFrom is a question`; `a paused plan asks`; `record waits on a tracked account` at due + 3 and + 4.

`PeriodCandidatesTest`: `nearest amount first`; `31 days in, 32 out`; `last month's paid row is not listed`; `a row matched to the next period is listed when dated between the two`; for a transfer plan: `an expense half converts when the destination is untracked`; `no conversion when the destination is tracked`; `no conversion when the income is already there`; `an income half is a note`; `an expense plan never lists transfers`.

- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement** from the spec sections Match, Automatic writing and Answers. The matcher builds every allowed pair, sorts by (days apart, due date, plan `createdAt`, plan id, row `createdAt`, row id) and takes greedily.
- [ ] **Step 4:** Run them, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(db): match recurring periods with ledger rows`.

---

### Task 4: The sync pass (risky: review)

**Files:**
- Create: `B/domain/recurring/usecase/SyncRecurringUseCase.kt`, `WriteDuePeriodUseCase.kt` (same folder); `B/domain/recurring/port/RecurringNotifier.kt`, `RecurringScheduler.kt`; `B/domain/recurring/model/RecurringReminder.kt`
- Test: `T/domain/recurring/usecase/SyncRecurringUseCaseTest.kt` (Robolectric, real repositories over `InMemoryDatabaseRule`, `MutableClock`), `T/domain/recurring/FakeRecurringNotifier.kt`, `FakeRecurringScheduler.kt`

**Interfaces:**
- Consumes: Tasks 1–3, `AddTransactionUseCase`, `AccountRepository`, `manualTimestamp`.
- Produces:
  - `enum class ReminderKind { UPCOMING, NEEDS_ANSWER }`, `data class RecurringReminder(planId, planName, dueDate: LocalDate, kind)`; `toString()` hides the name
  - `interface RecurringNotifier { fun isEnabled(): Boolean; fun notify(reminder: RecurringReminder); fun cancel(planId: String) }`
  - `interface RecurringScheduler { fun enable(); fun disable() }`
  - `SyncRecurringUseCase.invoke(canAsk: Boolean = false)`; throws `StorageException`
  - `WriteDuePeriodUseCase.invoke(periodId: String, today: LocalDate)`

- [ ] **Step 1: Write the failing tests.** Today 2026-12-10, zone `Asia/Ho_Chi_Minh`. `cash` is untracked; `bank` has `bankPackageName`; both start at 10,000,000.

| Test | Assertions |
|---|---|
| `a due automatic plan writes one row` | source `RECURRING`, note = plan name, balance down, period `PAID`; a second sync changes nothing |
| `a tracked account is never written` | period stays `OPEN`, no row |
| `an early bank row pays the period` | bank row 2 days before; no reminder on the due date |
| `a manual row the day before stops the automatic one` | one row in the ledger |
| `three missed periods are written on their dates` | weekly plan, clock 3 weeks on: rows at noon of each past due date, balance down three times |
| `a clock set back writes nothing new` | |
| `a deleted row does not return` | period `OPEN`, blocked, `askedAt` 0, `transactionId` null |
| `a row hidden by pairing reopens as normal` | not blocked, `askedAt` null, matches a later real row |
| `linking the account to a bank stops writing` | |
| `an unusable account opens and writes nothing, and goes on after its return` | period opened before the archive becomes a question; `autoWriteFrom` = the day of the last pass while archived |
| `an adjustment after the due date blocks the write` | also when it is on the transfer's destination |
| `a refused write becomes a question` | category of the wrong type; blocked; the next plan is still written |
| `an overflowing balance blocks one plan only` | |
| `a paused plan reopens a deleted row and opens nothing` | |
| `two plans, one row` | the nearer plan is paid |
| `a row saved between the phases is not doubled` | repository delegate that inserts the manual row before `WriteDuePeriodUseCase` reads |
| `upcoming once` / `not for a daily plan` | |
| `a question only with canAsk and no pending log` | untracked from the due date, tracked from + 4; once |
| `only the question when both are due` | one `notify`; both marks set |
| `three late periods of an ask-first plan send one question` | one `notify` with the newest due date; all three `askedAt` set |
| `reminders wait while notifications are off` | no mark, no `notify`; sent on the next pass after they are on |
| `a paid period cancels the notification` | |
| `the scheduler follows active plans` | enabled with one, disabled with none |

- [ ] **Step 2:** Run it. Expected: compile failure.
- [ ] **Step 3: `WriteDuePeriodUseCase`.** One `tx.write`: read period and plan again; stop unless `OPEN`, `willWrite` and `dueDate <= today`; run `matchPeriods` for this period over fresh `getUnlinkedRows` and link a hit; block on `hasAdjustmentAfter`; else `AddTransactionUseCase`. A nested write that ends in `Err` makes the whole outer transaction roll back silently, so return the `Err` and block the period in a second transaction.
- [ ] **Step 4: `SyncRecurringUseCase`.** Process-wide `Mutex` like `SettlePendingLogsUseCase`. Phase 1 in one `tx.write`: open, reopen, match (spec "The sync pass"), skipping a plan on `ArithmeticException` or `DateTimeException`. Then `WriteDuePeriodUseCase` per due period, oldest first, with a `shortcut:` comment on the rebuild per insert. Then reminders, only when `notifier.isEnabled()`; otherwise no mark is written, so the reminder waits until the user turns notifications on. Marks and sends sit inside one `withContext(NonCancellable)`; one reminder per plan, the newest due date. Before sending, cancel the notification of each plan whose last announced period, derived from the marks, is no longer `OPEN`. Last: `scheduler.enable()` when an active plan exists, else `disable()`.
- [ ] **Step 5:** Run the class, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(balance): sync recurring plans with the ledger`.

---

### Task 5: Answers (risky: review)

**Files:**
- Modify: `RecurringRepository`, `RecurringRepositoryImpl`, `RecurringDao`, `FakeRecurringRepository` (two reads, see Step 3)
- Create in `B/domain/recurring/usecase/`: `GetPeriodCandidatesUseCase.kt`, `RecordPeriodUseCase.kt`, `LinkPeriodUseCase.kt`, `SkipPeriodUseCase.kt`, `ReopenPeriodUseCase.kt`; `B/domain/recurring/error/RecurringError.kt`
- Test: one class per use case in `T/domain/recurring/usecase/` (Robolectric, same setup as Task 4)

**Interfaces (produces):**
- `sealed interface RecurringError`: `NotFound`, `PeriodChanged` (no longer in the expected state), `StillReading` (a `PENDING` log), `TooEarly`, `InvalidAmount`, `InvalidDate`, `InvalidName`, `InvalidSchedule`, `AccountUnusable`, `InvalidCategory`, `InvalidTransfer`, `data class NeedsConfirmation(val reasons: Set<ConfirmReason>)`, `data class Ledger(val error: TransactionError)`; `sealed interface ConfirmReason { data class SameAmount(val transactionId: String); data object AdjustedAfter }`
- `GetPeriodCandidatesUseCase.invoke(periodId): List<PeriodCandidate>`
- `RecordPeriodUseCase.invoke(periodId, amount: Long, date: LocalDate, confirmed: Set<ConfirmReason> = emptySet()): Outcome<Unit, RecurringError>`
- `LinkPeriodUseCase.invoke(periodId, transactionId): Outcome<Unit, RecurringError>`; it links, moves or converts by the candidate's action, and refuses a row that is no candidate any more with `PeriodChanged`
- `SkipPeriodUseCase.invoke(periodId)`, `ReopenPeriodUseCase.invoke(periodId)`: `Outcome<Unit, RecurringError>`; reopen serves `PAID` ("Not this one") and `SKIPPED`
- Each calls `sync()` after its commit; the sync cancels the notification when the answered period was the announced one, so an answer never calls `notifier.cancel` itself. A `StorageException` from that trailing `sync()` is swallowed: the answer is already stored, and the next trigger syncs again. Same rule in Task 7.

- [ ] **Step 1: Write the failing tests.**
  - Record: `writes one row and pays the period`; `a second call is PeriodChanged and writes nothing`; `a matching row is linked instead`; `an exact amount in the list asks first`, and passes with that `SameAmount` confirmed; `last month's row does not ask`; `an adjustment after the date asks`; `a tracked account is TooEarly at + 3 and allowed at + 4`; `a pending log is StillReading on a tracked account only`; `a future date is InvalidDate`; `a paused plan can still be answered`.
  - Link: `another amount pays the period`; `moving a link reopens the next period`; `a row of the period after next is not listed while the next one is open`; `an expense becomes a transfer`: same id, `TRANSFER`, destination up, `postBalance` kept, tags kept; `a half whose other side arrived meanwhile is refused`; `an income linked by another plan blocks the conversion`; `a NOTE candidate is refused`.
  - Reopen: `not this one keeps the row, blocks writing and matches the real row next day`; `a RECURRING row is refused` (`PeriodChanged`); `a skipped period opens and is not written`.
  - `a failing sync after the commit still returns Ok` (one use case is enough).
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement**, each in one `tx.write` that reads the period first. Reopening goes through `RecurringPeriod.reopenedByUser(now)` in `PeriodStates.kt`. `periodCandidates` needs linked rows too: add to `RecurringRepository` `getRows(accountIds, from, until)` (like `getUnlinkedRows`, linked rows included) and `getPeriodsPaidBy(transactionIds: Set<String>): List<RecurringPeriod>`, with repository tests. Pass `getPeriods(plan.id) + getPeriodsPaidBy(rowIds)` and the rows within `CANDIDATE_MARGIN_DAYS`. `getUnlinkedRows` stays strict, because the matcher uses it. Conversion: `UpdateTransactionUseCase` with a `TransactionEdit` built from the row (same amount, date, note, flags; `tagIds = null`; `categoryId = null`; type `TRANSFER`; `toAccountId` from the plan). `Record` uses `manualTimestamp(date, clock)`.
- [ ] **Step 4:** Run them, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(balance): answer recurring periods`.

---

### Task 6: Accounts and categories (risky: review, merge SQL only)

**Files:**
- Modify: `AccountMergeRepository`, `AccountMergeRepositoryImpl`, `AccountMergeDao`; `AccountRules.kt`, `MergeSuggestions.kt` (it calls `checkMerge`), `MergeRejection`; `MergeAccountsUseCase`, `AddAccountIdentifierUseCase`, `ObserveMergeSuggestionsUseCase`; `DeleteAccountUseCase`, `AccountError`, `AccountRepository` and its impl; `CategoryRepository`, `CategoryRepositoryImpl`, `DeleteImpact`, `CountCategoryTransactionsUseCase`; `ui/settings/accountedit/logic/AccountEditMessages.kt`, `ui/settings/categoryedit/component/DeleteMoveSheet.kt`; `CategoryEditScreenshots.kt` in `app/src/screenshotTest` (it builds a `DeleteImpact`, and `testDebugUnitTest` does not compile it); strings
- Test: the existing tests of every modified class; the fakes of the modified interfaces

**Interfaces (produces):**
- `MergeRejection.HAS_RECURRING_PLAN`; `AccountMergeRepository.countTransferPlansBetween(sourceId, targetId): Int`; `checkMerge` takes `plansBetween: Int` after `transfersBetween`
- `AccountError.HasRecurringPlans`; `AccountRepository.countRecurringPlans(id): Int` (source or destination); `checkDelete(liveTransactions, recurringPlans)`
- `CategoryRepository.countRecurringPlans(ids: Set<String>): Int`; `DeleteImpact.plans: Int`, part of `isEmpty`

- [ ] **Step 1: Write the failing tests.**
  - Accounts: `deleting an account with a plan is refused` (as source and as destination); `a merge moves plans of both sides`; `a merge with a transfer plan between the two is refused` in all three callers.
  - Categories: `plans move to the target`; `a delete without a target clears the category`; the count includes plans, and a category used only by a plan is not empty.
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement** from the spec section "Accounts and categories". Plans move to the chosen target itself, not to its top-level parent as budgets do. The plan updates run inside the existing write transactions of `merge` and `deleteAndMove`.
- [ ] **Step 4: Texts** in four languages: account deletion refused, merge refused, plan count in the delete sheet (plural).
- [ ] **Step 5:** Run them, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(balance): respect recurring plans in account and category changes`.

---

### Task 7: Save, pause, delete (risky: review)

**Files:**
- Create in `B/domain/recurring/usecase/`: `SaveRecurringPlanUseCase.kt`, `SetRecurringPlanActiveUseCase.kt`, `DeleteRecurringPlanUseCase.kt`; `B/domain/recurring/model/RecurringPlanDraft.kt`, `SaveRecurringResult.kt`; `B/domain/budget/model/PromptTopic.kt`
- Modify: `B/domain/budget/repository/NotificationPromptRepository.kt`, its impl, `SaveBudgetUseCase.kt` and their tests
- Test: one class per new use case in `T/domain/recurring/usecase/`

**Interfaces (produces):**
- `data class RecurringPlanDraft(id: String?, name, amount, type, accountId, toAccountId, categoryId, merchantName, frequency, intervalCount, startDate, remindDaysBefore, shouldAutoCreate)`
- `SaveRecurringPlanUseCase.invoke(draft): Outcome<SaveRecurringResult, RecurringError>`; `data class SaveRecurringResult(val nextDueDate: LocalDate, val shouldAskNotificationPermission: Boolean)`. `nextDueDate` is the date computed in the save transaction, before `sync()` moves the plan on.
- `SetRecurringPlanActiveUseCase.invoke(id, isActive)`, `DeleteRecurringPlanUseCase.invoke(id)`: `Outcome<Unit, RecurringError>`
- `enum class PromptTopic { BUDGET, RECURRING }`; `wasAsked(topic)`, `markAsked(topic)`. The budget key stays `asked`; recurring uses `asked_recurring` in the same prefs file, which is already out of backup.

- [ ] **Step 1: Write the failing tests.**
  - Save: `a plan due today is written on save` (one row, also after a second save without changes); `a past first date is InvalidSchedule`, also on a schedule edit, but not on an edit that leaves the schedule alone; each value error; `an automatic plan with 0 days is InvalidSchedule`; `turning automatic on writes no late period`; `changing the account writes no late period`; `moving the date by a day after an early payment writes nothing` (the result says 2027-01-06); `a plan due today returns today`; `a schedule edit removes open periods from today on and keeps late and blocked ones`; `a schedule edit cancels the notification`; `an amount edit changes later rows only`; `the permission is asked once, apart from budgets`.
  - Pause and resume: `pausing cancels the notification`; `resume runs the sync` (the scheduler is enabled again); `resume on the due day keeps the one period`; `dates inside the pause are not made up`; `a blocked period survives a pause and is not written`.
  - Delete: `rows stay, periods go, the notification is cancelled`.
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement** from the spec section "Editing, pausing, deleting". Value rules: name not blank; amount in `1..BudgetRules.MAX_LIMIT`; interval 1..99; reminder 0, 1, 3 or 7, and not 0 when automatic on an untracked account; a transfer has a different destination and no category; the category is live and of the plan's type; accounts are usable. Every save, resume, pause and delete ends with `sync()`, so the scheduler follows the active plans. After the commit, a schedule edit calls `notifier.cancel(planId)` before `sync()`; pause and delete call it after `sync()`.
- [ ] **Step 4:** Run them, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(balance): save and manage recurring plans`.

---

### Task 8: Worker, triggers and notifications (risky: review)

**Files:**
- Create: `B/work/RecurringWorker.kt`, `B/work/WorkRecurringScheduler.kt`, `B/ui/common/notification/AndroidRecurringNotifier.kt`, `B/ui/common/notification/NotificationSupport.kt`, `B/di/RecurringModule.kt`
- Modify: `B/work/SettleWorker.kt`, `B/work/BalanceRefresher.kt`, `B/ui/common/notification/AndroidBudgetNotifier.kt`, `BudgetAlertSettings.kt`, `B/MainActivity.kt`, `B/ui/navigation/AlertNavigation.kt`, `FinoteNavHost.kt`, `NavKeys.kt`; strings
- Test: `T/work/RecurringWorkerTest.kt`, `WorkRecurringSchedulerTest.kt`, `SettleWorkerTest.kt`, `BalanceRefresherTest.kt`, `T/ui/common/notification/AndroidRecurringNotifierTest.kt`, `T/ui/navigation/BudgetNavigationTest.kt`

**Interfaces (produces):**
- `NotificationSupport.kt`: the localized resources, the channel-aware `isChannelEnabled(context, channelId)`, one function that holds the permission check and the `notify` call together (Lint wants them in one place), and `openTabIntent(context, target, requestCode)`, moved out of the budget adapter. `areBudgetAlertsEnabled` stays and delegates; add `areRecurringRemindersEnabled(context)`.
- `const val OPEN_TAB_RECURRING = "recurring"`; `RecurringSettings` nav key
- `class OpenTabRequest(val target: String)` in `ui/common/notification`, compared by identity, so each tap is a new request; `FinoteNavHost(openTabRequest: OpenTabRequest?)`; `openTabFromAlert(backStack, target)`: recurring gives `[Overview, Settings, RecurringSettings]`

- [ ] **Step 1: Write the failing tests.**
  - `RecurringWorkerTest`: `refreshes the balances, then syncs with canAsk`; `a storage error retries`; `a failed refresh still syncs`.
  - `WorkRecurringSchedulerTest`: `first run at the next nine o'clock` (from 08:59 one minute; from 09:00 exactly 24 hours; from 09:01 23 h 59 min; local time); `a second enable keeps the schedule`; `disable cancels`.
  - `SettleWorkerTest`: `a settled notification pays its period` (this one on the real repositories over `InMemoryDatabaseRule`; the fakes share no rows); `a failing sync does not change the result`; `the settle pass never asks`.
  - `BalanceRefresherTest`: `syncs once per run and again on a new day`; `not every minute`; `a failed sync is tried again next minute`.
  - Notifier: `one plan posts one notification` (two reminders, one active); no digit of the amount in title or text; the public version has only the channel name; `cancel removes it`; `isEnabled is false without the permission or with the channel off`; nothing posted when the channel is off.
  - Navigation: tap from an empty stack, from an open sheet, during onboarding setup (nothing), when already on top (nothing), and with an unknown target (nothing: any app can send the extra).
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement.** The worker refreshes the balances first, for the reason `SettleWorker` does: a background booking must not run with a later cutoff than the stored one. `CancellationException` always passes. `WorkRecurringScheduler`: 24 hours, no constraints, `KEEP`, initial delay from the injected `Clock`. `BalanceRefresher` takes `Provider<SyncRecurringUseCase>`, runs it after the balances on the default dispatcher, and remembers the last synced day inside `run()`.
- [ ] **Step 4: Texts** in four languages: channel name, "upcoming" and "needs an answer" lines with the plan name and the day.
- [ ] **Step 5:** Run them and `*KonsistTest`, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(notif): remind about recurring plans`.

---

### Task 9: List and answer sheet

**Files:**
- Create: `B/domain/recurring/usecase/ObserveRecurringUseCase.kt`, `B/domain/recurring/model/RecurringOverview.kt`; `B/ui/settings/recurring/RecurringContract.kt`, `RecurringViewModel.kt`, `RecurringScreen.kt`, `component/PeriodAnswerSheet.kt`, `component/ConfirmRecordDialog.kt`, `component/RecurringRow.kt`; `B/ui/navigation/RecurringEntries.kt`
- Move: `ui/budget/component/NotificationOffBanner.kt` to `ui/common/component/display/`, with its text as a parameter and previews
- Modify: `SettingsScreen.kt`, `SettingsContract.kt`, `SettingsViewModel`, `SettingsEntries.kt`, `FinoteNavHost.kt`; strings; `docs/design-system.md` (the moved banner)
- Test: `T/domain/recurring/usecase/ObserveRecurringUseCaseTest.kt`, `T/ui/settings/recurring/RecurringViewModelTest.kt`, `RecurringScreenTest.kt`; screenshots in `app/src/screenshotTest/kotlin/.../ui/settings/recurring/`

**Interfaces (produces):**
- `ObserveRecurringUseCase.invoke(today: LocalDate): Flow<RecurringOverview>`; `RecurringOverview(questions: List<PeriodItem>, upcoming: List<PlanItem>, paused: List<PlanItem>)`, `PeriodItem(plan, period, daysLate: Int)`, `PlanItem(plan, dueDate: LocalDate?, state: PlanItemState)`, `enum class PlanItemState { WILL_WRITE, WILL_ASK, WAITING_FOR_BANK, ACCOUNT_UNUSABLE, PAUSED }`
- `PeriodAnswerSheet(state: AnswerSheetState, onIntent: (AnswerIntent) -> Unit)`; `AnswerSheetState` and `AnswerIntent` live in `logic/AnswerSheetState.kt`, because a Contract file may hold one State and one Intent only. The Record flag is `isRecordable`.
- `class PeriodAnswerActions` in `logic/PeriodAnswerActions.kt`: loads candidates, records, confirms, links, skips, reopens, maps errors to messages and guards a double tap. It holds no state: it takes and returns `AnswerSheetState`, whose `isSaving` is the double-tap guard. Both ViewModels use it, like `RefundActions` in `ui/cashentry/logic`

- [ ] **Step 1: Write the failing tests.**
  - Use case: grouping by the spec's Screens section: an untracked question on the due date, a tracked one from + 4 and "waiting" before that, a late period of a paused plan in the first group, an unusable account, order by due date then name.
  - ViewModel: `opening the screen runs the sync`; `a new day regroups` (`CurrentDay`); load error and retry; the sheet loads candidates; record with confirmation; `PeriodChanged` closes the sheet with a message; `StillReading` and `TooEarly` messages; a second tap while saving does nothing.
  - Screen: empty groups are hidden; the status is a word; the answer sheet order is ledger rows, record, skip; three ledger rows, then "See more" shows the rest; moving a link on an automatic plan says that the app will write the next period itself; record is absent while `isRecordable` is false; a `NOTE` row has a note and no button; a `CONVERT` row says that it becomes a transfer to the other account; the banner is read in the Route and follows `areRecurringRemindersEnabled` on resume, like `BudgetRoute`.
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement** with house components (`FinoteTopBar`, `FinoteSection`, `FinoteListRow`, `FinoteBottomSheet`, `FinoteDialog`, `FinoteEmptyState`, `FinoteErrorState`, `MoneyText`) and `LoadRetry` as in `KeywordRulesViewModel`. A Settings row "Định kỳ" in the accounts group.
- [ ] **Step 4:** Run them, the "Screen checklist" in `docs/design-system.md`, then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): list recurring plans and answer due periods`.

---

### Task 10: Plan form

**Files:**
- Create: `B/domain/recurring/usecase/ObserveRecurringPlanUseCase.kt`; `B/ui/settings/recurringedit/RecurringEditContract.kt`, `RecurringEditViewModel.kt`, `RecurringEditScreen.kt`, `component/RecurringForm.kt`, `component/PeriodHistory.kt`, `component/DeletePlanDialog.kt`, `logic/RecurringEditDraft.kt`, `logic/RecurringEditMessages.kt`
- Modify: `NavKeys.kt` (`EditRecurring(id: String? = null)`), `RecurringEntries.kt`; strings
- Test: `T/ui/settings/recurringedit/` (ViewModel, screen, draft); screenshots

**Interfaces:**
- Consumes: Task 5 and 7 use cases, `PeriodAnswerSheet` and `PeriodAnswerActions` from Task 9.
- Produces: `ObserveRecurringPlanUseCase.invoke(id): Flow<RecurringPlanDetail?>`, `RecurringPlanDetail(plan, periods: List<RecurringPeriod>, isTracked: Boolean)`; the last 12 periods, newest first.

- [ ] **Step 1: Write the failing tests.**
  - Draft: Save is off until name, amount and account are set; changing the type clears the category and the destination; turning automatic on with 0 days moves the reminder to 1.
  - ViewModel: create, edit, each `RecurringError` as a field or form message; `the next due date is shown after a create or a schedule edit`, not after another edit, where `nextDueDate` skips the open period (the close message, shown by the host as in `accountEditEntry` with `onClose(message)`); the permission is asked after the first save and the screen closes after the answer; pause, resume, delete with confirmation; a plan deleted elsewhere closes the screen; Save, Pause, Resume and Delete are blocked while one of them runs; "Not this one" is absent on a `RECURRING` row and tells that a converted row stays a transfer.
  - Screen: a tracked account shows the waiting line instead of the switch; the form says that reminders can be late; text at 200% wraps.
  - Answers: `an open period opens the answer sheet`; `record is hidden before the question is due on a tracked account`; a skipped period offers Reopen.
- [ ] **Step 2:** Run them. Expected: compile failure.
- [ ] **Step 3: Implement** with `FinoteForm`, `FinoteTextField`, `PickerRow`, `FinoteSegmented`, `FinoteChip`, `FinoteSwitchRow`, `FinoteDatePicker`; the permission launcher pattern of `BudgetEditScreen.kt`.
- [ ] **Step 4:** Run them, the "Screen checklist", then the full `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): create and edit recurring plans`.

---

### Task 11: Docs and branch gate (controller)

- [ ] **Step 1:** Update the docs listed in the spec, "Docs in the same branch"; roadmap section 1 (DB version 18, new screen) and section 5 (step 24 ✅ with spec and plan links).
- [ ] **Step 2:** Render the new screens' screenshots, and update the references of `SettingsScreenshots`, which the new row changes. Look at them once: light, dark, 200% text. Commit all PNGs: `feat(ui): add recurring screenshots`.
- [ ] **Step 3:** Run `qualityGate`. Expected: `exit_status` 0.
- [ ] **Step 4: Commit** `docs: record recurring plans in the roadmap`.
- [ ] **Step 5:** `reviewer`, mode `branch`, with the gate summary. Then ask the user before the squash into `dev`.
