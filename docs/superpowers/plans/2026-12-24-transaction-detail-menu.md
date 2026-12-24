# Transaction Detail and Row Menu Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A tap on a transaction shows it in a read-only sheet, a long press (or ⋮ in the sheet) opens a menu of actions beside the lifted row, and the edit form only edits.

**Architecture:** One domain use case reads a row with the actions it allows; the detail sheet and the menu both use it. The menu overlay is a shared component that knows nothing about transactions. One menu ViewModel lives at the nav host; the four lists only report which row was pressed.

**Tech Stack:** Kotlin, coroutines, Hilt, Compose Material 3, Compose Unstyled (`UnstyledDialog`), Navigation3, JUnit4 + Robolectric, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-24-transaction-detail-menu-design.md`. Read it before any task: it holds the rules, this plan holds names, order and tests.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`, `S/` = `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/`.

## Global Constraints

- No change to the schema, to balance code, to `DeleteTransactionUseCase`, `UnpairTransferUseCase`, `domain/trash` or `FinoteSnackbarState`. `UpdateTransactionUseCase` changes only in Task 0.
- No undo. Delete asks first, with today's words.
- Money is `Long` VND. No amount, note, name or notification text in Logcat or `toString()`.
- No new dependency. minSdk 26: blur only where `BlurEffect` is supported (API 31), the dim everywhere.
- Limits: 400 lines a file, 80 a composable (`*Screen` 120), 60 a function, 6 parameters (composables exempt; else `@Suppress("LongParameterList") // why: ...`). `OverviewScreen.kt` is at 396 lines and `CashEntryViewModel.kt` at 398.
- A file in a feature's `component/` has one non-private composable, named like the file. `ui/common` never imports a feature. Dimensions and motion values are tokens in `FinoteSizes` and `FinoteMotion`.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN`. Reuse a string that already has the text. Remove a string nothing uses.
- Fake data in tests. Run only the affected classes while working; end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill.
- `coder` never commits. The controller commits each finished task, a risky one after its review. No AI attribution in a commit. The controller runs `detektDebug` after Task 6: the commit hook does not check parameter counts.
- Skills: every task `ponytail:ponytail`; Tasks 2–7 `compose-state-and-effects`; Tasks 2, 3, 4, 8 `ui-ux-pro-max:ui-ux-pro-max`; Tasks 1, 3, 4, 7 `testing-coroutines-with-runtest`; Tasks 2, 4, 5 `using-robolectric-correctly`.
- Risky tasks, reviewed one by one (`reviewer`, mode `task`): 2 (overlay, touch, accessibility), 5 (navigation, four lists), 7 (writes a category). The branch review covers the rest.

## Review Focus

1. **The row disappears while its menu is open** (auto-pairing folds it, another screen deletes it), or another row is booked above it: the menu closes, or stays on its own row. It never shows one row and acts on another. Task 2, `the menu closes when its row leaves the day` and `a row booked above does not change the lifted row`.
2. **The user long-presses one row, then another before the first read ends:** only the second menu opens. Task 3, `a newer request drops the older read`.
3. **Large font in landscape:** every menu item can still be reached. Task 2, `a menu taller than the window scrolls to its last item`.
4. **A quick double tap on "Xóa" in the dialog:** one delete, no error message. Task 3, `a second confirm does nothing`.
5. **A row marked "Chờ trả" gets a new category from the menu:** it keeps its reimbursement state, tags, date and note. Task 7, `category mode changes the category and nothing else`.

---

### Task 0: Branch (controller)

- [ ] **Step 1:** `git status --short` lists only the spec and this plan. Anything else belongs to the user: stop and ask.
- [ ] **Step 2:** `git switch -c feature/transaction-detail dev`.
- [ ] **Step 3:** Stage the two files by name; commit `docs: add transaction detail and row menu design and plan`.
- [ ] **Step 4:** Fix `UpdateTransactionUseCase.resolveRefund` (approved by the user): a refund that already had no link before the edit keeps its `isExcludedFromAnalytics`; a refund the edit unlinks, or an income that becomes a refund, still counts in reports. Test in `UpdateTransactionRefundTest`: `an unlinked refund out of reports stays out when its category changes`; the unlink case is already covered there. Commit `fix: keep an unlinked refund out of reports on edit`.

---

### Task 1: The actions a row allows

**Files:**
- Create: `B/domain/transaction/model/OpenedTransaction.kt` (with `TransactionAction`), `B/domain/transaction/service/TransactionActionRules.kt`, `B/domain/transaction/usecase/GetOpenedTransactionUseCase.kt`, `B/domain/notification/usecase/GetNotificationLogUseCase.kt`
- Move: `B/ui/transactions/logic/TransactionOpenRule.kt` → `B/domain/transaction/service/TransactionOpenRule.kt`, and its test to `T/domain/transaction/service/`. Update the imports.
- Test: `T/domain/transaction/service/TransactionActionRulesTest.kt`, `T/domain/transaction/usecase/GetOpenedTransactionUseCaseTest.kt`

