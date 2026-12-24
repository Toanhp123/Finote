# Account Detail and Row Menu Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A tap on an account shows it in a read-only sheet, a long press (or ⋮ in the sheet) opens a menu of its actions, and the edit form only edits.

**Architecture:** One pure domain function says which actions an account allows. A new sub-feature `ui/settings/accountactions` draws the sheet, the menu and the questions over the accounts page; the list only reports what was pressed. The Transactions tab gets its account through a one-time holder read when its ViewModel is created.

**Tech Stack:** Kotlin, coroutines, Hilt (assisted), Compose Material 3, Navigation3, JUnit4 + Robolectric, Turbine, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-24-account-detail-design.md`. Read it before any task: it holds the rules, this plan holds names, order and tests.

Paths: `B/` = `app/src/main/java/io/github/toanhp123/finote/`, `T/` = `app/src/test/java/io/github/toanhp123/finote/`, `S/` = `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/`.

## Global Constraints

- No change to the schema, to `data`, to any use case, to `ui/transactionmenu`, or to the common overlay components.
- Money is `Long` VND. No name, balance or masked number in Logcat or in the `toString()` of a state, intent or question.
- No new dependency.
- Limits: 400 lines a file, 80 a composable (`*Screen` 120), 60 a function, 6 parameters (composables exempt; else `@Suppress("LongParameterList") // why: ...`). `TransactionListScreen.kt` is at 381 lines, `AccountEditViewModel.kt` at 400, the `FinoteNavHost` composable at about 75 of 80, `settingsEntries` at about 59 of 60.
- A file in `component/` has one non-private composable, named like the file. A file in `logic/` has no Compose. In a `*Screen.kt` only `Route` and `Screen` are not private. No `internal` in either.
- `accountactions` may import `accountedit`; `accountedit` never imports `accountactions`.
- Strings in `values` (vi), `values-en`, `values-ja`, `values-zh-rCN`. Reuse a string that already has the text. Remove a string nothing uses.
- Fake data in tests. Run only the affected classes while working; end each code task with one full `testDebugUnitTest`. All through the `gradle-run` skill.
- "Compile the screenshot sources" is the Kotlin compile task of the `screenshotTest` suite. The controller finds its name once with `tasks --all` in Task 0 and puts it in each brief.
- `coder` never commits. The controller commits each finished task, a risky one after its review. No AI attribution in a commit. The controller runs `detektDebug` after Task 5: the commit hook does not check parameter counts.
- Skills: every task `ponytail:ponytail`; Tasks 2–5 `compose-state-and-effects`; Tasks 4, 5 `ui-ux-pro-max:ui-ux-pro-max`; Tasks 2, 3 `testing-coroutines-with-runtest` and `kotlin-concurrency-and-flow`; Task 3 `testing-flows-with-turbine`; Tasks 2, 4, 5 `using-robolectric-correctly`.
- Risky tasks, reviewed one by one (`reviewer`, mode `task`): 2 (navigation, saved state), 3 (concurrency, trashes rows), 5 (removes working code). The branch review covers the rest.

## Review Focus

1. **"Bỏ qua" is tapped on one account, then another account is opened before the count is read:** no ignore dialog opens over the other account. Task 3, `a question still reading is dropped by the next request`.
2. **A quick double tap on "Xem giao dịch":** the next visit to the tab shows "Tất cả". Task 2, `asked twice, the next visit shows every account`.
3. **A bank notification creates an account while a menu is open:** the menu stays on its own account. Task 4, `a row inserted above keeps the menu on its account`.
4. **The primary account is archived:** the message says there is no primary account now. Task 3, `archiving the primary account says the star is gone`.
5. **The balance write fails or is slow:** the typed balance stays, and a second Save books nothing. Task 3, `a second reconcile while the first runs books once` and `a failed reconcile keeps the question`.

---

### Task 0: Branch (controller)

- [ ] **Step 1:** `git status --short` lists only the spec and this plan. Anything else: stop and ask.
- [ ] **Step 2:** `git switch -c feature/account-detail dev`.
- [ ] **Step 3:** Stage the spec and the plan by name; commit `docs: add account detail and row menu design and plan`.

---

### Task 1: The actions an account allows

**Files:**
- Create: `B/domain/account/model/AccountAction.kt`, `B/domain/account/service/AccountActionRules.kt`
- Modify: `B/ui/settings/accountedit/logic/AccountEditDialogs.kt` (loses `mergeCandidates`), `B/ui/settings/accountedit/AccountEditViewModel.kt` (import)
- Test: `T/domain/account/service/AccountActionRulesTest.kt`

**Interfaces (produces):**

```kotlin
enum class AccountAction { EDIT, RECONCILE, SET_PRIMARY, MERGE, IGNORE, FOLLOW_AGAIN, ARCHIVE, UNARCHIVE, DELETE }

object AccountActionRules {
    /** What the menu of [account] lists, in its order. [all] holds every live account. */
    fun actionsOf(account: Account, all: List<Account>): List<AccountAction>

    /** Live accounts [source] could merge into: the same bank app and type, not archived. */
    fun mergeCandidates(all: List<Account>, source: Account): List<Account>
}
```

