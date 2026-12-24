# Swipe to Delete with Undo Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Delete a transaction with one swipe, or from its menu without a question, and take the last delete back exactly as it was.

**Architecture:** A delete in `domain/trash` returns a receipt, and an undo use case puts the row back from it or refuses. One ViewModel, `TransactionMenuViewModel` at the nav host, runs both deletes and holds the one undo offer. The swipe lives in `TransactionRow`; each list only says which rows may use it.

**Tech Stack:** Kotlin, coroutines, Room 3, Hilt, Compose Material 3, Navigation3, JUnit4 + Robolectric, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-24-swipe-undo-design.md`. Read it before any task: it holds the rules, this plan holds names, order and tests.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`, `S/` = `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/`.

## Global Constraints

- Undo gives back exactly what was there, or writes nothing and says so. No schema change. `RestoreTrashUseCase` and `DeleteTransactionUseCase` do not change.
- The menu keeps its delete question until Undo works (Task 4). No task leaves a delete that has neither.
- Money is `Long` VND. No amount, note, name or notification text in Logcat or `toString()`.
- No new dependency. minSdk 26.
- Limits: 400 lines a file, 80 a composable (`*Screen` 120), 60 a function, 6 parameters (composables exempt). `OverviewScreen.kt` is at 390 lines, `TransactionListScreen.kt` at 376, the `FinoteNavHost` function at 79, so its new wiring goes in the helpers of Tasks 6 and 7.
- A file in a feature's `component/` has one non-private composable, named like the file. `ui/common` never imports a feature. No composable forwards a ViewModel to another one. Motion values are tokens in `FinoteMotion`. compose-rules may not be suppressed: no composable takes a `MutableList`, and no lambda parameter of a composable is named `on…ed`.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN`. Reuse a string that has the text. Remove a string nothing uses.
- Fake data in tests. Run only the affected classes while working; end each code task with one full `testDebugUnitTest`, and Tasks 4–8 also with `spotlessCheck`, which the commit hook runs. All through the `gradle-run` skill.
- `coder` never commits. The controller commits each finished task, a risky one after its review. No AI attribution in a commit. The controller runs `detektDebug` after Tasks 4 and 6.
- Skills: every task `ponytail:ponytail`; Tasks 3–8 `compose-state-and-effects`; Tasks 5, 6, 8 `ui-ux-pro-max:ui-ux-pro-max`; Tasks 2, 3, 4 `testing-coroutines-with-runtest`; Tasks 1, 2, 3, 5–8 `using-robolectric-correctly`; Tasks 3, 4 `kotlin-concurrency-and-flow`.
- Risky tasks, reviewed one by one (`reviewer`, mode `task`): 2 (money, periods), 3 (message order), 4 (drops the question, owns the offer), 5 (touch), 6 (four lists, navigation). The branch review covers the rest.

## Review Focus

1. **A rent payment is swiped at night, the phone sleeps past midnight, the plan writes the payment again, then the user taps Undo:** refused, nothing is counted twice. Task 2, `a period paid by the plan after the delete refuses the undo`.
2. **Two rows swiped quickly:** Undo brings back the second, and the message names the second. Task 4, `a second delete replaces the offer`.
3. **A long press whose finger drifts sideways:** the menu stays and nothing is deleted. Task 5, `a long press then a drag past the threshold deletes nothing`.
4. **A delete while "Không tải được… Thử lại" shows:** Undo shows first, then the Retry is back. Task 3, `a pushed-aside message with an action comes back`.
5. **Auto-pairing folds the row while it is being swiped:** no error, no wrong Undo offer. Task 4, `a row already gone keeps the old offer`.

---

### Task 0: Branch (controller)

- [ ] **Step 1:** The N-62 fix is squashed into `dev` (it changes `UpdateTransactionUseCase.kt`, `MutableClock.kt` and the roadmap, which this plan touches too). `git status --short` lists only the spec and this plan. Anything else belongs to the user or to another session: stop and ask.
- [ ] **Step 2:** `git switch -c feature/swipe-undo dev`.
- [ ] **Step 3:** Stage the two files by name; commit `docs: add swipe to delete and undo design and plan`.

---

### Task 1: An unlinked refund counts in reports again (N-64)

