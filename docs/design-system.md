# Design system

Binding for every human and agent that writes UI in this repo. Machines enforce most rules. A rule that only a human can check is listed in `docs/architecture.md`, "Rules only `reviewer` can check", and repeated here.

Everything lives in `ui/common/`. A feature screen in `ui/<feature>` draws with tokens and shared components only.

## Tokens

Code outside `ui/common/theme/` reads tokens through `FinoteTheme`. It never calls `MaterialTheme`, never writes `Color(...)`, `.dp`, `.sp`, `TextStyle(...)`, `RoundedCornerShape(...)`, or `Brush.`.

| Token | File in `ui/common/theme/` (colors in `color/`) | Call |
|---|---|---|
| M3 color role | `FinoteTheme.kt` | `FinoteTheme.scheme.surface` |
| Income, expense, transfer | `color/FinoteColors.kt` (values in `color/BrandColors.kt`) | `FinoteTheme.colors.income.color` (also `onColor`, `container`, `onContainer`) |
| Warning (near a limit) | `color/FinoteColors.kt` (values in `color/BrandColors.kt`) | `FinoteTheme.colors.warning.color` (same four roles; `ContrastTest` checks it as text on `card`) |
| Surface ladder | `color/FinoteColors.kt` | `FinoteTheme.colors.background` (screen, warm off-white `#F6F6F3` / dark `#121211`), `.card` (cards, `surfaceContainerLowest`), `.raised` (sheets, dialogs, nav bar; `surfaceContainerHigh`), `.fill` (chips, inputs, tracks, tiles; `surfaceContainerHighest`, steps off all three surfaces) |
| Hairline | `color/FinoteColors.kt` | `FinoteTheme.colors.hairline`: one 1dp divider and outline color per mode, a translucent warm dark (light) or warm light (dark) so it reads on every surface. Not a scheme role |
| On a swatch | `color/FinoteColors.kt` | `FinoteTheme.colors.onSwatch(swatch)`: the tick or icon color (white or near-black, whichever contrasts more) that sits on a user-picked palette color |
| Badge colors | `color/FinoteColors.kt` | `FinoteTheme.colors.badge` (`scheme.error`), `FinoteTheme.colors.badgeRing` (`scheme.onPrimary`). `ContrastTest` checks the dot against the ring, and each background (`primary`, `raised`, `card`) against the ring or the dot, at 3:1 |
| Disabled alpha | `color/FinoteColors.kt` | `FinoteTheme.colors.disabledAlpha` (0.38) |
| Muted alpha | `color/FinoteColors.kt` | `FinoteTheme.colors.mutedAlpha` (0.6; usable but de-emphasized) |
| Dark flag | `FinoteTheme.kt` | `FinoteTheme.isDark` |
| Text styles | `FinoteTypography.kt` | `FinoteTheme.typography.material.bodyLarge` (Material roles, all Inter), `.largeTitle` 29/36 bold, `.rowTitle` 15/21 medium, `.rowSubtitle` 13/19, `.sectionLabel` 13/18 semibold, `.amountLarge` 35/42, `.amountMedium` 20/28, `.amountSmall` 15/20 |
| Dong sign | `FinoteTypography.kt` | `FinoteTheme.typography.currencySign`: a `SpanStyle` at 0.6em that `MoneyText` puts on the dong sign of an amount at `amountMedium` or larger |
| Spacing | `FinoteSpacing.kt` | `FinoteTheme.spacing.none` 0, `xs` 4, `sm` 8, `md` 12, `lg` 16, `xl` 24, `xxl` 32 |
| Sizes | `FinoteSizes.kt` | `FinoteTheme.sizes.touchTarget`, `.iconMd`, `.avatar`, `.navBarHeight` 64 (a minimum: the bar grows with the font scale), `.navItemHeight` 32 (the selected pill), `.snackbarMinHeight` 40, `.badgeDot` 8dp, `.badgeRing` 2dp (ring width around the dot, added on every side), and more |
| Radii | `FinoteRadii.kt` | `FinoteTheme.radii.md` (`Dp`: `sm` 12, `md` 16, `lg` 20, `xl` 24) |
| Shapes | `FinoteShapes.kt` | `FinoteTheme.shapes.md` (`sm`, `md`, `lg`, `xl`, `full`, `sheet`) |
| Motion | `FinoteMotion.kt` | `FinoteTheme.motion.standard`, `.sheet` (sheet slide: softer spring, `StiffnessMediumLow`), `.emphasized`, `.emphasizedDecelerate`, `.shimmerMillis`, `.standardSize` (spring, `IntSize`), `.expandEnter`, `.expandExit` (rows that open and close under a header: grow down and fade; close faster), `.loadingSpinMillis` 1000, `.pageSlideMillis` 300, `.pageFadeOutMillis` 90, `.pageFadeInMillis` 210, `.pageSlideOffset` (`Dp` 30) |
| Category palette | `color/CategoryColors.kt` | `CategoryPalette` (14 colors; the only colors a user may pick) |

