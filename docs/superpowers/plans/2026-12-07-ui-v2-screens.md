# UI v2 Screens (20d-2) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put UI v2 on every main screen (Overview, Transactions, Report list and Search, Budget, Net worth, Cash entry) and open the cash entry sheet in create mode from the tabs.

**Architecture:** Shared pieces come from 20c and 20d-1 (`FinoteTitleCollapse`, `FinoteLargeTopBar`, `FinoteNavBar`, `FinoteProgressBar`, charts). Create mode is a new nav key `AddTransaction(type)` drawn by the same editor entry as `EditTransaction`. Every back stack call lives in a `*Entries.kt` file; a `Route` gets a callback, a `Screen` gets plain values (`docs/architecture.md`). Each tab body is one `LazyColumn` with one `TrackBodyScroll`, so states switch without two scroll trackers racing (`FinoteLargeTopBar.kt` warns about `AnimatedContent` between bodies).

**Tech Stack:** Kotlin, Compose Material 3 with Finote v2 tokens, Navigation 3, Hilt assisted factories, Robolectric compose tests, Turbine, AGP screenshot tests.

**Spec:** `docs/superpowers/specs/2026-12-07-ui-v2-screens-design.md` (section "Branch 20d-2" and "Decisions of 2026-12-07"). Screen looks: `docs/superpowers/specs/2026-12-06-ui-v2-design.md` sections 5 and 6 "Branch 3". Mockup: `.superpowers/brainstorm/1525-1796539493/content/a3-font-tone.html`.

## Global Constraints

- Branch `feature/ui-v2-screens` from `dev` (20d-1 is squashed as `05692df`). Commit this plan and the spec addendum on `dev` first (`docs:`), per `docs/git-workflow.md`. Commit scope `ui`. No AI attribution. `coder` never commits; the main session commits each task after its review.
- Skills for every implementer: `ponytail:ponytail`, `ui-ux-pro-max:ui-ux-pro-max`, `compose-state-and-effects`, `edge-to-edge`, `gradle-run`. Add `kotlin-concurrency-and-flow`, `testing-coroutines-with-runtest`, `testing-flows-with-turbine` for ViewModel work; `using-robolectric-correctly` for compose tests. Before done: `superpowers:verification-before-completion` and `references/pro-rules.md` of `ui-ux-pro-max`.
- Tokens only: no `.dp`, `.sp`, `Color(`, `MaterialTheme`, `TextStyle(`, `Brush.` outside `ui/common/theme/`. Roles: `FinoteTheme.scheme.<role>`. Surfaces: `FinoteTheme.colors.<name>` (`card`, `fill`, `raised`, `hairline`, `background`). `hairlineBorder` stays inside `ui/common/`. `fieldSurface()` is already used by a feature (`Selectors.kt`) and may be.
- Every public `@Composable` in `ui/common/component/` keeps `@FinotePreviews`.
- Compose tests that measure wrapping or shrink carry `@GraphicsMode(GraphicsMode.Mode.NATIVE)` (as `FinoteLargeTopBarTest`). "Font 2" = `CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f))`.
- ViewModel tests: `MainDispatcherRule`, `runTest(mainRule.dispatcher)`, Turbine `state.test {}` / `effects.test {}`.
- A tab body is one `LazyColumn(contentPadding = padding.bar)`; a pushed screen uses `padding.page`. Never `Modifier.padding(contentPadding)` on a lazy list, never nested lazy lists. Error, empty and loading are items of that list, so at 200% font their action scrolls above the nav bar. A list that holds `transactionDays` has no `verticalArrangement = spacedBy(...)`: `transactionDays` spaces its own days; other items get their gap from their own `padding(top = ...)`.
- New `Screen` parameters get defaults, so existing tests and previews still compile.
- Strings: each new key goes into `values`, `values-en`, `values-ja`, `values-zh-rCN` in the same task. `lintDebug` has `warningsAsErrors`. A key is reused when its text is the same (grep first). Text never glues a word to a formatted month (word order differs per language).
- Gradle only through `gradle-run`: `python3 .claude/skills/gradle-run/scripts/gradle_run.py`, pass `'.\gradlew.bat'` from Bash. One Gradle task per invocation. Unit tests `testDebugUnitTest`, screenshots `updateDebugScreenshotTestDefaultTestSuite`, gate `qualityGate`.
- Settings and CRUD screens: no layout change. N-42, N-43 only if the code is touched anyway; N-29, N-47 stay out.

## Decisions (user, 2026-12-07)

