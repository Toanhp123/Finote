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
| Surface ladder | `color/FinoteColors.kt` | `FinoteTheme.colors.background` (screen, warm off-white `#F6F6F3` / dark `#121211`), `.card` (cards, `surfaceContainerLowest`), `.raised` (sheets, dialogs, nav bar; `surfaceContainerHigh`), `.fill` (chips, inputs, tracks, tiles, keypad digits; `surfaceContainerHighest`, steps off all three surfaces), `.fillSelected` (the chosen segment on a `fill` track: lighter than the track in both modes), `.chartMuted` (a past column in a column chart: secondary text color at 70%, 3:1 on `card`, checked by `ContrastTest`) |
| Hairline | `color/FinoteColors.kt` | `FinoteTheme.colors.hairline`: one 1dp divider and outline color per mode, a translucent warm dark (light) or warm light (dark) so it reads on every surface. Not a scheme role |
| On a swatch | `color/FinoteColors.kt` | `FinoteTheme.colors.onSwatch(swatch)`: the tick or icon color (white or near-black, whichever contrasts more) that sits on a user-picked palette color |
| Badge colors | `color/FinoteColors.kt` | `FinoteTheme.colors.badge` (`scheme.error`), `FinoteTheme.colors.badgeRing` (`scheme.onPrimary`). `ContrastTest` checks the dot against the ring, and each background (`primary`, `raised`, `card`) against the ring or the dot, at 3:1 |
| Disabled alpha | `color/FinoteColors.kt` | `FinoteTheme.colors.disabledAlpha` (0.38) |
| Muted alpha | `color/FinoteColors.kt` | `FinoteTheme.colors.mutedAlpha` (0.6; usable but de-emphasized) |
| Dark flag | `FinoteTheme.kt` | `FinoteTheme.isDark` |
| Text styles | `FinoteTypography.kt` | `FinoteTheme.typography.material.bodyLarge` (Material roles, all Inter; a feature uses a role token, see Text roles), `.heading`, `.fieldLabel`, `.fieldText`, `.body`, `.bodyLong`, `.caption` (role tokens, each an alias of a Material style), `.largeTitle` 29/36 bold, `.rowTitle` 15/21 medium, `.rowSubtitle` 13/19, `.sectionLabel` 13/18 semibold, `.amountLarge` 35/42, `.amountMedium` 20/28, `.amountSmall` 15/20 |
| Dong sign | `FinoteTypography.kt` | `FinoteTheme.typography.currencySign`: a `SpanStyle` at 0.6em that `MoneyText` puts on the dong sign of an amount at `amountMedium` or larger |
| Spacing | `FinoteSpacing.kt` | `FinoteTheme.spacing.none` 0, `xs` 4, `sm` 8, `md` 12, `lg` 16, `xl` 24, `xxl` 32 |
| Sizes | `FinoteSizes.kt` | `FinoteTheme.sizes.touchTarget`, `.iconMd`, `.avatar` 40, `.barHeight` 6 (progress bar), `.shareBarHeight` 12 (share bar), `.shareGap` 2 (gap between its parts; no 2dp spacing token exists), `.chipHeight` 24 (delta chip), `.sparklineWidth` 56, `.sparklineHeight` 24, `.chartStroke` 2.5 (also the sparkline stroke), `.chartDot` 8, `.chartDotGap` 5 (gap between the dots of a dotted line, twice the stroke), `.chartDotLength` 0.1 (one dot's length: near zero, so the round cap alone makes the dot), `.chartColumnRadius` 4, `.accountTile` 148 (width of an account card in a horizontal row, before the font scale: on a 360 dp phone the third card shows its edge), `.fabHeight` 56 (least height of `FinoteFab`; it grows with the font scale), `.navBarHeight` 72 (a minimum: the bar grows with the font scale), `.navItemHeight` 32 (the selected pill), `.snackbarMinHeight` 40, `.badgeDot` 8dp, `.badgeRing` 2dp (ring width around the dot, added on every side), and more |
| Radii | `FinoteRadii.kt` | `FinoteTheme.radii.md` (`Dp`: `sm` 12, `md` 16, `lg` 20, `xl` 24) |
| Shapes | `FinoteShapes.kt` | `FinoteTheme.shapes.md` (`sm`, `md`, `lg`, `xl`, `full`, `sheet`) |
| Motion | `FinoteMotion.kt` | `FinoteTheme.motion.standard`, `.sheet` (sheet slide: softer spring, `StiffnessMediumLow`, ends within a pixel), `.emphasized`, `.emphasizedDecelerate`, `.shimmerMillis`, `.standardSize` (spring, `IntSize`), `.expandEnter`, `.expandExit` (rows that open and close under a header: grow down and fade; close faster), `.loadingSpinMillis` 1000, `.pageSlideMillis` 300, `.pageFadeOutMillis` 90, `.pageFadeInMillis` 210, `.pageSlideOffset` (`Dp` 30), `.monthSlide` (`IntOffset` tween 220 ms, emphasized decelerate: the figure of a month card moving to another month), `.menuLiftScale` 1.03 (the lifted row behind its menu), `.swipeDeleteFraction` 0.4 (how much of its width a row must move to be deleted) |
| Alpha | `FinoteAlpha.kt` | `STALE_ALPHA` 0.5: the alpha of a figure whose month is still loading. The old value stays, dimmed, until the new one arrives |
| Category palette | `color/CategoryColors.kt` | `CategoryPalette` (14 colors; the only colors a user may pick) |

- `FinoteTheme { }` is the root. The color scheme is hand-built in `color/BrandColors.kt`: warm neutrals with a teal accent (`#006A6A`), one light and one dark scheme. There is no Dynamic Color and no wallpaper-derived palette.
- Income, expense, transfer, and warning colors are fixed per mode. Background, card, raised, fill, and hairline come from the scheme.
- The font is Inter, bundled in `res/font/`. Amount styles use tabular figures (`tnum`) so digits line up.
- Labels are sentence case ("Recent activity", not "RECENT ACTIVITY"). `StringCaseTest` fails on an all-capitals label in `vi` and `en`. Do not capitalize with `uppercase()` either.
- `CategoryIcon` takes the category color as `colorArgb: Int` and derives its tile and tint. `ContrastTest` checks every palette color.
- Depth is flat. No shadows, no blur, no gradients (the row menu alone blurs the page behind it, see Row menu; the one fade is the area under the line chart, `chartAreaBrush`). Layers are told apart by color and a hairline: `background`, then `card`, then `raised`. Cards, sheets, dialogs, and the top edge of the nav bar carry a 1dp hairline. **No control has a dark outline.** Fields, the search field, chips, selectors, the segmented control, the secondary button and the keypad are a tonal `fill` with no frame of their own; a field has the hairline while idle, the accent (`scheme.primary`) on focus and red (`colors.expense`) on error, and nothing else. `scheme.outline` is only for `FinoteSwitch` and the Material date picker (rule 7). `Modifier.raisedSurface(shape)` (fill `raised` plus hairline) and `Modifier.hairlineBorder(shape)` in `display/RaisedSurface.kt` draw it (internal, for components).
- The fixed money colors in `color/BrandColors.kt` and `shimmerBrush` in `FinoteBrushes.kt` are `internal` helpers of the theme.

## Components

All are in `ui/common/component/<group>/`, one main component per file; a small type that serves it sits in the same file. `modifier: Modifier = Modifier` is the first optional parameter. Signatures below are shortened.

| Group | What goes there |
|---|---|
| `control/` | Input and actions: `FinoteButton`, `FinoteIconButton`, `FinoteTextField`, `FinoteSearchField`, `FinoteSwitch`, `FinoteSwitchRow`, `FinoteChip`, `FinoteSegmented`, `PickerRow`, `ColorPicker`, `ReorderHandle`, `MonthSwitcher`, `FinoteFab`, `FinoteTextLink`, `FinoteFoldButton`. `FinoteButtonStyle` is in `FinoteButton.kt` |
| `overlay/` | Layers and messages: `FinoteModalHost`, `FinoteBottomSheet`, `FinoteDialog`, `TagEditDialog`, `FinoteDatePicker`, `FinoteContextMenu` with `MenuSource`, `FinoteSnackbar` with its state in the same file, helpers `DatePickerDates`, `requestFocusAfterOpen` |
| `layout/` | Screen frame: `FinoteScaffold`, `FinoteTopBar`, `FinoteLargeTopBar` with `FinoteTitleCollapse`, `FinoteNavBar` (`FinoteNavItem` is in the same file), `FinoteForm`, `ScaffoldPadding` |
| `display/` | Generic display with no finance meaning (except `FinoteDeltaChip`, which shows money through `MoneyText`): `FinoteCard`, `FinoteCardInset`, `FinoteSection` (`FinoteSectionHeading` and `SectionAction` are in the same file), `FinoteListRow`, `FinoteSwipeRow` (`RowSwipe` is in the same file), `FinoteRowIcon`, `FinoteListDivider`, `FinoteRowList` (with `finoteRowItems`), `DetailLine`, `FinoteEmptyState`, `FinoteErrorState`, `NotificationOffBanner`, `FinoteSkeleton`, `FinoteSkeletonList`, `FieldSkeletons`, `FinoteLineChart` (`ChartSeries`, `ChartLine` are in the same file), `FinoteColumnChart` (`ChartColumn` and `ColumnSelection` are in the same file), `FinoteProgressBar` (`ProgressTone` is in the same file), `FinoteDeltaChip` (`DeltaTone` is in the same file), `FinoteShareBar` (`ShareSegment` is in the same file), `FinoteSparkline`, helpers `ListRowLayout`, `ChartGrid` |
| `finance/` | Finance widgets: `BalanceHeroCard`, `NetWorthChangeLine`, `TransactionRow`, `TransactionRowActions`, `transactionDays` (in `TransactionDays.kt`), `DayHeader`, `MerchantMonogram`, `MoneyText` (with `moneyString`), `CategoryIcon`, `FinoteStatPair` (`StatItem` is in the same file), `BudgetRow`, `BudgetSmallPrint`, `BudgetCarryLine`, `StressedAmountLine`, `SpentChangeChip` (a change in spending: more is `Bad`, less is `Good`), `MonthChartSection` (title, sentence, column chart, reading line, and its placeholder), `MonthAmountBlock` (that section for one amount per month, with the average of the earlier months) |
| `preview/` | Preview infrastructure: `FinotePreviews` (holds `FinotePreviewSurface`) |

A component file sits directly in one group. No group has a sub-group. `DesignSystemKonsistTest` checks this.

| Component | Signature | Use when |
|---|---|---|
| `FinoteScaffold` | `(modifier, topBar, bottomBar?, isBottomBarVisible = bottomBar != null, snackbarState, content: (ScaffoldPadding) -> Unit)` | Root of every screen: a column of `topBar`, the content, then `bottomBar`. The content always fills the frame; `bottomBar` draws over its bottom. Flipping `isBottomBarVisible` fades the bar and resizes nothing, so a list scrolled to its end does not jump. The snackbar draws above the bar while it is visible |
| `ScaffoldPadding` | `(bar, page, list)`: `PaddingValues` | What `FinoteScaffold` hands to its `content`. `bar`: bottom bar plus `lg` (a tab root). `page`: only the system bar (a pushed screen; the `contentPadding` of `FinoteForm`). `list`: a pushed list screen, `sm` top and `sm` + system bar bottom (see Screen frame) |
| `FinoteTopBar` | `(title, modifier, onBack?, isDividerShown = false, pinned = {}, actions)` | Screen title, back button, right-side actions. Every screen that is not a tab root. The back button acts only while the page is resumed, so a double tap during the page fade leaves once. Pass `isDividerShown = <body state>.canScrollBackward` for the content body (`false` for loading, empty, error, reorder mode): a `hairline` line at the bar's bottom fades in once the body has scrolled. It takes no layout space. A control that stays above the body while it scrolls (tabs, a search field, filter chips, the month switcher) goes in `pinned`, drawn under the title row and above the line; never place it under the bar by hand or in a `stickyHeader`. Hoist the body state to where the bar is built. When loading, empty or error can replace the body, recreate the state with `key(isContent)` so a returning list starts at the top |
| `FinoteLargeTopBar` | `(title, collapse: FinoteTitleCollapse, modifier, isDividerShown = false, pinned = {}, actions)` | The five tab roots only (Overview, Transactions, Reports, Budget, Settings): one title (`largeTitle`, one line, auto-sized at large fonts) under an actions row that slides up and shrinks to `titleLarge` size in the row as the list scrolls, following the finger with no snap. Get `collapse` from `rememberFinoteTitleCollapse()` and hang `collapse.connection` on the screen root with `nestedScroll`. The title is the bar's only heading. `isDividerShown` and `pinned` as in `FinoteTopBar` |
| `FinoteNavBar` | `(items: List<FinoteNavItem>, selectedIndex, onSelect, modifier)` | Bottom navigation, fixed under the content: a `raised` fill with a top hairline, a label under every icon, the selected tab on a `primaryContainer` pill (`navItemHeight`). At least `navBarHeight` high; it grows with the font scale. Pass it as `bottomBar`. `FinoteNavItem(iconRes, label, hasBadge = false)`: `hasBadge` draws a small dot (`colors.badge`, `sizes.badgeDot`, inside a `colors.badgeRing` ring of `sizes.badgeRing`) at the icon's top-end and the content description becomes "label, new" (`nav_item_new_cd`). See the badge rule below |
| `FinoteForm` | `(contentPadding: PaddingValues, modifier, scrollState: ScrollState = rememberScrollState(), footer: (@Composable () -> Unit)? = null, content: ColumnScope)` | A full-screen form: a scrolling column, `lg` side margin, `xl` between groups, `footer` pinned under it. Pass `padding.page` as `contentPadding`: the form pads itself with it and consumes its insets, so the footer sits on the keyboard. Never inside a sheet. See Forms |
| `FinoteModalHost` | `(modifier, content)` | Wrap the screen once per window. See Overlays |
| `FinoteBottomSheet` | `(isVisible, onDismiss, modifier, title: String? = null, titleLeading?, titleTrailing?, onDismissComplete, footer?, content)` | Pick, edit or read something without leaving the screen. `titleLeading` is an icon before the title, which then takes `rowTitle`. `titleTrailing` is one icon button at the end of the title (the ⋮ of the transaction detail), drawn only with a title. `title` is drawn as a heading (`typography.heading`) that scrolls with the content; a sheet never draws its own title `Text` (see Sheets). `onDismissComplete` runs each time the sheet has settled hidden while `isVisible` is false (also on a hidden first composition), never in previews. `footer` is pinned under the scrolled `content`, for a Save button that must stay visible; the sheet draws a `lg - xs` gap above it and pads the content `xs` below (as `FinoteForm` does), so the visible gap is `lg` and a chip or swatch that ends the content keeps its touch margin; a footer adds no top padding |
| `FinoteDialog` | `(isVisible, title, confirmText, onConfirm, onDismiss, modifier, text?, isDestructive, dismissText, content?)` | Confirm a destructive or irreversible action. It draws the Cancel and confirm buttons; Back dismisses it; `isDestructive` makes the confirm button red. `content` is one extra control between the text and the buttons, such as a checkbox row |
| `TagEditDialog` | `(isVisible, title, name, color, errorText?, onNameChange, onColorPick, onSave, onDismiss, modifier)` | Name and color a tag. Stateless and free of `domain/tag`: the caller keeps the draft and maps a refusal or a storage failure to `errorText`. Built on `FinoteDialog`; the content scrolls so the field and every swatch stay reachable at a large font |
| `FinoteDatePicker` | `(isVisible, selected: LocalDate, onConfirm: (LocalDate), onDismiss, modifier, onDismissComplete, latest: LocalDate? = null, earliest: LocalDate? = null)` | Date input. Days and years before `earliest` or after `latest` cannot be picked. Never expose `DatePickerState` |
| `FinoteCalendar` | `(selected: LocalDate, onPick: (LocalDate), modifier)` | Bare calendar page without chrome |
| `FinoteButton` | `(text, onClick, modifier, style, enabled, isLoading, leadingIcon?)` | Every button. `style`: `Primary` (filled), `Secondary` (tonal `fill`, no border), `Ghost`, `Danger` |
| `FinoteIconButton` | `(iconRes, contentDescription, onClick, modifier, enabled, tint: Color = onSurface)` | Icon-only action. 48dp touch target. A quiet action on a card passes `tint = onSurfaceVariant` |
| `FinoteTextField` | `(value, onValueChange, label, modifier, placeholder?, errorText?, maxLength?, singleLine, keyboardOptions, keyboardActions, visualTransformation)` | Text input with label, hint, error, counter. A tonal `fill` field: hairline idle, accent on focus, red with the error text. A label is always visible. `visualTransformation` shows the value differently (digit grouping for an amount) while `value` stays raw. On a raised sheet the `fill` field still reads as a field (checked in the cash-entry screenshots) |
| `FinoteSearchField` | `(value, onValueChange, placeholder, modifier, focusRequester: FocusRequester? = null)` | The text field of a search screen, same tonal look as `FinoteTextField`: search icon first, a clear button ("Clear") last once there is text, one line. The Search key drops the focus and closes the keyboard. Pass a `focusRequester` to focus it on open. Built on `BasicTextField`, so a feature never needs Material `TextField` |
| `FinoteSwitch` | `(checked, onCheckedChange, modifier, enabled)` | On/off setting. `onCheckedChange = null` draws it only; a `toggleable` parent owns the tap and the label |
| `FinoteSwitchRow` | `(title, checked, onCheckedChange, modifier, indent: Dp = spacing.none, subtitle: String? = null, leading: (@Composable () -> Unit)? = null, endIndent: Dp = spacing.none)` | A settings row with a title and a switch. The whole row is one `toggleable` target with `Role.Switch`. `indent`, `endIndent`, `subtitle` and `leading` as in `FinoteListRow`. The row pads `md` to the visible 32dp track, so it is 56dp tall, not 72dp: the 48dp box around the picture does not count toward the padding |
| `FinoteChip` | `(text, selected, onClick, modifier, iconRes?)` | Filter or single choice in a row. Tonal `fill` pill, as tall as it looks (about 36dp, one height at any font scale: the content is at least `iconSm` high, so a chip with an icon and one without match) with a 48dp touch target around it that does not count toward gaps; selected is `onSurface` fill with `background`-colored text, so it reads without a border in both modes |
| `ReorderHandle` | `ReorderableCollectionItemScope.(title, onMoveUp: (() -> Unit)?, onMoveDown: (() -> Unit)?, modifier)` | The drag handle of a reorderable row, `sizes.touchTarget` wide. It also carries the "Move up" and "Move down" accessibility actions; null (first or last row) drops that action. The row merges its descendants so the actions reach it |
| `ColorPicker` | `(selected, onPick, modifier)` | Pick one color of `CategoryPalette`; `selected` and `onPick` carry the ARGB int. A 40dp circle that lays out as the circle (like a chip), `sm` apart in a row and between wrapped rows, with Compose's minimum touch target as its 48dp hit area |
| `FinoteSegmented` | `<T>(options, selected, onSelect, label, modifier)` | Pick one of 2-3 options (expense, income, transfer). A `fill` track with the chosen segment on `fillSelected` (lighter than the track in both modes), selected label semibold. A label wraps to 2 lines, and a word too wide shrinks to 75% instead of breaking mid-word. Four labels do not fit one row at a large font: use a `FlowRow` of `FinoteChip` inside `selectableGroup()` |
| `BalanceHeroCard` | `(label, amount, modifier, amountColor: Color = onSurface, body: (@Composable () -> Unit)? = null)` | One big amount (`amountLarge`) under a label. A plain `card`: no gradient. The amount is `MoneyKind.Neutral`; the words carry the meaning. A state (over budget, used up) may color it through `amountColor`, always with its state word in `label` or `body`, never alone. `body` sits under the amount. **The Overview hero** picks its label, figure and color with `spendHeadlineOf` (`BudgetWording.kt`): what is left after the bills still due, "Heading over budget" when they do not fit, "Over budget" once over, or plain "Left" while the bills are unknown. Its label follows the state, unlike the Budget tab's, because the figure means something else. Under it: per day with the days left, the two-part bar, then one line per part with a `chartDot` in the part's color. The bills line opens `DuesSheet` and has its chevron after the label, so all amounts end at the same edge |
| `NetWorthChangeLine` | `(change: Long, modifier, isCompact: Boolean = false)` | How net worth moved against last month: arrow, signed amount, "vs last month". A rise is green, a fall red, zero reads "no change". Not drawn while amounts are hidden. `isCompact` drops the words, for a list row. The line wraps at a large font scale |
| `FinoteCard` | `(modifier, onClick?, contentPadding: Dp = spacing.md, content)` | Group content on a separate surface. A card of rows passes `contentPadding = spacing.none` |
| `FinoteCardInset` | `(modifier, content)` | Non-row content (text, a field, a button) inside a card of rows. Adds the `md` padding the rows add themselves, so a mixed card has one look |
| `FinoteSection` | `(title, modifier, action: SectionAction? = null, content)`; `SectionAction(label: String, onClick: () -> Unit)` | A settings group: a heading label above a `FinoteCard` that holds the rows. An `action` adds a `FinoteTextLink` at the end of the heading row. It is as tall as the label, so the row keeps its height and the gap under the heading is unchanged; it relies on Compose's own minimum touch target, as `FinoteChip` does. "View all" that opens another screen is this action; one that opens the rows in place is a `FinoteFoldButton` under the last row. A block that draws its own surfaces under the heading, such as the account cards of Overview, uses `FinoteSectionHeading(title, modifier, action)` alone |
| `FinoteFoldButton` | `(isExpanded, hiddenCount, onToggle, modifier)` | Opens the folded rows of a list in place, or folds them. Under the last row, where they appear: centered, `caption` in `primary`, "Show N more" or "Collapse" with a chevron, 48dp tall. Reports' groups and merchants (`FoldingSection`) and the recurring answer sheet use it |
| `FinoteTextLink` | `(text, onClick, modifier)` | A text link: `text` in `primary`, `caption` role, with a chevron as tall as the line. It lays out at its visual size and relies on Compose's own minimum touch target (as `FinoteChip` does). `FinoteSection`'s action and Overview's "set a budget" use it |
| `FinoteFab` | `(text: String, @DrawableRes iconRes: Int, onClick: () -> Unit, modifier)` | The floating action button: an icon and a text on `primaryContainer`, `shapes.md`, hairline, no shadow. At least `fabHeight` tall; it grows with the font scale and the text wraps, never cut. The icon is decoration, so the text names the button. See the FAB rule below |
| `BudgetRow` | `(status: BudgetStatus, title: String, onClick: () -> Unit, modifier, leading: (@Composable () -> Unit)? = null, marker: Float? = null, onLongClick: ((MenuSource) -> Unit)? = null, onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null)` | One budget as a row of a card list; it draws no card. The icon sits at the middle of the row. Beside it: the name with "Left X" (or the minus amount once over), the bar, then "X / Y" with the state word at the end of the line (`BudgetSmallPrint`). The row opens its report. `onLongClick` opens its menu; a swipe edits or deletes. All three are null in a past month. `marker` (0..1) is where today sits on the bar |
| `FinoteContextMenu` | `(isVisible, source: MenuSource?, items: List<FinoteMenuItem>, onDismiss, modifier)` | The actions of one row or of a ⋮ button, beside what was pressed. See Row menu |
| `BudgetSmallPrint` | `(status: BudgetStatus, modifier)` | Under the bar of a `BudgetRow`, of a total-budget card and of a category page: "X / Y" (a screen reader hears "Spent" first) with the state word at the end of the line (`wordOf`) and, for a rolling budget with a carry, the carry line. A large font wraps the word under the figures |
| `StressedAmountLine` | `(line: String, amount: String, modifier)` | A small sentence with one amount stressed. Pass the whole sentence, so the word order follows the language, and the amount from `moneyString` |
| `BudgetCarryLine` | `(status: BudgetStatus, modifier)` | What a rolling budget carried in or out; nothing without a carry. `BudgetSmallPrint` and the Overview hero draw it |
| `FinoteListRow` | `(title, modifier, subtitle?, leading?, trailing?, onClick?, onLongClick?, onLongClickLabel?, indent: Dp = spacing.none, endIndent: Dp = spacing.none, isTrailingTouchTarget = false, isAccentCaption = false, titleMaxLines?, subtitleMaxLines?, isTrailingOnTitle = false)` | One list line, title in `rowTitle`, subtitle in `rowSubtitle` (P1). A long press needs `onClick`: without one the row has no action. It pads itself `md` on every side, after `clickable`, so the ripple reaches the edge of its surface. `indent` moves a nested row in, inside the clickable area; `endIndent` does the same at the end (a row that breaks out of side padding passes both). Trailing content drops below the title when the title gets too narrow; the subtitle wraps. `isTrailingTouchTarget = true` for a trailing icon button (a 48dp box around a 24dp icon): the box uses the row's `md` padding as its margin instead of adding to it, so the row is 48dp (64dp beside a 40dp leading) and the touch target is kept. `isAccentCaption = true` draws the title as a hint, `caption` in `scheme.primary`, for a suggestion with actions (the account merge suggestion). `isTrailingOnTitle = true` keeps trailing content level with the title, so it does not move when a second line comes under it |
| `FinoteSwipeRow` | `(onSwipe: ((RowSwipe) -> Unit)?, modifier, onEdit: (() -> Unit)? = null, content: @Composable SwipeRowScope.() -> Unit)` | A row on a card that a swipe from end to start deletes. With `onEdit` a swipe from start to end edits (budget rows only). A null `onSwipe`: the row does not swipe. The row stays out until `RowSwipe.outcome` says it returned. The content draws no surface of its own, puts `rowModifier` on its own node, passes `isEnabled` on and calls `onLongPressed` in its long click. Transactions use it through `TransactionRow(onSwipe = ...)`. See Swipe to delete |
| `FinoteListDivider` | `(hasLeading, modifier, indent: Dp = spacing.none, endIndent: Dp = spacing.none)` | The 1dp divider above a row. Start inset is the title start of the row below it: `md` + `indent` + (`sizes.avatar` + `md` when the row has a leading slot); end inset is `md` + `endIndent`. A caller does not place it by hand: use `FinoteRowList` |
| `FinoteRowList` | `(items, modifier, hasLeading = true, indent: ((T) -> Dp)? = null, endIndent: Dp = spacing.none, isShown: (T) -> Boolean = { true }, key: ((T) -> Any)? = null, row)` | A column of rows with a divider between them, none before the first or after the last shown row. `indent` gives the indent of an item's row, so the divider above it starts at that row's title. `endIndent` is the end inset every row shares: a list that breaks out of side padding passes the same value its rows use, so the dividers end where the rows' content does. An item with `isShown` false is not drawn; when that flips, its row and the divider above it grow or fold (`motion.expandEnter` / `expandExit`). Pass the whole list and `isShown`, not a filtered list, or the fold cannot animate. Pass `key` when a row holds state, such as an open menu: without it the state follows the position, not the item. Use it for every list of rows in a card |
| `FinoteStatusTag` | `(text, modifier)` | A small label on `colors.warning.container` for a state that still waits for the user ("Pending"). Not a button. Settled states are plain text |
| `DetailLine` | `(label, value, modifier)` or `(label, modifier, value: @Composable () -> Unit)` | One fact in a read-only sheet: the label and its value, read as one stop: side by side, or the value under the label when one line cannot hold both. The transaction detail, the account detail and the trash use it |
| `finoteRowItems` | `LazyListScope.(items, hasLeading = true, key?, indent?, endIndent?, row)` | `FinoteRowList` for a `LazyColumn` |
| `FinoteRowIcon` | `(iconRes, tint, modifier)` | A leading icon for a row, centered in a `sizes.avatar` (40dp) box. Use it for every leading icon that is not a `CategoryIcon`, so the titles of one list line up |
| `PickerRow` | `(title, isSelected, onClick, modifier, subtitle: String? = null, icon: Int? = null, colorArgb: Int = 0, indent: Dp = spacing.none, reserveLeading: Boolean = false, endIndent: Dp = spacing.none)` | A pick in a list: the chosen row shows a check and `selected` semantics. `subtitle` is a second line in `rowSubtitle` (a "hidden" or "archived" mark, never part of the title). `reserveLeading = true` keeps an empty `sizes.avatar` slot for a row without an icon (a "none" pick), so its title lines up with the other rows |
| `TransactionRow` | `(title, subtitle, amount, kind, iconRes, colorArgb, modifier, fee: Long = 0, note: String? = null, isNoteTag: Boolean = false, isMuted: Boolean = false, stateLabel: String? = null, onClick?, onLongClick: ((MenuSource) -> Unit)?, onSwipe: ((RowSwipe) -> Unit)?)` | One transaction in a list. `onLongClick` gets the row as the source of its menu. `onSwipe` deletes; null: the row does not swipe. It draws no card: `transactionDays` or the caller supplies the surface. A 40dp leading tile, title, secondary subtitle, amount right-aligned. Title and subtitle take one line each and the amount stays level with the title, so every row is equally high. Under the amount goes one thing: the fee, else `note` (`isNoteTag` draws it as a `FinoteStatusTag`). `stateLabel` says to a screen reader why a row is muted. A feature does not call it with a `Transaction` of its own mapping: use `TransactionListRow` (`ui/transactions/component`), which names the row by merchant, note or category (`transactionTitle`), as the detail, the trash and the delete message do |
| `transactionDays` | `LazyListScope.(days: List<TransactionDay>, today, showNet, row)` | A transaction list grouped by day: one lazy item per day, a `DayHeader` and under it the day's rows in one `FinoteCard` with dividers. The list must not space its items; a day after the first gets `xl` above its header, the header and the card sit `md` apart. Transactions and Search use it. The Report list groups its rows by day the same way (`byDay` in `ReportDay.kt`), with no per-day net |
| `DayHeader` | `(date: LocalDate, today: LocalDate, net: Long?, modifier)` | The heading of one day in a list, `sectionLabel` style: "Today", "Yesterday" or the date, and the day's net as `MoneyText` when `net` is not null (the Report list passes null). It pads its own sides and is a heading for a screen reader |
| `MerchantMonogram` | `(name, modifier)` | A round 40dp tile with the first letter or digit of a merchant name, uppercase; a name that starts with neither shows the store icon. The color is a `CategoryPalette` color picked by a stable hash of the lowercased name, tile and letter derived like `CategoryIcon` so dark mode works. Only for merchants (Reports' top merchants); a transaction row keeps its category or type icon. The row title names the merchant, so the tile has no description |
| `CategoryIcon` | `(iconRes, colorArgb, contentDescription?, modifier)` | Category or account tile |
| `FinoteStatPair` | `(first: StatItem, second: StatItem, modifier)`; `StatItem(label: String, amount: Long?, badge: (@Composable () -> Unit)? = null)` | Two labeled amounts side by side, such as this month and last month. Equal columns; each amount is `amountMedium` through `MoneyText(Neutral)` and shrinks to fit; a null amount shows "—" and reads "no data". From font scale 1.5 the columns stack. `badge` (a `FinoteDeltaChip`) sits under the amount. No swatch: the legend carries color. Label and amount are one TalkBack stop, the badge its own. `StatItem.toString()` hides the amount |
| `MoneyText` | `(amount: Long, kind: MoneyKind, modifier, style, shrinkToFit)` | Every amount on the UI. `moneyString(amount, kind): String` in the same file is its twin for an amount inside a translated sentence, where word order differs per locale (P2); the two are the only callers of `formatMoney`. From `amountMedium` up the dong sign is small (`currencySign`) and in `onSurfaceVariant`; `amountSmall` keeps it full size. `shrinkToFit` shrinks down to 50% for large balances; past that floor the text clips. While amounts are hidden both give the mask (see Hidden amounts) |
| `FinoteSnackbarState` | `rememberFinoteSnackbarState()`, then `suspend show(message, actionLabel?): Boolean`, or `suspend showFirst(message, actionLabel): Boolean` | Transient message. Pass the state to `FinoteScaffold`. `show` returns true when the user pressed the action. A snackbar without an action is short; one with an action (the load-error Retry) stays until the user acts or leaves the screen; on Overview and Reports `rememberLoadFailedSnackbar` also takes it away once a reload starts or a fresh result arrives. `showFirst` is only for Undo: it goes ahead of the others and ends by itself after about 10 seconds. A message it pushes aside shows again when it has an action, and is dropped when it has none. While one shows, `FinoteScaffold` grows the bottom of `ScaffoldPadding.bar` and `.list` by the card's measured height (never `.page`: forms keep their size) and an `md` above and below it, so the last row scrolls clear; the card rests above the larger of the keyboard and the bar or page, so the keyboard never covers it. A screen does nothing for either |
| `FinoteEmptyState` | `(iconRes: Int?, title, modifier, message?, action?)` | A list or screen with no data. A null `iconRes` drops the icon, for an empty state that shares a short screen with other content (Overview, where the floating button must not cover its action) |
| `FinoteErrorState` | `(onRetry, modifier)` | A load that failed: `FinoteEmptyState` with `ic_error`, the text `load_error` and a Retry button (`action_retry`). Every screen that can fail to load uses it |
| `FinoteSkeleton` | `(modifier, shape)` | Placeholder block while data loads |
| `NotificationOffBanner` | `(text, onEnable, modifier)` | A card saying that one kind of notification is off (`text` says which) with a Turn on button (`notifications_turn_on`). The button uses `rememberEnableNotifications`. Budget and Recurring use it |
| `FinoteSkeletonList` | `(contentPadding: PaddingValues, modifier, rows: Int = 5, itemHeight: Dp = sizes.avatar + spacing.md * 2)` | Loading placeholder for a list: full-width blocks, `md` apart. `contentPadding` is required and is the side padding of the list it stands in for (see Screen frame); the list draws no margin of its own. See Loading, empty, and error states |
| `FieldSkeletons` | `(count: Int, modifier)` | The loading state of a form: `count` `FinoteSkeleton` blocks (`sizes.touchTarget` tall), one per field, `lg` apart. The caller draws the side margin and keeps the footer out |
| `FinoteProgressBar` | `(fraction: Float, tone: ProgressTone, modifier, marker: Float? = null, reserved: Float = 0f)` | A 6dp rounded bar on a `fill` track for a share of a limit. `fraction` is clamped to 0..1. `reserved` draws a second part after it in `onSurfaceVariant`, for money already spoken for (the bills still due), clamped to the empty part. `marker` (0..1) draws a thin "today" tick across the bar that overhangs it by `xs` top and bottom and takes no layout space: a parent must not clip it. `ProgressTone`: `Normal` (`scheme.primary`), `Warning` (`colors.warning`), `Over` (`scheme.error`). It has no semantics: the row that holds it says the state in words |
| `FinoteLineChart` | `(series: List<ChartSeries>, dayCount, contentDescription, modifier, today: Int? = null, xLabels: List<Int> = emptyList())` | Pace over a month, on Vico. The `Primary` line is a 2.5dp accent line with an area fading from 22% to 0; the `Muted` line is dashed, no fill; the `Dotted` line is round dots in `colors.warning` (`chartDotLength`, `chartDotGap`), no fill. Three hairline grid lines, no Vico axis, no amount drawn. `xLabels` (days of month, `labelSmall`) are Compose text under the plot on the same x mapping as the dot, hidden from accessibility: the chart's own description carries the meaning. A day label is allowed, an amount never. `today` (day of month, current month only) draws a dot on the primary line and a "Today" label with Compose over the plot; the label flips left of the dot at the right edge. Name each line in text under the chart: line style is never the only signal. The Y range is fixed so grid and dot are exact |
| `FinoteColumnChart` | `(columns: List<ChartColumn>, contentDescription, modifier, selection: ColumnSelection? = null)`; `ColumnSelection(onSelect: (Int) -> Unit, description: (Int) -> String)` | A column per period, on Vico. `ChartColumn.isCurrent` is the accent (red when negative); the rest are `chartMuted`. The end away from zero is rounded (4dp): the top of a positive column, the bottom of a negative one. A zero line and three hairlines run across; X labels thin out. No amount drawn. With a `selection`, every column slot is a `Role.Button` of the chart's height (at least 48dp wide), selected while `isCurrent`, named by `description(index)`; no Vico marker. The reading line for the chosen column is the caller's, under the chart |
| `MonthSwitcher` | `(month: YearMonth, isNextEnabled, onPrevious, onNext, modifier)` | Month title between previous and next buttons, on the `fill` track of `FinoteSegmented`. It goes in the `pinned` slot of a top bar and draws its own margins (`lg` at the sides, `sm` below). The title is a heading |
| `FinoteDeltaChip` | `(amount: Long?, percent: Int?, tone: DeltaTone, modifier)`; `DeltaTone { Good, Bad, Neutral }` | A change against a baseline: a pill (`shapes.full`, at least `chipHeight`) with an arrow (▲ up, ▼ down, – zero), a sign and the amount and percent as magnitudes, so there is never a second minus. At least one of `amount` and `percent` is non-null. The arrow follows the sign of `amount`, or of `percent` when `amount` is null; `tone` only sets the color (`Good` income container, `Bad` expense container, `Neutral` `fill`), because a fall in spending is good and a fall in income is bad. Zero shows "–" and "No change". Not drawn while amounts are hidden: the arrow and the sign give the direction. It wraps by whole pieces at a large font. Not clickable; one semantics node ("up 120,000, 12 percent"), so never put it inside a `mergeDescendants` group |
| `FinoteShareBar` | `(segments: List<ShareSegment>, contentDescription: String, modifier)`; `ShareSegment(value: Long, colorArgb: Int)` | One bar (`shareBarHeight`, rounded, `fill` track) split into colored parts as wide as their share of the sum, `shareGap` apart. A part with a value of zero or less is dropped; an empty list shows the track only. One semantics node: the caller's `contentDescription` says the shares in words, because color is never the only signal. `ShareSegment.toString()` hides the value |
| `FinoteSparkline` | `(points: List<Long>, tone: DeltaTone, contentDescription: String, modifier)` | A small trend line (`sparklineWidth` × `sparklineHeight`, `chartStroke`, no axes, evenly spaced points) in the color of `tone`. Fewer than 2 points draws nothing and takes no space. One semantics node: the caller says the trend in words |

- Features may import only `Text` and `Icon` from `androidx.compose.material3`. A feature never holds a type of Material 3 or Compose Unstyled. The wrappers keep that state.
- Icons are vector drawables named `ic_<name>.xml`. `material-icons-extended` is not used.
- A component used by one feature only (the cash-entry keypad: digit keys on `fill`, operator keys on `primaryContainer` with accent text, Save is the primary button, no borders) lives in `ui/<feature>/component/` and still uses tokens. When a second feature needs it, move it to the matching group in `ui/common/component/`.
- Internal helpers (`FinoteSnackbar`, `raisedSurface`, `hairlineBorder`, `InlineOverlay`, `CountAsOpenOverlay`, `SheetSurface`, `DialogCard`, `DatePickerContent`, `SnackbarCard`) are not API. Do not call them from a feature.

Badge rule: a nav tab flags "something new" only with `FinoteNavItem.hasBadge`, a dot with no number. The dot is never the only signal: the tab's content description gets the "new" suffix, and the screen the tab opens says what is new in text. Clear it when the user opens what it points to. Every badge dot, in the nav bar or a row, is `colors.badge` inside a `colors.badgeRing` ring.

Every component must also:
- Show every relevant state: normal, pressed, disabled, error, loading.
- Keep a 48dp touch target, the right `Role`, and a `contentDescription` from `strings.xml`.
- Survive font scale 200%. No clipped amount, no hidden title.
- Fit a word: a one-word label shrinks to its cell (`fitAutoSize`, floor half the style size) instead of breaking mid-word, and a multi-word label wraps at the spaces (`fitMaxLines`). Never let a word break in the middle (G2).

## Usage rules

Konsist enforces these in `DesignSystemKonsistTest`, inside `testDebugUnitTest`:

| # | Rule | Scope |
|---|---|---|
| 1 | No import from `androidx.compose.material3` or Compose Unstyled, except `Text` and `Icon` | `ui/`, not `ui/common/` |
| 2 | No `MaterialTheme`, `Color(`, `Color.<Name>` (except `Transparent`, `Unspecified`), `.dp`, `.sp`, `TextStyle(`, `RoundedCornerShape(`, `Brush.` | `ui/`, not `ui/common/theme/` |
| 3 | No `NumberFormat`, `DecimalFormat`, `String.format(`, `"...".format(` | all production code, not `ui/common/format/` |
| 4 | A file with a public `@Composable` has `@FinotePreviews` | `ui/common/component/` |
| 5 | No `DateTimeFormatter`. Every date is formatted in `ui/common/format/` (locale-aware) | `ui/`, not `ui/common/format/` |
| 6 | No `formatMoney(` call. An amount is drawn by `MoneyText`, or put into a sentence by `moneyString`, so one file masks them all while amounts are hidden (see Hidden amounts) | `ui/`, except `finance/MoneyText.kt` and `common/format/MoneyFormat.kt` (its declaration) |
| 7 | `scheme.outline` appears only in `FinoteSwitch`. The Material date picker reads `outline` through `MaterialTheme.colorScheme`, not through our code, so it needs no exception. `outlineVariant` is not covered | `ui/` |
| 8 | `FinoteLargeTopBar(` is called only from `OverviewScreen`, `TransactionListScreen`, `AnalysisScreen`, `BudgetScreen`, `SettingsScreen` and files in `ui/common/`. Every other screen uses `FinoteTopBar`. Comments are ignored, so a KDoc may name it | `ui/` |
| 9 | `typography.material.` does not appear in `ui/` outside `ui/common/`. A feature names a role (Text roles) | `ui/`, not `ui/common/`. The allowlist in `DesignSystemKonsistTest` holds only `cashentry/component/CashKeypad.kt` (out of scope) |

Rule 2 scans comments and strings too. `import` and `package` lines are skipped.

**FAB rule.** A floating button is only for the primary action of Overview ("Ghi chi tiêu"). Every other screen keeps its actions in the top bar. The button sits `lg` from the end and `lg` above the content padding, and the list under it ends `2 * lg` plus the button's measured height above that padding.

Only `reviewer` can check these. They are also in `docs/architecture.md`:
- D1, D2, D3, and every item of the Screen checklist at the end of this doc.
- A `raised` surface (`raisedSurface`) is only for what floats above or sits under the content: the nav bar, sheets, dialogs, the snackbar, the row menu. Never for content cards, which use `card`.
- Group labels and headings are sentence case.
- Color is never the only signal. An amount has a sign, a transaction has a type icon, an error has text.

### Decisions of UI v2 branch 2

- **P1. One row text for every list.** `FinoteListRow` itself uses `rowTitle` and `rowSubtitle`, and `sizes.avatar` is 40dp. Applying them to `TransactionRow` only would put two row looks side by side.
- **P2. A string twin of `MoneyText`.** `moneyString` is the only other caller of `formatMoney` (rule 6). Use it when an amount sits inside a translated sentence (fee label, merge warning).
- **P3. Today's dot and label on the line chart are drawn with Compose over Vico**, because Vico's marker cannot flip its label to the left at the edge. The chart's Y range is fixed, so the overlay maps a value to a height exactly.
- **P4. Report list is grouped by day.** It uses `DayHeader` and one card per day like Transactions, without the day's net.

### Text roles

A feature picks a role, never a Material style (rule 9). Each token on `FinoteTypography` aliases a Material style. A line may change size or weight a little when it moves to its role.

| Role | Token | Maps to | Color | Used for |
|---|---|---|---|---|
| Screen title (top bar) | in `FinoteTopBar` | `titleLarge` | `onSurface` | every pushed screen |
| Heading inside content | `typography.heading` | `titleLarge` | `onSurface` | form title, sheet title, page title |
| Section label | `typography.sectionLabel` | 13/18 semibold | `onSurfaceVariant` | above a card or a group: `FinoteSection`, `DayHeader` |
| Field label | `typography.fieldLabel` | `labelMedium` | `onSurfaceVariant` | above a non-text control in a form: chips, a picker |
| Field text | `typography.fieldText` | `bodyLarge` | `onSurface` | text in or imitating a field: `FinoteTextField`, `FinoteSearchField` |
| Body | `typography.body` | `bodyMedium` | `onSurfaceVariant` | dialog text (`FinoteDialog`), notices, sheet text |
| Long read | `typography.bodyLong` | `bodyLarge` | `onSurface` | onboarding only (`SetupScreen`) |
| Banner text | `typography.body` | `bodyMedium` | `onSurface` | `FailedInboxBanner`, `ListenerOffBanner`, `BalanceDriftBanner`, `NotificationOffBanner`, `CoveredNotice` (a message in a fill card). A named exception to the Body color: a banner is a message, not secondary text (the small line under a banner message is still `caption`) |
| Caption | `typography.caption` | `bodySmall` | `onSurfaceVariant` | hints, footnotes, chart legends, small print |
| Row title, row subtitle | `rowTitle`, `rowSubtitle` | | `onSurface`, `onSurfaceVariant` | every row, a log row too |
| Amounts | `amountLarge`, `amountMedium`, `amountSmall` | | by `MoneyKind` | inside `MoneyText` |
| Empty state, chip, button, tab label | in the component | | | a component's own style stays a Material name (`ui/common/` is exempt) |

- Close roles: a label that names the control right under it is `fieldLabel`; any other small secondary text is `caption`.
- A use that fits no row is a finding for the owner, not a new token.
- A shared component that draws a role a feature also draws (the field label, the fee line of `TransactionRow`) uses the role token, so a role changes in one place.

### Text colors

| Meaning | Color |
|---|---|
| Primary text | `scheme.onSurface` |
| Secondary text (labels, captions, subtitles) | `scheme.onSurfaceVariant` |
| A de-emphasized row (hidden, archived) | its normal colors at `colors.mutedAlpha`, on the whole row |
| Disabled | `colors.disabledAlpha` (components handle it) |
| An error message (a field error, a form error line) | `colors.expense`, the red `FinoteTextField` uses |
| A status with a bar (over a limit) | the tone of its bar: `scheme.error` for `Over`, `colors.warning` for `Warning` |
| A status with no bar (spending pace up or down) | `colors.expense` when bad, `colors.income` when good, always with words or a sign |
| Accent text (a link-like action, an "open" hint, a highlighted count) | `scheme.primary` |
| Money | by `MoneyKind`, inside `MoneyText` only; an expense takes the text color. Exception: `NetWorthChangeLine` passes red through `style` for a fall. Exception: a `FinoteDeltaChip` colors its amount through `style` (the tone's `onContainer` or `onSurfaceVariant`) with `MoneyKind.Neutral`, and always shows an arrow glyph. Exception: a state amount (the Overview hero when the budget is over, used up, or will not cover the bills still due) passes `amountColor` to `BalanceHeroCard`, always with its state word; its `MoneyText` stays `Neutral` |

### Spacing tiers (D3)

Binds every screen. Use the token of the tier, not the nearest number. A gap is measured to what the eye sees: the edge of the visible pill, track, or card, never the edge of an invisible 48dp touch box. A touch box may overlap the gap around it, so a control whose picture is lower than 48dp (a chip, a switch, a trailing icon button) takes the gap from its picture and keeps its touch target some other way (see Press feedback).

| Tier | Token | Use |
|---|---|---|
| Inside one text block | `xs` 4 | title and subtitle, amount and fee line, amount and share % |
| Inside one row or card | `sm` 8 / `md` 12 | elements stacked in a card (8), icon and text (12), row padding (12), card padding (12) |
| Between separate cards in a list | `md` 12 | inbox items. Budget rows and net worth months are rows inside one card each (`FinoteRowList`), not a card per row |
| A day header and its card; between day groups | `md` 12; `xl` 24 | `transactionDays` (Transactions, Search) and the Report list; the Report summary card to the first day header is also `xl`, and so are the blocks between them on a category page (budget, months, parts). `DayHeader` pads only its sides: the list draws these gaps and nothing is added to them |
| Search entry and the filter chips under it; between banners | `md` 12 | Transactions, Search: the entry or field to the chips. Transactions: the banners scroll with the list under the pinned chips, `md` apart and `xl` above the first day |
| Search total line and the first day header | `sm` + list top `sm` = 16 | Search: the bottom padding of the total line, plus the top of `padding.list`; `DayHeader` adds none |
| Between sections | `xl` 24 | Settings groups, Overview and Reports blocks, Budget total and category blocks |
| A top control (`MonthSwitcher`, the category tabs, the filter chips) and the first content below it | `xl` 24 | Reports, Budget, Categories, Transactions, Search |
| Screen side margin | `lg` 16 | every screen |
| Section heading and its card | `sm` 8 | `FinoteSection`, Budget categories, the budget of a category page. Where a bar carries today's tick, the heading row ends with `budget_marker_hint` |
| Field label and its control | `xs` 4 | "Category" label over chips |
| Helper line under its control | `xs` 4 | the field's error or counter line, the "N other items hidden" line under the ad keyword field, the Copy note under the Copy button, the archived-account line under the cash-entry selector cells |
| Lines of one amount summary | `sm` 8 | `ReconcileSheet`: the in-app balance, the typed amount (with its label), the difference |
| Chips of one group | `sm` 8 | between chips (and the swatches of `ColorPicker`) on a line and between wrapped rows: a `FlowRow` sets both `horizontalArrangement` and `verticalArrangement`; a `LazyRow` of chips sets `horizontalArrangement` |
| Items of a delta chip | `xs` 4 | `FinoteDeltaChip`: between the arrow, the signed amount and the percent, and between wrapped lines |
| A delta chip beside an amount in a row | `xs` 4 | the chip and the amount it explains, on one line; they wrap by whole pieces (`BucketList` rows) |
| Inside a stat pair | label to amount to badge `xs` 4; between the two columns (or stacked) `md` 12 | `FinoteStatPair` |
| FAB to the end of the Overview list | the measured `FinoteFab` height + `2 * lg` 32, added to the content padding (nav bar and snackbar reserve) | `OverviewScreen`: `lg` is the FAB's margin under it and the same again as the gap above it, so the last row clears the FAB at every font size |
| The items of the net worth footer | `sm` 8 between the title and the sparkline, and between the total and the chip; `xs` 4 between the two lines | `NetWorthFooter` in Reports: two fixed lines (title with the sparkline at its end, then total with chip), so the height does not change when the chip or sparkline is missing |
| The reading line under the column chart | `sm` 8 | `MonthChartSection` (`TrendBlock`, `MonthAmountBlock`): the line for the chosen month sits `sm` under the chart, like the sentence above it |
| Chart legend | `md` 12 between entries; `xs` 4 from swatch to label and between wrapped rows | `PaceCard` |
| Between fields of one form group | `lg` 16 | every form screen and form sheet |
| Between groups of a form (the fields, a section of rows, a danger action) | `xl` 24 | `FinoteForm` spaces its children at this tier |
| Children of a dialog's `content` slot | `md` 12 | the gap `FinoteDialog` puts between its own parts |
| Between stacked buttons of one group | `sm` 8 | Save and Cancel |
| Sheet title and the sheet content | `sm` 8 | drawn by `FinoteBottomSheet` (`title`) |
| Sheet content and its footer | `lg` 16 | drawn by `FinoteBottomSheet` · no caller value. With a footer the scrolled content is padded `xs` below, which keeps the touch margin of a control under 48dp that ends it, and the footer is padded `lg - xs` on top, so the pick list and the footer button are 16 apart, as in `FinoteForm` |
| Top of a list under a top bar | `sm` 8 | pushed screens: `ScaffoldPadding.list` |
| Top of a form under a top bar | `sm` 8 | drawn by `FinoteForm`; with no `footer` it also draws `sm` under the last group |
| Form content and its footer | `lg` 16 | drawn by `FinoteForm` · no caller value. With a footer the scrolled content is padded `xs` below, which keeps the touch margin of a control under 48dp that ends the form, and the footer is padded `lg - xs` on top, so the last group and the footer button are 16 apart, as in `FinoteBottomSheet` |
| Bottom of a list | pushed screen: `sm` 8 + system bar; tab root: nav bar + `lg` 16 (already in `bar`) | every scrolled screen |
| Blocks of a long-read page | `xl` 24 between blocks, `sm` 8 inside a block | `SetupScreen`; its title also has `md` 12 above it (no top bar draws a gap) |
| Blocks of the cash-entry keypad page | `md` 12 | `KeypadPage`: source notification, type row, amount, selectors, reimbursement, keypad, covered notice. Today's value, kept: the page height sets every sub-page's height |
| Cells of the cash-entry selectors | `sm` 8 | `Selectors`: between cells on a line and between lines. Today's value, kept |

### Press feedback (D1)

- Every clickable surface shows the Material ripple, clipped to its own shape and reaching its edge. Press never scales or moves the surface: no `scale`, no size change. The row menu is the one exception: it lifts a copy of the row by `motion.menuLiftScale`; the row itself stays.
- The ripple matches what the user sees. A round swatch (`ColorPicker`) has a round ripple: it lays out as the circle, like a chip. When the touch target is larger than the visible pill, there are two ways to keep it, and the gap around it is measured to the pill either way (D3). A nav item keeps the 48dp target on the outer box and draws the indication on the pill through a shared `MutableInteractionSource`. A chip lays out as the pill, with `selectable` after `clip`, so the ripple fills the pill; its 48dp target is Compose's own minimum touch target: a pointer node smaller than 48dp is hit in the margin around it (`ViewConfiguration.minimumTouchTargetSize`), through its parents too, unless a clipping parent (a `clip`, a card, the edge of a scroll view) cuts that margin. Do not wrap such a chip in a 48dp box again.

### Gestures

1. One gesture has one meaning in the whole app. Tap opens. A long press on a data row opens its menu. Drag exists only in reorder mode.
2. A gesture is a shortcut, never the only way. Each one has a visible button that does the same, and an action for the screen reader. Exception: a budget row has no button for edit and delete, because its tap opens the report; its menu and its screen reader actions do both.
3. A swipe from end to start deletes. It is not configurable. The other direction stays empty, except on a budget row, where it edits.
4. What can be undone is not asked first. A swipe deletes at once and shows "Undo". Only the last delete can be undone; the others are in the trash. Deleting several items still asks once, with the count. What has no undo asks first: deleting a balance correction, splitting a transfer, deleting a budget, and deleting, ignoring or merging an account.
5. Swipe is off while selecting. A read-only transaction (of an archived, ignored or deleted account) has a tap, which shows it, and no menu. The row of an archived or ignored account itself is muted and still has a menu, because its actions bring it back. A balance correction has a menu and no swipe. The same goes for a row that shows only the fee of a transfer: a swipe would delete the whole transfer.
6. Never fight Back for the screen edge: no gesture exclusion areas.

Today the app has tap, a long press for the row menu on transactions, on accounts, on budgets and in the trash, swipe to delete on transactions and budgets, swipe to edit on budgets, and drag in reorder mode.

| When | `HapticFeedbackType` | Who plays it |
|---|---|---|
| Long press to open a row's menu | `LongPress` | `combinedClickable` itself. The code adds no call, or it vibrates twice |
| A row is lifted to drag | `GestureThresholdActivate` | `ReorderHandle` (not built yet) |
| A dragged row changes place | `SegmentFrequentTick` | the reorderable list (not built yet) |
| A dragged row is dropped | `GestureEnd` | `ReorderHandle` (not built yet) |
| A swipe passes the delete or edit threshold | `GestureThresholdActivate` | `FinoteSwipeRow`, once per crossing |
| Tap, scroll, open a screen, save | none | |

### Swipe to delete

`FinoteSwipeRow`, through `TransactionRow(onSwipe = ...)`. The four transaction lists use it. A list gets its row gestures from `TransactionRowActions` (`longClickOf`, `swipeOf`), which asks the domain what the row allows; wrap both calls in `remember`, or the rows cannot skip.

- Only the position decides, never the speed: a lift past `motion.swipeDeleteFraction` of the width deletes, a lift before it brings the row back.
- A touch that first moves more up or down than sideways belongs to the list until it ends. A long press ends the swipe of that touch.
- Behind the row is `expense.color` with `ic_delete`: at `mutedAlpha` before the threshold, at full strength past it. Red shows only where the row has left.
- The row waits outside until the delete is answered. It comes back when the delete failed or was undone.
- Every list of swipeable rows is keyed by id.
- The screen reader gets the same delete as a custom action of the row.
- A budget row (`BudgetRow`) also swipes from start to end to edit: `scheme.primary` with `ic_edit`, the same threshold. Its delete has no undo, so past the threshold the row comes back and a dialog that names the budget asks.

### Row menu

`FinoteContextMenu` with `rememberMenuSource` and `Modifier.menuSource`. The four transaction lists and the ⋮ of the transaction detail share one menu, `ui/transactionmenu`. The accounts page and the ⋮ of the account sheet share `AccountMenu` in `ui/settings/accountactions`. The trash has its own, `TrashRowMenu`, and so do budget rows, `BudgetRowMenu`.

- The page dims. For a row it also blurs from API 31, and a copy of the row is lifted above it; below API 31 the dim alone does the work. A button source is not lifted and does not blur.
- The panel is a `raised` surface, `sizes.menuWidth` wide, below the row or above it when there is no room. It scrolls when it is taller than the window.
- Every action in the menu can also be reached without the long press: a tap opens the detail, and its ⋮ opens the same menu. In the trash, the detail sheet restores and "Select" in the top bar selects. Budget rows are the exception (Gestures, rule 2).
- A destructive item is last, red, with a divider above it. It acts at once and shows "Undo"; one without an undo asks in a dialog first (rule 4).
- Only the actions the row allows are listed. The domain decides them (`TransactionActionRules`, `AccountActionRules`), not the screen. A row with none has no long press.
- The menu closes when its row leaves the list. It never moves to another row.

### Select mode

`TrashScreen` is the model.

- It starts with "Select several" in the row's menu (that row is selected) or with "Select" in the top bar (nothing is). Close, Back and a finished action end it. An item that disappears leaves the selection.
- Outside the mode a row has one `combinedClickable` with `Role.Button` and an `onLongClickLabel` (the menu). In the mode it has one `toggleable` with `Role.Checkbox` and opens nothing. Both go in the `modifier` of `FinoteListRow`, with its `onClick` null, so the row has one role.
- The leading slot shows `ic_check_circle` or `ic_radio_button_unchecked` in a `FinoteRowIcon`, as wide as the icon it replaces: nothing shifts.
- The top bar shows the count, "Select all" and a close icon. From font scale 1.5 "Select all" gets its own row in the bar's `pinned` slot.
- The action is one `FinoteButton` with the count in a footer under the list, disabled at 0 and while it runs.
- A day with many rows is split into cards of 20 rows, each its own lazy item, because ignoring an account can delete hundreds of rows at one moment.

### Lists of rows (D2)

- A row inside a list card fills the card's width. The card clips the ripple at its rounded corners. `FinoteListRow` pads itself `md` on all sides.
- Between rows sits a 1dp `FinoteListDivider`, inset at the start to line up with the title of the row below it (that row's `indent` and leading slot count) and at the end by `md`. No divider before the first row or after the last, except above a `FinoteFoldButton` in a card (`FoldingSection`). Rows of one list share one leading width: a leading icon that is not a `CategoryIcon` goes in `FinoteRowIcon`, and either every row of the list has a leading slot or none does.
- A list of rows is always drawn by `FinoteRowList` or `finoteRowItems`. They draw the dividers from the list of items, so no screen can forget one. Never wrap rows in a hand-made `Column` with dividers.
- A `FinoteSection` card has zero content padding. Non-row content in the same card (text, a field, a button) goes in `FinoteCardInset`.
- A sheet or dialog that pads its content lets its rows break out of that padding, or drops the padding for the row list. Breaking out is `Modifier.escapeSidePadding(<the parent's side padding>)` on the list, plus `indent = <side padding> - md` and `endIndent = <side padding> - md` (on both ends) on every row, and `indent` in the list's `indent`, so the row titles line up with the text around them and the trailing switch, check or amount sits at the same margin.
- In a form sheet or form screen whose content can outgrow the screen, Save sits outside the scrolled area (the sheet `footer` or the `FinoteForm` `footer`) and stays visible.

### Sheets

- `FinoteBottomSheet(title = ...)` draws the title as a `typography.heading` heading, `sm` above the content, and scrolls with it. A sheet never draws its own title `Text`.
- One trailing icon button beside the title goes in `titleTrailing`. A sheet whose header holds more than that (the paged cash-entry sheet, a back arrow) keeps its own header row, but its title is `typography.heading` and sits `sm` above the content.
- An action that ends the sheet (Save, Apply, Clear, Done) goes in `footer`, with no top padding of its own: the sheet draws the `lg` above it. Content holds only what the user picks or edits.
- A form in a sheet (BudgetEdit) uses `title` and `footer`, never `FinoteForm`: the sheet already scrolls and pads, and a scrolling column inside it crashes. Its `footer` holds the form error line (`caption`, `colors.expense`) `sm` above Save, and is null while `isLoading`, so Save cannot write defaults over an edit. The fields sit `lg` apart, and a danger action comes last in the content, `xl` above it.
- A pick is a `PickerRow` (`subtitle` for a mark such as "hidden"; no hand-drawn check). Rows that break out of the side padding follow D2.

### Screen frame

- Navigation picks the padding: the entry of a pushed list screen passes `padding.list` where it passed `padding.page`. The screen takes `PaddingValues` and adds no `sm` of its own.
- The side margin `lg` is drawn exactly once: by the row (inside it, after `clickable`, so the ripple reaches the edge; D1) or by the list `contentPadding` (a list of cards, whose card clips its own ripple), never both and never by the screen around them. A skeleton list takes the same side padding as the rows or cards it stands in for.
- A control pinned above a scrolling body goes in the top bar's `pinned` slot, so the divider is under it. It keeps `sm` under itself in the bar; the body adds the rest of its gap (`xl - sm`). Search keeps its own gaps. In Transactions, on a window lower than `sizes.shortWindowHeight` 480 (landscape, split screen), the search entry and the chips are the first item of the list instead: pinned, they could cover all of it.

### Loading, empty, and error states

| State | Rule |
|---|---|
| Loading | `FinoteSkeletonList`: 5 rows by default, 3 under a hero or chart skeleton. A list of cards passes the card height; every skeleton list passes the side padding its real rows or cards draw (`PaddingValues(horizontal = lg)` for a row list; none when it sits inside a list whose `contentPadding` already holds the margin); Budget uses row blocks (its categories are rows in one card). A screen whose first block is not a row (a chart, a hero card) draws its own block skeleton first (not the Report list of a category: its budget bar and months may both be missing, so it keeps the row skeleton of every other filter). When the block can end up shorter or taller than its skeleton (the Overview hero without a budget), the item keeps one `Box` across the swap with `animateContentSize(motion.standardSize)`, so the blocks below slide. A list of day cards (Transactions, Search) puts `DayHeaderSpacer` before its skeleton rows, so the first card lands where the first block was. A first block that needs no storage is drawn as it is, outside the loading, error and list branches (Categories keeps its tabs, Capture its access row and its patterns section). A form keeps one block per field, not a list |
| Empty | `FinoteEmptyState`. In a `LazyColumn` it is one item; outside a list it is centered in the space left |
| Load error | `FinoteErrorState(onRetry)`: always with Retry, text `load_error` in all four `strings.xml`. A retry restarts the load as Budget does (a `retry` flow re-collected). No per-screen error string |
| Reload fails, same key (same month, same filter) | The data stays. A snackbar says `load_error` with a Retry action; it stays until the user acts or leaves the screen. On Overview and Reports, whose ViewModels outlive them, it shows only while the screen is resumed and the failure still stands, and a return to the tab also reloads the blocks that hid themselves on an error (`LoadRetry.failedSilently`); Budget does that for its bills, and Report for the budget bar of a category page. An Undo message goes ahead of it, and it comes back after. Every screen with a same-key reload applies it: Budget, Overview (a new month is a new key), Reports, NetWorth, Report (a fixed key: its failure after the first load is a reload), Transactions, Search (the query plus its chips), Tags (a fixed key), Trash (a fixed key: a new day loads the same trash), Accounts, Categories (a fixed key: the tab only filters what is loaded), KeywordRules (a fixed key), Inbox (a fixed key), Recurring (a fixed key: a new day re-groups the same plans), Capture (a fixed key: its banks and keywords are one chain; the auto-update switch and the last check come from preferences, outside it), Logs (a fixed key) |
| Load fails, new key (a new month or filter) | `FinoteErrorState`, never the old key's data under the new title |

| Screens | Today | The screen branch |
|---|---|---|
| Budget, NetWorth, Overview, Transactions | retry already | move to `FinoteErrorState`; all four also get the same-key snackbar |
| Search, Report | show an error with no retry | get a retry intent (both also get the same-key snackbar) |
| Accounts, Categories, KeywordRules, Inbox, Capture, Logs, Tags | swallow the failure and show the empty state (Inbox: a blank screen; Tags: an empty state that says the load failed) | get a loading skeleton, an error state, a retry intent and the same-key snackbar |
| CashEntry, BudgetEdit, KeywordRuleEdit, Settings | exempt | none |

Why the four are exempt:

- CashEntry: when its load fails the screen closes, so there is no screen left to show an error on.
- BudgetEdit: when its load fails the sheet hides, with nothing left to retry.
- KeywordRuleEdit: when its load fails the screen closes.
- Settings: it loads only hints (the bank count, the inbox count and its unseen dot). The rows are fixed, so no list is left to show an error on.

A source that only names or decorates what is on screen is not a load: its failure stays silent and keeps the last value (the bank names from the parser rules in Inbox and Logs fall back to the package; the spinner of Capture's check button). The preferences of Capture are no storage load either: they keep updating when the banks fail, and its switch waits for its first value behind a skeleton block.

Five more loaders are in no list above and are not findings:

- `AccountEditViewModel`, `CategoryEditViewModel` and `RecurringEditViewModel`: they load the one record the form edits, and follow the form's rule (Forms): the form area shows `FinoteErrorState` with Retry, the top bar stays, there is no footer.
- `AccountActionsViewModel`: it reads the accounts beside the accounts list, for the sheet and the menu over it. The list owns the load message. Its own reload failure is silent, unless the user waits for its result, and the next request reads again. With no accounts yet the sheet shows `FinoteErrorState`.
- `NavBarViewModel`: it loads only the hint that decorates the bar (the dot on the Settings tab). It is a decoration source, so its failure stays silent and keeps the last value.

A ViewModel that loads from storage and is in none of these lists is a finding. Each screen branch adds a ViewModel test for the retry.

### Forms

| Case | Rule |
|---|---|
| A full-screen form | `FinoteForm`: pass `padding.page` as `contentPadding`; the form consumes it. `xl` between groups, `lg` between the fields of a group. Save and the main action go in `footer`. `AccountEditScreen`, `CategoryEditScreen` |
| The form error line (it belongs to no single field) | In the footer, above Save, so 200% font never scrolls it off |
| A danger action (Delete, Archive) | The last child of the content, `xl` above it |
| A form that ends in a long pick list (`KeywordRuleEditScreen`, a `LazyColumn`) | Keeps its `LazyColumn` with the same tiers: `sm` under the top bar, fields `lg` apart, `xl` before the category group. Its rows break out of the side padding (D2: `indent` and `endIndent`, `lg - md`). Save in a pinned bar under the list, Delete in the top bar. A named exception: no other form puts Delete there |
| `CategoryEditScreen` reorder mode | Has its own Done button; the `FinoteForm` footer is hidden in that mode |
| A form whose record fails to load (`AccountEditScreen`, `CategoryEditScreen`) | The form area is `FinoteErrorState(onRetry)`; the top bar stays so Back works; no footer. Retry loads again. A form loads once, so there is no same-key snackbar: a failure after the form showed keeps the form and shows the storage-failed snackbar. Create mode that loads no record is unaffected (`CategoryEditScreen` still loads the categories in create mode, so it follows the rule) |
| A form while its record loads (`AccountEditScreen`, `CategoryEditScreen`, `KeywordRuleEditScreen`) | The top bar stays; the form area is `FieldSkeletons`, one block per field, `lg` apart (the fields of one group), in the same frame as the loaded form; no footer or Save. `KeywordRuleEditScreen` hangs its blocks `sm` under the bar and keeps its pinned Save out. A form in a sheet (BudgetEdit) draws the same blocks inside the sheet, with the `title` shown and no `footer`. Each caller keeps its own count |
| A form in a sheet | Sheets, never `FinoteForm` |
| A form title inside content | `typography.heading` |

### Buttons

| Case | Rule |
|---|---|
| In a form footer or a sheet footer | full width |
| In an empty or error state, in a row, in a card | wrap width; in a row or card `Ghost` or `Secondary` |
| Two stacked buttons | primary on top, the other below, `sm` apart |
| A danger action | `Danger` style, last, `xl` above it, never in a footer next to Save |

### Icons

An icon in content that is not a row leading icon is `sizes.iconMd`; in a chip or a small badge, `sizes.iconSm`. An empty leading slot is `Spacer(sizes.avatar)` (or `PickerRow(reserveLeading = true)`).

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

Dialogs, sheets, the row menu, and the date picker draw in the main window. They do not open an Android window: a new window costs a slow first frame (N-37).

- `FinoteModalHost { }` wraps the screen once per window: in `MainActivity`, in `CashEntryActivity`, and in the root of an overlay test. Without it an overlay has nowhere to draw. The host fills the window; the overlays draw above its content.
- Back closes the topmost overlay first. `FinoteDialog` and `FinoteBottomSheet` each have a `BackHandler` that is on while they are composed, so they also take Back during the exit animation (the press is swallowed). A `BackHandler` inside the sheet content wins over it.
- The page behind takes no touch until an overlay has left the composition, so the exits of the row menu and the sheet are short: the menu leaves with `motion.standard`, and the scrim of a sheet has no exit of its own. `FinoteBottomSheet` turns off the tap and Back handlers of the library: each of them restarts the exit.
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
- Color follows `kind`: income and transfer have a color; `Expense` and `Neutral` use the text style color or `onSurface`. Ordinary spending is told by its minus sign, never by red. Red is for a problem or a bad change: a late bill, over a limit, faster spending, net worth that falls, a month below zero, an error, delete. The sign always carries the meaning, so color is never the only signal.
- In tests write `\u00A0` and `\u2212` as escapes. A formatter or a tool write can turn them into raw characters and break the string compare. After `spotlessApply` or any tool write, check that `MoneyFormatTest.kt` and `MoneyFormat.kt` still hold the escapes.
- Unit tests use JDK locale data. A device uses ICU. The space or the dong position can differ. Check the four languages by eye on a device once.
- Money is `Long`. Never `Double`.

### Hidden amounts

The eye in Overview's top bar hides every amount in the app. `AmountPrivacyRepository` keeps the choice across restarts; `MainActivity` provides it as `LocalAmountsHidden` (`ui/common/AmountVisibility.kt`), outside the modal host.

- `MoneyText` and `moneyString` give "••••• ₫", the same for every amount: no sign, `onSurfaceVariant`. A screen does nothing for it.
- A content description or a snackbar with an amount uses `spokenMoneyString` ("amount hidden"). A visible sentence with an amount adds `Modifier.spokenWhenHidden`. Both change nothing while amounts show.
- Raw bank text does not pass through `MoneyText`: show `notification_text_hidden` in its place.
- A surface where the user types or confirms an amount is wrapped in `AmountsAlwaysShown`, with the sentences built for it inside the wrap: the cash entry, budget edit, account edit and recurring edit forms, `ReconcileSheet`, `MergeTargetSheet`, `MergeDialog`, `PeriodAnswerSheet`, `AdKeywordSheet`. Nothing else is exempt.
- Bars, shares and chart shapes stay; the net worth sparkline turns neutral. A chart shows no amount on an axis or a marker.

## Known risks

- Reference PNGs were made on Windows. Layoutlib on Linux (GitHub Actions `quality-gate`) may render text a few pixels differently, and `testDebugScreenshotTestDefaultTestSuite` would fail on the first CI run. If it fails only for that reason, decide with the owner: allow a small difference threshold, or generate the references on CI. This is not yet checked on CI.
- The AGP test suite API (`testOptions.screenshotTests`, engine `0.0.1-alpha18`, flag `android.experimental.enableScreenshotTest`) is experimental. A new AGP version can change the DSL or the task names.

## Screen checklist

`reviewer` runs this on every screen a branch touches; `coder` runs it before reporting done. Every line is yes or no. A no is a finding.

- Text: every `Text` uses a role token from Text roles; no `typography.material.` in feature code.
- Colors: every text color is a row of Text colors; an error message is `colors.expense`; money goes through `MoneyText`.
- Spacing: every gap is the token of its tier in Spacing tiers (D3); the side margin is `lg`, drawn once (Screen frame). A gap with no D3 row is a finding for the owner, not a guess.
- Press and rows (D1, D2): every clickable surface keeps its ripple; every list of rows is `FinoteRowList` or `finoteRowItems`.
- Sheets: the title is `title`; an action that ends the sheet is in `footer`; a pick is a `PickerRow`.
- Frame: a pushed list screen gets `padding.list`; a pinned control sits in the top bar's `pinned` slot.
- States: loading is `FinoteSkeletonList` (or its own block first), empty is `FinoteEmptyState`, a load error is `FinoteErrorState` with Retry; a same-key reload failure keeps data and shows the snackbar.
- Forms: a full-screen form is `FinoteForm`; Save and the error line are in the footer; Delete is last (or in the top bar only for a long pick list).
- Buttons: width, style, and order follow Buttons; a danger action is `Danger`, last.
- Icons: content icons are `iconMd` (`iconSm` in a chip or badge); an empty leading slot is `sizes.avatar`.
- Strings: no hardcoded text; a new string is in all four `strings.xml`.
- Font scale 200%: no clipped amount or title, Save still visible.
- Accessibility: touch targets 48dp, a `contentDescription` on every icon-only button, `heading()` semantics on page and sheet titles.
- Dark mode: every new state is checked in the Dark screenshot.
- Screenshots updated and opened.

For checks this doc does not cover, use `ui-ux-pro-max`.