- [ ] **Step 1: Write the failing tests**, one per row (order matters):

| Account | Actions |
|---|---|
| bank `vcb`, usable, fixed start, a second `vcb` bank account exists | EDIT, RECONCILE, SET_PRIMARY, MERGE, IGNORE, ARCHIVE, DELETE |
| the same, no second account | the same without MERGE |
| the same, the second one is archived, or a credit card | the same without MERGE |
| the same, primary | without SET_PRIMARY |
| the same, `isInitialized = false` | without RECONCILE |
| ignored | EDIT, MERGE, FOLLOW_AGAIN, ARCHIVE, DELETE |
| archived | EDIT, MERGE, IGNORE, UNARCHIVE, DELETE |
| archived and ignored | EDIT, MERGE, FOLLOW_AGAIN, UNARCHIVE, DELETE |
| wallet without a bank app, usable, fixed start | EDIT, RECONCILE, SET_PRIMARY, ARCHIVE, DELETE |
| two accounts without a bank app and of one type | no MERGE for either |
| `SYSTEM_CASH_ACCOUNT_ID`, provisional | EDIT, SET_PRIMARY, ARCHIVE |

- [ ] **Step 2:** Run `AccountActionRulesTest`. Expected: it does not compile.
- [ ] **Step 3:** Implement. MERGE needs `bankPackageName != null`, because `mergeCandidates` matches null with null.
- [ ] **Step 4:** Run `AccountActionRulesTest` and `AccountEditViewModelTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Commit `feat: say which actions an account allows`.

---

### Task 2: The Transactions tab opens on an account (risky)

**Files:**
- Create: `B/ui/navigation/RequestedAccount.kt`
- Modify: `B/ui/transactions/TransactionListViewModel.kt`, `B/ui/transactions/component/TransactionFilterChips.kt`, `B/ui/navigation/TransactionsEntries.kt`, `B/ui/navigation/FinoteNavHost.kt`
- Test: `T/ui/navigation/RequestedAccountTest.kt`, `T/ui/transactions/component/TransactionFilterChipsTest.kt`, `T/ui/transactions/TransactionListViewModelTest.kt`; constructor calls in `TransactionListViewModelTestBase.kt` and `TransactionListRouteTest.kt`

**Interfaces (produces):**

```kotlin
/** The account the Transactions tab should open on, once. Kept in plain `remember`, never saved. */
class RequestedAccount {
    fun ask(accountId: String)
    /** The asked id, or null. The second call returns null. */
    fun take(): String?
}

/** Shows the Transactions tab filtered to [accountId]. Does nothing when that tab is already current. */
fun openAccountTransactions(backStack: MutableList<NavKey>, requested: RequestedAccount, accountId: String)

// TransactionListViewModel: @HiltViewModel(assistedFactory = Factory::class), first parameter `@Assisted accountId: String?`
interface Factory { fun create(accountId: String?): TransactionListViewModel }
```

Decisions:
- The ViewModel writes a non-null `accountId` to the saved handle (`SELECTED_ACCOUNT_KEY`, and `PENDING_ONLY_KEY = false`) before it creates the two `getStateFlow`s. A null id leaves the handle alone, so the saved chip returns after process death.
- The entry passes `creationCallback = { it.create(requested.take()) }`. The callback runs only when a ViewModel is created, so nothing else has to clear the holder.
- `FinoteNavHost` holds `val requestedAccount = remember { RequestedAccount() }` and hands it to `transactionsEntries`. Task 4 hands it to the accounts entry.
- The chip row hoists a `rememberLazyListState()`. A `LaunchedEffect` keyed on the selected index (All = 0, account = its position + 1, pending = last) and on `state.accounts.map { it.id }` waits until `layoutInfo.totalItemsCount == accounts.size + 2` (`snapshotFlow { ... }.first { ... }`: the effect runs before the new items are laid out), then calls `animateScrollToItem(index)` unless that item lies wholly between the paddings of the viewport.
- The chips are an item of the day list, so they leave the composition and come back, and the effect runs again. The last handled choice and ids stay in `rememberSaveable`; when they are the same, nothing scrolls. They are stored after the wait and before the scroll: a finger that stops the scroll must not make it run again.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// RequestedAccountTest
fun `opens the tab and keeps the account for it`()      // [Overview, Settings, AccountsSettings] -> [Overview, Transactions], take() == "a"
fun `asked twice, the next visit shows every account`() // open("a"); take(); open("a") -> stack unchanged, take() == null
fun `the account is taken once`()                       // take() == "a", then null

// TransactionListViewModelTest
fun `an asked account is the first list shown`()        // source emits at once; every state with isLoading == false has selectedAccountId == "a"
fun `an asked account replaces a saved pending choice`()// handle pending_only = true, accountId "a" -> selectedAccountId "a", isPendingOnly false
fun `no asked account keeps the saved choice`()         // handle selected "b", accountId null -> "b"
fun `an asked account that is archived falls back to all`() // selectedAccountId null, days of every account
fun `a chip picked after the asked account stays`()     // SelectAccount("b"), new ViewModel on the same handle with null -> "b"

// TransactionFilterChipsTest (Robolectric, 200 dp wide, 12 accounts)
fun `the selected chip is scrolled into view`()         // selected = the last account -> its chip isDisplayed
fun `chips that arrive after the choice are scrolled too`() // first state with no accounts, then 12
fun `a new balance does not move the chips`()           // scroll by hand to the start, same ids with new balances -> the first chip still isDisplayed
fun `chips that leave the screen and return stay where they were`() // inside a LazyColumn: scroll the chips by hand, the days down and back
```