- `FinoteTheme { }` is the root. The color scheme is hand-built in `color/BrandColors.kt`: warm neutrals with a teal accent (`#006A6A`), one light and one dark scheme. There is no Dynamic Color and no wallpaper-derived palette.
- Income, expense, transfer, and warning colors are fixed per mode. Background, card, raised, fill, and hairline come from the scheme.
- The font is Inter, bundled in `res/font/`. Amount styles use tabular figures (`tnum`) so digits line up.
- Labels are sentence case ("Recent activity", not "RECENT ACTIVITY"). `StringCaseTest` fails on an all-capitals label in `vi` and `en`. Do not capitalize with `uppercase()` either.
- `CategoryIcon` takes the category color as `colorArgb: Int` and derives its tile and tint. `ContrastTest` checks every palette color.
- Depth is flat. No shadows, no blur, no gradients. Layers are told apart by color and a hairline: `background`, then `card`, then `raised`. Cards, fields, sheets, dialogs, and the top edge of the nav bar carry a 1dp hairline. No component draws `scheme.outline` as a frame: it stays a 3:1 control color for the switch and the date picker. `Modifier.raisedSurface(shape)` (fill `raised` plus hairline) and `Modifier.hairlineBorder(shape)` in `display/RaisedSurface.kt` draw it (internal, for components).
- The fixed money colors in `color/BrandColors.kt` and `shimmerBrush` in `FinoteBrushes.kt` are `internal` helpers of the theme.

## Components

All are in `ui/common/component/<group>/`, one main component per file; a small type that serves it sits in the same file. `modifier: Modifier = Modifier` is the first optional parameter. Signatures below are shortened.

| Group | What goes there |
|---|---|
| `control/` | Input and actions: `FinoteButton`, `FinoteIconButton`, `FinoteTextField`, `FinoteSearchField`, `FinoteSwitch`, `FinoteSwitchRow`, `FinoteChip`, `FinoteSegmented`, `PickerRow`, `ColorPicker`, `ReorderHandle`, `MonthSwitcher`. `FinoteButtonStyle` is in `FinoteButton.kt` |
| `overlay/` | Layers and messages: `FinoteModalHost`, `FinoteBottomSheet`, `FinoteDialog`, `TagEditDialog`, `FinoteDatePicker`, `FinoteSnackbar` with its state in the same file, helpers `DatePickerDates`, `requestFocusAfterOpen` |
| `layout/` | Screen frame: `FinoteScaffold`, `FinoteTopBar`, `FinoteLargeTopBar` with `FinoteTitleCollapse`, `FinoteNavBar` (`FinoteNavItem` is in the same file) |
| `display/` | Generic display with no finance meaning: `FinoteCard`, `FinoteCardInset`, `FinoteSection`, `FinoteListRow`, `FinoteRowIcon`, `FinoteListDivider`, `FinoteRowList` (with `finoteRowItems`), `FinoteEmptyState`, `FinoteSkeleton`, `FinoteLineChart`, `FinoteColumnChart` (`ChartColumn` is in the same file), `FinoteProgressBar` (`ProgressTone` is in the same file), helper `ListRowLayout` |
| `finance/` | Finance widgets: `BalanceHeroCard`, `NetWorthChangeLine`, `TransactionRow`, `DayHeader`, `MoneyText`, `CategoryIcon` |
| `preview/` | Preview infrastructure: `FinotePreviews` (holds `FinotePreviewSurface`) |

A component file sits directly in one group. No group has a sub-group. `DesignSystemKonsistTest` checks this.

