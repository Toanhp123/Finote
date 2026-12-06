# UI v2 Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Branch 1 of UI v2. It brings the warm hand-built theme, Inter, solid surfaces with hairlines, sentence-case labels, a small dong sign, a fixed nav bar, a large title on the tab roots, and dialogs and sheets drawn in the main window (closes N-37).

**Architecture:** Everything lives in `ui/common/` (theme, layout, overlay, finance). The only feature-level edits are the four tab roots (large title), the two activities (modal host), `TextPage` (delayed focus), and string resources. Screens get the new look from tokens; their layouts change in branch 3.

**Tech Stack:** Kotlin, Jetpack Compose, composeunstyled 2.10.2 (`ModalHost`, `UnstyledDialog`, `UnstyledModalBottomSheet`), Robolectric compose tests, AGP screenshot tests, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-06-ui-v2-design.md`. This plan covers section 5 and "Branch 1" of section 6. V1–V10 are the decision ids of spec section 4.

## Global Constraints

- Branch `feature/ui-v2-foundation`, cut from `dev`. Follow `docs/git-workflow.md`.
- Every implementer invokes `ponytail:ponytail` and `ui-ux-pro-max:ui-ux-pro-max`. Add `compose-state-and-effects` (Tasks 7–10), `using-robolectric-correctly` (any Robolectric test), and `gradle-run` (every Gradle run). Before saying done: `superpowers:verification-before-completion` and the pre-delivery checklist in `ui-ux-pro-max`'s `references/pro-rules.md`.
- Tokens only. No `.dp`, `.sp`, `Color(`, `MaterialTheme`, `TextStyle(` or `Brush.` outside `ui/common/theme/` (rules in `docs/design-system.md`). New tokens go in `ui/common/theme/`.
- Every public `@Composable` in `ui/common/component/` has `@FinotePreviews` and sits in one role subpackage (`DesignSystemKonsistTest`).
- A new `CompositionLocal` goes into `compose_allowed_composition_locals` in `.editorconfig`. A removed one comes out of it.
- Money is `Long` VND. Never log bank content, balances or account numbers.
- Gradle only through `gradle-run`; pass `'.\gradlew.bat'` from Bash. Unit tests: `testDebugUnitTest`. Gate: `qualityGate`.
- Reference screenshots change in almost every task. Do not regenerate them per task. Task 10 regenerates them once. Until then, `testDebugUnitTest` must pass; the screenshot validation task may fail.
- Commits: scope `ui` (`build` for the Haze removal in `libs.versions.toml`, `docs:` for docs). Never add AI attribution. `coder` never commits. The main session commits each task after its review.
- Not in this branch: the 6dp progress bar, the 40dp row icon, field and search hairlines, the dark segmented pill, and the month-change motion of spec section 5. They land with their components in branches 2 and 3.
- Removing Dynamic Color (V5) changes `FinoteTheme(dynamicColor = false) {` to `FinoteTheme {` at about 60 call sites in `app/src/test` and `app/src/screenshotTest`, plus `FinotePreviews.kt`. This is a mechanical replace, done in Task 1.

## Review Focus

- **Switching tabs while a tab root is scrolled:** the list comes back at its old position. The large title must come back collapsed too, not expanded over a scrolled list. Task 7 saves the collapse offset (test `collapse survives save and restore`).
- **Back while a dialog is open over a cash-entry sheet:** only the dialog closes. A second Back closes the sheet's sub-page, not the sheet (Task 9 tests).
- **TalkBack after a quick open and close:** the screen behind must become readable again after the exit ends. It must not stay hidden forever when a dialog is dismissed during its enter (Task 8 test `content is readable again after a dismiss during enter`).
- **200% font:** the nav labels, the large title and amounts with a small dong sign must not clip (Task 6 test `nav bar grows with font scale`, Task 7 test `large title wraps at font scale 2`, Task 10 screenshots).
- **A dong sign in English order (`₫12,450,000`) and in amounts that shrink to fit:** the small sign stays at 60% of the number (Task 5 tests on both orders; Task 10 long-amount screenshot).

---

### Task 1: Warm hand-built scheme, Dynamic Color off

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/color/BrandColors.kt`, `.../theme/color/FinoteColors.kt`, `.../theme/FinoteTheme.kt`, `.../component/preview/FinotePreviews.kt`
- Modify: every `FinoteTheme(dynamicColor = false)` call in `app/src/test` and `app/src/screenshotTest`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/ContrastTest.kt`

**Interfaces:**
- Produces: `FinoteTheme(darkTheme: Boolean = isSystemInDarkTheme(), content)` with no `dynamicColor`. `FinoteColors` gains `raised: Color`, `fill: Color`, `hairline: Color`, and `fun onSwatch(swatch: Color): Color`. Secondary text is `scheme.onSurfaceVariant`, accent is `scheme.primary`, and accent soft is `scheme.primaryContainer`. The plan adds no separate tokens for these three.
- `hero` and `glass` stay in this task so the build stays green. Task 2 removes them.

- [ ] **Step 1: Write the failing contrast tests** in `ContrastTest`. Keep the money, warning, category and palette tests. Add the cases below for both modes (`modes` stays `false to LightBrandScheme, true to DarkBrandScheme`):

```kotlin
@Test fun `text reads on every surface`() // onSurface and onSurfaceVariant ≥ TEXT on background, card, raised, fill
@Test fun `accent reads on accent soft`() // scheme.primary on scheme.primaryContainer ≥ TEXT
@Test fun `focus and error indicators read on surfaces`() // scheme.primary and scheme.error ≥ GRAPHIC on card, raised, background
@Test fun `outline stays a control color`() // scheme.outline ≥ GRAPHIC on card, raised, background
@Test fun `fill steps from every surface it sits on`() // ratio(fill, x) ≥ FILL_STEP for x in background, card, raised; FILL_STEP = 1.08f
@Test fun `swatch tick reads on every palette color`() // ratio(colors.onSwatch(c), c) ≥ GRAPHIC for c in CategoryPalette
@Test fun `badge reads on the selected nav pill`() // ring or dot ≥ GRAPHIC on scheme.primaryContainer (replaces the "primary" and "glass" keys of the old badge test; keep "card")
```

- [ ] **Step 2: Run** `testDebugUnitTest --tests "*ContrastTest"`. Expected: FAIL (no `raised`, `fill`, `onSwatch`).

- [ ] **Step 3: Replace the seed schemes** in `BrandColors.kt` with hand-built `lightColorScheme(...)` and `darkColorScheme(...)` from spec section 5. Remove the "Generated with material-color-utilities" comment. Starting values:

| Role | Light | Dark |
|---|---|---|
| `background`, `surface`, `surfaceContainer`, `surfaceDim` | `#F6F6F3` | `#121211` |
| `surfaceContainerLowest`, `surfaceContainerLow` (card) | `#FFFFFF` | `#1C1C1A` |
| `surfaceContainerHigh`, `surfaceBright` (raised) | `#FFFFFF` | `#252522` |
| `surfaceContainerHighest`, `surfaceVariant` (fill) | `#ECECE6` | `#2E2E2B` |
| `onSurface`, `onBackground` | `#141413` | `#F2F2EE` |
| `onSurfaceVariant` | `#5E5E58` | `#A5A59E` |
| `primary`, `surfaceTint` | `#006A6A` | `#5CCFC6` |
| `onPrimary` | `#FFFFFF` | `#003735` |
| `primaryContainer`, `secondaryContainer` | `#D7ECEA` | `#173A38` |
| `onPrimaryContainer`, `onSecondaryContainer` | `#004F4F` | `#9EEDE6` |
| `outline` | `#78786F` | `#8E8E86` |
| `outlineVariant` | `#DCDCD5` | `#3A3A36` |
| `inverseSurface` / `inverseOnSurface` | `#2E2E2B` / `#F2F2EE` | `#E6E6E1` / `#2E2E2B` |
| error roles, `tertiary*`, `scrim`, `*Fixed*` | today's values | today's values |

The fill values differ from the mockup on purpose: they give the 1.08 step that the mockup lacks. Tune any value until `ContrastTest` passes, and keep the money colors (`LightIncome` … `DarkWarning`) unchanged. Update the comment above them: they no longer need to "keep their hue under Dynamic Color".

- [ ] **Step 4: Rebuild `finoteColors(scheme, isDark)`.** Set `background = scheme.background`, `card = scheme.surfaceContainerLowest`, `raised = scheme.surfaceContainerHigh`, `fill = scheme.surfaceContainerHighest`. Set `hairline` to `#1C1C14` at 8% alpha in light and `#FFFFF0` at 9% in dark. `onSwatch(swatch)` returns `#FFFFFF` or `#141413`, whichever has the higher contrast on `swatch`. Delete the comment that says these colors "follow scheme, so they change with Dynamic Color".

- [ ] **Step 5: Drop Dynamic Color.**
  - Remove `dynamicColor` and the `dynamic*ColorScheme` branch from `FinoteTheme`.
  - Replace `FinoteTheme(dynamicColor = false)` with `FinoteTheme` in every file found by `grep -rl "dynamicColor = false" app/src`.

- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 7: Commit** `feat(ui): hand-built warm color scheme, drop Dynamic Color`.

---

### Task 2: Solid surfaces and hairlines; Haze, glass and hero removed

**Files:**
- Delete: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/glass/HazeLocals.kt` (the `glass` package goes away)
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/display/RaisedSurface.kt`
- Modify:
  - Theme: `.../theme/color/FinoteColors.kt`, `.../theme/FinoteBrushes.kt`, `.../theme/FinoteTheme.kt`, `.../theme/FinoteSizes.kt`.
  - Components: `.../component/display/FinoteCard.kt`, `.../display/FinoteListDivider.kt`, `.../overlay/FinoteBottomSheet.kt`, `.../overlay/FinoteDialog.kt` (`DialogCard`), `.../overlay/FinoteSnackbar.kt`, `.../layout/FinoteNavBar.kt`, `.../layout/FinoteScaffold.kt`, `.../finance/BalanceHeroCard.kt`, `.../control/ColorPicker.kt`.
  - The `glass.stroke` callers: `FinoteButton.kt`, `FinoteChip.kt`, `FinoteSearchField.kt`, `FinoteSegmented.kt`, `FinoteTextField.kt`, `cashentry/component/CashKeypad.kt`, `cashentry/component/Selectors.kt`.
  - Build and rules: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `.editorconfig`, `app/src/test/java/io/github/toanhp123/finote/architecture/DesignSystemKonsistTest.kt`, `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/FrameScreenshots.kt`.
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/display/FinoteCardTest.kt`, `ContrastTest.kt`

**Interfaces:**
- Consumes: `FinoteColors.raised`, `.fill`, `.hairline`, `.onSwatch` (Task 1).
- Produces: `internal fun Modifier.raisedSurface(shape: Shape): Modifier` (clip, `colors.raised` fill, hairline border), and `internal fun Modifier.hairlineBorder(shape: Shape): Modifier` (a `sizes.border` border in `colors.hairline`). Both go in `display/RaisedSurface.kt`. `FinoteColors` has no `hero` and no `glass`. `FinoteTheme.brushes`, `FinoteBrushes` and `LocalFinoteBrushes` are gone. `shimmerBrush` stays.

- [ ] **Step 1: Write the failing test** `card draws a hairline` in `FinoteCardTest`. Render `FinoteCard` in light mode, capture it with `captureToImage()`, and assert that the pixel on the card's top edge, horizontally centered, differs from the pixel 2px inside. Without the border, both are white.

- [ ] **Step 2: Run it.** Expected: FAIL.

- [ ] **Step 3: Implement.**
  - `FinoteCard` adds `hairlineBorder(shapes.lg)`. `DialogCard` adds `hairlineBorder(shapes.xl)` and draws `colors.raised`.
  - `finoteGlass` call sites switch to `raisedSurface`. These are `SheetSurface` (`shapes.sheet`), `SnackbarCard` (`shapes.md`) and `FinoteNavBar` (temporary; Task 6 redoes the bar).
  - `FinoteListDivider` and the sheet handle use `colors.hairline`. The handle is a control, so keep it visible: use `scheme.outlineVariant` if `hairline` is too faint by eye.
  - Remove every `LocalHazeState` provider and `hazeSource`.
  - Every `colors.glass.stroke` becomes `FinoteTheme.scheme.outline`. This is the same value as today, so the components look unchanged until branch 2 restyles them.
  - `BalanceHeroCard` loses the gradient. It draws `colors.card` with `hairlineBorder`. The label and the amount use `scheme.onSurface`, `HeroChip` uses `colors.fill` with `scheme.onSurface` text, and the KDoc stops talking about the gradient. Its layout stays; branch 2 changes it.
  - `ColorPicker`'s tick uses `colors.onSwatch(color)`.

- [ ] **Step 4: Remove the leftovers.**
  - In `FinoteColors`: `HeroColors`, `GlassColors`, `hero`, `glass`.
  - In theme: `FinoteBrushes`, `finoteBrushes`, `LocalFinoteBrushes`, `FinoteTheme.brushes`, and `sizes.glassBlur`.
  - Haze in `libs.versions.toml` (version and both libraries) and in `app/build.gradle.kts`.
  - In `.editorconfig`: `LocalFinoteBrushes`, `LocalBlurEnabled`, `LocalHazeState`.
  - In `DesignSystemKonsistTest`: the `HAZE` constant and `"glass"` from the role packages.
  - The `LocalBlurEnabled` use in `FrameScreenshots.kt`.
  - The `ContrastTest` cases for hero and glass.

  Afterwards, `grep -rn "haze\|Haze\|glass\|brushes\.\|\.hero" app/src gradle` must return nothing except `shimmerBrush` and unrelated words.

- [ ] **Step 5: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 6: Commit** `feat(ui): solid raised surfaces with hairlines, remove Haze and the hero gradient`.

---

### Task 3: Inter and the v2 type scale

**Files:**
- Create: `app/src/main/res/font/inter_regular.ttf`, `inter_medium.ttf`, `inter_semibold.ttf`, `inter_bold.ttf`, and `third_party/inter/OFL.txt`
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/theme/FinoteTypography.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/theme/FinoteTypographyTest.kt` (new)

**Interfaces:**
- Produces:
  - `FinoteTypography.material`, all 15 roles on Inter with Material's default sizes and weights.
  - New tokens `largeTitle` (29/36 w700, letterSpacing −0.5sp), `rowTitle` (15/21 w500), `rowSubtitle` (13/18 w400) and `sectionLabel` (13/18 w600).
  - Amount styles `amountLarge` 35/42 w700, `amountMedium` 20/28 w600, `amountSmall` 15/20 w600, all `tnum` on Inter.
  - `currencySign: SpanStyle = SpanStyle(fontSize = 0.6.em)`.
  - No token carries a color.

- [ ] **Step 1: Get the font.** Downloading needs the user's OK. Ask the user to approve the Inter 4.1 release zip from `github.com/rsms/inter/releases` (SIL OFL). Unpack it into an empty folder in the scratchpad. Copy the four static TTFs from `extras/ttf/` (`Inter-Regular`, `-Medium`, `-SemiBold`, `-Bold`) under the lowercase names above, and `LICENSE.txt` as `third_party/inter/OFL.txt`. Inter documents full Vietnamese and `tnum` support. Before copying, open one TTF in a viewer or with `fontTools` (if the user installs it), and confirm that U+20AB and `ạ ầ ệ ữ ỹ đ` have glyphs.

- [ ] **Step 2: Write the failing tests** in `FinoteTypographyTest` (plain JUnit, no Robolectric needed):

```kotlin
@Test fun `every style uses Inter`() // all 15 material roles + 4 new tokens + 3 amount styles: fontFamily == Inter
@Test fun `body text leaves room for diacritics`() // bodyLarge, bodyMedium, bodySmall, rowSubtitle: lineHeight.value / fontSize.value >= 1.4f
@Test fun `amounts use tabular figures`() // amountLarge/Medium/Small.fontFeatureSettings == "tnum"
@Test fun `v2 sizes`() // largeTitle 29/36, rowTitle 15/21, sectionLabel 13/18, amountLarge 35/42, amountMedium 20/28, amountSmall 15/20
@Test fun `bodyLarge keeps the Material weight`() // FontWeight.Normal
```

- [ ] **Step 3: Run them.** Expected: FAIL.

- [ ] **Step 4: Implement.**
  - `internal val Inter = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), …Medium, …SemiBold, …Bold)`.
  - `material` is `Typography()` with `fontFamily = Inter` on every role. `bodySmall` line height becomes 17sp (Material's 16 is under 1.4).
  - The amount helper takes Inter.

- [ ] **Step 5: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 6: Commit** `feat(ui): bundle Inter and the v2 type scale`.

---

### Task 4: Sentence-case labels

**Files:**
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-en/strings.xml`, `app/src/main/java/io/github/toanhp123/finote/ui/common/component/display/FinoteSection.kt`, and every place that draws one of the nine keys below outside `FinoteSection` (find with `grep -rn "settings_group_\|capture_group_\|keyword_rules_section_" app/src/main/java`)
- Test: `app/src/test/java/io/github/toanhp123/finote/architecture/StringCaseTest.kt` (new)

**Interfaces:**
- Consumes: `typography.sectionLabel` (Task 3).

- [ ] **Step 1: Write the failing test** `no label is written in capitals`. Read `src/main/res/values/strings.xml` and `src/main/res/values-en/strings.xml` relative to the module directory. Fail on any `<string>` whose letters number at least 3 and are all uppercase, and name each such key in the message. `ja` and `zh-rCN` are skipped because they have no case.

- [ ] **Step 2: Run it.** Expected: FAIL, listing the 9 keys (the spec's "10" was a miscount).

- [ ] **Step 3: Rewrite the strings.**

| Key | vi | en |
|---|---|---|
| `settings_group_capture` | Tự động ghi | Automatic capture |
| `capture_group_access` | Quyền truy cập | Access |
| `capture_group_patterns` | Mẫu nhận diện | Recognition patterns |
| `capture_group_banks` | Ngân hàng được hỗ trợ | Supported banks |
| `capture_group_ad_keywords` | Từ khóa quảng cáo | Ad keywords |
| `settings_group_accounts` | Tài khoản | Accounts |
| `settings_group_categories` | Danh mục | Categories |
| `keyword_rules_section_user` | Luật của bạn | Your rules |
| `keyword_rules_section_system` | Luật có sẵn | Built-in rules |

- [ ] **Step 4: Apply V8 to group labels.**
  - `FinoteSection`'s title uses `typography.sectionLabel` in `scheme.onSurfaceVariant`.
  - Any other place that draws these keys gets the same style and color.
  - No code may uppercase them, so search those call sites for `uppercase(` and `textTransform`.

- [ ] **Step 5: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 6: Commit** `fix(ui): group labels in sentence case`.

---

### Task 5: Small dong sign in large amounts (V9)

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/finance/MoneyText.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/finance/MoneyAnnotatedTest.kt` (new)

**Interfaces:**
- Consumes: `typography.currencySign`, `typography.amountMedium` (Task 3).
- Produces: `internal fun moneyAnnotated(text: String, signStyle: SpanStyle?): AnnotatedString`.

- [ ] **Step 1: Write the failing tests** (plain JUnit):

```kotlin
private val sign = SpanStyle(fontSize = 0.6.em)
@Test fun `sign after the number gets the span`() // "12.450.000 ₫": one span, start = text.indexOf('₫'), end = start + 1, item == sign
@Test fun `sign before the number gets the span`() // "₫12,450,000": one span at 0..1
@Test fun `null style leaves the text plain`() // spanStyles.isEmpty(), text unchanged
@Test fun `text without the sign stays plain`() // "12.450.000": spanStyles.isEmpty()
```

- [ ] **Step 2: Run them.** Expected: FAIL.

- [ ] **Step 3: Implement.**
  - `moneyAnnotated` puts `signStyle` on each U+20AB.
  - `MoneyText` passes `typography.currencySign.copy(color = scheme.onSurfaceVariant)` when `style.fontSize >= typography.amountMedium.fontSize`, and `null` otherwise.
  - The sign size is in `em`, so `shrinkToFit` auto-size scales it with the number.
  - Update the KDoc with one line about the sign.

- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 5: Commit** `feat(ui): smaller secondary dong sign in large amounts`.

---

### Task 6: Fixed bottom nav bar and scaffold

**Files:**
- Modify: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteNavBar.kt`, `.../layout/FinoteScaffold.kt`, `.../theme/FinoteSizes.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteNavBarTest.kt` (new)

**Interfaces:**
- Consumes: `raisedSurface`, `colors.hairline` (Task 2).
- Produces: the same `FinoteNavBar(items, selectedIndex, onSelect, modifier)` and `FinoteScaffold(...)` signatures. `sizes.navBarHeight` becomes 64dp and is used as a **minimum**. `sizes.navItemHeight` becomes the pill height, 32dp. `FinoteScaffold` passes `PaddingValues(bottom = 0)` to content when a bottom bar is shown, and the system bar inset when it is not.

- [ ] **Step 1: Write the failing tests** (Robolectric):

```kotlin
@Test fun `each tab shows its label`() // onNodeWithText("Home").assertIsDisplayed() for all four preview items
@Test fun `selected tab is marked selected`() // onAllNodes(isSelectable())[1].assertIsSelected()
@Test fun `badge tab announces new`() // content description contains the nav_item_new_cd text for the badged tab
@Test fun `nav bar grows with font scale`() // at fontScale 2f (LocalDensity override), bar height > 64dp and every label isDisplayed
@Test fun `label is read once`() // onAllNodesWithText("Home", useUnmergedTree = false).fetchSemanticsNodes().size == 1
```

- [ ] **Step 2: Run them.** Expected: FAIL (no visible labels today).

- [ ] **Step 3: Implement the bar.**
  - A `Column` with `raisedSurface(RectangleShape)`. Its top hairline is a `sizes.border` line in `colors.hairline`, without a full border.
  - Below the hairline: a `Row` with `heightIn(min = sizes.navBarHeight)`, then `navigationBarsPadding()` inside, so the fill runs under the system bar.
  - Each tab is a `Column` centered in a full-height `selectable` with `Role.Tab`. It holds a pill (`navItemWidth` × `navItemHeight`, `shapes.full`, `scheme.primaryContainer` when selected) with the icon (tint `scheme.primary` when selected, else `scheme.onSurfaceVariant`), then the label.
  - The label is `labelMedium`, `FontWeight.SemiBold` and `onSurface` when selected, else `onSurfaceVariant`. It has `maxLines = 1`.
  - The ripple stays on the pill. The badge stays as today, on the icon.
  - The tab's `contentDescription` stays as today, and the label `Text` uses `clearAndSetSemantics {}` so it is not read twice.
  - Update the KDoc: the bar is fixed, not floating.

- [ ] **Step 4: Implement the scaffold.**
  - `Column(fillMaxSize, background, statusBarsPadding) { topBar(); Box(weight(1f)) { content(...); snackbar aligned BottomCenter with padding md }; bottomBar?.invoke() }`.
  - With no bottom bar, the snackbar also adds the system nav inset.
  - Remove the "margin counts twice" math and the KDoc about running behind the bar.

- [ ] **Step 5: Run** `testDebugUnitTest`. Expected: PASS. Check that screens using `contentPadding` still compile; their bottom padding is now 0 with the bar, which is correct.

- [ ] **Step 6: Commit** `feat(ui): fixed bottom nav bar with labels`.

---

### Task 7: Large collapsing title on the tab roots

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteLargeTopBar.kt`
- Modify: `ui/overview/OverviewScreen.kt`, `ui/transactions/TransactionListScreen.kt`, `ui/budget/BudgetScreen.kt`, `ui/settings/SettingsScreen.kt` (each swaps its `FinoteTopBar` for the large one and adds `Modifier.nestedScroll(collapse.connection)` on its root `Column`)
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/layout/FinoteTitleCollapseTest.kt`, `.../layout/FinoteLargeTopBarTest.kt` (new)

**Interfaces:**
- Consumes: `typography.largeTitle` (Task 3).
- Produces:
  - `@Stable class FinoteTitleCollapse`. It has `var maxOffsetPx: Float` (set by the bar from the measured height of the large title block), `val offsetPx: Float` (0 = expanded, `maxOffsetPx` = collapsed), `val fraction: Float` (0..1), and `val connection: NestedScrollConnection`.
  - `@Composable fun rememberFinoteTitleCollapse(): FinoteTitleCollapse`, saved with `rememberSaveable` (it keeps `offsetPx`).
  - `@Composable fun FinoteLargeTopBar(title: String, collapse: FinoteTitleCollapse, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {})`.

- [ ] **Step 1: Write the failing pure tests** in `FinoteTitleCollapseTest` (plain JUnit; snapshot state works on the JVM). Use `maxOffsetPx = 100f`:

```kotlin
@Test fun `scrolling up collapses first`() // onPreScroll(Offset(0f,-30f)) returns Offset(0f,-30f); offsetPx == 30f; fraction == 0.3f
@Test fun `collapse stops at the max`() // pre-scroll -150 → consumed -100, offsetPx 100
@Test fun `scrolling down expands only with leftover`() // from offset 100: onPreScroll(Offset(0f,40f)) consumes 0; onPostScroll(consumed=Zero, available=Offset(0f,40f)) consumes 40, offsetPx 60
@Test fun `a smaller max clamps the offset`() // offset 100, then maxOffsetPx = 50 → offsetPx 50
```

- [ ] **Step 2: Write the failing UI tests** in `FinoteLargeTopBarTest` (Robolectric):

```kotlin
@Test fun `exactly one heading at any collapse`() // onAllNodes(isHeading()) size 1 when expanded, and after a LazyColumn swipeUp that fully collapses
@Test fun `large title wraps at font scale 2`() // long title at fontScale 2f: the large title node is displayed and its height > one line; nothing ellipsized (no "…" in text layout: use TextLayoutResult.hasVisualOverflow == false)
@Test fun `collapse survives save and restore`() // StateRestorationTester: collapse fully, emulateSavedInstanceStateRestore, offsetPx == maxOffsetPx
```

- [ ] **Step 3: Run them.** Expected: FAIL.

- [ ] **Step 4: Implement.**
  - The bar is a `Column`. Its first row is today's small bar layout (`touchTarget` min height, actions at the end) with the small title at `alpha = fraction`. Below that sits the large title block (`largeTitle`, `onSurface`, horizontal padding `lg`, bottom padding `sm`). It is placed with a `layout {}` modifier that reports `height = measured − offsetPx` and clips, and it feeds `maxOffsetPx` from the measured height. There is no fixed height anywhere.
  - Exactly one of the two titles carries `heading()` and the text in semantics: the large one while `fraction < 0.5`, the small one after. The other uses `clearAndSetSemantics {}`.
  - The connection consumes upward pre-scroll and downward post-scroll only.

- [ ] **Step 5: Swap the four tab roots.** Each makes `val collapse = rememberFinoteTitleCollapse()`, adds `Modifier.nestedScroll(collapse.connection)` on its root `Column`, and calls `FinoteLargeTopBar(title = stringResource(R.string.tab_*), collapse = collapse, actions = <today's actions>)`. Every other screen keeps `FinoteTopBar`.

- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS, including the existing `OverviewScreenTest` and screen tests that look for the title text.

- [ ] **Step 7: Commit** `feat(ui): large collapsing title on the tab roots`.

---

### Task 8: Overlays in the main window (N-37, part 1)

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/overlay/FinoteModalHost.kt`
- Modify:
  - `.../overlay/FinoteDialog.kt` and `.../overlay/FinoteBottomSheet.kt` (`ModalSheet`): each counts itself open.
  - `app/src/main/java/io/github/toanhp123/finote/MainActivity.kt` and `.../ui/cashentry/CashEntryActivity.kt`: wrap the content in the host.
  - `.editorconfig`: add `LocalOverlayTracker`.
  - `ui/navigation/SheetSceneStrategy.kt`: KDoc only. The sheet no longer "opens its own modal window".
  - Every Robolectric test that shows a real overlay: wrap its content in `FinoteModalHost`. Find them with `grep -rln "FinoteDialog\|FinoteBottomSheet\|ModalSheet\|FinoteDatePicker\|TagEditDialog\|EditTransaction\|CashEntry" app/src/test`, and keep only those whose content shows an overlay. At least `FinoteBottomSheetTest`, `EditTransactionHostTest`, `CashEntrySavePinnedTest` and `ParentPickerSheetTest`.
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/overlay/FinoteModalHostTest.kt` (new)

**Interfaces:**
- Produces:
  - `@Composable fun FinoteModalHost(modifier: Modifier = Modifier, content: @Composable () -> Unit)`. It wraps composeunstyled `ModalHost`, so every `Modal` below takes the in-window `PortalModal` path.
  - `@Stable internal class OverlayTracker { var openCount: Int }` (a `mutableIntStateOf`), and `internal val LocalOverlayTracker = staticCompositionLocalOf<OverlayTracker?> { null }`.
  - `@Composable internal fun CountAsOpenOverlay()`: a `DisposableEffect` that adds 1 to the tracker and subtracts it on dispose. With no tracker it does nothing.
  - `internal const val MODAL_HOST_CONTENT_TAG = "finoteModalHostContent"`.

- [ ] **Step 1: Write the failing tests** in `FinoteModalHostTest` (Robolectric, inside `FinoteTheme { FinoteModalHost { Box { Text("Behind"); <overlay> } } }`):

```kotlin
@Test fun `dialog draws in the main window`() // dialog visible: onNode(isDialog()).assertExists(); rule.onAllNodes(isRoot()).fetchSemanticsNodes().size == 1
@Test fun `sheet draws in the main window`() // same for FinoteBottomSheet
@Test fun `content behind an open dialog is hidden from accessibility`() // onNodeWithTag(MODAL_HOST_CONTENT_TAG, useUnmergedTree = true).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
@Test fun `content stays hidden until the exit ends`() // set visible=false; mainClock.autoAdvance=false; advanceTimeByFrame(): still hidden; advanceTimeBy(1000): not hidden (keyNotDefined)
@Test fun `closing a dialog over a sheet keeps content hidden`() // both open, close dialog, settle: still hidden; close sheet, settle: not hidden
@Test fun `content is readable again after a dismiss during enter`() // show then hide in the same frame, settle: not hidden
```

- [ ] **Step 2: Run them.** Expected: FAIL (no host).

- [ ] **Step 3: Implement the host.**
  - `ModalHost(modifier) { CompositionLocalProvider(LocalOverlayTracker provides tracker) { Box(Modifier.testTag(MODAL_HOST_CONTENT_TAG).semantics { if (tracker.openCount > 0) hideFromAccessibility() }) { content() } } }`.
  - The library's `PortalHost` draws the portal entries as siblings after `content()`, so the overlays themselves are not hidden.
  - Add a `@FinotePreviews` preview, because the composable is public.

- [ ] **Step 4: Count open overlays.**
  - Call `CountAsOpenOverlay()` as the first line inside `UnstyledDialog`'s content lambda in `FinoteDialog`, and inside `Sheet { … }` in `ModalSheet`.
  - The library keeps that content composed until its exit animation ends, so the count drops only then.
  - Do not call it on the `LocalInspectionMode` paths.

- [ ] **Step 5: Wrap the roots.** Both activities do `FinoteTheme { FinoteModalHost { … } }`. Wrap the overlay tests listed above the same way.

- [ ] **Step 6: Run** `testDebugUnitTest`. Expected: PASS, including every existing `FinoteBottomSheetTest` case (keyboard, footer, scrim tap, Back) now on the portal path. If an IME test fails, apply the fallback from spec section 6 item 5: `offsetForIme = false` with `imePadding()` alone. Say so in the task report.

- [ ] **Step 7: Commit** `feat(ui): draw dialogs and sheets in the main window`.

---

### Task 9: Back for dialogs, delayed focus (N-37, part 2)

**Files:**
- Create: `app/src/main/java/io/github/toanhp123/finote/ui/common/component/overlay/FocusAfterOpen.kt`
- Modify: `.../overlay/FinoteDialog.kt`, `.../overlay/TagEditDialog.kt`, `app/src/main/java/io/github/toanhp123/finote/ui/cashentry/component/TextPage.kt`
- Test: `app/src/test/java/io/github/toanhp123/finote/ui/common/component/overlay/FinoteDialogTest.kt` (new), `FinoteBottomSheetTest.kt`

**Interfaces:**
- Consumes: `FinoteModalHost` (Task 8).
- Produces: `suspend fun FocusRequester.requestFocusAfterOpen()`. It waits two frames (`withFrameNanos` twice), so the keyboard does not start in the overlay's first frame, then calls `requestFocus()`.

- [ ] **Step 1: Write the failing tests** (Robolectric, inside `FinoteModalHost`, using `Espresso.pressBack()` like `FinoteBottomSheetTest`):

```kotlin
// FinoteDialogTest
@Test fun `back closes the dialog`() // visible dialog, pressBack → onDismiss called once
@Test fun `back over a sheet closes only the dialog`() // sheet + dialog visible, pressBack → dialog dismiss 1, sheet dismiss 0
@Test fun `hidden dialog does not take back`() // isVisible=false, a BackHandler under it counts → pressBack reaches it
// FinoteBottomSheetTest
@Test fun `a back handler inside the sheet wins`() // content has BackHandler(enabled=true){ inner++ } → pressBack: inner == 1, dismissCount == 0
```

- [ ] **Step 2: Run them.** Expected: the three dialog tests FAIL (`UnstyledDialog` reacts only to key events). The sheet test should PASS already, because it pins today's behavior that cash-entry sub-pages rely on.

- [ ] **Step 3: Implement.**
  - Inside `FinoteDialog`'s `DialogPanel` content, add `BackHandler(enabled = isVisible) { onDismiss() }`. It is registered after the screen's handlers, so it wins.
  - `TagFields` and `TextPage` replace `requestFocus()` with `requestFocusAfterOpen()`. `TagFields` keeps its preview guard.

- [ ] **Step 4: Run** `testDebugUnitTest`. Expected: PASS.

- [ ] **Step 5: Commit** `fix(ui): back closes dialogs, focus waits for the overlay to open`.

---

### Task 10: Design doc, screenshots, gate

**Files:**
- Modify: `docs/design-system.md`, `docs/roadmap.md`, all changed PNGs under `app/src/screenshotTestDefaultDebug/reference/`
- Modify: `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/DisplayScreenshots.kt` (one long-amount `MoneyText` case at `amountLarge` with `shrinkToFit` in a narrow box)

- [ ] **Step 1: Rewrite `docs/design-system.md` for v2.**
  - Token table: new color roles, hand-built scheme, `raised`/`fill`/`hairline`/`onSwatch`, Inter and the new type tokens, `currencySign`, nav sizes.
  - Remove the hero, glass, brushes and Dynamic Color lines, and the whole "Blur" section.
  - Add an "Overlays" section: `FinoteModalHost` at each activity root and in overlay tests; in-window portal; dialog `BackHandler`; overlay count and hidden background; `requestFocusAfterOpen`; `InlineOverlay` for previews only.
  - Add a line on sentence-case labels, and the large title on tab roots only.
  - Remove "Modal blur is unverified" from Known risks.

- [ ] **Step 2: Update the roadmap.** Strike N-37 in `docs/roadmap.md` section 6, using its done format, with a pointer to this branch.

- [ ] **Step 3: Add the long-amount screenshot case,** then run `updateDebugScreenshotTestDefaultTestSuite`. Open every changed PNG. Light and dark Overview, Transactions, Budget, Settings, the nav bar, a sheet, a dialog and the long amount must look like spec section 5: warm surfaces, hairlines, no outlines on cards, Inter, a small dong sign, and no clipped text at the font-scale previews. Fix and rerun until they do.

- [ ] **Step 4: Run** `qualityGate` and read its summary. Expected: `exit_status` 0.

- [ ] **Step 5: Commit** `docs: design system for UI v2 foundation` (docs), then `test(ui): screenshot references for UI v2 foundation` (PNGs and the new case).

---

### Task 11: Device checks (the user runs these before the squash)

No code. The main session gives the user these checks and waits for the results:

1. **Jank.** On the user's device, a cold start and then each of: open and close a dialog (delete transaction), the cash-entry sheet, the date picker and the tag dialog. Run `adb shell atrace -t 40 gfx view wm am dalvik input res sched -a io.github.toanhp123.finote.debug` and `adb shell dumpsys gfxinfo io.github.toanhp123.finote.debug framestats`. It passes when no frame is over 16 ms around an open or close. If frame 1 is still over 16 ms, report what it spends its time on; per the spec, the next plan looks at composing the content then.
2. **Keyboard.** Cash-entry text page, budget form, tag dialog, at 100% and 200% font. Nothing jumps twice, and the footer stays above the keyboard.
3. **Back.** Predictive back on: a dialog over the cash-entry sheet closes alone; a sub-page closes before the sheet.
4. **TalkBack.** With a dialog open, swiping does not reach the screen behind. After it closes, it does.

A failure goes back to `coder` as a fix on this branch. Then the `reviewer` pass, then the squash into `dev` with the user's OK.
