# Top Bar Morph Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** One title in `FinoteLargeTopBar` that slides up and shrinks continuously with scroll, and a hairline divider under every top bar once the body has scrolled.

**Architecture:** `FinoteLargeTopBar` becomes one custom `Layout` (actions row + one title `Text`) driven by `FinoteTitleCollapse.fraction`. Both bars take `isDividerShown: Boolean`, drawn in `drawWithContent` with an animated alpha. Each screen passes its body's `canScrollBackward`.

**Tech Stack:** Kotlin, Jetpack Compose, Robolectric + compose-ui-test (`createComposeRule`), Konsist.

**Spec:** `docs/superpowers/specs/2026-12-11-top-bar-morph-design.md` (read it; the "why" for every rule below is there).

**Worktree:** `D:\dev\Finote-topbar`, branch `feature/top-bar-morph`. Never touch `D:\dev\Finote` (another session's staged work).

## Global Constraints

- No snapping: releasing mid-scroll leaves `collapse.offsetPx` unchanged. `FinoteTitleCollapse` logic (`connection`, cap, `Saver`) is not changed.
- Tokens only: `FinoteTheme.colors.hairline`, `FinoteTheme.sizes.border`, `FinoteTheme.motion.standard`, `typography.largeTitle`, `typography.material.titleLarge`, `spacing.xs/md/lg`, `sizes.touchTarget`. No new token unless none fits (then add to the theme and say so in the report).
- Exactly one `heading()` node in a bar at every fraction.
- Divider takes no layout space.
- Konsist rules in `docs/design-system.md` (table ~L125) keep passing; rule 8 (who may call `FinoteLargeTopBar(`) unchanged.
- No screenshot tasks and no PNG review per task; branch end does it.
- Commit subjects: `type(scope): lowercase imperative`, scope `ui` or none. No AI attribution.

## Review Focus

1. Large font (scale 2) with an action present: collapsed title inside the row, not over the action. Pinned in Task 2.
2. Budget's action appearing/disappearing while partly collapsed: no stale-width frame (title measured in the same layout pass). Pinned in Task 2 (toggle-actions test).
3. Body switching loading → content → empty: divider false outside content. Pinned in Tasks 4–6 by passing `false` for non-content bodies; checked by the branch reviewer.
4. Save/restore mid-collapse: title position restored from `offsetPx`. Existing `collapse survives save and restore` test kept green in Task 2.
5. Long localized titles (`ja`, `zh-rCN`, `vi`) at scale 2: shown in full. Pinned in Task 2.

---

### Task 1: Divider on `FinoteTopBar`

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteTopBar.kt`
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/TopBarDivider.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteTopBarTest.kt` (create)

**Interfaces:**
- Produces: `internal val TopBarDividerShown = SemanticsPropertyKey<Boolean>("TopBarDividerShown")` and `@Composable internal fun Modifier.topBarDivider(isShown: Boolean): Modifier` in `TopBarDivider.kt`. The modifier animates alpha 0↔1 with `animateFloatAsState(…, FinoteTheme.motion.standard)`, draws a full-width `sizes.border` line in `colors.hairline` at the bottom edge inside `drawWithContent`, and sets `semantics { this[TopBarDividerShown] = isShown }`.
- Produces: `FinoteTopBar(title, modifier, titleModifier, onBack, titleMaxLines, isDividerShown: Boolean = false, actions)`; applies `topBarDivider(isDividerShown)` to its root modifier before `.padding(horizontal = xs)`, so the line is full width.

- [ ] **Step 1: Write failing tests** in `FinoteTopBarTest` (Robolectric, same `@Config`/`@GraphicsMode` as `FinoteLargeTopBarTest`):
  - `divider flag follows isDividerShown`: render with a `mutableStateOf(false)`; assert node matching `SemanticsMatcher.expectValue(TopBarDividerShown, false)` exists; flip to true; assert `expectValue(TopBarDividerShown, true)`.
  - `divider takes no height`: put `Modifier.testTag("bar")` on the bar and compare its height with `isDividerShown = false` and `true`; assert equal.
- [ ] **Step 2: Run** `testDebugUnitTest --tests "*FinoteTopBarTest"` via `gradle-run`. Expected: FAIL (unresolved `TopBarDividerShown` / `isDividerShown`).
- [ ] **Step 3: Implement** `TopBarDivider.kt` and the `isDividerShown` parameter as in Interfaces. Add a `@FinotePreviews` preview with `isDividerShown = true` (rule 4 only applies to public composables; the modifier is internal, so the preview goes in `FinoteTopBar.kt`).
- [ ] **Step 4: Run** `--tests "*FinoteTopBarTest" --tests "*KonsistTest"`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): add scroll divider to top bar`.

### Task 2: One morphing title in `FinoteLargeTopBar`

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteLargeTopBar.kt` (only the `FinoteLargeTopBar` composable and its preview; `TrackBodyScroll`, `NoBodyScroll`, `overflowPx` stay)
- Modify: `FinoteTopBar.kt`: remove `titleModifier` and `titleMaxLines` if no caller remains (grep `titleModifier`, `titleMaxLines` under `app/src`).
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteLargeTopBarTest.kt`

**Interfaces:**
- Consumes: `Modifier.topBarDivider(isShown)` from Task 1; `fitAutoSize(style)` from `ui/common/component/display/LabelFit.kt`.
- Produces: `FinoteLargeTopBar(title: String, collapse: FinoteTitleCollapse, modifier: Modifier = Modifier, isDividerShown: Boolean = false, actions: @Composable RowScope.() -> Unit = {})`.

Layout rules (from the spec; the code shape is the implementer's):
- Put the `MeasurePolicy` in a private non-composable function so the composable stays under the 80-line Konsist limit (P6).
- One custom `Layout` with two children: the actions `Row` (no title, no heading), and the title `Text(title, style = largeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = fitAutoSize(largeTitle), modifier = Modifier.semantics { heading() })`.
- Measure the actions first. Row height `rowH = max(touchTarget, titleLarge line height in px)`. Title slot width `slotW = barWidth − 2·(xs + md) − actionsWidth`. Measure the title once with `maxWidth = slotW`, content-sized.
- `collapse.maxOffsetPx = titleBlockH`, where `titleBlockH = titleHeight + spacing.sm` (the bottom padding the old block had). Bar height `= rowH + titleBlockH − collapse.offsetPx` (rounded, ≥ rowH).
- `f = collapse.fraction`. `sEnd = min(1, titleLarge.fontSize / fontSizeUsed, rowH / titleHeight)`; `fontSizeUsed` from `onTextLayout { it.layoutInput.style.fontSize }`, stored in a plain remembered holder (not `mutableStateOf`) written during measure and read in placement, so the same pass uses it (P7). `s = lerp(1, sEnd, f)`.
- Title x = `xs + md` (fixed, start side; mirror for RTL). Title y = `lerp(rowH, (rowH − titleHeight·sEnd) / 2, f)` placed with `placeRelativeWithLayer { scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f or 1f for RTL, 0f) }` so the heading's semantic bounds include the scale (P2). Not clipped.
- Root modifier gets `topBarDivider(isDividerShown)`.

- [ ] **Step 1: Rewrite tests.** Delete `large title wraps at font scale 2` and `small title of the large bar is one line at large font`. Keep the others. Add:
  - `exactly one heading at any collapse`: keep, and add an assertion at a mid offset (`collapse.connection.onPreScroll(Offset(0f, -maxOffsetPx / 2), UserInput)`): one heading, one node with text `"Transactions"` (`onAllNodesWithText(...).assertCountEquals(1)`).
  - `bar height shrinks by exactly the offset`: tag the bar; at offsets 0, max/2, max assert `height(0) − height(o) == o` (±1 px).
  - `title never overlaps the action`: with a `FinoteIconButton` action tagged `"action"`, at f = 0, 0.5, 1 and font scale 1 and 2, assert the heading's `getBoundsInRoot()` ends at or before the action's left. Also assert the heading's height at f = 1 is smaller than at f = 0 (proves the bounds are scaled).
  - `collapsed title stays inside the row at font scale 2`: at f = 1, the heading's bottom ≤ bar bottom and its top ≥ bar top, ±1 px (P15).
  - `release mid way does not snap`: set offset to max/2, `rule.mainClock.advanceTimeBy(1_000)`, assert `offsetPx` unchanged.
  - `every large title shows in full at font scale 2`: for each of the 4 large titles (`R.string.tab_overview`, `tab_transactions`, `tab_budget`, `tab_settings`) in each locale `values/` (vi), `en`, `ja`, `zh-rCN` (resolve strings via `context.createConfigurationContext`): call `setContent` once at scale 2 with a search action, read the slot width from the measured bar (bar width − 2·(xs+md) − action width), then for each title assert with a `TextMeasurer` from `rememberTextMeasurer()` created inside the same `CompositionLocalProvider(LocalDensity … fontScale = 2f)` block (P13) that the title in `largeTitle` at `fitFloor(largeTitle.fontSize, 2f)` size, `maxLines = 1`, laid out at that width, has `!hasVisualOverflow`. Do not assert on `GetTextLayoutResult`: with `autoSize` it reports the largest size tried (`TextLayoutAsserts.kt:13`) (P1).
  - `toggling the action keeps one layout pass`: render with `var hasAction by mutableStateOf(false)` at f = 0.5; set `rule.mainClock.autoAdvance = false`, flip to true, `advanceTimeByFrame()` once, assert the heading's right edge ≤ the action's left edge (P3). (Guards Review Focus 2.)
  - `divider flag follows isDividerShown`: same check as Task 1 on the large bar.
- [ ] **Step 2: Run** `testDebugUnitTest --tests "*FinoteLargeTopBarTest"`. Expected: new tests FAIL, except `release mid way does not snap`, which is a guard and passes already.
- [ ] **Step 3: Implement** per the layout rules. Remove the `isCollapsed`/`HALF` logic and the `clipToBounds`. Keep the preview; add one at a mid collapse if cheap.
- [ ] **Step 4: Run** `testDebugUnitTest --tests "*FinoteLargeTopBarTest" --tests "*FinoteTitleCollapseTest" --tests "*FinoteTopBarTest" --tests "*KonsistTest"`. Expected: PASS (composables ≤ 80 lines, `ResponsibilityKonsistTest.kt:73`).
- [ ] **Step 5: Commit** `feat(ui): morph the large title with scroll`.

### Task 3: `FinoteForm` exposes its scroll state

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteForm.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteFormTest.kt`