- **D1. Overview with no transactions** draws the month switcher, the hero card at 0 ₫ with the net worth row, then a `FinoteEmptyState` with one action. The two action buttons under the card are hidden.
- **D2. "Bật bắt thông báo"** (empty Overview, listener off) opens Setup through `openSetup(backStack)`, as the `ListenerOffBanner` in Transactions does.
- **D3. Budget amounts stay `status.spent / status.available`** (limit plus carry), as today. The carry line shows only when `status.budget.isRollover && status.carry != 0L`. The percent goes.
- **D4. The month switcher stays outside the hero card**, sticky above it, in every Overview state after the first answer. `BalanceHeroCard` gets one new slot: `footer`.
- **D5. A month change keeps the card.** While the new month loads, the hero card (Overview) and the total card (Budget) stay, their figures at `STALE_ALPHA`; when the new figures arrive the main number slides (`monthSlide`): up for a later month, down for an earlier one. A skeleton shows only on the first load, when there is no figure yet. The ViewModels already keep the old `report` / `total` while `isLoading`; they do not change.

Plan-level choices:
- **S1.** `@Serializable data class AddTransaction(val type: TransactionType) : NavKey`, `init { require(type in ADDABLE_TYPES) }`, `ADDABLE_TYPES = setOf(EXPENSE, INCOME, TRANSFER)`. `TransactionType` is a plain enum; kotlinx serialization handles it without an annotation.
- **S2.** Editor helpers move to `ui/navigation/NavEditors.kt`. One private `isEditorOnTop(backStack)` serves `openEditor` and `openAddTransaction`.
- **S3.** Motion: `FinoteMotion.monthSlide: FiniteAnimationSpec<IntOffset>`, about 220 ms. Reduced motion: a Robolectric test sets `Settings.Global.ANIMATOR_DURATION_SCALE` to 0 before `setContent` and checks whether Compose already ends the slide at once. Only if not, the token resolves to `snap()` in that case. The task report says which.
- **S4.** `STALE_ALPHA = 0.5f`, a public `const val` in `ui/common/theme/FinoteAlpha.kt` (new). No other alpha token exists today.
- **S5.** `DayHeader(date: LocalDate, today: LocalDate, net: Long?, modifier)` replaces the `TransactionDay` parameter; null hides the net.
- **S6.** Budget state text (right of the name, always with its color): normal "Còn X", warning "Sắp hết · Còn X" (warning color), over "Vượt X" (expense color), used up "Hết" (expense color). The word never leaves the color (`BudgetWording` rule).
- **S7.** Budget total card label: "Còn lại" with the remaining amount; over: "Vượt" with `overBy`; used up: "Hết" with 0. The month is already in the switcher above, so the label carries no month.

## Review Focus

- **First frame of Overview** (`hasTransactions == null`, no error): nothing guessed is drawn. Test `before the first answer only the top bar shows` (Task 2).
- **Overview error before any answer:** switcher and Retry show. Test `error keeps the month switcher usable` (Task 2).
- **Month change:** the card stays and the number slides; no skeleton flash. Tests `month change keeps the hero card` (Task 2), `month change keeps the total card` (Task 5).
- **Double tap on `+`, or Add while an edit sheet is on top:** one editor. Test `second open is ignored while an editor is on top` (Task 1).
- **Retry after an accounts query fails:** the whole Transactions pipeline restarts, banners included. Test `retry recovers after an account query fails` (Task 3).
- **Fee or refund row in the report list:** shows `ReportRow.amount`. Test `report row shows the report amount` (Task 4).

---

