# Top bar: one morphing title and a scroll divider

Branch `feature/top-bar-morph`. Date 2026-12-11.

## Intent

The large title bar (`FinoteLargeTopBar`) draws two titles today. When you scroll, the large one fades and shrinks its height while the small one fades in. The user sees one title vanish and another appear. They want one title that slides up and shrinks into the top row as you scroll, and grows back as you scroll down. They also want a thin divider under every top bar once content has scrolled under it, as other apps do.

## Goals

- G1. One title text in `FinoteLargeTopBar`. Its size, position and the bar height follow `collapse.fraction` continuously: `largeTitle` below the row at 0, `material.titleLarge` size inside the row at 1.
- G2. The title stops where the finger leaves it. No snapping, no settle animation. (The user chose this: a short page such as Budget lets the title collapse only part way, and a snap would jump.)
- G3. A 1-border-wide `colors.hairline` divider at the bottom of every top bar, shown only when the body has scrolled away from its top. Applies to the 4 large-bar screens and the 13 `FinoteTopBar` screens.

## Non-goals

- No change to how far the title collapses: `FinoteTitleCollapse` keeps its cap from `bodyOverflowPx`. The `connection`, `Saver` and cap logic stay as they are.
- No Material3 top app bar or scroll behavior (rule 1 forbids M3 in features, and M3 crossfades two titles too).
- No divider on sheets, dialogs or the cash-entry sheet headers.
- No new motion, color or size tokens unless the builder finds no existing one fits; then add one to the theme and say so.

## Anti-goals

- A title that flickers, jumps, or shows two copies at any fraction.
- A screen reader that reads the title twice, or never.
- The title overlapping the action buttons at any fraction.

## Approaches

Title:
- **A (picked).** Rewrite `FinoteLargeTopBar` with one `Text` drawn in `largeTitle`, scaled and moved by `graphicsLayer` from `fraction`. Keeps `FinoteTitleCollapse` as is.
- B. Material3 `LargeTopAppBar`. Rejected: it crossfades two titles and has no cap by body overflow.
- C. Keep two titles, scale them toward each other. Rejected: still shows two ghosted copies.

Release behavior: stop in place (picked) vs snap to nearest end (rejected: on a page that barely overflows a full snap leaves a gap above the nav bar and the list jumps to its top) vs snap within the cap (rejected by the user as more code for little gain).

Divider:
- **A (picked).** An explicit `isDividerShown: Boolean` on both bars. Each screen passes `canScrollBackward` from its own `LazyListState` or `ScrollState`. Correct for flings, programmatic scroll and restored positions.
- B. `FinoteScaffold` guesses from nested-scroll deltas. Rejected: drifts after flings and restores.

## Design

### Title morph (`FinoteLargeTopBar`)

- Structure: a `Column` holding (1) a private `Row` with the actions only, no title and no heading node, `heightIn(min = max(touchTarget, titleLarge line height))` so a large font keeps room for the collapsed title (review F2, F3); (2) a block whose height is `largeTitleHeight * (1 - fraction)`, as the existing `layout {}` block does with `offsetPx`. Total bar height shrinks by exactly `offsetPx`, which the collapse connection assumes. `collapse.maxOffsetPx` is still set from the measured large title block height.
- The title is one `Text(title, style = largeTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = fitAutoSize(largeTitle))`, sized to its content (not `fillMaxWidth`), drawn over both parts. It is **not** clipped: with linear interpolation its bottom stays inside the bar at every fraction. Remove the `clipToBounds` on the old large title (F3).
- Width: the text is measured once, at a fixed width: the row's title slot (bar width minus `spacing.xs + spacing.md` on both sides and the actions' width, so the gap before the actions matches today's `FinoteTopBar`). The scale never exceeds 1, so the drawn title never reaches the actions at any fraction, and the ellipsis or auto-size result does not change while scrolling (F4). The bar is one custom `Layout` that measures the actions row first, then the title at the slot width, in the same pass, so no frame uses a stale width (Budget's action comes and goes) (review N6). My call: the large title at fraction 0 also stops before the actions; it already looks that way next to a search icon.
- Large font: `fitAutoSize` shrinks a long one-word title instead of cutting it; a multi-word title that still does not fit ellipsizes. This replaces today's wrapping at font scale 2. The test `large title wraps at font scale 2` (`FinoteLargeTopBarTest.kt:83`) is rewritten to assert every current large title is shown in full, not ellipsized, in all four locales at scale 2 (F1, N4).
- At fraction `f`:
  - scale `s = lerp(1, sEnd, f)` with `sEnd = min(1, titleLarge.fontSize / fontSizeUsed, rowHeight / titleHeight)`, where `fontSizeUsed` is the size auto-size picked (from `onTextLayout`) and `titleHeight` the measured title height. The height term matters because auto-size shrinks the font but keeps `largeTitle`'s fixed 36sp line height, so at font scale 2 the collapsed title could be taller than the row (N1). Origin at the text's start-top (mirrored in RTL; untested, all locales are LTR).
  - x is fixed: `spacing.lg` equals the row's `spacing.xs + spacing.md` (16dp). No x interpolation (F8).
  - y moves linearly from the large title's place under the row to the row's vertical center for the scaled text.