**Interfaces:**
- Produces: `FinoteForm(contentPadding, modifier, scrollState: ScrollState = rememberScrollState(), footer, content)`; the internal `verticalScroll` uses `scrollState`.

- [ ] **Step 1: Failing test** `uses the passed scroll state`: pass a hoisted `rememberScrollState()`, fill with 40 `Text`s, swipe up, assert `state.value > 0`.
- [ ] **Step 2: Run** `--tests "*FinoteFormTest"`. Expected: FAIL (no parameter).
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run.** Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): let forms share their scroll state`.

### Task 4: Divider on the four large-bar screens

**Files:** `ui/overview/OverviewScreen.kt`, `ui/transactions/TransactionListScreen.kt`, `ui/budget/BudgetScreen.kt`, `ui/settings/SettingsScreen.kt`.

**Interfaces:** Consumes `FinoteLargeTopBar(…, isDividerShown)` from Task 2.

- [ ] **Step 1:** Hoist each content `LazyListState` (Overview `:173`, Transactions `:182`, Budget `:195`) to the composable that builds the bar (Settings already has it at `:81`). Pass `isDividerShown = listState.canScrollBackward`. Loading, empty and retry are items inside the same `LazyColumn` on Transactions and Budget, so nothing else is needed there. Overview: `false` in the `hasTransactions == null` branch, otherwise `listState.canScrollBackward` (P4). `TrackBodyScroll(collapse, listState)` keeps receiving the same state.
- [ ] **Step 2:** In `TransactionListScreenTest`, add `divider shows after scrolling`: enough rows to scroll, assert `TopBarDividerShown` false, swipe up, assert true.
- [ ] **Step 3: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): show the divider on large title screens`.

