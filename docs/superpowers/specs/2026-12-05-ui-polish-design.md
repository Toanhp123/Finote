# UI polish — design

Date: 2026-12-05. Branch: `fix/ui-polish` (one branch, one review, one squash into `dev`). Inputs: the Gemini audit (`ui_polish_audit.md`, kept outside the repo, its findings copied below), the root-cause audit of 2026-12-05, and the `ui-ux-pro-max` skill checklist (`references/pro-rules.md`).

## 1. Intent

The UI looks stuck together in some places and broken in others. Each new screen added more of it, because the design system has tokens but no rules for using them. The user wants all UI/UX debt cleared in this branch. Leaving some of it for later is the anti-goal.

Root causes, agreed in the brainstorm:

1. **Spacing tokens have no meaning.** `docs/design-system.md` lists `xs`…`xxl` but not which one goes where. Screens pick at random: `spacedBy` uses `xs` 30 times, `sm` 41, `md` 27, `lg` 9. Settings uses 8dp between sections, the same as inside a row, so groups run together.
2. **The container owns the padding.** `FinoteCard` always pads `md`. A row inside it can never reach the card edge, and rows have no vertical padding or separators. Multi-line rows merge into one block of text.
3. **Two kinds of clickable "bar".** A clickable `FinoteCard` (Overview net worth, `TransactionRow`) clips to `shapes.lg`, so its ripple fills the whole card, and it also scales to 0.96. A `FinoteListRow` inside a `FinoteSection` shows a square ripple 12dp inside the card edge, with no scale. The nav bar items, `HiddenSection`, `NotificationLogsScreen` rows, and the `BudgetRow` column have the same square-ripple problem.
4. **Amount styles had no `lineHeight`**, so the dong sign's underline touches the next line. A fix is already in the working tree (`FinoteTypography.kt`).
5. **Nothing checks interaction states.** Screenshot tests are static. No skill or reviewer step checks press feedback, spacing tiers, or motion. The `ui-ux-pro-max` skill exists but no doc tells an agent to use it, so it was forgotten in the audit.

## 2. Goals, non-goals, anti-goals

Goals:
- Every item in sections 4–6 is done in this branch.
- One press feedback for the whole app. One way to draw a list of rows. One spacing table that every screen follows.
- Every agent, the main session included, invokes `ui-ux-pro-max` for any UI work, and the reviewer runs its pre-delivery checklist on a UI branch.
- Debts N-30, N-32, N-33, N-35, N-36 are closed and struck from `docs/roadmap.md` section 6.
- Reference screenshots are regenerated, and every changed PNG has been looked at.

Non-goals:
- No new screen, no new feature, no color or brand change beyond the contrast fixes in section 5.
- No `design-system/MASTER.md` from `ui-ux-pro-max --persist`. `docs/design-system.md` stays the single source of truth.

Anti-goals:
- Two ways to draw the same thing after this branch (for example an old and a new list card side by side).
- New debt lines added to the roadmap for items in this spec.
- A file or function split only to pass a size limit (`CLAUDE.md`).

## 3. Approaches

1. **Foundations first, then migrate every screen (picked).** Fix the shared components and rules, then move each screen onto them, then the remaining audit items, then tests. Root causes get fixed once; each step can be reviewed alone. Cost: reference PNGs change in bulk mid-branch.
2. Screen by screen. Visible sooner, but the same fix is repeated per screen. It does not fix the cause.
3. New components beside the old ones, old ones deprecated later. Leaves two ways to draw a row, which is root cause 3. Rejected.

## 4. Decisions taken in the brainstorm (the look)

**D1 — Press feedback: Material ripple, edge to edge, no scale.** Every clickable surface shows the standard ripple, clipped to its own shape. Remove `pressedScale` from `FinoteCard` and `FinoteButton` (and the `pressedScale` token if nothing else uses it). Press state never changes layout bounds or size (`ui-ux-pro-max` "Stable Interaction States").