**Files:**
- Modify: `B/data/transaction/local/dao/TransactionDao.kt` (`unlinkRefunds`), `B/domain/transaction/repository/TransactionRepository.kt` (its KDoc), `B/domain/transaction/usecase/UnpairTransferUseCase.kt` (`refitRefunds`), `B/domain/transaction/usecase/UpdateTransactionUseCase.kt` (comment only: purged refunds keep the flag, no more N-64), `T/domain/transaction/usecase/FakeTransactionRepository.kt`
- Test: `T/data/transaction/repository/TransactionRepositoryRefundTest.kt`, `T/domain/trash/usecase/RestoreTrashUseCaseTest.kt`, `T/domain/transaction/usecase/UnpairTransferUseCaseTest.kt`

**Interfaces (produces):** `refitRefunds(targetId, comingBack, now): Int` keeps its signature. It calls `syncLinkedRefunds` only when a kept refund's `categoryId` or `isExcludedFromAnalytics` differs from the spend.

- [ ] **Step 1: Write the failing tests.**
  - `TransactionRepositoryRefundTest`: `unlinkRefunds clears the link and keeps the balance` also asserts, on a refund stored with the flag, `assertFalse(row.isExcludedFromAnalytics)`, and that `r2` keeps its flag.
  - `RestoreTrashUseCaseTest`: `a refund unlinked from an excluded spend counts in reports` (excluded spend 100_000 with a refund that no longer fits → link null, flag false); `a refund that already matches its spend is not touched` (`updatedAt` unchanged after the spend comes back).
  - `UnpairTransferUseCaseTest`: `a split drops the flag with the link` (the setup of `a revived expense drops the refunds over its amount`, with an excluded spend).
- [ ] **Step 2:** Run the three classes. Expected: the new assertions FAIL.
- [ ] **Step 3:** Implement. The SQL sets `refundForTransactionId = NULL, isExcludedFromAnalytics = 0, updatedAt = :now`; the fake does the same.
- [ ] **Step 4:** Run the three classes and `UpdateTransactionRefundTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `fix: count a refund in reports once its link is dropped`.

---

### Task 2: Delete with a receipt, and the undo (risky)

**Files:**
- Create: `B/domain/trash/model/DeleteReceipt.kt` (all three types below), `B/domain/trash/error/UndoError.kt`, `B/domain/trash/usecase/DeleteWithUndoUseCase.kt`, `B/domain/trash/usecase/UndoDeleteUseCase.kt`
- Modify: `B/domain/trash/service/RestoreQuestions.kt`, `T/data/trash/repository/TrashRandomTest.kt`
- Test: `T/domain/trash/usecase/DeleteWithUndoUseCaseTest.kt`, `T/domain/trash/usecase/UndoDeleteUseCaseTest.kt`, `T/domain/trash/service/RestoreQuestionsTest.kt`

**Interfaces:**
- Consumes: `refitRefunds` (Task 1), `correctionWarnings`, `TransactionRepository.update` (writes the row and rebuilds the old and new accounts once, no cold start: it is the write of the undo, so no new repository method).
- Produces:

```kotlin
data class AccountStart(val initialBalance: Long, val isInitialized: Boolean)

/** What an undo needs to give the row back exactly. [starts] is by account id. */
data class DeleteReceipt(
    val row: Transaction,                 // as it was, old updatedAt included
    val deletedAt: Long,                  // read back from the stored row after the delete
    val starts: Map<String, AccountStart>,
    val periods: List<RecurringPeriod>,   // getPeriodsPaidBy(setOf(row.id)) before the delete
)

data class UndoableDelete(val receipt: DeleteReceipt, val category: Category?)
// toString() of each is its class name only.

class DeleteWithUndoUseCase(deleteTransaction: DeleteTransactionUseCase, transactions: TransactionRepository,
    accounts: AccountRepository, categories: CategoryRepository, recurring: RecurringRepository, tx: TransactionRunner) {
    /** Ok(null): the row was already deleted. */
    suspend operator fun invoke(id: String): Outcome<UndoableDelete?, TransactionError>
}

enum class UndoError { CHANGED, AMOUNT_OVERFLOW }

class UndoDeleteUseCase(transactions: TransactionRepository, accounts: AccountRepository,
    recurring: RecurringRepository, trash: TrashRepository, tx: TransactionRunner, clock: Clock) {
    suspend operator fun invoke(receipt: DeleteReceipt): Outcome<Unit, UndoError>
}

