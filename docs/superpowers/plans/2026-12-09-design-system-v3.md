# Design system v3 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Give every UI decision a rule in `docs/design-system.md`, lock the repeat offenders in code, and bring every screen and sheet in line.

**Architecture:** One foundation branch adds the rules, the text-role tokens, five small component changes, and Konsist rule 9 with an allowlist. Six screen branches then apply the rules area by area, each emptying its part of the allowlist. Approach C of the spec: code only where drift repeated, the rest by tiered tokens and the screen checklist.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3 (wrapped), Konsist, Robolectric, AGP screenshot tests, Turbine.

**Spec:** `docs/superpowers/specs/2026-12-09-design-system-v3-design.md`. Read it first; this plan does not repeat its rule tables.

## Global Constraints

- No new token values: `FinoteSpacing`, `FinoteColors`, and the Material type scale keep their values. New typography tokens alias existing styles.
- Features import only `Text` and `Icon` from Material 3 (rule 1). No `.dp`, `.sp`, `Color(` outside `ui/common/theme/` (rule 2).
- A new public component in `ui/common/component/` gets `@FinotePreviews` and a `@PreviewTest` (rule 4).
- Every user-visible string is in all four `strings.xml`: `values`, `values-en`, `values-zh-rCN`, `values-ja`.
- Never log notification content, balances, or account numbers.
- Branches: `chore/<name>` from `dev`, squash into `dev` (`docs/git-workflow.md`). `coder` and `reviewer` never commit; the main session commits each task. The squash into `dev` needs the owner's yes.
- Gradle only through the `gradle-run` skill. After a logic change: `testDebugUnitTest`. Before each squash: `qualityGate`. Screenshot update and `spotlessApply` run in separate invocations.
- Open every changed screenshot PNG before committing it.

## Review Focus

1. **Font scale 200%.** A sheet `footer` (Save plus the form error line) must not push the content to zero height. Test: in Task A4, a Robolectric test with font scale 2 shows the sheet content and the footer Save both displayed.
2. **Month switch that fails.** Budget or Overview must never show the old month's figures under the new month title. Test: in Task B1, `BudgetViewModel` test `failed load of a new month shows the error state, not the old month`.
3. **Save while loading.** BudgetEdit must not offer Save before stored values arrive. Test: in Task B4, `BudgetEditScreen` test `footer has no save button while loading`.
4. **Retry after failure.** Every retry intent must re-run the load and clear the error. Test: per screen in B1–B3, `retry after a load failure shows the data`.
5. **A use of a Material style slips back in.** Rule 9 must fail on a new feature file. Test: Task A6 red proof.

---

## Part A: foundation branch `chore/design-system-v3`

### Task A0: Clean start (owner decides)