| Component | Signature | Use when |
|---|---|---|
| `FinoteScaffold` | `(modifier, topBar, bottomBar?, snackbarState, content: (PaddingValues) -> Unit)` | Root of every screen: a column of `topBar`, the content, then `bottomBar`. The content ends where the bar starts. Its padding is only the system nav bar when `bottomBar` is null |
| `FinoteTopBar` | `(title, modifier, onBack?, actions)` | Screen title, back button, right-side actions. Every screen that is not a tab root |
| `FinoteLargeTopBar` | `(title, collapse: FinoteTitleCollapse, modifier, actions)` | The four tab roots only (Overview, Transactions, Budget, Settings): a small title row over a large title (`largeTitle`) that scrolls away as the list scrolls. Get `collapse` from `rememberFinoteTitleCollapse()` and hang `collapse.connection` on the screen root with `nestedScroll`. Only one of the two titles is a heading for a screen reader |
| `FinoteNavBar` | `(items: List<FinoteNavItem>, selectedIndex, onSelect, modifier)` | Bottom navigation, fixed under the content: a `raised` fill with a top hairline, a label under every icon, the selected tab on a `primaryContainer` pill (`navItemHeight`). At least `navBarHeight` high; it grows with the font scale. Pass it as `bottomBar`. `FinoteNavItem(iconRes, label, hasBadge = false)`: `hasBadge` draws a small dot (`colors.badge`, `sizes.badgeDot`, inside a `colors.badgeRing` ring of `sizes.badgeRing`) at the icon's top-end and the content description becomes "label, new" (`nav_item_new_cd`). See the badge rule below |
| `FinoteModalHost` | `(modifier, content)` | Wrap the screen once per window. See Overlays |
| `FinoteBottomSheet` | `(isVisible, onDismiss, modifier, onDismissComplete, footer?, content)` | Pick or edit something without leaving the screen. `onDismissComplete` runs each time the sheet has settled hidden while `isVisible` is false (also on a hidden first composition), never in previews. `footer` is pinned under the scrolled `content`, for a Save button that must stay visible |
| `FinoteDialog` | `(isVisible, title, confirmText, onConfirm, onDismiss, modifier, text?, isDestructive, dismissText, content?)` | Confirm a destructive or irreversible action. It draws the Cancel and confirm buttons; Back dismisses it; `isDestructive` makes the confirm button red. `content` is one extra control between the text and the buttons, such as a checkbox row |
| `TagEditDialog` | `(isVisible, title, name, color, errorText?, onNameChange, onColorPick, onSave, onDismiss, modifier)` | Name and color a tag. Stateless and free of `domain/tag`: the caller keeps the draft and maps a refusal or a storage failure to `errorText`. Built on `FinoteDialog`; the content scrolls so the field and every swatch stay reachable at a large font |
| `FinoteDatePicker` | `(isVisible, selected: LocalDate, onConfirm: (LocalDate), onDismiss, modifier, onDismissComplete)` | Date input. Never expose `DatePickerState` |
| `FinoteCalendar` | `(selected: LocalDate, onPick: (LocalDate), modifier)` | Bare calendar page without chrome |
| `FinoteButton` | `(text, onClick, modifier, style, enabled, isLoading, leadingIcon?)` | Every button. `style`: `Primary`, `Secondary`, `Ghost`, `Danger` |
| `FinoteIconButton` | `(iconRes, contentDescription, onClick, modifier, enabled)` | Icon-only action. 48dp touch target |
| `FinoteTextField` | `(value, onValueChange, label, modifier, placeholder?, errorText?, maxLength?, singleLine, keyboardOptions, keyboardActions, visualTransformation)` | Text input with label, hint, error, counter. `visualTransformation` shows the value differently (digit grouping for an amount) while `value` stays raw |
| `FinoteSearchField` | `(value, onValueChange, placeholder, modifier, focusRequester: FocusRequester? = null)` | The text field of a search screen: search icon first, a clear button ("Clear") last once there is text, one line. The Search key drops the focus and closes the keyboard. Pass a `focusRequester` to focus it on open. Built on `BasicTextField`, so a feature never needs Material `TextField` |
| `FinoteSwitch` | `(checked, onCheckedChange, modifier, enabled)` | On/off setting. `onCheckedChange = null` draws it only; a `toggleable` parent owns the tap and the label |
| `FinoteSwitchRow` | `(title, checked, onCheckedChange, modifier, indent: Dp = spacing.none)` | A settings row with a title and a switch. The whole row is one `toggleable` target with `Role.Switch`. `indent` as in `FinoteListRow` |
| `FinoteChip` | `(text, selected, onClick, modifier, iconRes?)` | Filter or single choice in a row |
| `ReorderHandle` | `ReorderableCollectionItemScope.(title, onMoveUp: (() -> Unit)?, onMoveDown: (() -> Unit)?, modifier)` | The drag handle of a reorderable row, `sizes.touchTarget` wide. It also carries the "Move up" and "Move down" accessibility actions; null (first or last row) drops that action. The row merges its descendants so the actions reach it |
| `ColorPicker` | `(selected, onPick, modifier)` | Pick one color of `CategoryPalette`; `selected` and `onPick` carry the ARGB int |
| `FinoteSegmented` | `<T>(options, selected, onSelect, label, modifier)` | Pick one of 2-3 options (expense, income, transfer). Four labels do not fit one row at a large font: use a `FlowRow` of `FinoteChip` inside `selectableGroup()` |
| `BalanceHeroCard` | `(label, amount, income, net, modifier)` | One big amount under a label, with income and net chips on `colors.fill`. A plain `card`: no gradient. Every amount is neutral; the words carry the meaning |
| `NetWorthChangeLine` | `(change: Long, modifier, isCompact: Boolean = false)` | How net worth moved against last month: arrow, signed amount, "vs last month". A rise is income-green, a fall expense-red, zero reads "no change". `isCompact` drops the words, for a list row. The line wraps at a large font scale |
| `FinoteCard` | `(modifier, onClick?, contentPadding: Dp = spacing.md, content)` | Group content on a separate surface. A card of rows passes `contentPadding = spacing.none` |
| `FinoteCardInset` | `(modifier, content)` | Non-row content (text, a field, a button) inside a card of rows. Adds the `md` padding the rows add themselves, so a mixed card has one look |
| `FinoteSection` | `(title, modifier, content)` | A settings group: a heading label above a `FinoteCard` that holds the rows |
| `FinoteListRow` | `(title, modifier, subtitle?, leading?, trailing?, onClick?, indent: Dp = spacing.none)` | One list line. It pads itself `md` on every side, after `clickable`, so the ripple reaches the edge of its surface. `indent` moves a nested row in, inside the clickable area. Trailing content drops below the title when the title gets too narrow; the subtitle wraps |
| `FinoteListDivider` | `(hasLeading, modifier, indent: Dp = spacing.none)` | The 1dp divider above a row. Start inset is the title start of the row below it: `md` + `indent` + (`sizes.avatar` + `md` when the row has a leading slot); end inset is `md`. A caller does not place it by hand: use `FinoteRowList` |
| `FinoteRowList` | `(items, modifier, hasLeading = true, indent: ((T) -> Dp)? = null, isShown: (T) -> Boolean = { true }, row)` | A column of rows with a divider between them, none before the first or after the last shown row. `indent` gives the indent of an item's row, so the divider above it starts at that row's title. An item with `isShown` false is not drawn; when that flips, its row and the divider above it grow or fold (`motion.expandEnter` / `expandExit`). Pass the whole list and `isShown`, not a filtered list, or the fold cannot animate. Use it for every list of rows in a card |
| `finoteRowItems` | `LazyListScope.(items, hasLeading = true, key?, indent?, row)` | `FinoteRowList` for a `LazyColumn` |
| `FinoteRowIcon` | `(iconRes, tint, modifier)` | A leading icon for a row, centered in a `sizes.avatar` box. Use it for every leading icon that is not a `CategoryIcon`, so the titles of one list line up |
| `PickerRow` | `(title, isSelected, onClick, modifier, icon: Int? = null, colorArgb: Int = 0, indent: Dp = spacing.none, reserveLeading: Boolean = false)` | A pick in a list: the chosen row shows a check and `selected` semantics. `reserveLeading = true` keeps an empty `sizes.avatar` slot for a row without an icon (a "none" pick), so its title lines up with the other rows |
| `TransactionRow` | `(title, subtitle, amount, kind, iconRes, colorArgb, modifier, fee: Long = 0, isMuted: Boolean = false, onClick?)` | One transaction in a list |
| `DayHeader` | `(day: TransactionDay, today: LocalDate, showNet: Boolean, modifier)` | The heading of one day in a transaction list: "Today", "Yesterday" or the date, and with `showNet` the day's net as `MoneyText`. It pads its own sides and is a heading for a screen reader |
| `CategoryIcon` | `(iconRes, colorArgb, contentDescription?, modifier)` | Category or account tile |
| `MoneyText` | `(amount: Long, kind: MoneyKind, modifier, style, shrinkToFit)` | Every amount on the UI. From `amountMedium` up the dong sign is small (`currencySign`) and in `onSurfaceVariant`; `amountSmall` keeps it full size. `shrinkToFit` shrinks down to 50% for large balances; past that floor the text clips |
| `FinoteSnackbarState` | `rememberFinoteSnackbarState()`, then `suspend show(message, actionLabel?): Boolean` | Transient message. Pass the state to `FinoteScaffold`. `show` returns true when the user pressed the action |
| `FinoteEmptyState` | `(iconRes, title, modifier, message?, action?)` | A list or screen with no data |
| `FinoteSkeleton` | `(modifier, shape)` | Placeholder block while data loads |
| `FinoteProgressBar` | `(fraction: Float, tone: ProgressTone, modifier)` | A thin bar for a share of a limit. `fraction` is clamped to 0..1. `ProgressTone`: `Normal` (`scheme.primary`), `Warning` (`colors.warning`), `Over` (`scheme.error`). It has no semantics: the row that holds it says the state in words |
| `MonthSwitcher` | `(month: YearMonth, isNextEnabled, onPrevious, onNext, modifier)` | Month title between previous and next buttons. The title is a heading |