- Semantics: the title is the only `heading` in the bar at every fraction. The old `isCollapsed` semantics switch goes away.
- `FinoteTopBar.titleModifier` and `titleMaxLines` exist only for the old large bar. Remove them if nothing else uses them.

### Divider

- Both bars get `isDividerShown: Boolean = false`. The user chose an explicit parameter from each screen's own scroll state for every bar, so the large bar uses the parameter too, not a field on `FinoteTitleCollapse` (F7; a field would also carry the "last writer wins" limit noted at `FinoteLargeTopBar.kt:42`).
- Drawn in `drawWithContent` at the bottom edge of the whole bar (under the large title block on a large bar, never between row and block), full width, `sizes.border` thick, `colors.hairline`. It takes no layout space, so scrolling never moves the body by 1dp (F6). Alpha animates with `motion.standard`.
- The bar carries a test tag (or semantics flag) for the divider state so tests can find it (F9).
- Each screen passes `isDividerShown = <content body state>.canScrollBackward`. Where the state is created below the bar today, it is hoisted to where the bar is built (F5): NetWorth, ReportList, Search, FailedInbox, NotificationLogs, KeywordRuleEdit, AccountsSettings, TagsSettings (`TagList`), KeywordRules (`RuleList`), CategoriesSettings (`CategoryList`, passed through `CategoriesTopBar`), and the large-bar screens Overview, Transactions, Budget. Where loading, empty or error is a separate body (Overview's `hasTransactions == null` branch), pass `false` there; where they are items inside the same list (Transactions, Budget), pass `canScrollBackward` always.
- `FinoteForm` creates its own `ScrollState` (`FinoteForm.kt:55`). It gains an optional `scrollState: ScrollState = rememberScrollState()` parameter so AccountEdit and CategoryEdit can read it (F5).
- AccountsSettings and CategoriesSettings call `FinoteTopBar` twice each; the normal-mode bar gets its body's state; the reorder-mode bar passes `false` (F9).

### Files touched

- `ui/common/component/layout/FinoteLargeTopBar.kt`, `FinoteTopBar.kt`, `FinoteForm.kt`.
- The 4 large-bar screens and the 13 `FinoteTopBar` screens (NetWorth, ReportList, Search, AccountEdit, AccountsSettings, NotificationCaptureSettings, CategoriesSettings, CategoryEdit, FailedInbox, KeywordRuleEdit, KeywordRules, NotificationLogs, TagsSettings).
- `docs/design-system.md`: update the `FinoteTopBar`, `FinoteLargeTopBar`, `FinoteForm` rows.
- Tests: `FinoteLargeTopBarTest`, `FinoteTitleCollapseTest`; screenshot references regenerated once at branch end.

## Tests and checks

- `FinoteLargeTopBarTest`: exactly one node with the title text and one heading at fraction 0, 0.5 and 1; bar height equals expanded height minus `offsetPx`; title bounds (content-sized) never intersect the action bounds at 0, 0.5, 1, at font scale 1 and 2; at font scale 2 the collapsed title stays inside the row (guard for N1).
- Divider: hidden when the body is at top, shown after a scroll, for one large-bar screen and one `FinoteTopBar` screen; bar height is the same with and without it.
- Release mid-way leaves `offsetPx` unchanged (no snap).
- Branch end: screenshot update, PNG review, branch review, `qualityGate`.

## Left to the builder

- The exact interpolation code (one `layout {}` vs `graphicsLayer` plus offset), as long as the bar height rule and the anti-goals hold.
- How exactly each hoisted scroll state reaches the bar, as long as the content composable still owns its layout.