**D2 — Rows in a card are full-bleed with an inset divider.** A row inside a list card fills the card's width, so its ripple reaches the card edge and is clipped by the card's rounded corners. Each row pads itself 12dp (`md`) on all sides. Between rows sits a 1dp divider, inset at the start to line up with the title text (after the leading icon and its gap) and inset 12dp at the end. No divider before the first row or after the last.

**D3 — Spacing tiers.** This table goes into `docs/design-system.md` and binds every screen:

| Tier | Token | Use |
|---|---|---|
| Inside one text block | `xs` 4 | title ↔ subtitle, amount ↔ fee line, amount ↔ share % |
| Inside one row or card | `sm` 8 / `md` 12 | elements stacked in a card (8), icon ↔ text (12), row padding (12), card padding (12) |
| Between separate cards in a list | `md` 12 | transactions, budgets, inbox items |
| Between sections | `xl` 24 | Settings groups, Overview blocks |
| Screen side margin | `lg` 16 | every screen |
| Section heading ↔ its card | `sm` 8 | `FinoteSection` |

## 5. Work items

Grouped in the order of approach 1. File paths are under `app/src/main/java/io/github/toanhp123/finote/ui/` unless written otherwise.

### 5.1 Docs and skill wiring
- `CLAUDE.md` Skills table: a row "Any change to how the UI looks, moves, or responds to touch (layout, spacing, color, typography, motion, press state)" → `ui-ux-pro-max:ui-ux-pro-max`, then its pre-delivery checklist in `references/pro-rules.md` before saying done.
- `.claude/agents/coder.md`: for a task that touches `ui/`, invoke `ui-ux-pro-max:ui-ux-pro-max` after `ponytail:ponytail`.
- `.claude/agents/reviewer.md`: when the branch touches `ui/`, invoke `ui-ux-pro-max:ui-ux-pro-max` and check the diff against its pre-delivery checklist and against the D1–D3 rules.
- `docs/design-system.md`: add the D3 table, the D1 press rule, the D2 list rule, and a line pointing to `ui-ux-pro-max` for checks the doc does not cover. Remove `.pressedScale (0.96)` from the Tokens table. Update the component table: `FinoteCard` (`contentPadding`), `FinoteSection`, `FinoteListRow` (indent), `FinoteTextField` (`visualTransformation`), add `PickerRow`, the divider, and the C1 padding helper.
- `docs/architecture.md` "Rules only `reviewer` can check": add D1–D3.

### 5.2 Tokens and typography
- Keep the `lineHeight` fix in `common/theme/FinoteTypography.kt` (32/40, 20/28, 14/20, centered, no trim).
- `common/theme/FinoteSizes.kt` `titleMinWidth`: make the threshold scale with font scale, so a long title moves trailing content down instead of breaking mid-word at 200% (N-32: `Transfe/r`, `Shoppin/g`, `Vietcom/bank`). How it scales is the builder's call; the test is the 200% screenshots of Overview, TransactionList, AccountsSettings, AccountsReorder.
- `common/theme/FinoteMotion.kt`: delete `pressedScale` (only `FinoteCard` and `FinoteButton` use it).