- Features may import only `Text` and `Icon` from `androidx.compose.material3`. A feature never holds a type of Material 3 or Compose Unstyled. The wrappers keep that state.
- Icons are vector drawables named `ic_<name>.xml`. `material-icons-extended` is not used.
- A component used by one feature only (the cash-entry keypad) lives in `ui/<feature>/component/` and still uses tokens. When a second feature needs it, move it to the matching group in `ui/common/component/`.
- Internal helpers (`FinoteSnackbar`, `raisedSurface`, `hairlineBorder`, `InlineOverlay`, `CountAsOpenOverlay`, `SheetSurface`, `DialogCard`, `DatePickerContent`, `SnackbarCard`) are not API. Do not call them from a feature.

## Usage rules

Konsist enforces these in `DesignSystemKonsistTest`, inside `testDebugUnitTest`:

| # | Rule | Scope |
|---|---|---|
| 1 | No import from `androidx.compose.material3` or Compose Unstyled, except `Text` and `Icon` | `ui/`, not `ui/common/` |
| 2 | No `MaterialTheme`, `Color(`, `Color.<Name>` (except `Transparent`, `Unspecified`), `.dp`, `.sp`, `TextStyle(`, `RoundedCornerShape(`, `Brush.` | `ui/`, not `ui/common/theme/` |
| 3 | No `NumberFormat`, `DecimalFormat`, `String.format(`, `"...".format(` | all production code, not `ui/common/format/` |
| 4 | A file with a public `@Composable` has `@FinotePreviews` | `ui/common/component/` |
| 5 | No `DateTimeFormatter`. Every date is formatted in `ui/common/format/` (locale-aware) | `ui/`, not `ui/common/format/` |