### Task 1: Create-mode entry

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/NavKeys.kt` (add `AddTransaction`)
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/NavEditors.kt` (move `openEditor`, `closeEditor` from `NavBackStack.kt`; add `openAddTransaction`, private `isEditorOnTop`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/NavBackStack.kt` (remove the moved functions; `isTabBarVisible` also skips `AddTransaction`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/FinoteNavHost.kt` (`editorEntry` adds `entry<AddTransaction>`; fix its KDoc: the sheet draws in the main window since 20b, not its own window)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/CashEntryViewModel.kt` (Factory third parameter, initial `type`)
- Modify: `app/src/test/java/io/github/toanhp123/finote/ui/cashentry/CashEntryTestSupport.kt` (helper takes `startType`)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/navigation/AddTransactionNavigationTest.kt` (new), `EditTransactionHostTest.kt` (extend), `app/src/test/java/io/github/toanhp123/finote/ui/cashentry/CashEntryViewModelTest.kt` (extend)

Wiring into Overview and Transactions is in Tasks 2 and 3, where the routes get their callbacks. This task compiles alone.

**Interfaces:**
- Produces: `AddTransaction(type: TransactionType) : NavKey`
- Produces: `fun openAddTransaction(backStack: MutableList<NavKey>, type: TransactionType)`
- Produces: `fun closeEditor(backStack: MutableList<NavKey>, key: NavKey)`
- Produces: `CashEntryViewModel.Factory.create(@Assisted("transaction") transactionId: String?, @Assisted("inbox") inboxItemId: String? = null, @Assisted("type") startType: TransactionType? = null)`

- [ ] **Step 1: Write the failing tests**

```kotlin
// AddTransactionNavigationTest — plain list tests, like EditTransactionNavigationTest
@Test fun `tab bar stays visible under an add sheet over a tab`() {
    val stack = mutableListOf<NavKey>(Overview, Transactions)
    openAddTransaction(stack, TransactionType.EXPENSE)
    assertEquals(AddTransaction(TransactionType.EXPENSE), stack.last())
    assertTrue(isTabBarVisible(stack))
}
@Test fun `second open is ignored while an editor is on top`() {
    val stack = mutableListOf<NavKey>(Overview)
    openAddTransaction(stack, TransactionType.EXPENSE)
    openAddTransaction(stack, TransactionType.TRANSFER)
    openEditor(stack, "t1")
    assertEquals(listOf(Overview, AddTransaction(TransactionType.EXPENSE)), stack)
    val other = mutableListOf<NavKey>(Overview, EditTransaction("t1"))
    openAddTransaction(other, TransactionType.EXPENSE)
    assertEquals(listOf(Overview, EditTransaction("t1")), other)
}
@Test fun `back closes the add sheet`() {
    val key = AddTransaction(TransactionType.EXPENSE)
    val stack = mutableListOf<NavKey>(Overview, key)
    closeEditor(stack, key)
    assertEquals(listOf<NavKey>(Overview), stack)
}
@Test fun `adjustment is not an addable type`() {
    assertFailsWith<IllegalArgumentException> { AddTransaction(TransactionType.ADJUSTMENT) }
}

// EditTransactionHostTest — reuse its Probe host (NavDisplay + ViewModelStore decorator); add an AddTransaction entry
@Test fun `closing and reopening the same add key gives a new view model`()
// open AddTransaction(EXPENSE) → probe A; closeEditor; open AddTransaction(EXPENSE) → probe B; assertNotSame(A, B); A cleared

// CashEntryViewModelTest
@Test fun `create mode starts with the given type and an empty amount`()  // startType = TRANSFER → type TRANSFER, expression "", result AmountResult.Empty
@Test fun `start type is ignored in edit and from-log mode`()            // transactionId = "t1", startType = TRANSFER → type comes from the row
```

- [ ] **Step 2: Run, expect FAIL** — `testDebugUnitTest --tests '*AddTransaction*' --tests '*EditTransactionHost*' --tests '*CashEntryViewModelTest*'`. Expected: unresolved reference `AddTransaction`.
- [ ] **Step 3: Implement.**
  - Initial state: `type = if (transactionId == null && inboxItemId == null) startType ?: TransactionType.EXPENSE else TransactionType.EXPENSE`. `withCreateLists` already offers categories by `type`. The quick tile keeps `create(null)`. An invalid type cannot arrive: `AddTransaction.init` rejects it.
  - `entry<AddTransaction>(metadata = SheetSceneStrategy.sheet())` with `it.create(null, null, key.type)` and `onClose = { closeEditor(backStack, key) }`.
  - `isEditorOnTop(stack) = stack.lastOrNull().let { it is EditTransaction || it is AddTransaction }`.
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): open cash entry in create mode with a start type`

---

### Task 2: Overview

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteAlpha.kt` (`STALE_ALPHA`, S4)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteMotion.kt` (`monthSlide`, S3)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/BalanceHeroCard.kt` (`footer` slot, padding moves inside)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/overview/OverviewScreen.kt` (one `LazyColumn`, no body `AnimatedContent`)
- Delete: `app/src/main/java/io/github/toanhp123/finote/ui/overview/component/NetWorthCard.kt`; Create: `ui/overview/component/NetWorthFooter.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/overview/component/BucketList.kt` (share bar → `FinoteProgressBar`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/OverviewEntries.kt` (`onAddTransaction`, `onOpenSetup`)
- Modify: 4 × `strings.xml`; `OverviewScreenshots.kt` (keep `OverviewNetWorthLoadingPreview`; add empty with listener off, first load, error, month change stale)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/overview/OverviewScreenTest.kt` (update, add `@GraphicsMode(NATIVE)`), `ui/common/component/finance/BalanceHeroCardTest.kt` (new), `ui/common/theme/MonthSlideTest.kt` (new, S3)

**Interfaces:**
- Produces: `BalanceHeroCard(label: String, amount: Long, income: Long, net: Long, modifier: Modifier = Modifier, footer: (@Composable () -> Unit)? = null)`. Without a footer it looks as today.
- Produces: `OverviewRoute(viewModel, onOpenReport, onOpenNetWorth, onAddTransaction: (TransactionType) -> Unit, onOpenSetup: () -> Unit, modifier, contentPadding)`. The Route reads `!rememberNotificationListenerEnabled()`.
- Produces: `OverviewScreen(state, onIntent, modifier, contentPadding, isListenerOff: Boolean = false, onAddTransaction: (TransactionType) -> Unit = {}, onOpenSetup: () -> Unit = {})`.
- Produces: `FinoteMotion.monthSlide`, `STALE_ALPHA`.
- Consumes: `openAddTransaction` (Task 1), `openSetup`, `MonthSwitcher`, `FinoteProgressBar`, `FinoteButton(style = Primary | Secondary, leadingIcon)`, `FinoteIconButton`, `FinoteEmptyState(iconRes, title, modifier, message, action)`, `FinoteSkeleton`.

**Items of the one `LazyColumn`** (`TrackBodyScroll` on its state; `NoBodyScroll` only in the Unknown case, where no list is drawn):

| State | Items after the sticky `MonthSwitcher` |
|---|---|
| `hasTransactions == null`, no error | none: Unknown, no list, no switcher (as today) |
| `report == null`, `hasError` | Retry state |
| `report == null`, `isLoading` | skeleton card, loading blocks |
| `hasTransactions == false`, not loading | hero 0 ₫ + footer, empty state (D1); no buttons |
| `report != null` (loading or not) | hero + footer, two buttons, pace chart, buckets, merchants; while `isLoading` these draw at `STALE_ALPHA` (D5) |

Hero card: `Column(clip(xl), background(card), hairlineBorder(xl))` → inner `Column(padding(lg))` with the figures → if `footer != null`: a full-width `sizes.border` line in `colors.hairline`, then `footer()` edge to edge. The card has no `onClick`. The main amount sits in `AnimatedContent(targetState = state.month)` with `monthSlide`; direction from comparing months.

Net worth footer (`NetWorthFooter`, in `ui/overview/component/`): `Shown` → `clickable(role = Role.Button)` then `heightIn(min = sizes.touchTarget).padding(lg)`, so the ripple reaches the card's bottom corners; total and change line in a `FlowRow`, so at font 2 the change wraps under the total instead of clipping. `Loading` → one `FinoteSkeleton` line of the same height (no layout jump). `Hidden` → no footer.

Buttons: `Row(Modifier.height(IntrinsicSize.Max))`, each `Modifier.weight(1f).fillMaxHeight()`. "Ghi chi tiêu" Primary, `ic_add` → `onAddTransaction(EXPENSE)`; "Chuyển tiền" Secondary, `ic_swap_horiz` → `onAddTransaction(TRANSFER)`. Top bar `+`: `FinoteIconButton(ic_add)` → `onAddTransaction(EXPENSE)`.

Empty action: `isListenerOff` → "Bật bắt thông báo" → `onOpenSetup()`; else "Ghi chi tiêu" → `onAddTransaction(EXPENSE)`.

New strings: `overview_add_expense` "Ghi chi tiêu", `overview_transfer` "Chuyển tiền", `overview_turn_on_capture` "Bật bắt thông báo", `overview_add_cd` "Thêm giao dịch".

- [ ] **Step 1: Write the failing tests**

```kotlin
// BalanceHeroCardTest
@Test fun `footer draws when given`()
@Test fun `card without footer has no clickable node`()   // onAllNodes(hasClickAction()).assertCountEquals(0)