### Task 5: Divider on detail and form screens

**Files:** `ui/networth/NetWorthScreen.kt`, `ui/report/ReportListScreen.kt`, `ui/search/SearchScreen.kt`, `ui/settings/accountedit/AccountEditScreen.kt`, `ui/settings/categoryedit/CategoryEditScreen.kt`, `ui/settings/keywordruleedit/KeywordRuleEditScreen.kt`.

**Interfaces:** Consumes `FinoteTopBar(…, isDividerShown)` (Task 1), `FinoteForm(…, scrollState)` (Task 3).

- [ ] **Step 1:** CategoryEdit's `isReordering` body (`CategoryReorderList`) passes `false`. In each screen, hoist the content body's `LazyListState`/`ScrollState` (create one with `rememberLazyListState()`/`rememberScrollState()` and pass it as `state =` where the body uses an implicit one) up to where `FinoteTopBar` is built; pass `isDividerShown = state.canScrollBackward` for the content body, `false` otherwise. Forms pass the state into `FinoteForm(scrollState = …)`; the skeleton form gets its own unshared state.
- [ ] **Step 2: Run** `testDebugUnitTest`. Expected: PASS (existing screen tests unchanged).
- [ ] **Step 3: Commit** `feat(ui): show the divider on detail and form screens`.