Rule 2 scans comments and strings too. `import` and `package` lines are skipped.

Only `reviewer` can check these. They are also in `docs/architecture.md`:
- D1, D2, and D3 below.
- A `raised` surface (`raisedSurface`) is only for what floats above or sits under the content: the nav bar, sheets, dialogs, the snackbar. Never for content cards, which use `card`.
- The large title is only for the four tab roots. Every other screen uses `FinoteTopBar`.
- Group labels and headings are sentence case.
- Color is never the only signal. An amount has a sign, a transaction has a type icon, an error has text.

### Spacing tiers (D3)

Binds every screen. Use the token of the tier, not the nearest number.

| Tier | Token | Use |
|---|---|---|
| Inside one text block | `xs` 4 | title and subtitle, amount and fee line, amount and share % |
| Inside one row or card | `sm` 8 / `md` 12 | elements stacked in a card (8), icon and text (12), row padding (12), card padding (12) |
| Between separate cards in a list | `md` 12 | transactions, budgets, inbox items |
| Between sections | `xl` 24 | Settings groups, Overview blocks |
| Screen side margin | `lg` 16 | every screen |
| Section heading and its card | `sm` 8 | `FinoteSection` |

### Press feedback (D1)

- Every clickable surface shows the Material ripple, clipped to its own shape and reaching its edge. Press never scales or moves the surface: no `scale`, no size change.
- The ripple matches what the user sees. A round swatch has a round ripple. When the touch target is larger than the visible pill (nav item, chip), keep the 48dp target on the outer box and draw the indication on the pill through a shared `MutableInteractionSource`.
- A row in a `LazyColumn` keeps its side margin inside the row, after `clickable`, not as `contentPadding` of the list.