- [ ] **Step 2:** Run the three classes. Expected: they do not compile.
- [ ] **Step 3:** Implement.
- [ ] **Step 4:** Run the three classes, `TransactionListRouteTest`, `TransactionListViewModelLoadFailureTest` and `TopLevelTabTest`, then `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): open the transactions tab on one account`.

---

### Task 3: The actions ViewModel (risky)

**Files:**
- Create: `B/ui/settings/accountactions/AccountActionsContract.kt`, `B/ui/settings/accountactions/AccountActionsViewModel.kt`, `B/ui/settings/accountactions/logic/LoadedAccounts.kt`
- Modify: `B/ui/settings/accountedit/AccountEditContract.kt`, `AccountEditViewModel.kt`, `component/MergeDialog.kt`, `AccountEditScreen.kt`, `S/ui/settings/accountedit/AccountEditScreenshots.kt` (its `AccountEditDialog.Merge` call)
- Test: `T/ui/settings/accountactions/AccountActionsViewModelTest.kt`, `AccountActionsViewModelLoadTest.kt`, `AccountActionsViewModelFixture.kt`, `logic/LoadedAccountsTest.kt`; `AccountEditViewModelTest.kt` follows the new merge type

**Interfaces:**
- Consumes: `AccountAction`, `AccountActionRules` (Task 1).
- Produces:

```kotlin
// AccountEditContract.kt, top level: `AccountEditViewModel.kt` is at 400 lines and has no room for an import.
// toString prints the two ids and the count only.
data class MergeQuestion(val source: Account, val target: Account, val count: Int, val droppedStart: Long? = null)
// accountedit: `AccountEditDialog.Merge(val question: MergeQuestion)`
@Composable fun MergeDialog(question: MergeQuestion, isVisible: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit)

/** [accounts] is null until the first read. [openedId] is the account of the sheet. */
data class AccountActionsState(
    val today: LocalDate,
    val accounts: List<Account>? = null,
    val hasError: Boolean = false,
    val openedId: String? = null,
    val identifiers: List<AccountIdentifier> = emptyList(),
    val bankNames: Map<String, String> = emptyMap(),
    val question: AccountQuestion? = null,
) // toString: hasError only

sealed interface AccountQuestion {
    val accountId: String
    data class Reconcile(override val accountId: String)
    data class MergeTarget(override val accountId: String, val targets: List<Account>) // toString: id and size
    data class Merge(val question: MergeQuestion)                                      // accountId = source.id
    data class Ignore(override val accountId: String, val trashableCount: Int, val shouldTrash: Boolean = false)
    data class Delete(override val accountId: String)
}

sealed interface AccountActionsIntent {
    data class Opened(val id: String)
    data object SheetDismissed
    data class MenuRequested(val id: String)
    data class ActionPicked(val id: String, val action: AccountAction)
    data class MergeSuggested(val sourceId: String, val targetId: String)
    data object ViewTransactionsClicked
    /** The user left the rows for something else (reorder mode, a new account). */
    data object ListLeft
    data class ReconcileSubmitted(val actual: Long) // toString hides the amount
    data class MergeTargetPicked(val targetId: String)
    data class TrashToggled(val isChecked: Boolean)
    /** Yes to the open Merge, Ignore or Delete question. */
    data object Confirmed
    data object QuestionDismissed
    data object RetryClicked
    data object Resumed
}

enum class AccountDone { STARRED, ARCHIVED, UNARCHIVED, IGNORED, FOLLOWED, DELETED, MERGED }

sealed interface AccountActionsEffect {
    data class OpenEditor(val id: String)
    data class OpenTransactions(val id: String)
    /** [isStarLost]: there was a primary account before this action and there is none now. */
    data class ShowDone(val done: AccountDone, val account: Account, val isStarLost: Boolean) // toString: done only
    data class ShowError(val error: AccountError)
    data object ShowReconcileFailed
    data object ShowStorageFailed
    data object ShowGone
    /** The read a menu waited for failed: the page drops its menu request and shows the load error. */
    data object MenuFailed
}

// accountactions/logic/LoadedAccounts.kt
data class LoadedAccounts(val state: AccountActionsState, val goneIds: Set<String>)
/** [state] with [accounts], minus the sheet and the question of an account that is gone. */
fun withAccounts(state: AccountActionsState, accounts: List<Account>): LoadedAccounts
```

