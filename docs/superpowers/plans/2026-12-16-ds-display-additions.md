# Design-system display additions Implementation Plan (Overview redesign, branch 1 of 6)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add four design-system pieces the Overview redesign needs (`FinoteDeltaChip`, `FinoteShareBar`, `FinoteSparkline`, `FinoteStatPair`), their size tokens, docs, and the roadmap row. No screen uses them yet.

**Architecture:** Each piece is one file in `ui/common/component/display/` or `finance/`, tokens only, with a `@FinotePreviews` preview, a `@PreviewTest` screenshot, and a Robolectric compose test for its semantics and rules. Colors come from `FinoteTheme.colors` money roles; amounts go through `MoneyText`.

**Tech Stack:** Kotlin, Jetpack Compose, Robolectric + compose-ui-test (`createComposeRule`), JUnit 4, AGP screenshot tests, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-16-overview-redesign-design.md`, sections 6 (table rows A, B, C, F, size tokens, doc updates) and 8 (branch 1). Read both before starting.

**Branch:** `chore/ds-display-additions` from `dev`, in `D:\dev\Finote`.

## Global Constraints

- Tokens only. New tokens go in `FinoteSizes` (`app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteSizes.kt`), each with a one-line KDoc: `chipHeight = 24.dp`, `shareBarHeight = 12.dp`, `shareGap = 2.dp` (no 2dp spacing token exists), `sparklineWidth = 56.dp`, `sparklineHeight = 24.dp`. (`fabHeight` comes in branch 3.) The sparkline stroke is the existing `chartStroke`.
- No `Color(` call outside the theme package (`DesignSystemKonsistTest` `rawStyle`). An ARGB `Int` becomes a color through `Int.toComposeColor()` (`theme/color/CategoryColors.kt`).
- Every user-visible string, including punctuation in a joined description, comes from resources in all 4 locales: `values`, `values-en`, `values-ja`, `values-zh-rCN`.
- Every amount drawn through `MoneyText`; amounts are `Long` VND. No `Double` for money. Layout fractions may use `Double`, but never in a local whose name contains a money word (`ProjectRulesKonsistTest` MONEY_WORDS, e.g. `total`, `delta`, `amount`); use names like `weightSum`, `span`.
- `toString()` of any new data class that holds an amount hides it (`ShareSegment`, `StatItem`), and a test pins it.
- Color is never the only signal: the chip always shows an arrow glyph.
- `modifier: Modifier = Modifier` is the first optional parameter.
- No screen or feature code changes in this branch.
- Test classes: `@RunWith(AndroidJUnit4::class)`, `@Config(sdk = [37], qualifiers = "vi-w360dp-h640dp")`, `@GraphicsMode(GraphicsMode.Mode.NATIVE)` (the `BudgetRowTest` pattern). Vietnamese text in assertions uses escapes: `\u00A0` (no-break space before ₫), `\u2212` (minus). Strings may also be read with `context.getString(R.string.…)`.
- Glyph and text assertions under a `clearAndSetSemantics` node use `useUnmergedTree = true`; description and click checks use the merged tree.
- Each task's test run includes the Konsist rules: run `testDebugUnitTest --tests "*<ThisTask>Test" --tests "*KonsistTest"`.
- JUnit 4 only: `assertThrows(IllegalArgumentException::class.java) { ... }`.
- Screenshot `@PreviewTest` functions are added per task; reference PNGs are generated and opened once, in Task 5 (branch-end rule).
- Commit subjects `type(scope): lowercase imperative`, scope `ui` or none (`docs: ...`). No AI attribution. Pre-commit runs spotless and detekt; `qualityGate` also runs detekt on test sources.
- Run Gradle through the `gradle-run` skill with `'.\gradlew.bat'` from Bash or `.\gradlew.bat` from PowerShell.

## Review Focus

1. Tests that only pass in one locale or tree: the test locale is en-US unless `qualifiers = "vi"`, and `clearAndSetSemantics` empties the merged tree. Pinned by the Global Constraints test setup and the Task 1 step 2 red run.
2. A `FinoteDeltaChip` given a negative amount or percent: one sign only (glyph), never a second U+2212 from the formatter. Pinned in Task 1 (`negative amount shows one minus`).
3. A `Color(` or a money-named `Double` slipping in: caught early by running `*KonsistTest` in every task.
4. `FinoteShareBar` with all values ≤ 0, an empty list, or values whose `Long` sum would overflow: no crash, no division by zero. Pinned in Task 2.
5. Huge amounts at font scale 2 in the chip and the stat pair: the chip's items wrap as whole pieces and the stat amount shrinks to fit; nothing is clipped. Pinned in Task 1 (screenshot) and Task 4 (`huge amount shrinks to fit`).

---

### Task 1: `FinoteDeltaChip` and `chipHeight`

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/display/FinoteDeltaChip.kt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteSizes.kt` (add `chipHeight`)
- Modify: `app/src/main/res/values*/strings.xml` (4 files)
- Modify: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/ContrastTest.kt` (path as found)
- Modify: `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/DisplayScreenshots.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/display/FinoteDeltaChipTest.kt` (create)

**Interfaces:**
- Produces: `enum class DeltaTone { Good, Bad, Neutral }` and
  `@Composable fun FinoteDeltaChip(amount: Long?, percent: Int?, tone: DeltaTone, modifier: Modifier = Modifier)` in `display/FinoteDeltaChip.kt`. Tasks 3–4 and branches 5–6 use both.

Rules (spec 6 A):
- Direction from the sign of `amount`, or of `percent` when `amount` is null: > 0 up "▲", < 0 down "▼", 0 "–". Tone is separate (the caller decides good or bad).
- Layout: a `FlowRow` with `spacing.xs` gaps (both axes, items centered vertically), the `NetWorthChangeLine` pattern. Items: (1) the arrow; (2) when amount is not null, one non-breaking `Row` of the sign glyph ("+" up, "\u2212" down, none at 0) and `MoneyText(abs(amount), MoneyKind.Neutral, style = typography.material.labelMedium.copy(color = text color))`; (3) when percent is not null, `stringResource(R.string.percent, abs(percent))`. Direction 0 (user's choice, spec 6 A): items are the arrow "–" and the text `stringResource(R.string.delta_unchanged)`; no sign, no amount, no percent.
- Colors: Good = `colors.income`, Bad = `colors.expense`: background `container`, text and arrow `onContainer`. Neutral: background `colors.fill`, text `scheme.onSurfaceVariant`.
- Pill: a `Box(contentAlignment = Alignment.Center)` with `shapes.full`, `heightIn(min = sizes.chipHeight)` (grows with font), horizontal padding `spacing.sm`; the `FlowRow` inside it.
- KDoc note: the chip has its own content description, so never put it inside a `mergeDescendants` group; it would replace that group's text for TalkBack.
- `require(amount != null || percent != null)`.
- Not clickable. One semantics node: `clearAndSetSemantics { contentDescription = … }`. The description comes from one format string per case so each locale owns its punctuation:
  - `delta_up_cd` "Tăng %1$s", `delta_down_cd` "Giảm %1$s", `delta_unchanged` "Không đổi"; `%1$s` = the amount and/or percent part.
  - amount part = `moneyString(abs(amount), MoneyKind.Neutral)`; percent part = `stringResource(R.string.delta_percent_cd, abs(percent))` "%1$d phần trăm"; both = `stringResource(R.string.delta_both_cd, amountPart, percentPart)` "%1$s, %2$s".
  - Direction 0 → just `delta_unchanged`.
- New strings in 4 locales:

| key | vi | en | ja | zh-rCN |
|---|---|---|---|---|
| `percent` | `%1$d%%` | `%1$d%%` | `%1$d%%` | `%1$d%%` |
| `delta_up_cd` | Tăng %1$s | Up %1$s | %1$s増加 | 增加%1$s |
| `delta_down_cd` | Giảm %1$s | Down %1$s | %1$s減少 | 减少%1$s |
| `delta_unchanged` | Không đổi | No change | 変化なし | 无变化 |
| `delta_percent_cd` | %1$d phần trăm | %1$d percent | %1$dパーセント | 百分之%1$d |
| `delta_both_cd` | %1$s, %2$s | %1$s, %2$s | %1$s、%2$s | %1$s，%2$s |

- [ ] **Step 1: Write the failing tests** in `FinoteDeltaChipTest` (setup per Global Constraints; content wrapped in `FinoteTheme`):

```kotlin
@Test fun `rise shows up arrow plus sign and the amount`()
// amount = 120_000, Good → unmerged: onNodeWithText("▲"), onNodeWithText("+"), onNodeWithText("120.000\u00A0₫") exist
@Test fun `negative amount shows one minus`()
// amount = -120_000, Bad → unmerged: "▼" exists; count of '\u2212' across all SemanticsProperties.Text values == 1
@Test fun `zero shows dash and reads no change`()
// amount = 0, percent = 0, Neutral → unmerged "–" and "Không đổi" exist, no node with "0 ₫" or "0%"; merged: onNode(hasContentDescription("Không đổi", substring = false)) exists
@Test fun `percent only shows the percent`()
// amount = null, percent = 12 → unmerged "12%" and "▲" exist
@Test fun `description reads direction amount and percent`()
// amount = 120_000, percent = 12 → merged: exactly one node with contentDescription "Tăng 120.000\u00A0₫, 12 phần trăm"
@Test fun `chip is not clickable`()
// onNode(hasContentDescription("Tăng", substring = true)).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
@Test fun `amount and percent both null throws`()
// assertThrows(IllegalArgumentException::class.java) { rule.setContent { FinoteTheme { FinoteDeltaChip(null, null, DeltaTone.Neutral) } } }
```

Add to `ContrastTest`: `assertContrast(TEXT, …)` for `income.onContainer` on `income.container` and `expense.onContainer` on `expense.container`, light and dark, the way the warning pair is tested there.

- [ ] **Step 2: Run them and confirm they fail** — `testDebugUnitTest --tests "*FinoteDeltaChipTest" --tests "*ContrastTest"` via `gradle-run`. Expected: compile failure (`FinoteDeltaChip` unresolved). After Step 4, if a glyph test fails because `clearAndSetSemantics` children are missing from the unmerged tree on this Compose version, stop and report; do not weaken the assertion.

- [ ] **Step 3: Add `chipHeight` to `FinoteSizes` and the 6 strings to all 4 locales.**

- [ ] **Step 4: Implement `FinoteDeltaChip` and `DeltaTone`**, with a `@FinotePreviews` preview: Good +120.000, Bad −45.000 with 12%, Neutral 0, percent only.

- [ ] **Step 5: Run the tests** — `--tests "*FinoteDeltaChipTest" --tests "*ContrastTest" --tests "*KonsistTest"`. Expected: all pass.

- [ ] **Step 6: Add the screenshot** `FinoteDeltaChipScreenshot` (`@PreviewTest @FinotePreviews`) to `DisplayScreenshots.kt`: the preview cases plus a zero amount and `amount = 1_000_000_000_000L` with percent 250 (wrapping at font 2).

- [ ] **Step 7: Commit** — `feat(ui): add delta chip`.

---

### Task 2: `FinoteShareBar`, `shareBarHeight`, `shareGap`

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/display/FinoteShareBar.kt`
- Modify: `FinoteSizes.kt` (add `shareBarHeight`, `shareGap`; change the `barHeight` KDoc to "Height of a progress bar.")
- Modify: `DisplayScreenshots.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/display/FinoteShareBarTest.kt` (create)

**Interfaces:**
- Produces: `data class ShareSegment(val value: Long, val colorArgb: Int)` (`toString()` = `"ShareSegment(colorArgb=$colorArgb)"`), `@Composable fun FinoteShareBar(segments: List<ShareSegment>, contentDescription: String, modifier: Modifier = Modifier)`, and `internal fun shareWeights(segments: List<ShareSegment>): List<Pair<Float, Int>>` (weights 0..1 of kept segments, with their ARGB).

Rules (spec 6 C): height `sizes.shareBarHeight`; track `colors.fill` clipped to `shapes.full`; segments with `value <= 0` dropped; weights = `value.toDouble() / weightSum` where `weightSum` is the sum of kept `value.toDouble()` (layout fractions, so no `Long` overflow); a `Row` of `weight(...)` boxes with `Arrangement.spacedBy(sizes.shareGap)`; colors `colorArgb.toComposeColor()`. One semantics node: `clearAndSetSemantics { this.contentDescription = contentDescription }`. Empty or all non-positive: the track alone.

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun `weights drop non positive values and sum to one`()  // shareWeights([3, 0, -2, 1]) → weights [0.75f, 0.25f] (±0.001), ARGBs of the 1st and 4th
@Test fun `empty and all non positive give no weights`()      // shareWeights(emptyList()) and shareWeights([0, -5]) → empty
@Test fun `values past the long range do not crash`()         // shareWeights(List(3) { ShareSegment(Long.MAX_VALUE / 2, 0) }) → three weights of 1/3 (±0.001)
@Test fun `one node with the description`()                   // onAllNodes(hasContentDescription("Ăn uống 60%")).assertCountEquals(1)
@Test fun `height is the token`()                             // bounds height == 12.dp
@Test fun `toString hides the value`()                        // ShareSegment(4_200_000, 0).toString() does not contain "4200000"
```

- [ ] **Step 2: Run and confirm they fail** — `--tests "*FinoteShareBarTest"`. Expected: compile failure.

- [ ] **Step 3: Add `shareBarHeight` and `shareGap`; fix the `barHeight` KDoc.**

- [ ] **Step 4: Implement `ShareSegment`, `shareWeights`, `FinoteShareBar`**, with a `@FinotePreviews` preview: 4 segments, 1 segment, empty.

- [ ] **Step 5: Run the tests** — `--tests "*FinoteShareBarTest" --tests "*KonsistTest"`. Expected: all pass.

- [ ] **Step 6: Add the screenshot** `FinoteShareBarScreenshot` (same cases, using `PreviewGreenArgb`, `PreviewRedArgb` and category colors).

- [ ] **Step 7: Commit** — `feat(ui): add share bar`.

---

### Task 3: `FinoteSparkline` and sparkline sizes

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/display/FinoteSparkline.kt`
- Modify: `FinoteSizes.kt` (add `sparklineWidth`, `sparklineHeight`)
- Modify: `DisplayScreenshots.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/display/FinoteSparklineTest.kt` (create)

**Interfaces:**
- Consumes: `DeltaTone` (Task 1).
- Produces: `@Composable fun FinoteSparkline(points: List<Long>, tone: DeltaTone, contentDescription: String, modifier: Modifier = Modifier)` and `internal fun sparklineYs(points: List<Long>): List<Float>` (0 = top, 1 = bottom).

Rules (spec 6 F): `points.size < 2` → emit nothing (no layout node at all). Else a `Canvas` of `sparklineWidth × sparklineHeight`, no axes, a `Path` through evenly spaced x, stroke `sizes.chartStroke`, round caps and joins, inset by half the stroke so it is not clipped; color Good `colors.income.color`, Bad `colors.expense.color`, Neutral `scheme.onSurfaceVariant`. `sparklineYs` maps min..max to 1..0 as `(p.toDouble() - min.toDouble()) / span` with `span = max.toDouble() - min.toDouble()` (never subtract as `Long`); all equal → 0.5 for every point. One semantics node with `contentDescription`.

- [ ] **Step 1: Write the failing tests:**

```kotlin
@Test fun `ys map min to bottom and max to top`()        // sparklineYs([10, 20, 15]) == [1f, 0f, 0.5f]
@Test fun `equal points sit in the middle`()             // sparklineYs([5, 5, 5]) == [0.5f, 0.5f, 0.5f]
@Test fun `extreme values do not overflow`()             // sparklineYs([Long.MIN_VALUE, Long.MAX_VALUE]) == [1f, 0f]
@Test fun `one point draws nothing and takes no space`() // Box(Modifier.testTag("box")) { FinoteSparkline(listOf(5), …) } → box width == 0.dp; onAllNodes(hasContentDescription(...)).assertCountEquals(0)
@Test fun `size is the token and one node reads the description`() // width 56.dp, height 24.dp; exactly one node with the description
```

- [ ] **Step 2: Run and confirm they fail.** Expected: compile failure.

- [ ] **Step 3: Add the two size tokens.**

- [ ] **Step 4: Implement `sparklineYs` and `FinoteSparkline`**, with a preview: rising (Good), falling (Bad), flat (Neutral), and a 1-point case.

- [ ] **Step 5: Run the tests** — with `--tests "*KonsistTest"`. Expected: all pass.

- [ ] **Step 6: Add the screenshot** `FinoteSparklineScreenshot`.

- [ ] **Step 7: Commit** — `feat(ui): add sparkline`.

---

### Task 4: `FinoteStatPair`

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/FinoteStatPair.kt`
- Modify: `app/src/main/res/values*/strings.xml` (4 files)
- Modify: `DisplayScreenshots.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/finance/FinoteStatPairTest.kt` (create)

**Interfaces:**
- Consumes: `FinoteDeltaChip`, `DeltaTone` (Task 1) in the preview and tests only.
- Produces: `data class StatItem(val label: String, val amount: Long?, val badge: (@Composable () -> Unit)? = null)` (`toString()` = `"StatItem(label=$label)"`) and `@Composable fun FinoteStatPair(first: StatItem, second: StatItem, modifier: Modifier = Modifier)`.

Rules (spec 6 B):
- Each item is a `Column` with gap `spacing.xs` (D3 "inside one text block"). Its first two children sit in an inner `Column(Modifier.semantics(mergeDescendants = true))`: label (`typography.caption`, `onSurfaceVariant`); then the amount `MoneyText(amount, Neutral, style = typography.amountMedium, shrinkToFit = true)` or, when `amount == null`, the text "—" in `amountMedium` with `Modifier.clearAndSetSemantics { text = AnnotatedString(noData) }` (`noData` from `stat_no_value_cd`; text, not a content description, so it does not override the label). The `badge` sits outside the merged group, as its own TalkBack stop: a chip carries a content description, which would replace the label and amount if merged.
- Two equal columns (`Row`, each `weight(1f)`, gap `spacing.md`); when `LocalDensity.current.fontScale >= 1.5f`, a `Column` with gap `spacing.md` instead.
- New string `stat_no_value_cd`: vi "Không có số liệu", en "No data", ja "データなし", zh-rCN "无数据".

- [ ] **Step 1: Write the failing tests** (font-scale override with `CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f))`, the `BudgetRowTest.kt:88` pattern):

```kotlin
@Test fun `two columns side by side at normal font`()     // left of the second label > right of the first label (unmerged)
@Test fun `columns stack at font scale 2`()               // top of the second label >= bottom of the first amount (unmerged)
@Test fun `null amount shows a dash and reads no data`()  // merged: one node whose Text holds "Tháng này" and "Không có số liệu"
@Test fun `badge is drawn under the amount`()             // badge = { Text("chip", Modifier.testTag("badge")) } → badge top >= amount bottom
@Test fun `label and amount are one TalkBack stop`()      // badge = a FinoteDeltaChip; merged: the node with text "Tháng này" also holds "4.200.000 ₫" and has no ContentDescription key; the chip is a separate node
@Test fun `huge amount fits at the shrink floor`()        // TextMeasurer, the FinoteLargeTopBarTest.kt:280-300 pattern: "999.999.999.999.999 ₫" at half of amountMedium size, fontScale 2, maxWidth = (320.dp − spacing.md) / 2 → !hasVisualOverflow. The screenshot (Task 5 step 3) checks the component really shrinks
@Test fun `toString hides the amount`()                   // StatItem("Tháng này", 4_200_000).toString() does not contain "4200000"
```

- [ ] **Step 2: Run and confirm they fail.** Expected: compile failure.

- [ ] **Step 3: Add `stat_no_value_cd` to the 4 locales.**

- [ ] **Step 4: Implement `StatItem` and `FinoteStatPair`**, with a preview: two amounts with a `FinoteDeltaChip` badge on the first; first with an amount, second null.

- [ ] **Step 5: Run the tests** — with `--tests "*KonsistTest"`. Expected: all pass.

- [ ] **Step 6: Add the screenshot** `FinoteStatPairScreenshot`, including the huge amount.

- [ ] **Step 7: Commit** — `feat(ui): add stat pair`.

---

### Task 5: Docs, roadmap, references, gate

**Files:**
- Modify: `docs/design-system.md`:
  - group table (~50–51): add `FinoteDeltaChip` (`DeltaTone` in the same file), `FinoteShareBar` (`ShareSegment`), `FinoteSparkline` to `display/`; `FinoteStatPair` (`StatItem`) to `finance/`;
  - component table: 4 rows, signature and "use when" from spec 6 A/B/C/F;
  - sizes table: the 5 new tokens; `barHeight` described as the progress bar;
  - money color rule (~187): a chip colors its amount through `style` with `MoneyKind.Neutral` and an arrow glyph;
  - D3 gap rows: chip items `spacing.xs`; chip beside an amount in a row `spacing.xs`; stat pair label→amount→badge `spacing.xs`, columns `spacing.md`.
- Modify: `docs/roadmap.md` section 5, a row after 20e: `| 20f | \`chore/ds-display-additions\`, \`chore/ds-chart-additions\`, \`chore/ds-fab-section-action\`, \`feature/overview-data\`, \`feature/overview-redesign\`, \`feature/overview-trend\` | UI v2 | | 🔧 Thiết kế lại màn Tổng quan, 6 nhánh. [spec](superpowers/specs/2026-12-16-overview-redesign-design.md), [plan 1](superpowers/plans/2026-12-16-ds-display-additions.md) |`
- Create: reference PNGs under `app/src/screenshotTestDefaultDebug/`

- [ ] **Step 1: Edit the two docs** as listed.

- [ ] **Step 2: Generate references** — `updateDebugScreenshotTestDefaultTestSuite` via `gradle-run`. Expected: success; new PNGs for the 4 screenshots × 3 variants.

- [ ] **Step 3: Open every new PNG** with the Read tool. Check: dark colors; the font-2 chip wraps whole items with "+"/"−" next to its number; the zero chip reads "– Không đổi"; one sign on the negative chip; the sparkline is not clipped; share-bar gaps visible; the huge stat amount shrinks and is not cut. Fix and regenerate if any check fails.

- [ ] **Step 4: Run the full gate** — `qualityGate` via `gradle-run`. Expected: `exit_status` 0.

- [ ] **Step 5: Commit** — `docs: document display additions and add roadmap step 20f` (docs), then `test(ui): add display addition screenshots` (PNGs).

Then the branch goes to `reviewer` (mode branch) before the squash into `dev`; the squash needs the user's yes.