### 5.3 Shared components (D1, D2)
- `common/component/display/FinoteCard.kt`: add `contentPadding` (default `md`, so other callers keep their look). Remove the scale animation. Ripple stays clipped by the card shape.
- `common/component/display/FinoteListRow.kt`: own padding `md`, applied after `clickable` so the ripple and touch area reach the edge; an indent parameter (also applied inside, after `clickable`) for nested rows, replacing the caller-side `Modifier.padding(start = …)` in `common/component/finance/CategoryList.kt`, `settings/categories/component/CategoryChildRow.kt`, and `settings/accounts/AccountsSettingsScreen.kt` (`AccountRow`). Subtitle wraps instead of `maxLines = 1` + ellipsis.
- New divider component in `common/component/display/` drawn per D2 and C2. Needs `@FinotePreviews` and a screenshot test in `DisplayScreenshots.kt`.
- Dividers come from one shared list helper that iterates over the items and draws a divider between them (C8). `FinoteSection` does not inspect its children: callers today wrap rows in a `Column` (`BucketList`, `MerchantList`, `TagsSettingsScreen`, `KeywordRulesScreen`, `NotificationCaptureSettingsScreen`), so a section would see one child.
- `FinoteSection`: its card uses zero content padding (C1).
- The C1 padding helper for non-row content in a list card lives in a role subpackage of `ui/common/component/`; if it is a public `@Composable` it needs `@FinotePreviews` (`DesignSystemKonsistTest`).
- `common/component/control/FinoteButton.kt`: remove the scale. Loading state: the progress indicator must not show as a tiny "comma" arc on its first frame. Do not change the `Ghost` style's padding (it is used by `FinoteDialog` and `AccountRow`'s `SuggestionStrip`).
- Clip the ripple to the visible shape (D1):
  - Plain clip before click: `budget/component/BudgetRow.kt` (the whole row is the target, not one column), `common/component/control/ColorPicker.kt` (round swatch inside a square 48dp box: ripple must be round).
  - Touch area larger than the visible pill: `common/component/layout/FinoteNavBar.kt` item and `common/component/control/FinoteChip.kt`. Keep the 48dp target on the outer box and draw the indication on the pill through a shared `MutableInteractionSource`.
  - Rows in a `LazyColumn` with horizontal `contentPadding`: `settings/logs/NotificationLogsScreen.kt` rows and both `HiddenSection.kt` (`settings/inbox/component/`, `settings/categories/component/`). Move the side margin inside the row (after `clickable`) or put the rows in a list card.
  - Already correct, no change: `cashentry/component/Selectors.kt`, `cashentry/component/CashKeypad.kt`, `settings/categories/component/CategoryParentRow.kt`.
- Expand and collapse animate with `AnimatedVisibility` (or `animateContentSize`) using `FinoteTheme.motion` tokens: BucketList "view all", archived/hidden sections, `SourceNotificationBlock`, account groups.

### 5.4 Migrate every screen (D3)
- Every screen follows the D3 table. Known changes: section gaps to `xl` in `SettingsScreen` and the settings sub-screens, `OverviewScreen` (`lg` → `xl`); gaps between separate cards to `md` in `settings/accounts/component/ReorderList.kt`, `common/component/finance/CategoryReorderList.kt`, `settings/inbox/FailedInboxScreen.kt` (`sm` → `md`). The builder sweeps every `spacedBy` against D3.
- List cards that become full-bleed rows with D2 dividers (C1): `SettingsScreen`, `TagsSettingsScreen`, `KeywordRulesScreen`, `AccountsSettingsScreen`, `CategoriesSettingsScreen`, `NotificationCaptureSettingsScreen`, Overview `BucketList` and `MerchantList`, `settings/accounts/component/ArchivedSection.kt`, `settings/accountedit/component/AccountFormSection.kt` (switch rows), `AccountEditScreen`, `CategoryEditScreen`, and every sheet, dialog, and picker that lists rows. Mixed cards (for example `AccountRow` with its `SuggestionStrip`) use the C1 helper for the non-row part.
- `overview/component/BucketList.kt` `BucketRow`: `spacedBy(xs)` in the trailing column; the `ShareBar` gets `md` side padding and sits inside the row's click area, above the divider.
- `common/component/finance/TransactionRow.kt` `RowAmount`: `spacedBy(xs)` between amount and fee; fee line in a lighter style than the amount (`labelSmall`/`bodySmall`, muted); fee label and amount merged into one TalkBack node (N-33).
- `common/component/finance/BalanceHeroCard.kt`: gap between the large amount and the chips per D3 (`sm`).
- `budget/component/BudgetRow.kt` `BudgetFigures`: gap above the progress bar; a `·` between "Left …" and "… /day".
- `networth/component/NetWorthMonthRow.kt`: `spacedBy` between the total and the change line; total and change line share one alignment when the `FlowRow` wraps.
- `settings/inbox/component/InboxItemRow.kt`: `spacedBy` in the card and the `FlowRow`; the Dismiss ghost button's text lines up with the title's start edge without shrinking its 48dp target and without changing the `Ghost` style (an offset or a layout choice in this row).