Constructor of the ViewModel: `ObserveAccountsUseCase`, `ObserveAccountIdentifiersUseCase`, `ObserveBankAppsUseCase`, `SetPrimaryAccountUseCase`, `ArchiveAccountUseCase`, `DeleteAccountUseCase`, `SetAccountIgnoredUseCase`, `MergeAccountsUseCase`, `CountMergeMovesUseCase`, `GetMergeDroppedStartUseCase`, `CountTrashableTransactionsUseCase`, `ReconcileBalanceUseCase`, `CurrentDay`, `@IsDebuggable Boolean`. Plain `@Inject`, no assisted id.

Decisions:
- **Reading.** The accounts collector runs in `LoadRetry { }.collectRuns` with an empty `sendLoadFailed`: the list owns that message. With `accounts` null a failure sets `hasError`; with accounts on screen it calls `loadFailed()`. Each result calls `resultCollected(list)`. `Opened`, `MenuRequested`, `MergeSuggested`, `Resumed` and `RetryClicked` call `retryClicked(hasError) { copy(hasError = false) }`, which restarts only a collector that ended. `MergeSuggested` always restarts and waits for the new list, and `Opened` restarts when `accounts` does not hold the id: the old list may call a live account gone. It is the last step of the intent: the restarted read can fail inside the call, so the flag or pair it must drop is set before.
- **Waiting requests.** With `accounts` null: `MenuRequested` sets a private flag; a failed read with the flag set clears it and sends `MenuFailed`, a result clears it. `MergeSuggested` keeps the pair until the result; a failure drops it and sends `ShowStorageFailed`.
- **Side reads.** Masked numbers: `flatMapLatest` on the opened id, with `identifiers` emptied when the id changes and a failure left empty. Bank names: a failure keeps the last value. `today` follows `currentDay.date`.
- **One pending request.** `askIgnore` and `askMerge` read before they open; their `Job` is one field, `questionRead`. One private function, `dropPending()`, cancels it and clears the waiting pair and the menu flag. `MergeTargetPicked` calls it first. `Opened`, `MenuRequested`, `ActionPicked`, `MergeSuggested`, `ListLeft` and `QuestionDismissed` also close an open question. An action or a suggestion about an id in `leaving` does nothing. After the read, an account that is gone sends `ShowGone`. The target picker stays open until the merge question replaces it, as today.
- **An action** sets `openedId = null`. EDIT sends `OpenEditor`. RECONCILE, DELETE and MERGE (picker) open their question at once. SET_PRIMARY, ARCHIVE, UNARCHIVE and FOLLOW_AGAIN write at once. An action `actionsOf` no longer lists for the account does nothing.
- **Confirming** clears the question before the write starts, so a second tap finds none. IGNORE trashes only when `shouldTrash && trashableCount > 0`.
- **Reconcile** keeps the question until `Ok`, which clears it only while it is still the `Reconcile` of that account: the user may have opened another one. A private `Job` guards it: a submit while it is active does nothing.
- **Star.** Before a write: is one account primary in `state.accounts`. After an `Ok`: `observeAccounts().first()` has none. A failure of that second read counts as "not lost", through `.catchStorage { emit(<the accounts before the write>) }` before `.first()`: the write worked, so it must not show an error.
- **Vanishing.** On each result, when the opened account, the question's account or a `Merge` target is missing, close what was about it and send one `ShowGone`. An id under an own delete or merge goes in a private `leaving` set before the write and closes without `ShowGone`. It leaves the set only when the write failed: after an `Ok` the new list arrives later than the result. `withAccounts` does the closing; the ViewModel sends `ShowGone` when `goneIds` holds an id outside `leaving`.
- **An opened id that never arrives.** `Opened` ignores an id in `leaving`. A reload that fails while the opened id is not in `accounts` closes the sheet and sends `ShowStorageFailed`, or its skeleton would stay for good.
- `ViewTransactionsClicked` closes the sheet and sends `OpenTransactions` once; with no sheet open it does nothing.

- [ ] **Step 1: Write the failing tests** over the real use cases and the fakes, as `accountEditViewModel` does. `a`, `b`, `c` are `vcb` bank accounts with `isInitialized = true` (`testAccount` has false). `LoadedAccountsTest`: the sheet, each question, a `Merge` target, and an account nothing is open about.

`AccountActionsViewModelTest`:

```kotlin
fun `an action closes the sheet`()                    // Opened(a), ActionPicked(a, EDIT) -> openedId null, OpenEditor("a")
fun `the star moves and says so`()                    // b primary; SET_PRIMARY on a -> a primary, b not; ShowDone(STARRED, a, isStarLost = false)
fun `archive and unarchive say so`()
fun `archiving the primary account says the star is gone`() // isStarLost true; b stays live and not primary
fun `an action with no primary before does not say it is gone`() // no primary at all, archive a -> isStarLost false
fun `a failed read after the write still says it worked`() // observeFailure set after the load, archive a -> ShowDone(ARCHIVED, a, false), no ShowStorageFailed
fun `the last usable account cannot be archived`()    // ShowError(LastUsableAccount)
fun `ignore with the box ticked trashes, follow again undoes it`() // count 3; the two IgnoreCalls of today's test
fun `ignore with nothing to trash does not trash`()   // count 0, TrashToggled(true), Confirmed -> trash = false
fun `merge picker lists live accounts of the same bank and type`() // targets == [b]; MergeTargetPicked(b) -> Merge question b
fun `a suggestion opens the merge question`()         // liveCounts a = 4, droppedStarts (a,b) = 700 -> count 4, droppedStart 700
fun `a suggestion whose partner is gone says so`()    // ShowGone, question null
fun `a confirmed merge runs once`()                   // Confirmed twice -> one merge (a, b, 5_000), one ShowDone(MERGED)
fun `a refused merge shows its reason`()              // transferCounts 1 -> ShowError(MergeRejected(HAS_TRANSFER))
fun `a confirmed delete says so once and never as gone`() // Confirmed, Opened(a), then runCurrent -> ShowDone(DELETED), no ShowGone, openedId null
fun `an account being deleted does not open again`()  // delete done, Opened(a) -> openedId null, no event
fun `delete of an account with transactions is refused`() // ShowError(HasTransactions), a not deleted
fun `reconcile books the correction and closes`()     // reconcileCalls == [9_000]
fun `a second reconcile while the first runs books once`()
fun `a late reconcile leaves another question open`() // submit on a, dismiss, ActionPicked(b, DELETE), the write ends -> question Delete(b)
fun `a failed reconcile keeps the question`()         // unusable for the tx fake -> ShowReconcileFailed, question still Reconcile
fun `a question still reading is dropped by the next request`() // for each of Opened(b), MenuRequested(b), ActionPicked(b, EDIT), ListLeft, QuestionDismissed: question stays null
fun `a second target replaces the first read`()      // MergeTargetPicked(b), then (c) while b is read -> the question names c
fun `an account that vanishes closes its sheet and question`() // ShowGone once each; a Merge target that vanishes too
fun `a menu alone vanishes without a message`()
fun `an action that is no longer allowed does nothing`() // a archived meanwhile, ActionPicked(a, RECONCILE)
fun `a failed write shows the error and the next one works`()
fun `view transactions closes the sheet and asks once`()
fun `toString keeps names, balances and masks out`()  // state, Merge, MergeTarget, ReconcileSubmitted, ShowDone
```

`AccountActionsViewModelLoadTest`:

```kotlin
fun `a first failure shows the error, Retry loads`()
fun `a reload failure is silent and keeps the accounts`() // no effect, accounts unchanged
fun `the next request restarts an ended read`()       // after the failure, MenuRequested -> a new balance arrives
fun `Resumed restarts an ended read`()
fun `a failed read drops the waiting menu`()          // MenuFailed once; a later good read sends nothing
fun `a suggestion before the first read opens when it ends well`()
fun `a suggestion before the first read is dropped by a tap`() // MergeSuggested(a, b), Opened(c), result -> question null
fun `a reload failure closes a sheet still waiting for its account`() // Opened("new") not in accounts -> openedId null, ShowStorageFailed
fun `masks follow the opened account`()               // Opened(a) -> "1234", Opened(b) -> empty
fun `a new day moves today`()
```

The fixture takes an `AccountRepository`. `FakeAccountRepository` is final and has no switch for these, so the fixture has one delegating repository (`AccountRepository by fake`) that can suspend `getTrashableTransactionCount` and `getLiveTransactionCount` on a `CompletableDeferred` and throw a `StorageException` from `setArchived`. A slow reconcile does the same with the transaction repository.

- [ ] **Step 2:** Run both classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. First move the merge type and `MergeDialog` to the signatures above (the form keeps working), then the ViewModel.
- [ ] **Step 4:** Run the new classes, `AccountEditViewModelTest` and `AccountEditCardViewModelTest`, then `testDebugUnitTest`, then compile the screenshot sources: the unit tests do not. Expected: PASS.
- [ ] **Step 5:** Review (mode `task`), then commit `feat(ui): run account actions from one view model`.

---

### Task 4: The sheet, the menu and the list

**Files:**
- Create: `B/ui/settings/accountactions/AccountActionsScreen.kt`, `component/AccountDetailSheet.kt`, `component/AccountMenu.kt`, `component/AccountQuestions.kt`, `component/IgnoreAccountDialog.kt`, `component/DeleteAccountQuestion.kt`, `component/MergeTargetSheet.kt`; `B/ui/navigation/AccountsEntry.kt`
- Modify: `B/ui/settings/accounts/` (`AccountsSettingsContract.kt`, `AccountsSettingsViewModel.kt`, `AccountsSettingsScreen.kt`, `component/AccountRow.kt`, `component/ArchivedSection.kt`), `B/ui/navigation/SettingsEntries.kt` (`openPage` becomes `internal`), `FinoteNavHost.kt`, four `strings.xml`, `S/ui/settings/accounts/AccountsSettingsScreenshots.kt` (the new parameter)
- Create: `ic_archive.xml` and `ic_merge.xml` in `app/src/main/res/drawable`
- Test: `T/ui/settings/accountactions/AccountActionsScreenTest.kt`, `AccountActionsRouteTest.kt`, `T/ui/navigation/AccountsEntryTest.kt`, `T/ui/settings/accounts/AccountsSettingsRouteTest.kt`, `AccountsSettingsViewModelTest.kt`, `component/AccountRowTest.kt`