**Interfaces (produces):**

```kotlin
enum class TransactionAction { EDIT, CHANGE_CATEGORY, RECORD_REFUND, UNPAIR, DELETE }

/** [original] is the live spend a refund names; [refundedTotal] the sum of a spend's live refunds. */
data class OpenedTransaction(
    val transaction: Transaction,
    val actions: List<TransactionAction>,
    val refundedTotal: Long,
    val original: Transaction?,
) // toString() = "OpenedTransaction"

object TransactionActionRules {
    fun actionsOf(
        transaction: Transaction,
        usableAccountIds: Set<String>,
        linkedRefunds: List<Transaction>,
        original: Transaction?,
        hasPairedOriginals: Boolean,
    ): List<TransactionAction>
}

class GetOpenedTransactionUseCase(TransactionRepository, TransferPairRepository) {
    /** Null when the row is missing or deleted. */
    suspend operator fun invoke(id: String): OpenedTransaction?
}

class GetNotificationLogUseCase(UserKeywordRepository) {
    suspend operator fun invoke(id: String): NotificationLog?
}
```

- [ ] **Step 1: Write the failing tests.** `TransactionActionRulesTest`, one assertion per row (order matters, it is the menu's order):

| Row | Actions |
|---|---|
| expense 100_000, no refund | EDIT, CHANGE_CATEGORY, RECORD_REFUND, DELETE |
| expense 100_000, live refund 40_000 | the same |
| expense 100_000, live refunds 100_000 | EDIT, CHANGE_CATEGORY, DELETE |
| income | EDIT, CHANGE_CATEGORY, DELETE |
| transfer by hand | EDIT, DELETE |
| transfer with paired originals | EDIT, UNPAIR, DELETE |
| expense with paired originals | EDIT, CHANGE_CATEGORY, RECORD_REFUND, UNPAIR, DELETE |
| refund with a live original | EDIT, DELETE |
| refund with `original == null` | EDIT, CHANGE_CATEGORY, DELETE |
| adjustment | DELETE |
| any type, source or destination account not usable | empty |

`GetOpenedTransactionUseCaseTest` over the fakes: `a deleted row reads as null`; `a spend sums its live refunds` (40_000 + 10_000 → 50_000); `a refund whose original is deleted has no original` (`original == null`, CHANGE_CATEGORY present); `a row on an archived account has no action`.

- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. `actionsOf` uses `isOpenable`, `RefundRules.roomLeft` and nothing of its own for them. The use case gets the original through `RefundRules.originalOf`, reads linked refunds only for an expense, and usable ids through `getUsableAccountIds`.
- [ ] **Step 4:** Run both classes and `TransactionOpenRuleTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat: read a transaction with the actions it allows`.

---

### Task 2: The menu overlay (risky)

**Files:**
- Create: `B/ui/common/component/overlay/FinoteContextMenu.kt`, `B/ui/common/component/overlay/MenuSource.kt`, `B/ui/common/component/overlay/MenuPlacement.kt`, `app/src/main/res/drawable/ic_more_vert.xml`
- Modify: `FinoteModalHost.kt` (blur), `B/ui/common/component/display/FinoteListRow.kt`, `B/ui/common/component/finance/TransactionRow.kt`, `FinoteSizes.kt`, `FinoteMotion.kt`, strings (`menu_open`: "Mở menu thao tác"); `B/ui/common/component/display/FinoteRowList.kt` (row key), and its callers that draw transactions: `B/ui/common/component/finance/TransactionDays.kt`, `B/ui/report/ReportListScreen.kt`, `B/ui/overview/component/RecentBlock.kt`
- Test: `T/ui/common/component/overlay/MenuPlacementTest.kt`, `FinoteContextMenuTest.kt`

**Interfaces (produces):**

```kotlin
/** What a menu opens from. [label] names the menu for a screen reader. */
@Stable class MenuSource // internal: layer, bounds in the window, isLiftable, isLifted, isAttached
/** [isLiftable] false is for a button such as ⋮: its menu has no lifted row and no blur, only the dim. */
@Composable fun rememberMenuSource(label: String, isLiftable: Boolean = true): MenuSource
fun Modifier.menuSource(source: MenuSource): Modifier

data class FinoteMenuItem(
    @DrawableRes val iconRes: Int,
    val label: String,
    val onClick: () -> Unit,
    val isDestructive: Boolean = false,
)

@Composable fun FinoteContextMenu(
    isVisible: Boolean,
    source: MenuSource?,
    items: List<FinoteMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
)

internal data class MenuPlacement(val menuTop: Int, val rowTop: Int, val isAbove: Boolean)
/** All in window px. [top] and [bottom] are the edges inside the system bars. */
internal fun placeMenu(rowTop: Int, rowHeight: Int, menuHeight: Int, top: Int, bottom: Int, gap: Int): MenuPlacement
```

`FinoteListRow` and `TransactionRow` gain a long click, null by default: `FinoteListRow(onLongClick: (() -> Unit)? = null, onLongClickLabel: String? = null)`, `TransactionRow(onLongClick: ((MenuSource) -> Unit)? = null)`. `FinoteRowList` gains `key: ((T) -> Any)? = null`.

Decisions:
- **A source belongs to a transaction, not to a position.** One lazy item is a whole day, and `FinoteRowList` loops over its rows without a key, so today a new row takes over the state of the row it pushes down. With `key`, the whole loop body sits in Compose's `key(...)`. The three callers above pass the transaction id; the "view all" row of `RecentBlock` (null in its list) gets a constant key.
- `UnstyledDialog` carries the menu, as in `FinoteDialog`: same `shown` start, `Scrim`, `CountAsOpenOverlay`, always-enabled `BackHandler`. The menu surface is a `DialogPanel(paneTitle = source.label)` that scales and fades from the corner next to the row with `motion.emphasized`; `raisedSurface(shapes.lg)`.
- The lifted row is the row's own drawing: `Modifier.menuSource` records its content into a `rememberGraphicsLayer()` in `drawWithContent` only while `isLifted` is true, read in the draw phase, so nothing recomposes. The overlay draws that layer on a `colors.card` surface with `shapes.lg`, scaled by a new token `motion.menuLiftScale = 1.03f`. No shadow.
- Bounds are `positionInWindow()` plus the size, not `boundsInWindow()`, which cuts a half-scrolled row. The menu reads them while it is open, so the lifted row follows its source. `onDispose` of the source sets `isAttached` false, and the menu then calls `onDismiss`. Without a source the menu draws nothing, whatever `isVisible` says.
- `placeMenu`: `rowTop` is first `coerceAtMost(bottom - rowHeight).coerceAtLeast(top)`, so a half-scrolled row is lifted whole (never `coerceIn`, which throws when the row is taller than the space). It runs on the source's current bounds at each layout. Then below when `rowTop + rowHeight + gap + menuHeight <= bottom`; else above when `rowTop - gap - menuHeight >= top`; else the menu ends at `bottom` and the row moves up to sit `gap` above it; only here may the row pass `top`, when row and menu together are taller than the space. The menu is measured with at most `bottom - top` and scrolls inside. Horizontally its start is the source's start, clamped so it stays `lg` from both window edges (from ⋮ this puts it at the end edge).
- Insets: system bars only. The keyboard is ignored.
- Blur: `OverlayTracker` gets a float state the menu drives with its enter and exit; the content box of `FinoteModalHost` reads it in a `graphicsLayer {}` block and sets `BlurEffect` when it is above 0 and `isSupported()`, else null. The menu sets it to 0 in `onDispose`, so the app can never stay blurred. Radius is a new token `sizes.menuBlur = 16.dp`; `sizes.menuWidth = 240.dp`.
- On open it hides the keyboard and clears the focus before `shown` turns true: `ModalHost` saves the focused child when a modal registers and restores it when the last one leaves.
- `LocalInspectionMode`: draw through `InlineOverlay`, as the other overlays, so screenshots work. A preview builds its source with `rememberMenuSource` and `Modifier.menuSource`, and there `isLifted` starts true (`LocalInspectionMode`), so the row's drawing is recorded in the first frame.
- An item: `sizes.touchTarget` high at least, `Role.Button`, icon + `rowTitle`; `colors.expense` when destructive, with a `FinoteListDivider` above it unless it is first.

- [ ] **Step 1: Write the failing tests.** `MenuPlacementTest` with `top = 100, bottom = 2000, gap = 20, rowHeight = 200, menuHeight = 600`:

```kotlin
fun `below when it fits`()              // rowTop 500  -> menuTop 720, rowTop 500, isAbove false
fun `above when there is no room below`() // rowTop 1500 -> menuTop 880, rowTop 1500, isAbove true
fun `the row moves up when neither fits`() // menuHeight 1200, rowTop 900 -> menuTop 800, rowTop 580
fun `a menu as tall as the space starts at the top`() // menuHeight 1900, rowTop 900 -> menuTop 100, rowTop -120
fun `a half-scrolled row is lifted whole`() // rowTop 1950 -> menuTop 1180, rowTop 1800; rowTop 0 -> menuTop 320, rowTop 100
fun `a row taller than the space does not crash`() // rowHeight 2000, rowTop 500 -> menuTop 1400
```

`FinoteContextMenuTest` (Robolectric, `@GraphicsMode(NATIVE)`, `FinoteModalHost` around a `LazyColumn` that draws its rows through the real `transactionDays`):

```kotlin
fun `lifting the finger on an item picks nothing`() // down; advance past the long-press time; items exist; moveTo an item; up -> no onClick ran, menu open
fun `a row without a long click opens on release`() // longClick() -> onClick ran once, no menu
fun `an item runs once and is a button`()
fun `back and a tap outside each dismiss`()
fun `content behind is hidden from accessibility while open`() // MODAL_HOST_CONTENT_TAG, as FinoteModalHostTest
fun `the menu closes when its row leaves the day`() // rows A, B, C of one day, menu on A, remove A -> onDismiss once
fun `a row booked above does not change the lifted row`() // menu on A, insert N before A -> source.label is A's, its bounds are A's new place, no onDismiss
fun `the keyboard field is not focused again after the menu`() // focused text field, open, dismiss -> field not focused
fun `the blur is gone after every way out`() // tracker blur == 0f after a dismiss, a dismiss during enter, the source leaving, the menu leaving the composition
fun `a source that is not liftable keeps the page sharp`() // blur stays 0f, no lifted row drawn
fun `no source draws nothing`() // isVisible true, source null -> no dialog node, no crash
fun `a menu taller than the window scrolls to its last item`() // 12 items, small window: performScrollTo on the last, click runs
fun `the source is announced`() // paneTitle == label
```

- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement the interfaces with the decisions above.
- [ ] **Step 4:** Run both classes, `FinoteRowListTest`, `FinoteModalHostTest`, `FinoteDialogTest`, `FinoteBottomSheetTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): add the context menu overlay`.

---

### Task 3: The transaction menu

**Files:**
- Create: `B/ui/transactionmenu/TransactionMenuContract.kt`, `TransactionMenuViewModel.kt`, `TransactionMenuScreen.kt` (with `TransactionMenuRoute`), `component/DeleteConfirmDialog.kt`, `component/UnpairConfirmDialog.kt`, `app/src/main/res/drawable/ic_undo.xml` (for "Ghi hoàn tiền")
- Modify: `B/ui/navigation/NavKeys.kt`: `EditTransaction(val id: String, val shouldStartOnCategory: Boolean = false)`; Task 7 reads the flag.
- Strings: `transaction_menu_category` "Đổi danh mục", `transaction_menu_unpair_error` "Không tách được. Thử lại.", `action_edit` "Sửa"
- Test: `T/ui/transactionmenu/TransactionMenuViewModelTest.kt`

**Interfaces:**
- Consumes: `GetOpenedTransactionUseCase`, `TransactionAction` (Task 1); `FinoteContextMenu`, `MenuSource` (Task 2).
- Produces:

```kotlin
/** One press. Not a data class: a second press on the same row is a new request. */
class TransactionMenuRequest(val id: String, val source: MenuSource)

data class TransactionMenuState(val menu: OpenedTransaction? = null, val confirm: MenuConfirm? = null)
data class MenuConfirm(val id: String, val kind: MenuConfirmKind)
enum class MenuConfirmKind { DELETE, DELETE_ADJUSTMENT, UNPAIR }

sealed interface TransactionMenuIntent // MenuRequested(id), MenuDismissed, ActionPicked(action), ConfirmAccepted, ConfirmDismissed
sealed interface TransactionMenuEffect // OpenEditor(key: NavKey), CloseDetail, ShowError(error: TransactionMenuError)
enum class TransactionMenuError { LOAD, DELETE, UNPAIR, ACCOUNT_UNUSABLE }

@Composable fun TransactionMenuRoute(
    viewModel: TransactionMenuViewModel,
    request: TransactionMenuRequest?,
    snackbarState: FinoteSnackbarState,
    onOpenEditor: (NavKey) -> Unit,
    onCloseDetail: () -> Unit,
)
```

Decisions:
- `TransactionMenuRequest` lives in the Contract file. `LaunchedEffect(request)` in the Route sends `MenuRequested(id)`, or `MenuDismissed` for null. A recreated activity starts with a null request, which closes the menu; until then the Route passes `isVisible = state.menu != null && request != null`.
- `MenuRequested` cancels the read before it. `MenuDismissed` cancels the read and clears `menu`; it never touches `confirm`.
- A read that gives null or no action sends `CloseDetail`. A storage failure sends `CloseDetail` and `ShowError(LOAD)` (`load_error`).
- `ActionPicked` clears `menu` first. EDIT → `OpenEditor(EditTransaction(id))`; CHANGE_CATEGORY → `OpenEditor(EditTransaction(id, shouldStartOnCategory = true))`; RECORD_REFUND → `OpenEditor(RecordRefund(id))`; UNPAIR and DELETE → `CloseDetail`, then `confirm`. An action that is not in `menu.actions`, or with no menu, does nothing.
- `ConfirmAccepted` clears `confirm`, then writes, so a second one does nothing. `Outcome.Err` and a storage failure send `ShowError`: DELETE uses `transactions_delete_error`; UNPAIR uses `cash_entry_error_account_unusable` for `AccountUnusable`, else the new string.
- The dialogs take `(isVisible, ..., onConfirm, onDismiss)`; `DeleteConfirmDialog` also takes `isAdjustment` and picks `transactions_delete_adjustment_*` or `cash_entry_delete_*`. The old dialogs stay until Tasks 5 and 6. The menu, the dialogs and the source keep their last content while they leave (`rememberLastNonNull`).
- Snackbars run in a scope of the Route, which lives at the host.

- [ ] **Step 1: Write the failing tests** (`runTest`, fakes, real use cases):

```kotlin
fun `a request opens the menu with the row's actions`()
fun `a newer request drops the older read`()          // hold the first read; request "b" -> menu.transaction.id == "b", never "a"
fun `a dismiss while reading opens nothing`()
fun `a row that is gone opens nothing and closes the detail`() // menu null, CloseDetail
fun `edit, category and refund open their editor`()   // three keys as above, menu null
fun `delete asks first and a cancel writes nothing`() // CloseDetail, confirm DELETE; dismissed -> deletedAt null
fun `a confirmed delete moves the row to the trash`()
fun `a second confirm does nothing`()                 // on UNPAIR, two ConfirmAccepted before the first ends -> no ShowError (a second run would give NotFound; a second delete would pass unseen)
fun `an adjustment asks with its own words`()         // kind DELETE_ADJUSTMENT
fun `a failed delete says so`()                       // StorageException -> ShowError(DELETE), row live
fun `a split asks, then splits`()                     // originals live again, transfer deleted
fun `a split on an archived account has its own message`() // ShowError(ACCOUNT_UNUSABLE)
fun `a null request keeps an open confirm`()          // MenuDismissed -> confirm unchanged
```

- [ ] **Step 2:** Run the class. Expected: it does not compile.
- [ ] **Step 3:** Implement the contract, ViewModel, Route and dialogs. Icons: `ic_edit`, `ic_category`, `ic_undo`, `ic_swap_horiz`, `ic_delete`.
- [ ] **Step 4:** Run the class, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): add the transaction menu`.

---

### Task 4: The detail sheet

**Files:**
- Create: `B/ui/transactiondetail/TransactionDetailContract.kt`, `TransactionDetailViewModel.kt`, `TransactionDetailScreen.kt` (with `TransactionDetailRoute`), `component/TransactionLines.kt`, `logic/TransactionDetailText.kt`; `B/ui/common/component/display/DetailLine.kt`
- Modify: `B/ui/common/component/overlay/FinoteBottomSheet.kt`: `titleTrailing: (@Composable () -> Unit)? = null`, at the end of the title's row; `B/ui/common/format/DateFormat.kt`: `fun formatMediumDate(epochMillis: Long, zone: ZoneId, locale: Locale): String`; `B/ui/settings/trash/component/TrashDetailSheet.kt`, `B/ui/settings/trash/logic/TrashText.kt`
- Strings: `transaction_detail_read_only` "Tài khoản đã lưu trữ, bị bỏ qua hoặc đã xóa nên chỉ xem được."
- Test: `T/ui/transactiondetail/TransactionDetailViewModelTest.kt`, `TransactionDetailScreenTest.kt`; `TrashScreenTest` stays green unchanged

**Interfaces:**
- Consumes: Task 1 use cases, `MenuSource` and `rememberMenuSource` (Task 2).
- Produces:

```kotlin
data class TransactionDetailState(
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
    val isVisible: Boolean = true,
    val opened: OpenedTransaction? = null,
    val tags: List<Tag> = emptyList(),
    val accountsById: Map<String, Account> = emptyMap(),
    val categoriesById: Map<String, Category> = emptyMap(),
    val source: SourceText? = null,
)
sealed interface TransactionDetailIntent // EditClicked, Dismissed, RetryClicked
sealed interface TransactionDetailEffect // Close, OpenEditor(key: NavKey)

@Composable fun TransactionDetailRoute(
    viewModel: TransactionDetailViewModel,   // assisted Factory.create(id: String)
    onClose: () -> Unit,
    onOpenEditor: (NavKey) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit,
)

@Composable fun TransactionLines(
    transaction: Transaction, tags: List<Tag>, accountsById: Map<String, Account>,
    categoriesById: Map<String, Category>, modifier: Modifier = Modifier, extras: TransactionExtras? = null,
)
/** The lines only the detail sheet has. */
class TransactionExtras(val refundedTotal: Long, val originalTitle: String?, val source: SourceText?)

fun Resources.transactionTitle(transaction: Transaction, categoriesById: Map<String, Category>): String
fun Resources.accountName(accountsById: Map<String, Account>, id: String): String // moved from TrashText.kt
@Composable fun DetailLine(label: String, value: String, modifier: Modifier = Modifier) // and an overload with a value slot
```

Decisions:
- `trashTitle` calls `transactionTitle` for a transaction. The sentence `trash_brings_account` moves out of the lines into `TrashDetailSheet`, above them, so the trash draws exactly what it did.
- Order in `TransactionLines`: today's order (amount labelled with the type, fee, account, destination, merchant, category, date, note, tags), then the extras: reimbursement (`reimbursement_title` with `reimbursement_pending` or `_settled`); `transactions_not_in_reports` as a plain line when the row is excluded and has no reimbursement status, the rule of `rowSubtitle`; `refund_refunded` as a plain line when `refundedTotal > 0`; `refund_for` with the original's name (`toLinkUi(...).title(resources)`); then `SourceNotificationBlock`.
- The ViewModel reads once with `first()` on the account, category and tag flows. `source` is the log of `notificationLogId`; no log, or a log with an empty text, gives null.
- `opened.actions` decides the rest: empty → the read-only sentence, no ⋮, no footer; EDIT in it → the footer "Sửa"; not empty → ⋮ (`FinoteIconButton(ic_more_vert, menu_open)` with `menuSource`, its source made with `isLiftable = false`).
- Loading: the sheet shows `FinoteSkeletonList` lines. A row that is gone sends `Close`. A storage failure shows `FinoteErrorState` with Retry. A user dismiss sets `isVisible = false`; `onDismissComplete` calls `onClose`, as `CashEntryRoute` does.

- [ ] **Step 1: Write the failing tests.** ViewModel:

```kotlin
fun `a row shows with its tags, account and category`()
fun `a row that is gone closes the sheet`()              // Close once
fun `a storage failure shows the error and retry loads`()
fun `the notification text comes from the row's log`()   // title + content; state.toString() holds neither
fun `a missing or empty log shows no notification`()
fun `edit opens the form`()                              // OpenEditor(EditTransaction(id))
```

Screen (Robolectric): `a row on an archived account has no menu, no edit and says why`; `an adjustment has a menu and no edit`; `the menu button reports a source that is not liftable`; `a spend shows what was refunded`; `the notification opens in place`; `an excluded row says it is out of reports`.

- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. Move the trash lines first and run `TrashScreenTest`, then build the sheet.
- [ ] **Step 4:** Run both classes, `TrashScreenTest`, `FinoteBottomSheetTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): add the transaction detail sheet`.

---

### Task 5: Tap and long press in the four lists (risky)

**Files:**
- Create: `B/ui/navigation/TransactionDetailEntries.kt`
- Modify: `NavKeys.kt`, `NavEditors.kt`, `NavBackStack.kt`, `FinoteNavHost.kt`, `TransactionsEntries.kt`, `OverviewEntries.kt`; `B/ui/transactions/*` (Contract, ViewModel, Screen), `B/ui/search/*`, `B/ui/report/ReportList*`, `B/ui/overview/OverviewScreen.kt`, `B/ui/overview/component/RecentBlock.kt`
- Delete: `B/ui/transactions/component/DeleteAdjustmentDialog.kt`, `B/ui/search/logic/SearchOpenRule.kt` and its test, the preview `TransactionListDeleteAdjustmentPreview` in `S/ui/transactions/TransactionListScreenshots.kt` with its reference PNGs
- Test: `T/ui/navigation/TransactionDetailNavigationTest.kt`, `NavEditorsTest.kt`, `EditTransactionNavigationTest.kt`, `EditTransactionHostTest.kt`, `TransactionListViewModelTest.kt`, `SearchViewModelTest.kt`, `ReportListViewModelTest.kt`, `AddTransactionNavigationTest.kt`, `T/ui/navigation/TransactionMenuRequestsTest.kt` (new), `SearchRouteTest.kt`, `TransactionListRouteTest.kt`, `T/ui/transactions/TransactionListMenuTest.kt` (new), the overview, search and report screen tests

**Interfaces:**
- Consumes: `TransactionMenuRoute`, `TransactionMenuRequest` (Task 3); `TransactionDetailRoute` (Task 4); `TransactionRow(onLongClick)` (Task 2).
- Produces: `@Serializable data class TransactionDetail(val id: String) : NavKey`; `openDetail(backStack, id)` (replaces `openEditor`, which goes, since no caller is left); `closeDetail(backStack)`, which removes the top key only when it is a `TransactionDetail`; `isEditorOnTop` and `isTabBarVisible` know `TransactionDetail`.

Decisions:
- `TransactionDetailEntries.kt` holds `EntryProviderScope<NavKey>.transactionDetailEntry(backStack, onOpenMenu)`, `@Stable class TransactionMenuRequests { val current: TransactionMenuRequest?; fun open(id: String, source: MenuSource); fun clear() }` and `@Composable fun rememberTransactionMenuRequests(backStack)`. The holder clears the request whenever the top key changes: a tap, a tab change and an alert all drop a late or open menu.
- `FinoteNavHost` calls `TransactionMenuRoute(viewModel = hiltViewModel(), request = requests.current, ...)` itself, with `onOpenEditor` = `replaceEditor` and `onCloseDetail` = `closeDetail`. No composable takes a `MutableState` or forwards a ViewModel: compose-rules fails both, and the commit hook runs it. The lists and the detail entry all get `requests::open`. The function stays under 80 lines (69 today).
- The entries pass `onOpenMenu: (String, MenuSource) -> Unit` down as a callback, like `onAddTransaction`; it never goes through a screen's ViewModel.
- In all four lists the tap is always on. The ViewModels send the open effect for any row they show; the effect is renamed `OpenDetail`. `TransactionListState.deletingId`, `DeleteConfirmed`, `DeleteDismissed`, `DeleteFailed` and `DeleteTransactionUseCase` leave the list.
- The long click is on only when `transaction.isOpenable(ids)`, with the ids each screen holds today.
- `OverviewScreen.kt` (396 lines) needs about 8 more. Move its private `PaddingValues.plusBottom` to `B/ui/common/component/layout/ScaffoldPadding.kt` as a public function: it is a padding helper, and that package holds the scaffold padding.
- `OverviewEffect.OpenTransaction` and `onOpenTransaction` keep their names.

- [ ] **Step 1: Write the failing tests.** Navigation:

```kotlin
fun `opening a detail twice keeps the first one`()
fun `an editor takes the place of the detail`()        // [Overview, Transactions, TransactionDetail("a")] + replaceEditor(EditTransaction("a")) -> no detail left
fun `closing the detail leaves an editor alone`()      // top is EditTransaction -> unchanged
fun `the tab bar stays under a detail`()
fun `a stored EditTransaction without the flag still reads`() // decode {"id":"a"} -> shouldStartOnCategory false
```

`TransactionMenuRequestsTest` (Robolectric; the real holder and the real `TransactionMenuRoute` over a back stack, with a hand-built ViewModel whose repository, `object : TransactionRepository by transactions`, holds the read): `a tap while the menu is read drops the menu` (request "a", push `TransactionDetail("b")`, release the read → no menu, `current == null`).

`TransactionListMenuTest` (Robolectric): `a long press reports the row`; `an adjustment opens its detail on tap`; `a row on an archived account opens on tap and has no long click` (`SemanticsActions.OnLongClick` absent). The same archived-row check in the search, report and overview screen tests. In the three ViewModel tests, the cases "sends nothing" for an archived account or an adjustment now expect `OpenDetail(id)`; the delete-adjustment cases go (Task 3 covers them).

- [ ] **Step 2:** Run the affected classes. Expected: FAIL or no compile.
- [ ] **Step 3:** Implement: keys and helpers, then the entries and host, then the four screens.
- [ ] **Step 4:** Run `--tests '*navigation*' --tests '*transactions*' --tests '*search*' --tests '*report*' --tests '*overview*'`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): show a transaction on tap and its menu on long press`.

---

### Task 6: The form only edits

**Files:**
- Modify: `B/ui/cashentry/CashEntryContract.kt`, `CashEntryViewModel.kt`, `CashEntryScreen.kt`, `component/KeypadPage.kt`, `component/TypeRow.kt`, `component/RefundEntryButtons.kt`, `logic/CashEntryInput.kt`, `logic/CashEntryPrefill.kt`, `logic/CashEntryStart.kt`, `logic/RefundReducers.kt`, `S/ui/cashentry/CashEntryScreenshots.kt`, `S/ui/cashentry/CashEntryRefundScreenshots.kt` (sets `storedAmount`), `T/ui/cashentry/*`
- Delete: `B/ui/cashentry/component/DeleteConfirmDialog.kt`, `UnpairConfirmDialog.kt`, `B/domain/transaction/usecase/IsAutoPairedUseCase.kt`

**What goes:** the intents `DeleteClicked/Confirmed/Dismissed`, `UnpairClicked/Confirmed/Dismissed`, `RecordRefundClicked`; the state `isDeleteConfirmOpen`, `isUnpairConfirmOpen`, `isAutoPaired`, `shouldShowRecordRefund`, `storedAmount`; `withoutConfirms`, `onEdit`; both use cases in the ViewModel's constructor; `TypeRow`'s delete button; the string `cash_entry_delete_cd`; the `transactionId` parameter of `editorFor`. `refund_save_first` stays: `RefundLinkRow` and `RefundListPage` use it. `RefundEntryButtons` keeps only "Đây là hoàn tiền" and is renamed `MarkRefundButton`. Everything else of the refund steps stays.

- [ ] **Step 1:** Delete the tests of what goes (the delete and unpair cases of `CashEntryEditViewModelTest`, the record-refund cases of `CashEntryViewModelRefundTest` and `CashEntryRefundScreenTest`). In `CashEntryScreenTest`, replace the delete-and-unpair case with:

```kotlin
fun `the edit form offers no delete, no split and no refund entry`() // none of the three texts or the delete icon exists for a stored expense
```

`edit of a refund keeps delete` (`CashEntryViewModelRefundTest`) loses its delete half and becomes `edit of a refund keeps its type`.
- [ ] **Step 2:** Run `CashEntryScreenTest`. Expected: FAIL.
- [ ] **Step 3:** Remove the code. Grep each removed name in `app/src`: no hit is left. The unit test run does not compile `screenshotTest`, so also run `compileDebugScreenshotTestKotlin`.
- [ ] **Step 4:** Run `--tests '*cashentry*'`, then `testDebugUnitTest`. Expected: PASS. Controller: `detektDebug`.
- [ ] **Step 5:** Commit `refactor(ui): keep only editing in the edit form`.

---

### Task 7: Change the category from the menu (risky)

**Files:**
- Modify: `CashEntryContract.kt`, `CashEntryViewModel.kt` (assisted `shouldStartOnCategory: Boolean = false`), `CashEntryScreen.kt`, `logic/CashEntryInput.kt`, `B/ui/navigation/FinoteNavHost.kt` (pass `key.shouldStartOnCategory`)
- Test: `T/ui/cashentry/CashEntryCategoryModeTest.kt`, `CashEntryTestSupport.kt`

**Interfaces:**
- Consumes: `EditTransaction.shouldStartOnCategory` (Task 3).
- Produces: `CashEntryState.isCategoryMode: Boolean` and `internal fun CashEntryState.categoryEdit(row: Transaction, categoryId: String?): TransactionEdit?`: the loaded edit with the new category, `row`'s own `isExcludedFromAnalytics` and `reimbursementStatus`, and `tagIds = null`, which keeps the tags.

Decisions:
- The mode starts with `page = CATEGORY`. A pick does not turn the page: it marks the picked category and saves with `categoryEdit`, never with the form's own `toEdit`, which rounds an odd reimbursement pair.
- A pick equal to the shown one hides the sheet and writes nothing. A pick while `isSaving` does nothing.
- After the save: the rule offer as `saveRow` makes it, else the sheet leaves.
- A failed save sets `isCategoryMode = false`, `page = KEYPAD`, the error, and keeps the picked category in the form.
- `closePage` in `CashEntryRoute` sends `Dismissed` while `isCategoryMode`, for Back and for the header arrow.

- [ ] **Step 1: Write the failing tests:**

```kotlin
fun `category mode opens on the category page`()
fun `category mode changes the category and nothing else`() // row with tags, note, date, PENDING -> stored row equals the old one but categoryId and updatedAt; tags unchanged
fun `an excluded row without a status stays excluded`()
fun `an excluded refund whose link was cleared stays excluded`() // refund, no link, excluded -> saved with isExcludedFromAnalytics true
fun `picking none clears the category`()
fun `the same category writes nothing and leaves`()
fun `a second pick while saving does nothing`()
fun `the page stays until the save ends`()                  // page == CATEGORY while isSaving
fun `a failed save shows the form and a later pick waits for save`() // page KEYPAD, saveError set; then PageOpened(CATEGORY) + pick -> no write, page KEYPAD
fun `a notification row offers the rule`()                  // ruleOffer set
fun `back closes the sheet`()                               // Compose: Back on the page -> onClose once, row unchanged
```

- [ ] **Step 2:** Run the class. Expected: it does not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run `--tests '*cashentry*'`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): change a category from the row menu`.

---

### Task 8: Screenshots and documents

**Files:**
- Create: `S/ui/transactiondetail/TransactionDetailScreenshots.kt`, `S/ui/transactionmenu/TransactionMenuScreenshots.kt`
- Modify: `docs/design-system.md`, `docs/architecture.md`, `docs/roadmap.md`, `docs/superpowers/research/2026-12-23-gestures-haptics.md`

- [ ] **Step 1:** Previews, light, dark and font scale 2 as the other files do: detail of an expense with every line, of a transfer, of an adjustment, read-only; the menu below a row, above a row, from ⋮; the delete dialog in both wordings.
- [ ] **Step 2:** `updateDebugScreenshotTestDefaultTestSuite`. Look at every new or changed PNG once. The trash's PNGs must not change. Changed cash entry PNGs show only the removed buttons.
- [ ] **Step 3:** Documents, as the spec's "Documents" section lists them. In the roadmap: this branch as a done step, one later step for account detail, one for undo together with swipe to delete with the two facts the spec names, and the trash menu (C1) as the next free `N-` number in the debt ledger.
- [ ] **Step 4:** Controller: branch review (`reviewer`, mode `branch`), fixes, then `qualityGate`. Commit `docs: describe the row menu and the detail sheet` before the review.
- [ ] **Step 5:** Give the user the device checks of the spec: blur, haptic, TalkBack, a long press in search with the keyboard open. The squash into `dev` waits for their yes.