// MonthSlideTest (S3)
@Test fun `month slide ends at once when animations are off`()
// Settings.Global ANIMATOR_DURATION_SCALE = 0f before setContent; mainClock.autoAdvance = false; change month; advance one frame → new value displayed, old gone

// OverviewScreenTest (replaces the two old cases)
@Test fun `before the first answer only the top bar shows`()
@Test fun `fresh install shows the switcher, hero at zero and the empty state`()
@Test fun `empty overview hides the two action buttons`()
@Test fun `empty overview offers turn-on capture when the listener is off`()  // click → onOpenSetup once
@Test fun `error keeps the month switcher usable`()       // hasTransactions = null, hasError → prev month click → PreviousMonth; Retry exists
@Test fun `month change keeps the hero card`()            // report present, isLoading = true → overview_spent label exists, no skeleton node
@Test fun `net worth loading keeps a footer placeholder`()
@Test fun `only the net worth row is a button inside the hero card`()
@Test fun `buttons keep equal height when one label wraps at font 2`()
@Test fun `plus opens add expense`()
```

- [ ] **Step 2: Run, expect FAIL** — `testDebugUnitTest --tests '*Overview*' --tests '*BalanceHeroCard*' --tests '*MonthSlide*'`.
- [ ] **Step 3: Implement** per the table and notes. Pace chart, buckets, merchants keep their logic. Wire `OverviewEntries`: `onAddTransaction = { openAddTransaction(backStack, it) }`, `onOpenSetup = { openSetup(backStack) }`.
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): restyle overview with the v2 hero card`