**Interfaces:**
- Consumes: everything Task 3 produces, `RequestedAccount` and `openAccountTransactions` (Task 2).
- Produces:

```kotlin
// AccountActionsContract.kt
/** The row (or ⋮) a menu opens from. Not saved: a rotation closes the menu. */
data class AccountMenuRequest(val accountId: String, val source: MenuSource)

@Composable fun AccountActionsRoute(
    viewModel: AccountActionsViewModel, menu: AccountMenuRequest?, onMenuChange: (AccountMenuRequest?) -> Unit,
    snackbarState: FinoteSnackbarState, onOpenEditor: (id: String) -> Unit, onOpenTransactions: (id: String) -> Unit,
)
@Composable fun AccountActionsScreen(
    state: AccountActionsState, menu: AccountMenuRequest?, onMenuChange: (AccountMenuRequest?) -> Unit,
    onIntent: (AccountActionsIntent) -> Unit,
)

// AccountsSettingsEffect: OpenAccount goes; a nested interface comes, for what the page handles
sealed interface PageEvent : AccountsSettingsEffect
data class ShowAccount(val id: String) : PageEvent; data object CreateAccount : PageEvent
data class ReviewMerge(val id: String, val partnerId: String) : PageEvent; data object ReorderStarted : PageEvent
/** The user asked to load the list again: the actions read the same accounts, so they restart too. */
data object ReloadRequested : PageEvent

/** What the accounts page does with [event]. Plain, so a test can call it. */
internal fun onAccountsEvent(
    event: AccountsSettingsEffect.PageEvent, backStack: MutableList<NavKey>, onIntent: (AccountActionsIntent) -> Unit,
)

@Composable fun AccountsSettingsRoute(viewModel, snackbarState, onEvent: (AccountsSettingsEffect.PageEvent) -> Unit,
    onOpenMenu: (id: String, source: MenuSource) -> Unit, onClose, modifier, contentPadding)
@Composable fun AccountRow(account, onIntent, onOpenMenu: (id: String, source: MenuSource) -> Unit, modifier, indent, partner, nextDue)

internal fun EntryProviderScope<NavKey>.accountsEntry(
    backStack: MutableList<NavKey>, snackbarState: FinoteSnackbarState, padding: PaddingValues, requested: RequestedAccount,
)
```