/** Whether one of [periods] that [row] could have paid was paid by another row at or after [deletedAt]. */
fun isPaidInsteadOf(row: Transaction, plans: List<RecurringPlan>, periods: List<RecurringPeriod>, deletedAt: Long, zone: ZoneId): Boolean
```

Decisions:
- `category` is null when the row has none or its category is deleted: the lists name such a row by its type.
- The checks and writes are the spec's table and list, in that order, all in one `tx.write`. Compare the stored row with `receipt.row.copy(deletedAt = receipt.deletedAt, updatedAt = receipt.deletedAt)`.
- `correctionWarnings` gets the stored (deleted) row, `trash.getLiveAdjustments` and `trash.getMergedInto` of the row's accounts, `clock.zone`.
- A period of the receipt: gone → left out; equal to the stored one → nothing; `OPEN` → `updatePeriod` with the receipt's; `SKIPPED`, or `PAID` by another row → `CHANGED`; still paid by the row but with other marks → left as stored.
- `isPaidInsteadOf` needs same route, same amount, `daysBetween(dueDate, row.localDate(zone)) <= matchWindow`, `PAID` by another row, `updatedAt >= deletedAt`, and the row not in `rejectedTransactionIds`. The use case passes only the periods of plans with the row's route and amount.
- `ArithmeticException` → `AMOUNT_OVERFLOW`. Every `Err` rolls back.

- [ ] **Step 1: Write the failing tests.** `UndoDeleteUseCaseTest` runs on Room with `RoomTransactionRunner`, set up like `RestoreTrashUseCaseTest` with a `MutableClock`. A helper `ledger()` reads every row of `transactions`, `accounts`, the balance snapshots, tag refs, `recurring_plans` and `recurring_periods`, without the `updatedAt` of accounts and snapshots. A rebuild also writes the snapshots of months that passed since the last one, so the test rebuilds the touched accounts (`AccountRepository.rebuildBalance`) before it reads "before", wherever the clock moved or a fixture wrote by DAO.

```kotlin
// each: val before = ledger(); delete; undo; assertEquals(before, ledger())
fun `a spend, an income and a refund come back exactly`()
fun `a transfer with a fee comes back exactly`()
fun `an auto-paired transfer comes back exactly`()      // and still splits
fun `a bank row on a provisional account does not move its start`()
fun `a future row comes back exactly`()
fun `a tagged row keeps its tags`()
fun `a period paid by the row is paid by it again after a sync`()
fun `a period linked by hand is paid by the row again after a sync`()
fun `a period another row paid before the delete does not refuse`()
fun `a rejected period does not refuse`()
fun `an archived account does not refuse`()
fun `an undone bank row can still pair`()               // updatedAt == createdAt as before; PairTransferUseCase or its candidate query finds it
fun `a row restored from the trash meanwhile is Ok and not written again`()

// each: Err(CHANGED), and ledger() equals the ledger right before the undo
fun `a row changed in the trash refuses the undo`()      // its account merged away
fun `a deleted account refuses the undo`()
fun `a moved start refuses the undo`()
fun `a correction made after the delete refuses the undo`()
fun `a receipt period paid by another row or skipped refuses the undo`()
fun `a period paid by the plan after the delete refuses the undo`()   // clock to the next day, real SyncRecurringUseCase writes the row
fun `a period made by a schedule edit and then paid refuses the undo`()
fun `a refund that no longer fits refuses the undo`()    // undo of the spend, and undo of the refund
fun `an overflow is AMOUNT_OVERFLOW and nothing is written`()
```

`DeleteWithUndoUseCaseTest` (fakes): `the receipt holds the row, its starts and its periods`; `a missing row is NotFound`; `a row already deleted gives null`; `a failed category read deletes nothing` (`StorageException`, row live); `a deleted category is left out`; `the texts hold no data` (`toString()` of the three types).

`RestoreQuestionsTest`: one assertion per condition of `isPaidInsteadOf`, each flipped alone.

`TrashRandomTest`: a step `UNDO(4)`: advance the clock one second, rebuild the accounts of the picked row (as above), read `transactions`, `accounts`, the snapshots and the tag refs (not the FTS tables), delete that row (random, live, no `ADJUSTMENT`), undo, `ensure(result is Outcome.Ok)` and `ensure(same rows)`, account and snapshot `updatedAt` left out.

- [ ] **Step 2:** Run the four classes. Expected: they do not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the four classes, then `testDebugUnitTest` (Konsist checks the layers). Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(balance): undo the delete of a transaction`.

---

### Task 3: A message that goes first (risky)

**Files:**
- Modify: `B/ui/common/component/overlay/FinoteSnackbar.kt`
- Test: `T/ui/common/component/overlay/FinoteSnackbarStateTest.kt` (new)