- [ ] **Step 1:** Check `git status` on `dev`. As of 2026-12-09 it holds two uncommitted changes: `app/build.gradle.kts` (the owner's `qualityGate` change to `detektDebug*`) and the Budget spacing fix (`ui/budget/BudgetScreen.kt`, `docs/design-system.md`). The owner lands the gradle change first on its own branch: A7 relies on the gate. The Budget spacing fix rides into this branch (A1 rewrites its D3 rows anyway). Nothing else may be carried over.
- [ ] **Step 2:** Cut `chore/design-system-v3` from the clean `dev`. Commit this plan and the spec (status line changed to "approved 2026-12-09"): `docs(ui): add design system v3 spec and plan`.

### Task A1: Rewrite `docs/design-system.md` and point the agents at the checklist

**Files:**
- Modify: `docs/design-system.md` (new sections after "Usage rules"; D3 rewritten; checklist at the end)
- Modify: `docs/architecture.md` ("Rules only `reviewer` can check": one line pointing to the checklist)
- Modify: `.claude/agents/reviewer.md`, `.claude/agents/coder.md` (where they cite D1–D3: "run the screen checklist in `docs/design-system.md`")

**Interfaces:**
- Produces: section names later tasks cite: "Text roles", "Text colors", "Spacing tiers (D3)", "Sheets", "Screen frame", "Loading, empty, and error states", "Forms", "Buttons", "Screen checklist".

- [ ] **Step 1:** Add the sections from spec parts 1–9 as tables or at most five lines each, with the round-2 fixes (part 4 sheet rules, part 6 screen lists and same-key rule, part 7 KeywordRuleEdit exception and CategoryEdit reorder mode). Register `FinoteSkeletonList`, `FinoteErrorState`, `FinoteForm`, `FinoteBottomSheet.title`, `PickerRow.subtitle`, `ScaffoldPadding.list` in the component table. Add rule 9 to the Konsist table: "`typography.material.` does not appear in `ui/` outside `ui/common/` (allowlist in the test)".
- [ ] **Step 2:** Write the "Screen checklist": one yes/no line per section, ending with "screenshots updated and opened". Example line: "Text: every `Text` uses a role token from Text roles; no `typography.material.` in feature code."
- [ ] **Step 3:** Check the doc renders: no broken table rows (`grep -n '^|' docs/design-system.md` shows every row with the same column count per table).
- [ ] **Step 4: Commit** `docs(ui): add design system v3 rules and screen checklist`.

### Task A2: Text-role tokens

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteTypography.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/FinoteTypographyTest.kt`

**Interfaces:**
- Produces on `FinoteTypography`: `heading` (= `material.titleLarge`), `fieldLabel` (= `material.labelMedium`), `fieldText` (= `material.bodyLarge`), `body` (= `material.bodyMedium`), `bodyLong` (= `material.bodyLarge`), `caption` (= `material.bodySmall`). All `TextStyle`, defaults computed from the `material` parameter.

- [ ] **Step 1: Write the failing test** `text roles alias the material styles`: for a default `FinoteTypography()`, assert `heading == material.titleLarge`, `fieldLabel == material.labelMedium`, `fieldText == material.bodyLarge`, `body == material.bodyMedium`, `bodyLong == material.bodyLarge`, `caption == material.bodySmall`.
- [ ] **Step 2:** Run `testDebugUnitTest --tests "*FinoteTypographyTest"`. Expected: compile FAIL (unresolved `heading`).
- [ ] **Step 3:** Add the six properties after `sectionLabel`, each defaulting to `material.<style>`.
- [ ] **Step 4:** Run the test. Expected: PASS.
- [ ] **Step 5:** Move shared components that draw a role onto the token: `FinoteTextField` label → `fieldLabel`, its value text → `fieldText`; `FinoteSearchField` text → `fieldText`; `TransactionRow` fee line → `caption`; `FinoteDialog` body → `body`; `FinoteTopBar` title stays `titleLarge` (component internal). Screenshot check must stay green (same values).
- [ ] **Step 6: Commit** `feat(ui): add text role tokens`.

### Task A3: `PickerRow.subtitle` and `ScaffoldPadding.list`

**Files:**
- Modify: `ui/common/component/control/PickerRow.kt`, `ui/common/component/layout/ScaffoldPadding.kt`, `ui/common/component/layout/FinoteScaffold.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/control/PickerRowTest.kt` (create if missing), `.../layout/FinoteScaffoldTest.kt`

**Interfaces:**
- Produces: `PickerRow(title, isSelected, onClick, modifier, subtitle: String? = null, icon, colorArgb, indent, reserveLeading)`; the subtitle renders in `rowSubtitle`, `onSurfaceVariant`, under the title (pass through to `FinoteListRow.subtitle`).
- Produces: `ScaffoldPadding(bar, page, list)`; `list = PaddingValues(top = spacing.sm, bottom = systemBar + spacing.sm)`. `bar` and `page` unchanged.

- [ ] **Step 1: Write the failing tests** `picker row shows its subtitle` (text displayed) and `list padding adds sm above and below` (`list.calculateTopPadding() == 8.dp`, bottom == system bar + 8.dp; in the test file `.dp` is allowed).
- [ ] **Step 2:** Run both. Expected: compile FAIL.
- [ ] **Step 3:** Implement. Add a `PickerRow` preview variant with a subtitle.
- [ ] **Step 4:** Run tests. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): add picker row subtitle and list padding`.

### Task A4: `FinoteBottomSheet.title`

**Files:**
- Modify: `ui/common/component/overlay/FinoteBottomSheet.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/overlay/FinoteBottomSheetTest.kt`
- Screenshot: `app/src/screenshotTest/kotlin/.../ui/common/component/OverlayScreenshots.kt`

**Interfaces:**
- Produces: `FinoteBottomSheet(isVisible, onDismiss, modifier, title: String? = null, onDismissComplete, footer, content)`. When `title` is set, the first child of the scrolled content is a `Text(title, style = typography.heading, color = onSurface, Modifier.semantics { heading() })`, `spacing.sm` above the caller's content. It scrolls with the content.

- [ ] **Step 1: Write the failing tests** `title is a heading above the content` (node with the title text has heading semantics) and `footer stays visible at font scale 2` (Robolectric `@Config(qualifiers = "+w360dp-h640dp")`; the `LocalDensity` override with `fontScale = 2f` wraps `FinoteModalHost`, as `FinoteBottomSheetTest.showSheet` builds it, or the sheet never sees it; content is 30 text lines so it must scroll; assert the first content line and the footer button are displayed).
- [ ] **Step 2:** Run. Expected: compile FAIL on `title`.
- [ ] **Step 3:** Implement. Add a preview and a `@PreviewTest` with a title and a footer.
- [ ] **Step 4:** Run tests, then update and check screenshots for `OverlayScreenshots` only. Open the new PNGs.
- [ ] **Step 5: Commit** `feat(ui): let a bottom sheet draw its title`.

### Task A5: `FinoteSkeletonList`, `FinoteErrorState`, `FinoteForm`

**Files:**
- Create: `ui/common/component/display/FinoteSkeletonList.kt`, `ui/common/component/display/FinoteErrorState.kt`, `ui/common/component/layout/FinoteForm.kt`
- Create: `app/src/main/res/drawable/ic_error.xml` (Material Symbols "error" outline, 24dp, `fillColor="#FFFFFFFF"` like `ic_check.xml`)
- Modify: four `strings.xml`: `load_error` = vi "Không tải được. Thử lại.", en "Could not load. Try again.", zh-rCN "无法加载，请重试。", ja "読み込めませんでした。もう一度お試しください。"
- Test: `.../display/FinoteSkeletonListTest.kt`, `.../display/FinoteErrorStateTest.kt`, `.../layout/FinoteFormTest.kt`
- Screenshot: `DisplayScreenshots.kt`, `FrameScreenshots.kt`

**Interfaces:**
- Produces: `FinoteSkeletonList(modifier: Modifier = Modifier, rows: Int = 5, itemHeight: Dp = sizes.avatar + spacing.md * 2)`: a column of `rows` `FinoteSkeleton`s, full width, `itemHeight` tall, `spacing.md` apart, `spacing.lg` side padding.
- Produces: `FinoteErrorState(onRetry: () -> Unit, modifier: Modifier = Modifier)`: `FinoteEmptyState(iconRes = R.drawable.ic_error, title = stringResource(R.string.load_error), action = { FinoteButton(text = stringResource(R.string.action_retry), onClick = onRetry) })`.
- Produces: `FinoteForm(modifier: Modifier = Modifier, footer: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit)`: an outer `Column(fillMaxSize)`; inside, a `Column(weight(1f), verticalScroll, padding(horizontal = lg), spacedBy(xl))` for content; under it the footer in `padding(lg)`, pinned and lifted with the keyboard (`imePadding`), the same as the sheet footer. Reuse the sheet's footer code if it can be shared without exposing an internal type.

- [ ] **Step 1: Write the failing tests:** `skeleton list draws the given row count` (5 nodes with `SKELETON_TAG` by default, 3 when `rows = 3`); `error state calls retry` (click `text(R.string.action_retry)` → callback called once; Robolectric runs in `en`, use the resource as `BudgetScreenTest.kt:101` does); `form keeps the footer visible when content is long` (30 text children, footer button displayed); `form footer is absent when null`.
- [ ] **Step 2:** Run. Expected: compile FAIL.
- [ ] **Step 3:** Implement the three components with previews (`@FinotePreviews`).
- [ ] **Step 4:** Run tests. Expected: PASS. Add `@PreviewTest`s, update screenshots, open the PNGs.
- [ ] **Step 5: Commit** `feat(ui): add skeleton list, error state and form frame`.

### Task A6: Konsist rule 9 with red proof and allowlist

**Files:**
- Modify: `app/src/test/java/io/github/toanhp123/finote/architecture/DesignSystemKonsistTest.kt`

**Interfaces:**
- Produces: test `features name a text role instead of a material style`; private `materialStyle = Regex("""\btypography\.material\.""")`; private `materialStyleAllowlist: Set<String>` of paths relative to `ui/` (`"budget/BudgetScreen.kt"`, ...). Screen branches remove their entries. `cashentry/component/CashKeypad.kt` stays with the comment `// The keypad is outside the design system v3 scope (spec non-goal).`

- [ ] **Step 1:** Write the test over `featureUi`. `codeText()` drops only `package` and `import` lines, so strip comments with `.replace(comment, "")` as rule 8 does. Match allowlist entries with the Windows-safe pattern of `ProjectRulesKonsistTest.kt:166` (`path.replace('\\', '/').endsWith("/$it")`). A second assertion fails when an allowlist entry no longer has a match (stale entry), so each branch must delete its own entries. Start with an empty allowlist.
- [ ] **Step 2: Red proof.** Run `testDebugUnitTest --tests "*DesignSystemKonsistTest"`. Expected: FAIL listing 50 files.
- [ ] **Step 3:** Fill the allowlist with exactly those 50 paths, sorted.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5: Commit** `test(ui): name a text role in feature code`.

### Task A7: Branch gate

- [ ] **Step 1:** `qualityGate` through `gradle-run`. Expected: `exit_status: 0`.
- [ ] **Step 2:** `reviewer`, mode `branch`, on `chore/design-system-v3` against the spec and this Part A.
- [ ] **Step 3:** Fix findings through `coder`, re-review once.
- [ ] **Step 4:** Ask the owner, then squash into `dev`: `feat(ui): design system v3 foundation`.

---

## Part B: screen branches

Every screen task below follows the same steps. The per-task lists say what is specific.

**Standard steps for a screen task:**
- [ ] Apply the text map (Appendix) for the task's files; remove those files from `materialStyleAllowlist`.
- [ ] Apply the spacing, frame, sheet, form, button, and state rules per the screen checklist. Use `FinoteSkeletonList` for list loading, `FinoteErrorState` for a load error with nothing on screen.
- [ ] Write each listed test first, run it red, implement, run it green.
- [ ] `testDebugUnitTest`, then update screenshots for the touched screens, open every changed PNG, then `spotlessApply` in its own run.
- [ ] Commit per screen: `refactor(ui): apply design system v3 to <screen>`.
- [ ] Branch end: `qualityGate`, `reviewer` mode `branch` with the screen checklist, fixes, owner's yes, squash.

### Task B1: `chore/ds-v3-overview-budget` (Overview, Budget, NetWorth)

**Files:** `ui/overview/**`, `ui/budget/**`, `ui/networth/**`, their tests and screenshots.

Also covers Report (pushed from Overview like NetWorth): `ui/report/**`.

- Navigation: `overviewPushedEntries(backStack, padding: ScaffoldPadding)` (was `PaddingValues`); NetWorth and Report get `padding.list`. Both screens drop their own `sm` sums (`ReportListScreen.kt:185`, `NetWorthScreen.kt:114-118`). `budgetEntry` and `overviewEntry` also take `snackbarState` (for the same-key rule below).
- Skeletons (spec part 6, updated): a plain list uses the default 5 rows; under a hero or chart block, 3 rows. Budget: `FinoteSkeletonList(rows = 3)` with the default row height (categories are rows inside one card). Overview: hero skeleton, then 3 rows. NetWorth: chart block, then 3 rows. Report: 5 rows.
- NetWorth summary card stacks at `sm` (was `md`).
- Errors: Budget, Overview, NetWorth, Report use `FinoteErrorState`. Report gains `RetryClicked` with the Budget restart (`retry: MutableStateFlow<Int>` re-collected with `collectLatest`). Remove `net_worth_error` when unused.
- **Same-key rule (spec part 6).** The "data shown" check is the state, not a flow-local flag (a flag resets when `Resumed` re-emits `today` and `flatMapLatest` resubscribes): a failure keeps the data when the state already holds data for the current key (`state.month == month && !state.isLoading && !state.hasError`). Apply it at every catch that can fire after data: `BudgetViewModel` inner catch (`:62`) and outer `combine(...).catchStorage` (`:68-70`); `OverviewViewModel` inner catch (`:62-65`), the `hasTransactionsOrNull` null path, and the outer catch that calls `showReportError()`. When kept, the ViewModel sends the new effect `LoadFailed` (in `BudgetEffect` / `OverviewEffect`) instead of setting `hasError`. The screen shows `snackbarState.show(load_error, action_retry)` and sends `RetryClicked` when the action is pressed.
- **Retry guard.** `RetryClicked` today acts only `if (state.value.hasError)` (`BudgetViewModel.kt:134`, `OverviewViewModel.kt:139`, `TransactionListViewModel.kt:188`). Change it to act when `hasError` or after a `LoadFailed` (a private `needsRetry` flag set with the effect, cleared on the next emit), so the snackbar action re-subscribes. Transactions (B2) and Tags (B3) apply the same rule; NetWorth and Report apply it too (owner decision after the B1 review): a reload failure with data on screen keeps the data and sends `LoadFailed`, a first-load failure is the error state.
- **Guard tests** (pass on today's code, keep them): `failed load of a new month shows the error state, not the old month` for Budget and Overview.
- **Tests (red first):** `same-month reload failure keeps the data and sends LoadFailed` for Budget and Overview (fake flow emits data, then throws: state keeps rows, `LoadFailed` received via Turbine). `snackbar retry after LoadFailed re-subscribes and shows fresh data` for Budget and Overview (after `LoadFailed`, `RetryClicked` → the fake flow is collected again and its new rows reach the state). Budget also: `categories flow failure after data keeps the rows` (outer catch). `ReportListViewModel` `retry after a load failure shows the data`.

### Task B2: `chore/ds-v3-lists` (Transactions, Search)

**Files:** `ui/transactions/**` (not the sheets, see B5), `ui/search/SearchScreen.kt`, `ui/search/SearchViewModel.kt`, `ui/search/SearchContract.kt`, `ui/search/component/SearchTotalLine.kt`, `ui/navigation/TransactionsEntries.kt`.

- Navigation: Search passes `padding.list`; `SearchScreen.kt:161` drops its own `sm` sum.
- Transactions error → `FinoteErrorState` (intent exists) and the same-key rule of B1 (account filter = key; state-based check and retry guard as in B1; `LoadFailed` effect, snackbar already wired). Search gains `RetryClicked` with the Budget restart.
- **Tests:** `SearchViewModel` `retry after a load failure shows the data` (repository fails once, then returns rows; after `RetryClicked`, state has rows and no error). `TransactionListViewModel` `same-account reload failure keeps the rows and sends LoadFailed` and `snackbar retry after LoadFailed re-subscribes`.
- Remove `transactions_error` from all four `strings.xml` when no caller is left.

### Task B3: `chore/ds-v3-settings` (Settings and its list screens)

**Files:** `ui/settings/SettingsScreen.kt`, `settings/accounts/**`, `settings/categories/**`, `settings/tags/**` (not its sheet), `settings/keywordrules/**`, `settings/inbox/**` (not its sheet), `settings/capture/**`, `settings/logs/**` (not its sheet), `ui/navigation/SettingsEntries.kt`, `ui/navigation/FinoteNavHost.kt` (lines 108-110), the file that declares `keywordRuleEntries`.

- Navigation: every pushed Settings list screen passes `padding.list`. `inboxEntry`, `logsEntry`, `keywordRuleEntries` take `ScaffoldPadding`; `keywordRuleEntries` passes `list` to the rules list and `page` to the rule form (B4 keeps that).
- Error states and retry intents for the screens that swallow a failure today: Accounts (`AccountsSettingsViewModel.kt:45`), Categories (`CategoriesSettingsViewModel.kt:35`), Inbox (`FailedInboxViewModel.kt:53`), Capture (`NotificationCaptureSettingsViewModel.kt:52`), KeywordRules (`KeywordRulesViewModel.kt:30`), Logs (`NotificationLogsViewModel.kt:42`). Tags gets retry plus the same-key rule of B1.
- Exempt, with reason (write it in the doc's states section): CashEntry (`CashEntryViewModel.kt:131` closes on failure), BudgetEdit (`BudgetEditViewModel.kt:52` hides), KeywordRuleEdit (`KeywordRuleEditViewModel.kt:61` closes), Settings (loads only hints).
- **Tests:** for each of Accounts, Categories, Inbox, Capture, KeywordRules, Logs, Tags: `load failure shows the error state` and `retry after a load failure shows the data`. Tags also: `reload failure with data keeps the list and sends LoadFailed`.
- Logs row title and Inbox row title move to `rowTitle` (Appendix).
- Remove `tag_load_failed` when no caller is left.

### Task B4: `chore/ds-v3-forms` (AccountEdit, CategoryEdit, KeywordRuleEdit, BudgetEdit)

**Files:** `settings/accountedit/AccountEditScreen.kt`, `settings/accountedit/component/AccountFormSection.kt`, `settings/accountedit/component/IdentifierSection.kt`, `settings/categoryedit/CategoryEditScreen.kt`, `settings/categoryedit/component/CategoryFormSection.kt`, `settings/categoryedit/component/CategoryIconPicker.kt`, `settings/keywordruleedit/**`, `budgetedit/**`, the sheet host of BudgetEdit.

- AccountEdit and CategoryEdit use `FinoteForm`: groups as children (`xl`), fields `lg` inside `AccountFormSection`/`CategoryFormSection` (they already use `lg`), Save in `footer`, Delete/Archive last. CategoryEdit hides the footer in reorder mode.
- KeywordRuleEdit: keep the `LazyColumn`; fields group `lg`, groups `xl`; pinned Save stays; Delete stays a top-bar icon.
- BudgetEdit: fields `lg` apart (was `md`); sheet `title` = the form title; `footer` = error line (if any) above Save, `null` while `isLoading`; Delete moves from `Secondary` to `Danger`, last in content, `xl` above. Previews and screenshots render through `FinoteBottomSheet`.
- **Test:** `BudgetEditScreen` `footer has no save button while loading` (state `isLoading = true` → no node with the Save text). `form error line sits above save in the footer at font scale 2` (both displayed).

### Task B5: `chore/ds-v3-sheets` (every sheet)

**Files:** `search/component/{Account,Category,Tag,Time}PickerSheet.kt`, `settings/accountedit/component/MergeTargetPickerSheet.kt`, `settings/categoryedit/component/{ParentPicker,DeleteMove}Sheet.kt`, `settings/inbox/component/AdKeywordSheet.kt`, `settings/logs/component/LogDetailSheet.kt`, `settings/tags/component/TagActionsSheet.kt`, `transactions/component/ReconcileSheet.kt`.

- Each sheet passes `title` and deletes its own title `Text` and its `padding(bottom = …)`.
- Actions that end the sheet move to `footer` (Clear, Apply, Save, Done). Row actions that do not end the sheet stay in content.
- ParentPicker and DeleteMove use `PickerRow(subtitle = hidden label)` and delete their own check `Icon`.
- **Test:** `ParentPickerSheet` `hidden parent shows its subtitle and the selected check` (subtitle text displayed, selected node has `selected` semantics).

### Task B6: `chore/ds-v3-setup-cashentry` (Setup, cash entry, close the allowlist)

**Files:** `ui/setup/**`, `ui/cashentry/**` (not `CashKeypad.kt`), `DesignSystemKonsistTest.kt`.

- Setup: title `headlineSmall` → `heading` (accepted visible change), body `bodyLong`, blocks `xl` apart, inside a block `sm`.
- Cash entry pages: titles `heading`, notices `body`, captions `caption`, source block per Appendix.
- Allowlist: remove every entry except `cashentry/component/CashKeypad.kt`.
- Final: `qualityGate`, `reviewer` mode `branch` also checks that the allowlist holds only the keypad.

---

## Appendix: text map (feature file:line today → role)

`titleLarge` → `heading`; `bodyMedium` → `body`; `bodySmall` → `caption` unless listed. Paths under `ui/`.

| Use | Today | Role |
|---|---|---|
| `budget/BudgetScreen.kt:344` marker hint | labelSmall | caption |
| `budget/component/BudgetRow.kt:171` status line | labelLarge | rowSubtitle (keeps its tone color) |
| `budget/component/BudgetSmallPrint.kt:31` | labelSmall | caption |
| `budget/component/BudgetTotalCard.kt:99` status label | labelMedium | caption (keeps its tone color) |
| `budgetedit/component/BudgetForm.kt:110` | labelMedium | fieldLabel |
| `budgetedit/component/ThresholdChips.kt:28` | labelMedium | fieldLabel |
| `cashentry/component/ReimbursementRow.kt:28` | labelLarge | fieldLabel |
| `cashentry/component/SourceNotificationBlock.kt:61` block title | labelMedium | sectionLabel |
| `cashentry/component/SourceNotificationBlock.kt:67` notification title | titleSmall | rowTitle |
| `cashentry/component/SourceNotificationBlock.kt:82` show-more toggle | labelMedium | caption, `scheme.primary` |
| `cashentry/component/CashKeypad.kt:76` | titleMedium | unchanged (allowlisted) |
| `networth/component/NetWorthMonthRow.kt:40` | bodyLarge | rowTitle |
| `overview/component/BucketList.kt:130` share % | labelSmall | caption |
| `overview/component/NetWorthFooter.kt:73` | labelMedium | caption |
| `overview/component/PaceCard.kt:111` legend | labelMedium | caption |
| `overview/component/PaceCard.kt:126` pace trend | titleSmall | body (trend color per Text colors) |
| `search/component/CategoryPickerSheet.kt:79` group label | titleSmall | sectionLabel |
| `settings/accountedit/component/AccountFormSection.kt:119` | labelMedium | fieldLabel |
| `settings/capture/component/AdKeywordList.kt:40` bank name | labelMedium | caption |
| `settings/categoryedit/component/CategoryFormSection.kt:126` | labelMedium | fieldLabel |
| `settings/categoryedit/component/CategoryIconPicker.kt:49` group label | labelSmall | fieldLabel |
| `settings/inbox/component/HiddenSection.kt:54` header | labelMedium | sectionLabel |
| `settings/inbox/component/InboxItemRow.kt:60` bank name | labelLarge | caption |
| `settings/inbox/component/InboxItemRow.kt:72` item title | bodyLarge | rowTitle |
| `settings/keywordruleedit/component/RuleCategoryPicker.kt:34` | labelMedium | fieldLabel |
| `settings/logs/NotificationLogsScreen.kt:142` row title | bodyLarge | rowTitle |
| `settings/logs/component/LogDetailSheet.kt:126` key label | labelMedium | caption |
| `setup/SetupScreen.kt:78` | headlineSmall | heading |
| `setup/SetupScreen.kt:83`, `:95` | bodyLarge | bodyLong |
| `setup/SetupScreen.kt:152` granted line | titleMedium | body, `scheme.primary` |
| `transactions/component/ReconcileSheet.kt:111` | labelMedium | fieldLabel |
| `transactions/component/SearchEntry.kt:53` | bodyLarge | fieldText |

A line number may have moved by the time a branch runs: match by file and text, not by number. A use not in this table and not covered by the three default lines is a finding for the owner.

## Review record (2 rounds, `reviewer`, 2026-12-09)

- Round 1: 12 findings (P1–P12), all fixed: allowlist files without a branch, blocked commit scopes, the same-key rule design, the ViewModel sweep, navigation padding across branches (Report moved to B1), dirty `dev`, Konsist path and comment details, test details, skeleton counts aligned with the spec.
- Round 2: 5 findings (P13–P17), all fixed: the snackbar Retry was a no-op behind the `hasError` guard and the outer catches still wiped data (now a state-based check at every catch, a retry guard change, and three new tests); A0 rewritten for the current working tree; TagActionsSheet kept in B5; spec skeleton text made consistent; Review Focus 4 points to B1–B3.
- Open disputes: none.