### 5.5 Insets, keyboard, scrolling
- `AndroidManifest.xml`: `android:windowSoftInputMode="adjustResize"` on `MainActivity` and `CashEntryActivity`.
- `common/component/overlay/FinoteBottomSheet.kt` `SheetSurface`: `imePadding()` before the inner `verticalScroll`, without doubling with the outer `navigationBarsPadding()` (follow the `edge-to-edge` skill). Check on a real device that the sheet's own window receives IME insets. Affects cash entry NOTE/FEE pages, `RuleOfferPage`, `BudgetForm`, `AdKeywordSheet`.
- Scaffold padding becomes the scroll container's bottom padding, so content scrolls under the bar: under the floating `FinoteNavBar` for `SettingsScreen` (moves to `LazyColumn`, `contentPadding`), under the system navigation bar for pushed screens (`bottomBar == null`). Pushed screens on `LazyColumn` (`ReportListScreen`, `NetWorthScreen`, `FailedInboxScreen`, `NotificationLogsScreen`) take `contentPadding`. Pushed screens on `Column(verticalScroll)` (`AccountsSettingsScreen`, `CategoriesSettingsScreen`, `TagsSettingsScreen`, `KeywordRulesScreen`, `NotificationCaptureSettingsScreen`) add the bottom inset as padding inside the scrolled column; moving them to `LazyColumn` is the builder's call, and the reorder modes of the first two must keep working.
- `settings/keywordruleedit/KeywordRuleEditScreen.kt`: the form and the category list become one `LazyColumn` (fields, picker header, segmented control, then the category items). `CategoryList` is a `LazyColumn` and cannot sit inside `verticalScroll`. Save is pinned per C9.
- `cashentry/component/TagsPage.kt`: bottom `contentPadding` so the list does not touch "+ Add tag".
- Cash entry from log at 200% font on a 640dp screen: Save is pinned per C9.