**Interfaces (produces):** `suspend fun FinoteSnackbarState.showFirst(message: String, actionLabel: String): Boolean`. True when the action was pressed, false when it timed out (`SnackbarDuration.Long`). `show` keeps its signature and its callers.

Decisions:
- `SnackbarHostState` queues on its own mutex, so `show` must hold at most one message in the host. `show` takes a mutex of `FinoteSnackbarState`; inside it waits until no `showFirst` is active, shows, and repeats when it was pushed aside and has an action. A pushed-aside message without an action is dropped: it was news, and is old by then.
- `showFirst` counts itself active, marks the message on screen as pushed aside, dismisses it, shows, and leaves the count in `finally`. Its caller being cancelled takes the message away.
- A press that lands together with the push counts as a press: only a `Dismissed` result repeats.

- [ ] **Step 1: Write the failing tests** (Robolectric, a compose rule with `FinoteSnackbar`, `mainClock` for the time):

```kotlin
fun `it shows before messages that wait`()                 // A on screen, B waiting, showFirst U -> U, then B
fun `a pushed-aside message with an action comes back`()   // and its action still returns true to its caller
fun `a pushed-aside message without an action is dropped`()
fun `it ends by itself and returns false`()                // gone after 10 s
fun `a message with an action still waits for the user`()  // show(..., "Retry") is there after 60 s
fun `the action returns true`()
fun `cancelling the caller takes the message away and lets the next one show`()
fun `a new one takes the place of the last one`()          // cancel the first caller, start the second: the second shows, nothing between is left behind
```

- [ ] **Step 2:** Run the class. Expected: it does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the class and `FinoteScaffoldTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): let one snackbar go ahead of the others`.

---

### Task 4: The menu deletes at once, with Undo (risky)

After this task Undo works from the menu, so the user can try it on a device before any swipe exists.

**Files:**
- Modify: `B/ui/transactionmenu/TransactionMenuContract.kt`, `TransactionMenuViewModel.kt`, `TransactionMenuScreen.kt`; `B/ui/settings/inbox/FailedInboxScreen.kt` and `strings.xml` ×4 (`inbox_snack_undo` → `action_undo`); `S/ui/transactionmenu/TransactionMenuScreenshots.kt` (drop `TransactionMenuDeleteDialogPreview` and its reference PNGs)
- Rename: `component/DeleteConfirmDialog.kt` → `component/DeleteAdjustmentDialog.kt`, without `isAdjustment`. Remove `cash_entry_delete_title` and `cash_entry_delete_text`.
- Test: `T/ui/transactionmenu/TransactionMenuViewModelTest.kt`, `T/ui/transactionmenu/TransactionMenuRouteTest.kt` (new), `T/ui/navigation/TransactionMenuRequestsTest.kt`

**Interfaces:**
- Consumes: Task 2 use cases, `showFirst` (Task 3).
- Produces:

```kotlin
data class TransactionMenuState(..., val offer: UndoableDelete? = null)
enum class MenuConfirmKind { DELETE_ADJUSTMENT, UNPAIR }

// new intents
data class DeleteRequested(val id: String)   // the swipe and its screen reader action
data class UndoClicked(val id: String)
data class OfferEnded(val id: String)

// new effect: what became of the delete of row [id]
data class DeleteSettled(val id: String, val isDeleted: Boolean)

enum class TransactionMenuError { LOAD, DELETE, UNPAIR, ACCOUNT_UNUSABLE, UNDO, UNDO_CHANGED }

// TransactionMenuRoute gains: onSettleDelete: (id: String, isDeleted: Boolean) -> Unit
```

Strings (vi; translate the other three):

| Name | Text |
|---|---|
| `transaction_menu_deleted` | Đã xóa %1$s, %2$s |
| `transaction_menu_undo_changed` | Dữ liệu đã thay đổi nên không hoàn tác được. Hãy khôi phục trong Thùng rác. |
| `transaction_menu_undo_error` | Không hoàn tác được. Hãy khôi phục trong Thùng rác. |