### Lists of rows (D2)

- A row inside a list card fills the card's width. The card clips the ripple at its rounded corners. `FinoteListRow` pads itself `md` on all sides.
- Between rows sits a 1dp `FinoteListDivider`, inset at the start to line up with the title of the row below it (that row's `indent` and leading slot count) and at the end by `md`. No divider before the first row or after the last. Rows of one list share one leading width: a leading icon that is not a `CategoryIcon` goes in `FinoteRowIcon`, and either every row of the list has a leading slot or none does.
- A list of rows is always drawn by `FinoteRowList` or `finoteRowItems`. They draw the dividers from the list of items, so no screen can forget one. Never wrap rows in a hand-made `Column` with dividers.
- A `FinoteSection` card has zero content padding. Non-row content in the same card (text, a field, a button) goes in `FinoteCardInset`.
- A sheet or dialog that pads its content lets its rows break out of that padding, or drops the padding for the row list. Breaking out is `Modifier.escapeSidePadding(<the parent's side padding>)` on the list, plus `indent = <side padding> - md` on every row and in the list's `indent`, so the row titles line up with the text around them.
- In a form sheet or form screen whose content can outgrow the screen, Save sits outside the scrolled area (`FinoteBottomSheet` `footer`) and stays visible.

For checks this doc does not cover, use `ui-ux-pro-max`.

Badge rule: a nav tab flags "something new" only with `FinoteNavItem.hasBadge`, a dot with no number. The dot is never the only signal: the tab's content description gets the "new" suffix, and the screen the tab opens says what is new in text. Clear it when the user opens what it points to. Every badge dot, in the nav bar or a row, is `colors.badge` inside a `colors.badgeRing` ring.

Every component must also:
- Show every relevant state: normal, pressed, disabled, error, loading.
- Keep a 48dp touch target, the right `Role`, and a `contentDescription` from `strings.xml`.
- Survive font scale 200%. No clipped amount, no hidden title.

## Add a token or a component

Token:
1. Put it in the matching class in `ui/common/theme/` (`FinoteSizes`, `FinoteSpacing`, and so on). Every token group is its own class in its own file.
2. Expose it through `FinoteTheme` if it is a new group.
3. A constant token gets a default and is not provided. Only tokens that follow the color scheme are provided in `FinoteTheme`.
4. A new `CompositionLocal` in `ui/common/` needs an allowlist line in `.editorconfig` for compose-rules. That edit goes in its own commit. Never suppress a compose-rules finding; `@Suppress` is allowed only for the detekt size rules in `docs/architecture.md`.

Component:
1. One file in the matching group of `ui/common/component/` (`control/`, `overlay/`, `layout/`, `display/`, `finance/`), named after the component. Tokens only, no raw numbers or colors.
2. Add a `@FinotePreviews` preview (light, dark, font scale 2) inside `FinotePreviewSurface`. Rule 4 fails without it.
3. Add a `@PreviewTest` function in `app/src/screenshotTest/kotlin/io/github/toanhp123/finote/ui/common/component/`. Group related components per file (`InputScreenshots.kt`, `DisplayScreenshots.kt`, `FrameScreenshots.kt`, `OverlayScreenshots.kt`). Use `@FinotePreviews` for the three variants, or a plain `@Preview` for one case such as a locale.
4. Generate the reference images (next section), look at them, then run the gate.
5. A text that a user sees comes from `strings.xml`. Preview-only strings may be literals.

## Screenshot workflow

Screenshot tests use the experimental AGP test suite `screenshotTest`. Sources are in `app/src/screenshotTest/kotlin/`. Reference PNGs are in `app/src/screenshotTestDefaultDebug/` and are committed.

| Task | Run |
|---|---|
| Update references | `updateDebugScreenshotTestDefaultTestSuite` |
| Check references | `testDebugScreenshotTestDefaultTestSuite` (part of `qualityGate`) |

Run both through the `gradle-run` skill.

- Always open the new or changed PNGs and look at them before you commit. A green run only means the image matches itself.
- Look for: clipped or hidden text at font scale 2, low contrast in dark, a wrong sign on an amount, a layout that differs from the other variants.
- Do not run `spotlessApply` and the update task in one Gradle invocation. Run them one after the other.
- The first run downloads the layoutlib jar (about 60 MB) and can look stuck on a slow link. Wait for it.
- A failed check writes a diff under `app/build/`. Read it. Update the references only when the change is intended.
- Commit the PNGs together with the code that changed them.

## Overlays

Dialogs, sheets, and the date picker draw in the main window. They do not open an Android window: a new window costs a slow first frame (N-37).

- `FinoteModalHost { }` wraps the screen once per window: in `MainActivity`, in `CashEntryActivity`, and in the root of an overlay test. Without it an overlay has nowhere to draw. The host fills the window; the overlays draw above its content.
- Back closes the topmost overlay first. `FinoteDialog` has a `BackHandler` that is on only while `isVisible`. `FinoteBottomSheet` has none of its own: the library handles Back while the sheet is composed, so it also takes Back during its exit animation (the press is swallowed). A `BackHandler` inside the sheet content wins over it.
- Overlays count themselves (`CountAsOpenOverlay` and `LocalOverlayTracker`). While the count is above zero, the content behind the host is hidden from accessibility, so TalkBack stays inside the overlay. The count drops only after the exit animation ends.
- `FocusRequester.requestFocusAfterOpen()` waits two frames, then focuses. Call it from a `LaunchedEffect` for a field in a sheet (cash-entry `TextPage`). A dialog does not need it: the library `DialogPanel` already focuses its first focus target when it opens, so the keyboard timing of a dialog comes from the library, not from this helper.
- The scrim comes from the library `Scrim`. Sheets and dialogs are opaque `raised` surfaces with a hairline. Nothing shows through them.
- layoutlib cannot open a second window. In preview mode (`LocalInspectionMode`) an overlay draws through `InlineOverlay` (internal): a scrim over its parent, content aligned. It only covers what is drawn before it in the same parent, so call overlays at the screen root, after the body, in one `Box`. `InlineOverlay` is for previews and screenshots only; a feature never calls it.

## Money display

Every amount on the UI goes through `MoneyText`, which calls `formatMoney(amount: Long, kind: MoneyKind, locale: Locale)` in `ui/common/format/`. No other code formats a number (rule 3).

| Case | Result |
|---|---|
| `Income`, amount > 0 | `+` then the value |
| `Expense`, amount > 0 | U+2212 then the value |
| Any kind, amount < 0 | U+2212 then the absolute value (a credit-card balance) |
| `Transfer`, `Neutral`, amount > 0 | no sign |
| Amount 0 | no sign |
| `Long.MIN_VALUE` | `IllegalArgumentException` (`abs` overflows) |

- The minus is U+2212, not a hyphen. The app writes the sign. `NumberFormat` only formats the absolute value.
- The value is VND currency, 0 decimals, in the locale of the app (`vi`, `en`, `zh-CN`, `ja`). The position of the dong sign and the non-breaking space (U+00A0) come from the locale.
- Color follows `kind`: income, expense, transfer colors; `Neutral` uses the text style color or `onSurface`. The sign and color together carry the meaning (color is never the only signal).
- In tests write `\u00A0` and `\u2212` as escapes. A formatter or a tool write can turn them into raw characters and break the string compare. After `spotlessApply` or any tool write, check that `MoneyFormatTest.kt` and `MoneyFormat.kt` still hold the escapes.
- Unit tests use JDK locale data. A device uses ICU. The space or the dong position can differ. Check the four languages by eye on a device once.
- Money is `Long`. Never `Double`.

## Known risks

- Reference PNGs were made on Windows. Layoutlib on Linux (GitHub Actions `quality-gate`) may render text a few pixels differently, and `testDebugScreenshotTestDefaultTestSuite` would fail on the first CI run. If it fails only for that reason, decide with the owner: allow a small difference threshold, or generate the references on CI. This is not yet checked on CI.
- The AGP test suite API (`testOptions.screenshotTests`, engine `0.0.1-alpha16`, flag `android.experimental.enableScreenshotTest`) is experimental. A new AGP version can change the DSL or the task names.