### Task 6: Divider on settings list screens

**Files:** `ui/settings/accounts/AccountsSettingsScreen.kt`, `ui/settings/capture/NotificationCaptureSettingsScreen.kt`, `ui/settings/categories/CategoriesSettingsScreen.kt` (pass through `CategoriesTopBar`), `ui/settings/inbox/FailedInboxScreen.kt`, `ui/settings/keywordrules/KeywordRulesScreen.kt`, `ui/settings/logs/NotificationLogsScreen.kt`, `ui/settings/tags/TagsSettingsScreen.kt`.

- [ ] **Step 1:** Same hoisting rule as Task 5. Accounts and Categories have two `FinoteTopBar` calls each (normal and reorder mode): the normal-mode bar gets its body's state; the reorder-mode bar passes `false` (`ReorderList.kt:42` and `CategoryReorderList.kt:40` keep their own state, not changed) (P5).
- [ ] **Step 2: Test** in `TagsSettingsScreenTest`: `divider shows after scrolling` with enough tags to scroll (false before swipe, true after).
- [ ] **Step 3: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(ui): show the divider on settings list screens`.

### Task 7: Docs

**Files:** `docs/design-system.md` (rows for `FinoteTopBar` ~L60, `FinoteLargeTopBar` ~L61, `FinoteForm`).

- [ ] **Step 1:** Update the signatures (`isDividerShown`, `scrollState`; removed `titleModifier`/`titleMaxLines` if Task 2 removed them) and one line each: large title morphs as one text, no snap; divider shows when the body has scrolled.
- [ ] **Step 2: Commit** `docs: describe the top bar divider and morph`.

### Branch end (orchestrator, not a coder task)

- Screenshot update (`updateDebugScreenshotTestDefaultTestSuite`), open changed PNGs once, branch `reviewer` (including the PNGs), `qualityGate`, then ask the user before the squash into `dev`.