Decisions:
- DELETE in the menu: an adjustment asks as today and runs `DeleteTransactionUseCase`; its success sets `offer = null`. Every other row sends `CloseDetail(id)` and runs `DeleteWithUndoUseCase`, as `DeleteRequested` does without the `CloseDetail`.
- Result of a delete: a receipt → `offer` replaced, `DeleteSettled(id, true)`; null → offer kept, `DeleteSettled(id, true)`; `Err` or storage failure → offer kept, `ShowError(DELETE)`, `DeleteSettled(id, false)`.
- `UndoClicked` takes the offer out of the state before the write, and does nothing when the ids differ. `Ok` → `DeleteSettled(id, false)`, no message.
- `offer` is a `UndoableDelete`, so the state's `toString` prints no data.
- The Route: `LaunchedEffect(state.offer)` calls `showFirst` and then sends `UndoClicked(id)` or `OfferEnded(id)`. The text is built in composition, outside the effect: `resources.transactionTitle(row, listOfNotNull(offer.category).associateBy { it.id })` and `moneyString(row.amount, MoneyKind.Neutral)`. Konsist allows `formatMoney` only in `MoneyText.kt` and `MoneyFormat.kt`.
- The host passes `onSettleDelete = { _, _ -> }` until Task 6.

- [ ] **Step 1: Write the failing tests.** `TransactionMenuViewModelTest`; the plain delete question goes, so its cases are replaced by these, and `a null request keeps an open confirm` moves to a split:

```kotlin
fun `delete in the menu deletes at once and offers undo`()   // confirm null, CloseDetail, offer.receipt.row.id == "a"
fun `a swipe deletes at once and offers undo`()              // DeleteRequested; no CloseDetail
fun `a second delete replaces the offer`()
fun `a late undo for the first row does nothing`()           // offer is "b", UndoClicked("a") -> both deleted, offer still "b"
fun `a double tap undoes once`()                             // one write, no error
fun `undo brings the row back and settles it`()              // DeleteSettled("a", true), then DeleteSettled("a", false)
fun `an undo that finds a change says so`()                  // ShowError(UNDO_CHANGED), row deleted
fun `a failed undo says so`()                                // StorageException -> ShowError(UNDO)
fun `a failed delete keeps the old offer and settles the row`()
fun `a row already gone keeps the old offer`()               // no error, DeleteSettled("a", true)
fun `deleting an adjustment ends the offer`()                // asks, then offer == null
fun `a split keeps the offer`()
fun `an ended offer goes only when it is the shown one`()    // OfferEnded("a") while "b" is offered
```

`TransactionMenuRouteTest` (Robolectric, the real Route and a snackbar): `the message names the row and undoes it`; `the message comes back after a rotation` (`StateRestorationTester`, same ViewModel); `it times out and the offer ends`; `an unlabelled row is named by its type`. `TransactionMenuRequestsTest`: `delete from the detail closes it and deletes`.

- [ ] **Step 2:** Run the three classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. Grep each removed string and `MenuConfirmKind.DELETE` in `app/src`: no hit is left.
- [ ] **Step 4:** Run the three classes, `compileDebugScreenshotTestKotlin`, then `testDebugUnitTest`. Expected: PASS. Controller: `detektDebug`.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): undo a delete from the menu`.

---

### Task 5: The swipe in TransactionRow (risky)

**Files:**
- Create: `B/ui/common/component/display/FinoteSwipeRow.kt` (with `RowSwipe`)
- Modify: `B/ui/common/component/finance/TransactionRow.kt`, `B/ui/common/theme/FinoteMotion.kt` (`swipeDeleteFraction: Float = 0.4f`)
- Test: `T/ui/common/component/display/FinoteSwipeRowTest.kt`, `T/ui/common/component/finance/TransactionRowTest.kt`

**Interfaces (produces):**

```kotlin
/** One swipe of one row. A new swipe makes a new one, so an answer never reaches a later swipe. */
@Stable class RowSwipe {
    enum class Outcome { PENDING, DELETED, RETURNED }
    var outcome: Outcome by mutableStateOf(Outcome.PENDING)
}

/** What the content of a [FinoteSwipeRow] needs. */
@Stable interface SwipeRowScope {
    val isEnabled: Boolean      // false while the row is out: the content takes no input then
    val rowModifier: Modifier   // carries the screen reader action; put it on the row's own node
    fun onLongPressed()         // call it in the long click: the touch in progress can no longer swipe
}