Decisions:
- `accountsEntry` holds `var menu by remember { mutableStateOf<AccountMenuRequest?>(null) }` and both ViewModels (`hiltViewModel()` twice in one entry). `ShowAccount` → `Opened`; `ReviewMerge` → `MergeSuggested`; `CreateAccount` → `ListLeft`, then `EditAccount()`; `ReorderStarted` → `ListLeft`; `ReloadRequested` → `Resumed`. That mapping is `onAccountsEvent`; the entry also clears `menu` on each event but `ReloadRequested`. A long press sets `menu` and sends `MenuRequested`. The Route itself still handles `ActionFailed` and `LoadFailed`.
- The list ViewModel sends `ReorderStarted` when `ReorderClicked` turns the mode on, and `ReloadRequested` on `RetryClicked` (the snackbar and the error state both send that). Without it only the list recovers, and the actions call a new account gone.
- A suggestion with no partner left sends nothing from the list ViewModel; the strip is already gone with it.
- `AccountRow`: `rememberMenuSource(label = the account name)`, `Modifier.menuSource` on the account's `FinoteListRow` only, `onLongClick`, `onLongClickLabel = R.string.menu_open`. The muted alpha goes inside the source, so the lifted copy is muted too.
- Keys of `FinoteRowList`: the account id for a single and a member, `"group:<package>"` for a header; in `ArchivedSection` the account id, and `"header"` for the null row.
- `AccountMenu` items, icons: EDIT `ic_edit`, RECONCILE `ic_account_balance_wallet`, SET_PRIMARY `ic_stars`, MERGE `ic_merge`, IGNORE `ic_visibility_off`, FOLLOW_AGAIN `ic_visibility`, ARCHIVE and UNARCHIVE `ic_archive`, DELETE `ic_delete` with `isDestructive`. Use the drawable that exists for that meaning; add a missing one as the Material Symbols vector, in the style of the others. Labels are today's strings: `action_edit`, `account_edit_correct_balance`, `account_edit_star`, `accounts_merge_into`, `accounts_ignore_action`, `accounts_follow_again`, `account_edit_archive`, `account_edit_unarchive`, `account_edit_delete`. A pick clears `menu`, then sends `ActionPicked`.
- The menu draws only when its account is in `state.accounts`. When the accounts are loaded and it is not, a `LaunchedEffect` clears the request. `MenuFailed` clears it too and shows `load_error`.
- `AccountDetailSheet` keeps its last account and masked numbers, as one pair, while it slides out (`rememberLastNonNull`, as `TrashDetailSheet`). It uses them only while `openedId` is null. An opened id that is not in `accounts` yet draws the skeleton, never the account shown before. Lines in the spec's order, through `DetailLine`; the card lines come from `cardSummaryOf(account, state.today)`, with the balance line above them when `currentBalance > 0`. The bank line reads `bankNames[package] ?: package`. ⋮ as `MenuButton` in `TransactionDetailScreen.kt`; it does the same as a long press (sets `menu`, sends `MenuRequested`). Footer: `FinoteButton` "Sửa" Primary, then "Xem giao dịch" Secondary only when `isUsable`.
- `AccountQuestions` draws the open question: `MergeDialog` (from `accountedit`), the two dialogs, `MergeTargetSheet` and `ReconcileSheet` (from `ui/transactions/component`), as `AccountEditScreen` does: the two sheets are always composed with a nullable argument, and only the three dialogs share a `when (rememberLastNonNull(...))`. A sheet inside the `when` would vanish at once when the next question replaces it. The two dialogs copy the look of `IgnoreDialog` and `DeleteAccountDialog`; Task 5 deletes the old ones.
- The Route shows messages through `rememberCoroutineScope`, and sends `Resumed` in a `LifecycleResumeEffect`, as `TrashRoute`. `AccountError` text comes from `messageRes()`.
- New strings (vi; translate the others): `account_menu_view_transactions` "Xem giao dịch"; `account_detail_provisional` "Số dư tạm tính. Bấm Sửa để nhập số dư đầu."; `account_detail_provisional_debt` "Dư nợ tạm tính. Bấm Sửa để nhập dư nợ đầu."; `account_detail_archived` "Đã lưu trữ"; `account_ignore_title` "Bỏ qua %1$s?"; `account_delete_title` "Xóa %1$s?"; `account_snack_starred` "Đã đặt %1$s làm tài khoản chính"; `account_snack_archived` "Đã lưu trữ %1$s"; `account_snack_unarchived` "Đã bỏ lưu trữ %1$s"; `account_snack_ignored` "Đã bỏ qua %1$s"; `account_snack_followed` "Đang theo dõi lại %1$s"; `account_snack_no_primary` "%1$s. Hiện chưa có tài khoản chính." (%1$s is the message; each language uses its own full stop). It is used when the star is lost.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// AccountActionsScreenTest (Robolectric, FinoteModalHost)
fun `the sheet shows the lines that have a value`()      // bank account: type, bank name, "Tài khoản ••1234"; no limit, no primary line
fun `a provisional account says where to set its balance`() // the hint is there; gone with isInitialized = true; absent when archived
fun `a card shows its debt, an overpaid one its balance too`()
fun `an archived account has no transactions button`()
fun `the menu lists what the account allows, delete last`()
fun `a picked item closes the menu and sends the action`()
fun `the menu goes when its account goes`()              // onMenuChange(null) once
fun `the menu button of the sheet opens the same menu`()
fun `the ignore dialog names the account`()
fun `no accounts yet shows a skeleton, a failure shows Retry`()

fun `a card without a limit and days shows only its debt`()
fun `a card shows its limit, use and next dates`()
fun `a leaving sheet keeps its lines`()                  // openedId null -> the masked number is still drawn until it is gone
fun `an account not loaded yet never shows the last one`() // a, closed, then openedId = "new" not in accounts -> no text of a
fun `a target picked keeps the list until the question opens`()

// AccountActionsRouteTest (the real ViewModel over the fakes)
fun `archiving the primary account shows both sentences`()  // "Đã lưu trữ a. Hiện chưa có tài khoản chính."; without a star only the first
fun `a failed first read drops the menu and shows the load error`()
fun `a refused delete shows its reason`()

// AccountsEntryTest
fun `each list event reaches the actions`()              // ShowAccount("a") -> [Opened("a")]; ReviewMerge("a", "b") -> [MergeSuggested("a", "b")]; ReorderStarted -> [ListLeft]; ReloadRequested -> [Resumed]
fun `a new account leaves the list first`()              // CreateAccount -> [ListLeft], stack ends with EditAccount()

// AccountsSettingsRouteTest
fun `a tap shows the account and a long press opens its menu`()
fun `a group header and the reorder rows have no long press`()
fun `an archived row has a tap and a menu`()
fun `a row inserted above keeps the menu on its account`() // the source's label and bounds follow the account