---

### Task 3: Transactions

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/transactions/TransactionListContract.kt` (`RetryClicked`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/transactions/TransactionListViewModel.kt` (retry)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/transactions/TransactionListScreen.kt`
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/transactions/component/SearchEntry.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/navigation/TransactionsEntries.kt` (`onAddTransaction`)
- Modify: 4 × `strings.xml`, `TransactionListScreenshots.kt`
- Test: `TransactionListViewModelTest.kt` (extend), `app/src/test/java/io/github/toanhp123/finote/ui/transactions/TransactionListScreenTest.kt` (new)

**Interfaces:**
- Produces: `TransactionListIntent.RetryClicked`; `TransactionListRoute(..., onAddTransaction: (TransactionType) -> Unit, ...)`; `TransactionListScreen(..., onAddTransaction: (TransactionType) -> Unit = {})`.
- Consumes: `openAddTransaction` (Task 1).

**Behavior:**
- Retry, the repo pattern (`OverviewViewModel`, `BudgetViewModel`): `private val retry = MutableStateFlow(0)`; `init` runs `retry.collectLatest { coroutineScope { ... } }` around every collector of the screen: the main `combine(listing, observeAccounts(), observeCategories())` and the drift, auto-paired and inbox-alert collectors, which today end for good on a storage error. `RetryClicked` does `if (state.value.hasError) { setState { copy(isLoading = true, hasError = false) }; retry.update { it + 1 } }`.
- One `LazyColumn`, no `spacedBy`, items in order: `SearchEntry`, the three banners (listener off, failed inbox, balance drift), account chips (also while loading), then loading rows, or the empty item, or the error item, or `transactionDays`. Search icon leaves the top bar; `+` → `onAddTransaction(EXPENSE)` with `overview_add_cd`.
- `SearchEntry(onClick, modifier)`: `fieldSurface()`, `ic_search`, visible hint text; `Role.Button`; `heightIn(min = sizes.touchTarget)`; `semantics(mergeDescendants = true)`; no extra `contentDescription` (the visible hint is the label, so TalkBack reads it once).
- Empty: all or one account → action "Ghi chi tiêu"; pending → none. Error → Retry.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TransactionListViewModelTest
@Test fun `retry recovers after an account query fails`()  // accounts flow throws StorageException once → hasError; RetryClicked → days shown
@Test fun `retry recovers after a listing query fails`()
@Test fun `retry restarts the inbox alert banner`()           // alerts flow fails once, then emits → banner state back after RetryClicked
@Test fun `retry does nothing without an error`()

// TransactionListScreenTest
@Test fun `search entry is one button read once`()    // onNode(hasText(hint) and SemanticsMatcher Role.Button).performClick → onOpenSearch
@Test fun `top bar has no search icon`()
@Test fun `banners scroll inside the list`()          // scroll to last day → failed-inbox banner not displayed
@Test fun `empty all offers add transaction`()
@Test fun `empty pending has no action`()
@Test fun `error state retries`()
```

- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** per Behavior. Wire `TransactionsEntries`: `onAddTransaction = { openAddTransaction(backStack, it) }`.
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): restyle transactions with the v2 search entry`

---

### Task 4: Report list and Search

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/DayHeader.kt` (S5; its preview)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/TransactionDays.kt` (`DayHeader(day.date, today, if (showNet) day.net else null)`)
- Modify: `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/DisplayScreenshots.kt` (its `DayHeader` calls, ~L214)
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/report/logic/ReportDays.kt` (pure, no Compose import)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/report/ReportListContract.kt` (`today`, `days`; `rows` stays)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/report/ReportListViewModel.kt` (inject `Clock`; fill `today` and `days`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/report/ReportListScreen.kt`
- Modify: callers of `ReportListState(`: `ReportListScreenshots.kt:89` (pass `days = rows.byDay(zone)`), `OverviewViewModelTest.kt:382`; `ReportListViewModelTest.kt` (fixed `Clock`)
- Modify: `ui/report/ReportListScreenshots.kt`, `ui/search/SearchScreenshots.kt` (add `vi`)
- Test: `ReportDaysTest.kt` (new), `ReportListViewModelTest.kt` (extend), `ReportListScreenTest.kt` (new)

