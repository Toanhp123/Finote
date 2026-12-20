# UI v2 Components Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Branch 2 of UI v2. Shared components lose the dark outline and get the v2 look: tonal fields, chips, segmented control and keypad; rows without their own card, grouped by day in one card; merchant monograms; a 6dp progress bar with a today marker; the v2 line and column charts; a flat hero card. Closes N-25, N-38, N-39, N-40, N-44.

**Architecture:** Almost everything lives in `ui/common/component/` and `ui/common/theme/`. Feature edits are only where a component's API or role changes: `cashentry/component/` (keypad, selectors), Transactions and Search (day groups), `overview/component/MerchantList.kt` (monogram), the two chart callers (Overview, Net worth), `MergeDialog.kt` (N-25). Screen layouts stay for branch 3.

**Tech Stack:** Kotlin, Jetpack Compose, Vico 3.3.1, Robolectric compose tests, AGP screenshot tests, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-06-ui-v2-design.md`, section 6 "Branch 2", section 7, section 9. Section 5 holds the token roles. Branch 1 plan (for its conventions): `docs/superpowers/plans/2026-12-06-ui-v2-foundation.md`.

## Global Constraints

- Branch `feature/ui-v2-components`, cut from `dev`. Follow `docs/git-workflow.md`.
- Every implementer invokes `ponytail:ponytail` and `ui-ux-pro-max:ui-ux-pro-max`. Add `compose-state-and-effects` (Task 3), `using-robolectric-correctly` (any Robolectric test), `gradle-run` (every Gradle run). Before saying done: `superpowers:verification-before-completion` and the pre-delivery checklist in `ui-ux-pro-max`'s `references/pro-rules.md`.
- Tokens only. No `.dp`, `.sp`, `Color(`, `MaterialTheme`, `TextStyle(` or `Brush.` outside `ui/common/theme/`. New tokens go in `ui/common/theme/`.
- Every public `@Composable` in `ui/common/component/` has `@FinotePreviews` and sits in one role subpackage (`DesignSystemKonsistTest`).
- Money is `Long` VND. Never log bank content, balances or account numbers. Chart data classes keep their redacting `toString`.
- Gradle only through `gradle-run`; pass `'.\gradlew.bat'` from Bash. Unit tests: `testDebugUnitTest`. Gate: `qualityGate`.
- Reference screenshots change in almost every task. Do not regenerate them per task. Task 9 regenerates them once. Until then `testDebugUnitTest` must pass; screenshot validation may fail.
- Commits: scope `ui` (`docs:` for docs). Never add AI attribution. `coder` never commits. The main session commits each task after its review.
- Material roles stay as branch 1 set them: secondary text `scheme.onSurfaceVariant`, accent `scheme.primary`, accent soft `scheme.primaryContainer`, tonal fill `colors.fill`, hairline `colors.hairline`.
- `scheme.outline` stays only in `FinoteSwitch` and the Material date picker (spec section 5). Task 8 adds a Konsist rule for it.

Decisions this plan makes (the spec leaves them open; the user may overturn them):
- **P1. Row text for every list.** `FinoteListRow` itself moves to `rowTitle` / `rowSubtitle`, and `sizes.avatar` becomes 40dp. Applying them only to `TransactionRow` would put two row looks side by side (spec anti-goal).
- **P2. N-25 by a string twin of `MoneyText`.** The fee label and the merge warning put the amount inside a translated sentence, where word order differs per locale. `MoneyText.kt` gains `moneyString(amount, kind): String`, the only other caller of `formatMoney`. Step 28 masks both in that one file. A Konsist rule keeps `formatMoney` out of every other file.
- **P3. Today's dot and label on the line chart are drawn with Compose on top of Vico.** Vico's persistent marker cannot flip its label to the left of the dot at the edge. The chart's Y range is fixed (min and max given to Vico), so the overlay maps a point exactly.
- **P4. Report list keeps flat rows until branch 3.** It has no day grouping today (`ReportRow`, not `TransactionDay`). Branch 3 groups it. Until then its rows sit without a card.

## Review Focus

- **Dark mode fields on a raised sheet** (cash entry, budget form): a field must still read as a field with no outline (N-38). Task 1 contrast test `fill steps from every surface it sits on` already covers fill on raised; Task 9 looks at the dark cash-entry screenshots.
- **Segmented labels at 200% font:** "Chuyển khoản" must not break inside a word (N-39). Task 2 test `segmented label never breaks inside a word`.
- **A month whose net worth goes negative:** the column rounds its bottom, not its top, and stays visible against the zero line. Task 6 preview `negative months` and the Task 9 screenshot.
- **Today at the first or last day of the month:** the "Hôm nay" label flips to the dot's left near the right edge and never leaves the chart. Task 5 tests on `todayLabelSide`.
- **A merchant name starting with a diacritic or a symbol** ("điện lực", "@home", "7-Eleven"): the monogram shows "Đ", the store icon, and "7". Task 4 tests.

---

### Task 1: Tonal fields without outline

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/control/FieldSurface.kt`
- Modify: `.../component/control/FinoteTextField.kt`, `.../control/FinoteSearchField.kt`, `.../control/FinoteButton.kt` (Secondary palette), `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/Selectors.kt` (`SelectorRow`)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/control/FieldSurfaceTest.kt`

**Interfaces:**
- Produces: `internal enum class FieldState { Idle, Focused, Error }`; `@Composable internal fun fieldBorderColor(state: FieldState): Color` (Idle → `colors.hairline`, Focused → `scheme.primary`, Error → `colors.expense.color`); `@Composable internal fun Modifier.fieldSurface(state: FieldState = FieldState.Idle, shape: Shape = FinoteTheme.shapes.md): Modifier` = clip, `colors.fill`, 1dp border in `fieldBorderColor(state)`.

- [ ] **Step 1: Write the failing test** `FieldSurfaceTest` (Robolectric, inside `FinoteTheme`):

```kotlin
@Test fun `idle field draws a hairline, not the outline`() // fieldBorderColor(Idle) == colors.hairline && != scheme.outline
@Test fun `focus draws the accent`() // fieldBorderColor(Focused) == scheme.primary
@Test fun `error wins and draws red`() // fieldBorderColor(Error) == colors.expense.color
```

- [ ] **Step 2: Run** `testDebugUnitTest --tests "*FieldSurfaceTest"`. Expected: FAIL (no `FieldSurface.kt`).
- [ ] **Step 3: Implement** `FieldSurface.kt`. Switch `FieldBox` (text field), the search field box and `SelectorRow` to `fieldSurface(...)`; delete their `background(colors.card)` and `border(... outline ...)`. The text field maps `errorText != null` → Error, else focus → Focused. The search field has no error. `SelectorRow` is always Idle. The label above a text field stays visible.
- [ ] **Step 4: Secondary button:** `ButtonPalette(colors.fill, scheme.onSurface, Color.Transparent)` — tonal, no border, like Primary, Ghost and Danger.
- [ ] **Step 5: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 6: Commit** `feat(ui): tonal fields and secondary button without outline`.

---

### Task 2: Chip, segmented control, keypad

**Files:**
- Modify: `.../theme/color/FinoteColors.kt`, `.../control/FinoteChip.kt`, `.../control/FinoteSegmented.kt`, `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/CashKeypad.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/ContrastTest.kt`, create `app/src/test/java/io/github/toanhp123/finote/ui/common/component/control/FinoteSegmentedTest.kt`

**Interfaces:**
- Consumes: `fieldSurface` is not used here (chips and keys carry no hairline).
- Produces: `FinoteColors.fillSelected: Color` — the selected segment. Light `#FFFFFF`, dark lighter than `fill` (start `#3E3E3A`).

- [ ] **Step 1: Write the failing tests.** In `ContrastTest`, both modes:

```kotlin
@Test fun `selected segment is lighter than its track`() // luminance(fillSelected) > luminance(fill) && ratio ≥ FILL_STEP
@Test fun `selected segment text reads`() // onSurface on fillSelected ≥ TEXT
@Test fun `selected chip text reads`() // colors.background on scheme.onSurface ≥ TEXT
```

In `FinoteSegmentedTest` (`@Config(qualifiers = "w360dp-h640dp")`, font scale 2 via `LocalDensity`), options "Chi", "Thu", "Chuyển khoản":

```kotlin
@Test fun `segmented label never breaks inside a word`()
// For each label, read its TextLayoutResult (SemanticsActions.GetTextLayoutResult);
// for every line but the last, text[getLineEnd(line) - 1] is a space (or the break is at a space).
@Test fun `selected option is announced as selected`() // onNodeWithText("Thu").assertIsSelected() after select
```

- [ ] **Step 2: Run** both test classes. Expected: FAIL (no `fillSelected`; the long label breaks mid-word at 200%).
- [ ] **Step 3: Implement.**
  - `FinoteColors.fillSelected`, set in `finoteColors(scheme, isDark)`.
  - `FinoteChip`: unselected `colors.fill` with `scheme.onSurface` text; selected `scheme.onSurface` fill with `colors.background` text. No border.
  - `FinoteSegmented`: track `colors.fill`, no border; pill `colors.fillSelected`; selected label `onSurface` in `labelLarge` at weight 600, others `onSurfaceVariant`. Label: `maxLines = 2`, `TextAutoSize.StepBased(minFontSize = style.fontSize * 0.75f, maxFontSize = style.fontSize)`, so a word too wide shrinks instead of breaking (N-39).
  - `CashKeypad`: digit keys `colors.fill`, operator keys `scheme.primaryContainer` with `scheme.primary` text; no `border`. Save stays `FinoteButton` Primary.
- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): tonal chip, segmented control and keypad`.

---

### Task 3: Rows without a card, days in one card

**Files:**
- Modify: `.../theme/FinoteSizes.kt` (`avatar` 36 → 40dp), `.../display/FinoteListRow.kt` (`RowText`), `.../finance/TransactionRow.kt`, `.../finance/DayHeader.kt`
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/TransactionDays.kt`
- Modify callers: `app/src/main/java/io/github/toanhp123/finote/ui/transactions/TransactionListScreen.kt` (`DayList`, `TransactionItem`), `app/src/main/java/io/github/toanhp123/finote/ui/search/SearchScreen.kt` (result list)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/finance/TransactionRowTest.kt`, create `.../finance/TransactionDaysTest.kt`

**Interfaces:**
- Produces: `fun LazyListScope.transactionDays(days: List<TransactionDay>, today: LocalDate, showNet: Boolean, row: @Composable (Transaction) -> Unit)`. One lazy item per day, key `"day-${day.date}"`: `DayHeader`, then `FinoteCard(contentPadding = spacing.none, modifier = padding(horizontal = spacing.lg))` holding `FinoteRowList(day.transactions) { row(it) }`. The day after the first gets the section gap the screens use today (`spacing.xl` above the header).
- `TransactionRow` keeps its signature. It no longer draws `FinoteCard`; `onClick` and `isMuted` go on its `FinoteListRow`.

- [ ] **Step 1: Write the failing tests.**

```kotlin
// TransactionRowTest
@Test fun `row draws no card of its own`() // the row's root has no background: the pixel at its corner equals the surface under it

// TransactionDaysTest: two days with 3 and 1 transactions in a LazyColumn
@Test fun `one header per day`() // onAllNodes(isHeading()).assertCountEquals(2)
@Test fun `every transaction is a row`() // 4 row titles displayed
@Test fun `a day's rows are divided, the last is not`() // 2 dividers in day one, 0 in day two (tag dividers via FinoteListDivider's testTag if it has one; else count by semantics of the rows' positions)
```

- [ ] **Step 2: Run** them. Expected: FAIL.
- [ ] **Step 3: Implement.**
  - `RowText`: title `typography.rowTitle` in `onSurface`, subtitle `typography.rowSubtitle` in `onSurfaceVariant` (P1).
  - `DayHeader`: label in `typography.sectionLabel`, `onSurfaceVariant`; keep `heading()` and the net.
  - `transactionDays` as in Interfaces. Transactions and Search replace their `item` + `items` pairs with it; drop `padding(horizontal = lg)` and `animateItem()` from the row (the card carries the side padding). The day's `Column` takes `Modifier.animateItem()`, so a day that appears or goes still animates. Report list is untouched (P4).
- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS. `CategoryListTest` and `FinoteListRowTest` must still pass with the 40dp avatar; fix any size they hard-code.
- [ ] **Step 5: Commit** `feat(ui): rows without own card, days grouped in one card`.

---

### Task 4: Merchant monogram

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/MerchantMonogram.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/overview/component/MerchantList.kt` (`hasLeading = true`, `leading = { MerchantMonogram(merchant.name) }`)
- Test: create `app/src/test/java/io/github/toanhp123/finote/ui/common/component/finance/MerchantMonogramTest.kt`

**Interfaces:**
- Produces: `internal fun monogramOf(name: String): String?` — the first letter or digit of `name.trim()`, uppercased with `Locale.ROOT`; null if that first character is neither. `internal fun monogramColorArgb(name: String): Int` — `CategoryPalette[abs(name.trim().lowercase().hashCode()) % size]`. `@Composable fun MerchantMonogram(name: String, modifier: Modifier = Modifier)`: round 40dp tile (`shapes.full`, `sizes.avatar`), colors from `categoryIconColors(monogramColorArgb(name), isDark)`, letter in `typography.rowTitle` w600, or the generic store icon (an existing `ic_*` store drawable) when `monogramOf` is null. No semantics: the row title names the merchant.

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun `vietnamese initial keeps its letter`() // monogramOf("điện lực") == "Đ"
@Test fun `digit is a monogram`() // monogramOf("7-Eleven") == "7"
@Test fun `symbol start has no monogram`() // monogramOf("@home") == null
@Test fun `blank name has no monogram`() // monogramOf("  ") == null
@Test fun `color is stable and case blind`() // monogramColorArgb("Highlands") == monogramColorArgb(" highlands ")
```

- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement** the three functions and the `@FinotePreviews` preview (letter, digit, icon case). Use `hashCode` only for color choice (not a security use).
- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(ui): merchant monogram in top merchants`.

---

### Task 5: Progress bar and line chart

**Files:**
- Modify: `.../theme/FinoteSizes.kt` (`barHeight` 4 → 6dp, `chartStroke` 2 → 2.5dp, add `chartDot` 8dp), `.../display/FinoteProgressBar.kt`, `.../display/FinoteLineChart.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteBrushes.kt`
- Modify caller: `app/src/main/java/io/github/toanhp123/finote/ui/overview/component/PaceCard.kt`; `values*/strings.xml` (4 locales, `chart_today`)
- Test: create `app/src/test/java/io/github/toanhp123/finote/ui/common/component/display/ChartPlacementTest.kt`

**Interfaces:**
- Produces:
  - `FinoteProgressBar(fraction: Float, tone: ProgressTone, modifier: Modifier = Modifier, marker: Float? = null)` — `marker` in 0..1 draws a thin vertical tick (`sizes.border` wide, bar height plus `spacing.xs` above and below, `scheme.onSurface`). Clamped to 0..1. Still no semantics.
  - `ChartSeries` unchanged.
  - `FinoteLineChart(series, dayCount, contentDescription, modifier, today: Int? = null)` — `today` is the day of month to mark; the caller passes it only for the current month.
  - `internal enum class LabelSide { Start, End }` and `internal fun todayLabelSide(dotX: Float, labelWidth: Float, chartWidth: Float, gap: Float): LabelSide` — End (right of the dot) unless `dotX + gap + labelWidth > chartWidth`.
  - `internal fun chartAreaBrush(color: Color): Brush` in `ui/common/theme/FinoteBrushes.kt`, next to `shimmerBrush`: vertical gradient from `color` at alpha 0.22 to 0.
  - String `chart_today` ("Hôm nay", "Today", "今日", "今天").

- [ ] **Step 1: Write the failing tests** in `ChartPlacementTest`:

```kotlin
@Test fun `label sits right of the dot when it fits`() // todayLabelSide(100f, 50f, 300f, 4f) == LabelSide.End
@Test fun `label flips left at the right edge`() // todayLabelSide(280f, 50f, 300f, 4f) == LabelSide.Start
@Test fun `first day keeps the label right`() // todayLabelSide(0f, 50f, 300f, 4f) == LabelSide.End
```

- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Progress bar.** Add `marker`; track `colors.fill`. The preview gains a `marker = 0.6f` case, so the tick shows in this branch's screenshots (Budget passes it only in branch 3).
- [ ] **Step 4: Line chart.** On Vico 3.3.1:
  - Primary line: `scheme.primary`, `sizes.chartStroke`, `LineCartesianLayer.AreaFill.single(Fill(chartAreaBrush(primary)))`.
  - Muted line: `onSurfaceVariant`, `LineStroke.Dashed`, no area fill.
  - Grid: three `HorizontalLine` decorations (as the column chart's zero line does today) at `floorY + k * (ceilY - floorY) / 3`, k = 1..3, in `colors.hairline` at `sizes.border`. No axis at all: an axis, even without label, may take horizontal space and shift the plot under the P3 overlay.
  - Range: `CartesianLayerRangeProvider.fixed(minX = 1, maxX = dayCount, minY = floorY, maxY = ceilY)` where `ceilY` is the largest point (at least 1). P3 needs a known max.
  - Today (P3): in a `Box` over `CartesianChartHost`, when `today != null`, `dayCount > 1` and the primary series has a point at `today`, draw a `sizes.chartDot` dot in `scheme.primary` at x = `(today - 1) / (dayCount - 1)` of the plot width and y from `(value - floorY) / (ceilY - floorY)`; then `chart_today` in `labelSmall` beside it on `todayLabelSide(...)`. Overlay has no semantics (the summary sentence is the screen's). Check in the Task 9 screenshot that the dot sits on the line; if Vico adds layer padding, subtract it.
  - If any piece cannot be drawn by Vico as listed, write which one in the task report and draw it on the overlay; do not replace Vico.
- [ ] **Step 5: Caller `overview/component/PaceCard.kt`.** Pass `today = pace.thisMonth.size` only when the shown month is the current month. `ReportCalculator.paceOf` cuts the current month's curve at `today.dayOfMonth`, so its size is today's day; `OverviewState` needs no new field. The legend stays where it is (`LegendEntry`, strings `overview_pace_legend_this` / `_last`); its color swatch becomes a short stroke sample, solid for this month and dashed for last month (drawn with `Canvas`), so line style is never the only signal.
- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `feat(ui): v2 progress bar and line chart`.

---

### Task 6: Column chart and hero card

**Files:**
- Modify: `.../theme/FinoteSizes.kt` (add `chartColumnRadius` 4dp), `.../display/FinoteColumnChart.kt`, `.../finance/BalanceHeroCard.kt`, the Net worth caller of `FinoteColumnChart` (`grep -rn "ChartColumn(" app/src/main`)
- Test: `ContrastTest.kt`

**Interfaces:**
- Produces: `ChartColumn(value: Long, label: String, isCurrent: Boolean = false)`. `BalanceHeroCard` keeps its signature.

- [ ] **Step 1: Write the failing test** in `ContrastTest`, both modes: `@Test fun `muted column is visible on the card`()` — the muted column color ≥ GRAPHIC (3:1) against `colors.card`. The muted color is `onSurfaceVariant` at an alpha the implementer tunes to pass (start 0.45).
- [ ] **Step 2: Run.** Expected: FAIL (no muted color token yet; add `FinoteColors.chartMuted`).
- [ ] **Step 3: Column chart.** Four `LineComponent`s by (current, sign): current ≥ 0 `scheme.primary`, current < 0 `colors.expense.color`, others `colors.chartMuted`. Shape: `CorneredShape` rounded `sizes.chartColumnRadius` on the top corners for values ≥ 0, on the bottom corners for values < 0. The zero line and a 3-line hairline grid (`HorizontalLine` decorations as in Task 5, no axis) in `colors.hairline`. Keep the label thinning and centering logic as is. Preview gains a `negative months` case.
- [ ] **Step 4: Caller.** Net worth marks the column of the current month `isCurrent = true` (the last column when the range ends at the current month; check the ViewModel's month list).
- [ ] **Step 5: Hero card.** Drop `HeroChip`. Under the `amountLarge` number: one `FlowRow` of two secondary texts, "↑ Thu …" and "Ròng …" (existing strings `balance_income`, `balance_net`), label in `labelMedium` `onSurfaceVariant`, amount `MoneyText` `amountSmall` Neutral with `onSurfaceVariant`. Card stays `colors.card` + hairline, no gradient.
- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `feat(ui): v2 column chart and flat hero card`.

---

### Task 7: N-25, amounts in sentences through MoneyText.kt

**Files:**
- Modify: `.../finance/MoneyText.kt`, `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/Selectors.kt` (`FeeSelector`), `app/src/main/java/io/github/toanhp123/finote/ui/settings/accountedit/component/MergeDialog.kt` (`mergeText`)
- Test: `MoneyTextTest.kt`

**Interfaces:**
- Produces: `@Composable fun moneyString(amount: Long, kind: MoneyKind): String` in `MoneyText.kt` — `formatMoney(amount, kind, LocalConfiguration.current.locales[0])`, remembered. KDoc says: for an amount inside a translated sentence; the app lock (step 28) masks it with `MoneyText`.

- [ ] **Step 1: Write the failing test** `moneyString matches MoneyText's text` in `MoneyTextTest`: for 1_100 Neutral in `vi`, the string equals the text `MoneyText` shows.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement** and switch the two call sites (P2). Remove their `LocalConfiguration` and `formatMoney` imports if unused.
- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 5: Commit** `fix(ui): route sentence amounts through MoneyText (N-25)`.

---

### Task 8: Konsist rules, nav bar fixes, icon check

**Files:**
- Modify: `app/src/test/java/io/github/toanhp123/finote/architecture/DesignSystemKonsistTest.kt`, `.../layout/FinoteNavBar.kt`, `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteNavBarTest.kt`
- Create (screenshot only): an icon sheet preview in `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/DisplayScreenshots.kt`

- [ ] **Step 1: Write the failing rules** in `DesignSystemKonsistTest`:

```kotlin
@Test fun `formatMoney is called only from MoneyText`() // files under ui/ other than finance/MoneyText.kt and common/format/MoneyFormat.kt (its declaration) contain no "formatMoney(" call
@Test fun `the outline color is only for switches`() // "scheme.outline" (not outlineVariant) appears in ui/ only in control/FinoteSwitch.kt
```

The Material date picker also reads `outline`, but through `MaterialTheme.colorScheme`, not `scheme.outline` in our code, so the rule needs no exception for it. Say so in the rule's KDoc.

- [ ] **Step 2: Run** `testDebugUnitTest --tests "*DesignSystemKonsistTest"`. Expected: PASS if Tasks 1, 2, 7 are done; a FAIL names the file still breaking the rule. Fix it there.
- [ ] **Step 3: N-39.** `FinoteNavBar` label `maxLines = 2` (the bar already grows by `heightIn`). Extend `nav bar grows with font scale`: at font scale 2 with a long label ("Ngân sách tháng"), the label node is displayed and `TextLayoutResult.hasVisualOverflow` is false.
- [ ] **Step 4: N-44.** In `FinoteNavBarTest`, replace `onAllNodes(isSelectable())[3]` with `onNode(isSelectable() and hasAnyDescendant(hasText("Settings")))` (or the merged-text matcher that works with the bar's semantics); same for `[1]` and `[0]`.
- [ ] **Step 5: Icons.** Add `IconSheet` preview: every `R.drawable.ic_*` except the launcher pair, 8 per row, light and dark. Look at it after Task 9 regenerates. All 92 icons are fill-only paths on a 24 viewport (checked 2026-12-07), so only style (rounded vs sharp, outlined vs filled) can differ. Replace up to 5 outliers with the matching Material Symbols path; more than 5 → a debt line in the roadmap.
- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS.
- [ ] **Step 7: Commit** `test(ui): guard money and outline use, fix nav labels at large font`.

---

### Task 9: Screenshots, Vietnamese captures, docs, roadmap

**Files:**
- Modify: `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/{overview,transactions,budget,networth,cashentry}/*Screenshots.kt`, `docs/design-system.md`, `docs/roadmap.md`
- Regenerated: reference PNGs

- [ ] **Step 1: N-40.** Add one `@Preview(name = "Vietnamese", device = PHONE, locale = "vi")` capture per main screen: Overview, Transactions, Budget, Net worth, Cash entry. Use real Vietnamese sample names with diacritics ("Ăn uống", "Điện nước").
- [ ] **Step 2: Regenerate** with `updateDebugScreenshotTestDefaultTestSuite` through `gradle-run`. Look at every changed PNG. Check by eye: no dark outline left on any control (N-38, dark mode included); fields on raised sheets read as fields; segmented and nav labels at 200% whole; Vietnamese diacritics intact; negative net-worth columns round their bottom; the "Hôm nay" label inside the chart.
- [ ] **Step 3: `docs/design-system.md`:** rewrite the field, chip, segmented, keypad, row, day group, monogram, progress bar, chart and hero sections for v2. Add the two Konsist rules and P1, P2.
- [ ] **Step 4: `docs/roadmap.md`:** strike N-25, N-38, N-39 (nav and segmented), N-40, N-44 from section 6; mark row 20c done; add any new debt found in this branch (icons, if over 5 outliers).
- [ ] **Step 5: Run** `qualityGate` through `gradle-run`. Read the summary. Expected: `exit_status` 0.
- [ ] **Step 6: Commit** `test(ui): regenerate v2 component screenshots, add vi captures` and `docs: ui v2 components in design system and roadmap`.

Then: `reviewer` once on the branch, fixes through `coder`, squash into `dev` after the user approves.