// AccountsSettingsViewModelTest: the two OpenAccount tests become ShowAccount and ReviewMerge
fun `reorder tells the page the list was left`()          // ReorderStarted
fun `Retry tells the page to reload`()                    // ReloadRequested
```

- [ ] **Step 2:** Run the six classes. Expected: they do not compile.
- [ ] **Step 3:** Implement. Go through `references/pro-rules.md` of the UI skill before saying done.
- [ ] **Step 4:** Run the six classes, then `testDebugUnitTest`, then compile the screenshot sources. Expected: PASS.
- [ ] **Step 5:** Commit `feat(ui): add the account detail sheet and row menu`.

---

### Task 5: The form only edits (risky)

**Files:**
- Modify: `B/ui/settings/accountedit/` (`AccountEditContract.kt`, `AccountEditViewModel.kt`, `AccountEditScreen.kt`, `component/IdentifierSection.kt`), `B/ui/navigation/NavKeys.kt`, `SettingsEntries.kt`, four `strings.xml`
- Move: `accountedit/logic/CardSummaryOf.kt` → `accountactions/logic/`
- Delete: `accountedit/component/` `IgnoreDialog.kt`, `DeleteAccountDialog.kt`, `MergeTargetPickerSheet.kt`, `CardSummarySection.kt`
- Test: `AccountEditViewModelTest.kt`, `AccountEditCardViewModelTest.kt`, `AccountEditViewModelFixture.kt`, `AccountEditScreenTest.kt`, `S/ui/settings/accountedit/AccountEditScreenshots.kt`

**Interfaces (produces):** `EditAccount(val id: String? = null)`; `AccountEditViewModel.Factory.create(id: String?)`; `AccountEditDialog` keeps `Merge`, `AddIdentifier`, `RemoveLastIdentifier`; `CloseReason` keeps `MERGED`, `GONE`.

- [ ] **Step 1: Change the tests.** Before deleting a test of a moved action, name the test of Task 3 or 4 that covers the same case in the report. `each account error maps to its own effect` and `mask and star errors map to their own effect` keep their masked number parts. The merge tests that opened through `mergeTargetId` start from a taken masked number instead: `confirmed merge closes once as MERGED`, `merge rejection emits its own error and the screen stays`. Add:

```kotlin
// AccountEditScreenTest
fun `an existing account shows its fields and numbers only`() // no "Chỉnh số dư", star, merge, ignore, archive, delete, card summary
fun `an archived account says how to change its numbers`()    // "Bỏ lưu trữ để sửa số cuối." in the numbers block; absent when live
```

- [ ] **Step 2:** Run the three test classes. Expected: they do not compile.
- [ ] **Step 3:** Remove from the form: the intents `StarToggled`, `ReconcileClicked`, `ReconcileSubmitted`, `IgnoreClicked`, `TrashToggled`, `IgnoreConfirmed`, `FollowAgainClicked`, `ArchiveToggled`, `DeleteClicked`, `DeleteConfirmed`, `MergeClicked`, `MergeTargetPicked`; the effects `ShowReconcileFailed`, `ShowNoMergeTarget`; `cardSummary`, `pendingMergeTarget`, `allAccounts`, and the use cases and `CurrentDay` only they used. Keep `offerMerge`, `openMerge`, `confirmMerge` and `finish`. `account_edit_archived_hint` becomes "Bỏ lưu trữ để sửa số cuối." in four languages and is drawn by `IdentifierSection`; an archived account without a bank app keeps only its bank hint. Delete the strings nothing uses now (`account_edit_no_merge_target`, `accounts_ignore_dialog_title`, `account_edit_delete_title`, and any other a search finds).
- [ ] **Step 4:** Run the three classes, then `testDebugUnitTest`, then compile the screenshot sources. Expected: PASS. Controller: `detektDebug`.
- [ ] **Step 5:** Review (mode `task`), then commit `refactor(ui): keep account actions out of the edit form`.

---

### Task 6: Screenshots and documents (controller)

- [ ] **Step 1:** Add `S/ui/settings/accountactions/AccountActionsScreenshots.kt`: the sheet for a bank account, a card, an archived account and provisional cash; the menu on a row and from ⋮. Update the form's screenshots. Light, dark and large font, as the screenshots beside them. Render once with the workflow in `docs/design-system.md`, look at every image, and send what needs a fix to `coder`.
- [ ] **Step 2:** `docs/design-system.md`: Gestures rule 5 (a muted account row has a menu, because its actions bring it back; a transaction of such an account has none); the "Today the app has" line; Row menu (accounts, `ui/settings/accountactions`, `AccountActionRules`); the list of loaders that are not findings gets `AccountActionsViewModel`: it reads the accounts beside the list, the list owns the load message, and its own reload failure is silent and restarts with the next request.
- [ ] **Step 3:** `docs/roadmap.md`: step 26c done with links to the spec and the plan, sections 1 and 5.
- [ ] **Step 4:** Commit `docs: record the account detail step`. Then the branch review, `qualityGate`, and the user's check on a real device: the lift of a row inside a card, TalkBack, and the jump to the Transactions tab. The squash into `dev` waits for the user's yes.