**Interfaces:**
- Produces: `fun DayHeader(date: LocalDate, today: LocalDate, net: Long?, modifier: Modifier = Modifier)`
- Produces: `data class ReportDay(val date: LocalDate, val rows: List<ReportRow>)`; `fun List<ReportRow>.byDay(zone: ZoneId): List<ReportDay>` (newest day first, row order kept); `ReportListState.today: LocalDate` (no default), `ReportListState.days: List<ReportDay> = emptyList()`.

Layout: remove `start`/`end` from the list's `contentPadding` and its `spacedBy(md)`. Summary is the first item, then one item per day: `DayHeader(day.date, state.today, net = null)` and `FinoteCard(Modifier.padding(horizontal = lg), contentPadding = none) { FinoteRowList(day.rows) { ReportRowItem(...) } }`, `xl` above every day after the first, `md` between header and card (as `transactionDays`). Summary: the month label and the amount stack in a `Column` (label above, amount below with `shrinkToFit = true`), so neither squeezes the other at font 2.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ReportDaysTest
@Test fun `rows group by local day, newest first`()
@Test fun `a row at 23h59 local stays on its day`()      // zone Asia/Ho_Chi_Minh

// ReportListViewModelTest (Clock fixed at 2026-12-07)
@Test fun `state carries today and days`()

// ReportListScreenTest
@Test fun `today and yesterday headers`()
@Test fun `report row shows the report amount`()          // fee row: amount 3_300, transaction.amount 500_000 → "3.300" shown, "500.000" absent
@Test fun `summary amount fits at font 2`()               // @GraphicsMode NATIVE; amount node width <= parent width
```

- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** Search: only the `vi` preview; look at it.
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): group report rows by day`

---

### Task 5: Budget

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/budget/component/BudgetRow.kt` (no own card; content per S6)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/budget/component/BudgetTotalCard.kt` (own card; S7 layout; stops wrapping `BudgetRow`)
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/budget/BudgetScreen.kt` (one `LazyColumn`)
- Modify: 4 × `strings.xml`; `BudgetScreenshots.kt` (normal, warning, over, used up, rollover carry, past month)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/budget/component/BudgetRowTest.kt` (update, `@GraphicsMode(NATIVE)`), `BudgetTotalCardTest.kt` (new), `BudgetScreenTest.kt` (new)

`BudgetContract` and `BudgetViewModel` do not change: the state already has `today`, `isCurrentMonth`, `total`, `rows`; `BudgetWording` gives `wordOf`, `overByOf`, `leftOf`, `perDayOf`; `moveTo` keeps `total` while loading (D5).

**Interfaces:**
- Produces: `BudgetRow(status: BudgetStatus, title: String, onClick: () -> Unit, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null, marker: Float? = null, onEdit: (() -> Unit)? = null)`. No card: `clickable(role = Button)` then `padding(md)`.
- Produces: `BudgetTotalCard(status, today: LocalDate, isCurrentMonth: Boolean, onClick, modifier, onEdit: (() -> Unit)? = null)`.
- Consumes: `MonthSwitcher`, `FinoteProgressBar(fraction, tone, modifier, marker)`, `FinoteMotion.monthSlide`, `STALE_ALPHA` (Task 2), `FinoteRowList`.

**Marker:** `marker = (today.dayOfMonth - 1 + 0.5f) / month.lengthOfMonth()` only when `isCurrentMonth`, else null; same value for the total card and every row. One helper `todayMarkerOf(today: LocalDate, isCurrentMonth: Boolean): Float?` in `ui/budget/logic/BudgetWording.kt`.