### 5.6 Controls and contrast
- `common/component/control/FinoteSegmented.kt`: keep `height(IntrinsicSize.Min)` (it makes every segment as tall as the tallest, which `fillMaxHeight` and the pill's `matchParentSize` rely on). Remove `maxLines = 1` and the `TextAutoSize.StepBased` half-size shrink so labels wrap to two lines instead. Check the 200% preview of `AccountFormSection`, which passes four options (the doc says 2–3; update the doc to match).
- `common/component/layout/FinoteTopBar.kt`: a long title wraps to two lines at 200% instead of an ellipsis.
- `common/theme/color/FinoteColors.kt` per C6.

### 5.7 Inputs and accessibility
- Thousands separators while typing an amount in `budgetedit/component/BudgetForm.kt`, `settings/accountedit/component/AccountFormSection.kt`, and the cash entry FEE page, per C5. `FinoteTextField` gains a `visualTransformation` parameter.
- N-30: one shared drag handle / move action for `settings/accounts/component/ReorderList.kt` and `common/component/finance/CategoryReorderList.kt`; icon descriptions in `settings/categoryedit/component/CategoryIconPicker.kt` are unique (not "Icon n" repeated per group); `.selectableGroup()` on the `FlowRow` in `CategoryIconPicker`, `common/component/control/ColorPicker.kt`, and `AccountFormSection`'s `IconPicker`.
- N-35 per C3.

### 5.8 Tests and references
- New `CategoriesSettingsScreenshots.kt` and `CategoryEditScreenshots.kt` in `app/src/screenshotTest/kotlin/…`.
- `SettingsScreenshots.kt` uses `@TallScreenPreviews` (N-36).
- In `DisplayScreenshots.kt`: the divider, and a clickable card next to a list card.
- C4 previews: 200% font plus a 640dp-tall frame for `CashEntryScreenshots` (from log), `KeywordRuleEditScreenshots`, `BudgetEditScreenshots`, `AccountEditScreenshots` (they use 1000–1300dp frames today).
- Unit tests for new logic: the amount `VisualTransformation` (grouping per locale, cursor mapping), the retry path in the three ViewModels.
- Regenerate references with `updateDebugScreenshotTestDefaultTestSuite`, open every changed PNG (light, dark, 200%), then `qualityGate`.

## 6. Constraints

- Tokens only, shared components only (`docs/design-system.md` rules 1–5). New tokens go in `ui/common/theme/`.
- Money stays `Long`. No bank content, balances, or account numbers in Logcat.
- One branch, `fix/ui-polish`. Commits as the user approves them during execution, per `CLAUDE.md` and `docs/git-workflow.md`; no AI attribution.
- `ui-ux-pro-max` search output is advice. Repo rules win when they conflict.

## 7. Calls settled after the builder check and the Gemini review

Made by the assistant, not by the user. Each can be changed at review.

- **C1 — Full-bleed scope.** The rule is D1, not a screen list: every `FinoteListRow` with `onClick` (or `toggleable`, `selectable`) reaches the edge of the surface that holds it, in every caller (sections, sheets, dialogs, pickers, `FinoteSwitchRow`, `PickerRow`). A `FinoteSection` card has zero content padding. Non-row content in the same card (text, a field, a button) gets `md` padding from one shared helper, so a mixed card still has one look. A sheet or dialog that pads its content lets its rows break out of that padding, or drops the padding for the row list.
- **C2 — Divider inset.** One value per list, not per row: start = row padding + standard leading size (`sizes.avatar`) + icon gap when the rows have a leading slot, else row padding; end = `md`. Rows in one list share a leading size.
- **C3 — N-35 retry.** A retry button in the error state of Overview, Budget, and Net worth. Retry rebuilds the whole observation chain from its cold sources (for example a retry trigger that `flatMapLatest` restarts on), not a re-collect of the existing flows. In `OverviewViewModel` the `hasTransactionsOrNull` `shareIn(Eagerly)` caches `null` forever after a failure, and `netWorth` runs in its own `launch`; both must restart on retry. Month errors inside `flatMapLatest` already recover by changing month and stay as they are. Where the shared code lives (`BaseViewModel` or a helper) is the builder's call.
- **C4 — 200% checks.** Each acceptance check in 5.2, 5.5, and 5.6 needs a screenshot at font scale 2, and for Save a short (640dp) screen. Add the previews that are missing; they are part of 5.8.
- **C5 — Amount input.** A `VisualTransformation` on `FinoteTextField` that groups digits with the app locale's grouping separator, built in `ui/common/format/`. The field's value stays digits only and the cursor maps through the transformation. No rewriting of the text while typing.
- **C6 — Contrast target.** WCAG 1.4.11 (3:1, non-text UI) applies to what draws the boundary, not to the fill. `glass.stroke`, composited over its fill, reaches 3:1 against `card` in light and dark. `glass.fill`/`solidFill` use a surface tone different from `card` (for example `surfaceContainer`/`surfaceContainerHigh`). The badge dot (`scheme.error`) reaches 3:1 on every background it sits on: `scheme.primary` (selected tab), `glass.solidFill` (unselected tab), `colors.card` (Settings inbox row). `ContrastTest` asserts every pair, light and dark.
- **C7 — `HiddenSection`.** Both files, `settings/inbox/component/` and `settings/categories/component/`.
- **C8 — Divider placement.** A shared list helper draws the dividers between items; callers pass a list, so no screen can forget one and wrapper `Column`s do not hide rows.
- **C9 — Pinned Save.** In a form sheet or form screen whose content can outgrow the screen (cash entry from log, `KeywordRuleEditScreen`), Save sits outside the scrolled area at the bottom and stays visible; the content above it scrolls.

## 8. Left to the builder

- Names and signatures of the divider component, the list helper, the C1 padding helper, and `FinoteCard`'s padding parameter.
- How `titleMinWidth` scales with font size.
- Whether the five `Column(verticalScroll)` settings screens move to `LazyColumn`.
- Where the shared retry code lives.
- Task order inside each group of section 5, and how to split commits.