/** [onSwipe] null: the row does not swipe. */
@Composable fun FinoteSwipeRow(
    onSwipe: ((RowSwipe) -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable SwipeRowScope.() -> Unit,
)

@Composable fun TransactionRow(..., onLongClick: ((MenuSource) -> Unit)? = null, onSwipe: ((RowSwipe) -> Unit)? = null)
```

Decisions:
- `detectHorizontalDragGestures`, on a `pointerInput` keyed by nothing that a list update changes; the callbacks are read through `rememberUpdatedState`. So a list update does not restart a drag, and lifting decides as usual. When `onSwipe` turns null in mid-drag the row goes back to its place.
- The offset is the sum of the moves, drawn at most 0, so the row stays under the finger after a move the wrong way. Past `width * swipeDeleteFraction` counts as past the threshold. Speed is never read. The app's four languages are all left to right, so end to start is right to left.
- On a lift past the threshold: `val swipe = RowSwipe()`, kept in a plain `remember` in the row, `onSwipe(swipe)` at once, and the row slides on to `-width` with `motion.standard`. While the row holds a swipe, the detector ignores input. `RETURNED` slides it back and forgets the swipe. `DELETED` draws the plain card instead of the red surface.
- `FinoteSwipeRow` owns the long-pressed flag. `onLongPressed()` sets it, the next first-down in the row clears it, and moves are ignored while it is set.
- Behind the row: a `colors.expense.color` surface with `ic_delete` in `colors.expense.onColor` at the end side, padded `lg`, drawn only while the offset is not 0. The icon goes from `colors.mutedAlpha` to full strength past the threshold.
- The row draws no surface of its own (the card does), so the moving layer gets a `colors.card` background while the offset is not 0. It sits outside the alpha of a muted row, or the red shows through.
- `GestureThresholdActivate` through `LocalHapticFeedback`, each time the threshold is passed forward.
- The screen reader action is a `CustomAccessibilityAction` (`action_delete`) on the row's own node, only while `onSwipe` is set and the row is not out. It does what the lift does.
- The wrapper `Box` is always composed, also with a null `onSwipe`; only its modifiers depend on it. Adding or removing it would drop the row's `MenuSource` and leave nothing to slide back.
- An `@FinotePreviews` preview, as Konsist asks of every component.

- [ ] **Step 1: Write the failing tests** (Robolectric, `performTouchInput`, a recording `HapticFeedback`). Rows are 360 dp wide:

```kotlin
fun `lifting past the threshold swipes once`()                    // 45% -> one call
fun `lifting before the threshold does nothing`()                 // 35% -> none, offset back to 0
fun `a short fast flick does nothing`()
fun `coming back before the lift does nothing`()                  // 60%, then back to 20%
fun `the wrong direction does not move the row`()
fun `a cancelled touch past the threshold does nothing`()         // cancel()
fun `a vertical drag scrolls the list and does not swipe`()
fun `a tap and a long press still work`()
fun `a long press then a drag past the threshold deletes nothing`()
fun `a drag after an earlier long press swipes`()                 // the flag is cleared by the next touch
fun `each pass of the threshold vibrates`()                       // forward, back, forward -> 2
fun `a returned row is back and can be swiped again`()
fun `a row that is out takes no tap and no drag`()
fun `a deleted row shows no red surface`()
fun `a row composed anew is not out`()                            // removed from the list and added again
fun `a list update in mid-drag leaves the lift to decide`()
fun `a muted row in mid-drag shows no red through it`()          // drag 20%, no lift; a pixel in the moving row's padding is colors.card (as in TransactionRowTest)
fun `losing the swipe in mid-drag returns the row`()
fun `the next row under the finger does not move`()               // the row leaves in mid-drag; the gesture goes on from onRoot()
fun `the screen reader action swipes, and is absent without onSwipe`()
```

- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run both classes, `FinoteContextMenuTest` and `FinoteListRowTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Render two screenshots, a row before and past the threshold, and look at them. A preview cannot drag, so `FinoteSwipeRow` draws through an `internal` stateless composable `SwipeRowLayout(offset: () -> Float, isPastThreshold: Boolean, ...)`, which the screenshots call. The references are recorded in Task 9.
- [ ] **Step 6:** Review (mode `task`), then commit `feat(ui): add the swipe to a transaction row`.

---

### Task 6: Swipe in the four lists (risky)

**Files:**
- Create: `B/ui/common/component/finance/TransactionRowActions.kt`
- Modify: `B/domain/transaction/service/TransactionOpenRule.kt`; `B/ui/navigation/{FinoteNavHost,OverviewEntries,TransactionsEntries,TransactionDetailEntries}.kt`; `B/ui/transactions/TransactionListScreen.kt`, `B/ui/search/SearchScreen.kt`, `B/ui/report/ReportListScreen.kt`, `B/ui/overview/OverviewScreen.kt`, `B/ui/overview/component/RecentBlock.kt`
- Test: `T/domain/transaction/service/TransactionOpenRuleTest.kt`, `T/ui/navigation/TransactionMenuRequestsTest.kt`, `T/ui/transactions/TransactionListMenuTest.kt`, `T/ui/search/SearchRouteTest.kt`, `T/ui/report/ReportListScreenTest.kt`, `T/ui/overview/OverviewBlocksScreenTest.kt`; `T/ui/overview/component/RecentBlockTest.kt` and `T/ui/transactions/TransactionListRouteTest.kt` name the old parameter

**Interfaces:**
- Consumes: `RowSwipe`, `TransactionRow(onSwipe)` (Task 5); `DeleteRequested`, `onSettleDelete` (Task 4).
- Produces:

```kotlin
/** Openable, and no balance correction. */
fun Transaction.isSwipeable(usableAccountIds: Set<String>): Boolean

/** What a list may do with a row. The rules are the domain's: a null means the row has no such gesture. */
@Stable class TransactionRowActions(
    private val onOpenMenu: (id: String, source: MenuSource) -> Unit = { _, _ -> },
    private val onDelete: (id: String, swipe: RowSwipe) -> Unit = { _, _ -> },
) {
    fun longClickOf(transaction: Transaction, usableAccountIds: Set<String>): ((MenuSource) -> Unit)?
    fun swipeOf(transaction: Transaction, usableAccountIds: Set<String>): ((RowSwipe) -> Unit)?
}

// TransactionMenuRequests gains
fun track(id: String, swipe: RowSwipe)
fun settle(id: String, isDeleted: Boolean)

// TransactionDetailEntries.kt: a swipe is tracked, then sent as DeleteRequested
@Composable fun rememberTransactionRowActions(
    menus: TransactionMenuRequests, onIntent: (TransactionMenuIntent) -> Unit,
): TransactionRowActions
```

Decisions:
- `rowActions: TransactionRowActions` takes the place of `onOpenMenu` in the four lists, their routes and entries, and in `RecentBlock` of `onRowLongClick`. The detail sheet keeps `onOpenMenu`.
- The host calls `rememberTransactionRowActions(menus, hiltViewModel<TransactionMenuViewModel>()::onIntent)`, with the call inside the argument: compose-rules refuses a ViewModel held in a `val` there. The Route keeps its own `hiltViewModel()`, which is the same instance. The host is at 79 of 80 lines: move its `Setup` entry into a private `setupEntry` function in the same file.
- `settle` sets the outcome of the swipe tracked for the id, `DELETED` or `RETURNED`. A new swipe of the id takes its place in the map; nothing else is removed. An id with no swipe (a delete from the menu) does nothing.
- `ReportListScreen` passes `swipeOf` only for a row that is no `TRANSFER`: a report shows a transfer by its fee, in the fee list and in "Đã chi".

- [ ] **Step 1: Write the failing tests.**
  - `TransactionOpenRuleTest`: spend, income, refund, transfer → swipeable; adjustment → not; source or destination not usable → not.
  - In each list's test: `a swipe deletes the row` (the holder gets the id), `a row on an archived account does not swipe`; in the Transactions one also `an adjustment does not swipe`; in the report one `a fee row has a menu and no swipe`.
  - `TransactionMenuRequestsTest`, with a real list row, the real `rememberTransactionRowActions` and the Route: `a swiped row that fails to delete comes back`; `undo before the list drops the row brings it back`; `a swipe of another row leaves the first one out`; `undo brings a row back after another swipe found its row gone`.
- [ ] **Step 2:** Run the six classes. Expected: they do not compile.
- [ ] **Step 3:** Implement: the rule and the holder, the host, then the four lists.
- [ ] **Step 4:** Run `--tests '*navigation*' --tests '*transactions*' --tests '*search*' --tests '*report*' --tests '*overview*'` and `compileDebugScreenshotTestKotlin`, then `testDebugUnitTest`. Expected: PASS. Controller: `detektDebug`.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): swipe a transaction to delete it`.

---

### Task 7: An alert closes the question (N-63)

**Files:**
- Modify: `B/ui/navigation/AlertNavigation.kt`, `B/ui/navigation/FinoteNavHost.kt`
- Test: `T/ui/navigation/BudgetNavigationTest.kt`, `T/ui/navigation/TransactionMenuRequestsTest.kt`

**Interfaces (produces):** `fun openTabFromAlert(backStack, target): Boolean`, true when it replaced the stack; in the same file `@Composable fun OpenTabFromAlertEffect(request: OpenTabRequest?, backStack: NavBackStack<NavKey>, onReplace: () -> Unit)`, which takes the place of the host's `LaunchedEffect(openTabRequest)`.

- [ ] **Step 1: Write the failing tests.** `BudgetNavigationTest`: the existing alert cases also assert the result: true for a budget and a recurring alert; false during setup, for an unknown target, and when the page is already on top. `TransactionMenuRequestsTest`, with the real `OpenTabFromAlertEffect`: `an alert closes the question`; `an alert that changes nothing keeps it`; `the question stays when the detail under it closes`; `the question survives a rotation` (`StateRestorationTester`, same ViewModel).
- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. The host's `onReplace` sends `TransactionMenuIntent.ConfirmDismissed` through one `onIntent` value, `val onMenuIntent = hiltViewModel<TransactionMenuViewModel>()::onIntent`, which Task 6's call then uses too. The test wraps its list in `NavBackStack(mutableStateListOf(...))`.
- [ ] **Step 4:** Run both classes, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `fix(ui): close an open question when an alert changes the page`.

---

### Task 8: The row menu of the trash (N-61)

**Files:**
- Modify: `B/ui/settings/trash/TrashContract.kt`, `TrashViewModel.kt`, `TrashScreen.kt`, `component/TrashRow.kt`; strings
- Create: `B/ui/settings/trash/component/TrashRowMenu.kt`
- Test: `T/ui/settings/trash/TrashViewModelTest.kt`, `T/ui/settings/trash/TrashScreenTest.kt`

**Interfaces:**
- Consumes: `FinoteContextMenu`, `rememberMenuSource`, `Modifier.menuSource`.
- Produces: `TrashIntent.RowRestoreClicked(key)`; `RowLongClicked(key)` is renamed `RowSelected(key)` with the same meaning; `TrashRow(onLongClick: (MenuSource) -> Unit)`; `@Composable fun TrashRowMenu(request: TrashMenuRequest?, onIntent: (TrashIntent) -> Unit, onDismiss: () -> Unit)` with `class TrashMenuRequest(val key: TrashKey, val source: MenuSource)`.

Decisions:
- Items: "Khôi phục" (`trash_restore`, `ic_undo`) sends `RowRestoreClicked`; "Chọn nhiều" (`trash_long_click`, its text changed to "Chọn nhiều", `ic_check_circle`) sends `RowSelected`. The row's long click label is `menu_open`.
- The open request is a plain `remember` in `TrashScreen`: a rotation closes the menu, as in the lists. The menu closes by itself when its source leaves.
- `RowRestoreClicked` runs the same path as the sheet's button, with that one key; it does nothing while a restore runs.
- `FinoteRowList(rows, key = { it.key })`.

- [ ] **Step 1: Write the failing tests.** ViewModel: `restore from the menu asks like the sheet`; `restore from the menu does nothing while one runs`; the select case under its new name. Screen: `a long press opens the menu with its two actions`; `Select several starts the mode with that row`; `Restore sends the row`; `in the select mode a row has no long press`; `the menu closes when its item leaves the trash`; `the menu follows its item when a row above leaves`.
- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run both classes, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): give the rows of the trash a menu`.

---

### Task 9: Docs, screenshots, end of the branch (controller)

- [ ] **Step 1:** `docs/design-system.md`: gesture rules 1, 4 and 5; the "Today the app has" line; the haptics table (the long press row; the swipe is built); Row menu (delete acts at once with Undo, only a correction and a split ask); Select mode (it starts from the menu); messages: `showFirst`, only for Undo, and what a pushed-aside message does.
- [ ] **Step 2:** `docs/roadmap.md`: section 1, step 26d done, remove N-61, N-63 and N-64. Leave the N-62 row to its own branch.
- [ ] **Step 3:** Screenshots: a row before and past the threshold, the undo message, the trash menu. Render, look at the PNGs, record the references.
- [ ] **Step 4:** Commit `docs: describe swipe to delete and undo`, the screenshots apart: `test(ui): add swipe and undo screenshots`.
- [ ] **Step 5:** `reviewer` on the branch. Fix, then `qualityGate`.
- [ ] **Step 6:** Ask the user to try on a device: the feel of 40% and the vibration, a swipe near the screen edge with gesture navigation, a long press that drifts, Undo after switching pages. Then ask for the squash into `dev`.