**Row:** line 1: leading icon, name (weight 1), state text (S6), edit button (`FinoteIconButton(ic_edit)`, 48dp, only when `onEdit != null`, last in focus order). At font ≥ 2 the state text moves under the name (a `FlowRow` or a font-scale check, builder's choice). Line 2: `labelSmall`, `scheme.onSurfaceVariant`: "Đã chi X / Y", `Y = status.available` (D3). Bar with marker. Carry line when non-zero.

**Total card:** `FinoteCard(onClick)`; header row: S7 label and edit button; main amount (`amountLarge`, slides with `monthSlide`, `STALE_ALPHA` while loading); per day ("Khoảng X mỗi ngày", current month only); bar with marker, the card's padding (`lg`) keeps the marker overhang inside, no `clipToBounds`; "Đã chi X / Y"; carry line.

**Screen, one `LazyColumn`:** `NotificationOffBanner` (when shown) → sticky `MonthSwitcher` → then: first load → loading blocks; error → Retry; empty month → empty state; else total card (if any), section header "Theo danh mục" with "Vạch = hôm nay" on the right (current month only), then `if (rows.isNotEmpty()) FinoteCard(contentPadding = none) { FinoteRowList(rows, hasLeading = true) { BudgetRow(...) } }`. While `isLoading` with data present, keep the cards at `STALE_ALPHA` (D5).

New strings: `budget_left_label` "Còn lại", `budget_section_categories` "Theo danh mục", `budget_marker_hint` "Vạch = hôm nay", `budget_per_day_line` "Khoảng %1$s mỗi ngày" (the amount is a `MoneyText`, so build it with an annotated string or a `FlowRow`; builder's choice). Reuse `budget_word_*`, `budget_spent`, `budget_left`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// BudgetRowTest
@Test fun `row has no card of its own`()
@Test fun `second line shows spent over available`()   // limit 1_000_000, carry 200_000, spent 300_000 → "300.000" and "1.200.000"
@Test fun `state text per state`()                     // normal "Còn", warning "Sắp hết", over "Vượt", used up "Hết"
@Test fun `carry line only when non-zero`()
@Test fun `no percent text`()
@Test fun `state moves under the name at font 2`()     // state top >= name bottom

// BudgetWording test
@Test fun `today marker only in the current month`()   // 2026-12-07, 31 days → 6.5f / 31; past month → null

// BudgetTotalCardTest
@Test fun `label and main number per state`()          // normal "Còn lại", over "Vượt" + overBy, used up "Hết"
@Test fun `per day only in the current month`()

// BudgetScreenTest
@Test fun `no total budget still shows the month switcher`()
@Test fun `month change keeps the total card`()        // total present, isLoading → total card exists, no skeleton
@Test fun `tapping the total card or a row opens the report list`()
@Test fun `edit icon only in the current month`()
```

- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): restyle budget with the v2 total card`

---

### Task 6: Net worth

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/networth/NetWorthScreen.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/networth/component/NetWorthMonthRow.kt` (drop its `FinoteCard`; keep `semantics(mergeDescendants = true) {}`; pad `spacing.md`; side padding moves to the outer card)
- Modify: `NetWorthScreenshots.kt`
- Test: `NetWorthMonthRowTest.kt` (update), `NetWorthScreenTest.kt` (new)

Layout: one `FinoteCard(Modifier.padding(horizontal = lg))` holds the total, the range switch and the chart, `md` apart. Below, `xl` gap, one `FinoteCard(Modifier.padding(horizontal = lg), contentPadding = none) { FinoteRowList(months, hasLeading = false) { NetWorthMonthRow(it) } }`. No card inside a card.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `month row keeps merged semantics without a card`()
@Test fun `total, range switch and chart share one card`()
@Test fun `month rows share one card`()
```

- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): group net worth into v2 cards`

---

### Task 7: Cash entry restyle

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/SourceNotificationBlock.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/CoveredNotice.kt`
- Modify: `CashEntryScreenshots.kt` (dark mode for both blocks)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/cashentry/CashEntryScreenTest.kt` (new or extend; render inside `FinoteModalHost`, as `EditTransactionHostTest` does for `CashEntryRoute`)

`Selectors.kt` already uses `fieldSurface()` and has no label above values; `CashKeypad` already uses `colors.fill`. Leave both, including the 20d-1 reflow.

- `SourceNotificationBlock`: `Modifier.fillMaxWidth().clip(shapes.lg).background(colors.fill).clickable(role = Role.Button) { isExpanded = !isExpanded }.padding(spacing.md).animateContentSize(motion.standardSize)`, children in a `Column(spacedBy(xs))` as `FinoteCard` gave them.
- `CoveredNotice`: same surface without `clickable`; its button becomes `FinoteButtonStyle.Ghost` (`Secondary` is drawn on `colors.fill` and would vanish).

- [ ] **Step 1: Write the tests** (they pass before and after; they guard the restyle)

```kotlin
@Test fun `source block still expands and collapses on tap`()     // from-log state; tap → cash_entry_source_collapse text; tap → cash_entry_source_expand
@Test fun `covered notice dismiss still works`()                  // click dismiss → onDismiss once
@Test fun `create form keeps its fields`()     // EXPENSE: type row, amount, account, category, date, note, tags, reimbursement
@Test fun `transfer form keeps destination and fee`()
@Test fun `edit form keeps unpair and delete`() // auto-paired row
```

Rule offer replaces the form, so it is checked on its existing screenshot, not here.

- [ ] **Step 2: Run, expect PASS.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS** — `testDebugUnitTest`.
- [ ] **Step 5: Commit** — `feat(ui): put cash entry notices on the fill surface`

---

### Task 8: Contrast, rule, screenshots, docs

**Files:**
- Modify: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/ContrastTest.kt`
- Modify: `app/src/test/java/io/github/toanhp123/finote/architecture/DesignSystemKonsistTest.kt`
- Modify: `docs/design-system.md`, `docs/roadmap.md`
- Generated: screenshot PNGs

- [ ] **Step 1: Write the new cases.**
  - Contrast (4.5:1, light and dark): `scheme.primary` on `colors.fill`; `income`, `expense`, `transfer`, `warning`, `error` on `colors.raised`; `MoneyKind.Income` / `Expense` colors on `colors.background` (`DayNet` sits on the page).
  - Konsist: `FinoteLargeTopBar` is called only from `OverviewScreen`, `TransactionListScreen`, `BudgetScreen`, `SettingsScreen`, and from files in `ui/common/` (its own preview). Not the all-caps rule: `StringCaseTest` has it. Red proof per `docs/architecture.md`: call it once from `ReportListScreen`, see the test fail, revert.
- [ ] **Step 2: Run `testDebugUnitTest`.** A contrast failure is a token fix in `ui/common/theme/`, not a skip.
- [ ] **Step 3: Regenerate screenshots** (`updateDebugScreenshotTestDefaultTestSuite`, own invocation). Look at every changed PNG, `en` and `vi`, 200% font, dark mode for the cash entry blocks.
- [ ] **Step 4: Run `qualityGate`.** Read `exit_status`.
- [ ] **Step 5: Run the `pro-rules.md` checklist**; its result goes in the report to the reviewer.
- [ ] **Step 6: Update the docs.**
  - `docs/design-system.md`: Motion (`monthSlide`, `STALE_ALPHA`); `BalanceHeroCard` footer slot; `DayHeader` signature; P4 and the component list (report list is grouped by day; drop the P4 note on `transactionDays`); D3 (budgets and net worth months are rows in one card now).
  - `docs/roadmap.md`: 20d-1 → ✅, 20d-2 → ✅ with the plan link.
- [ ] **Step 7: Commit** — `test(ui): regenerate v2 screen screenshots`; docs in a separate `docs:` commit.

Device checks (atrace, IME, Back prediction, TalkBack, 200% font on a real device) stay with the user, as in the main spec section 7.

---

## Self-Review

- Spec coverage: create mode → 1; Overview (switcher always usable, net worth row only tappable, net worth loading kept, "Ròng" kept, empty action, equal buttons, `+`, `BucketList` bar) → 2; month motion and reduced motion → 2 (token, test), 2 and 5 (use); Transactions (search entry, scrolling banners, empty actions, Retry) → 3; Report list (days, `Clock`, no per-day net, `shrinkToFit`) and Search `vi` → 4; Budget (switcher, total states, today marker on card and rows, row state words, edit icon) → 5; Net worth → 6; Cash entry (restyle, notices off `FinoteCard`, behavior kept) → 7; screenshots, checklist, docs → 8.
- Deviations from the main spec, decided by the user on 2026-12-07 and recorded in the spec addendum: switcher outside the hero card (D4); budget amounts over `available` (D3); old figures stay dimmed during a month change (D5).
- Types across tasks: `AddTransaction`, `openAddTransaction`, `closeEditor(stack, key: NavKey)`, `Factory.create(transactionId, inboxItemId, startType)`, `BalanceHeroCard(..., footer)`, `OverviewRoute(..., onAddTransaction, onOpenSetup)`, `TransactionListIntent.RetryClicked`, `DayHeader(date, today, net)`, `ReportDay`, `byDay`, `BudgetRow(..., marker, onEdit)`, `todayMarkerOf`, `FinoteMotion.monthSlide`, `STALE_ALPHA`.
- Left to the implementer to check, not decide: whether Compose already honors the animator scale (S3).

## Execution Handoff

Subagent-driven. Order: 1 → 2 → 3 (2 and 3 use Task 1; 5 uses Task 2's `monthSlide` and `STALE_ALPHA`). After 2: 4, 5, 6, 7 in any order. 8 last.
