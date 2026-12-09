# Design system v3: a rule for every UI decision

Date: 2026-12-09. Status: approved 2026-12-09.

## Intent

`docs/design-system.md` has rules for tokens, components, rows, and the list screens. It has no rule for many other
choices a screen makes: the text style of a caption, the gap in a form, the layout of a sheet, the top and bottom
padding of a list, the loading, empty, and error states. Each screen picked its own values, so screens disagree. The
owner found one case (the gap under `MonthSwitcher`: 24 on Overview, 12 on Budget). A sweep on 2026-12-09 found more:

- Caption text uses `bodySmall`, `labelSmall`, and `labelMedium`. Body text uses `bodyMedium` and `bodyLarge`. Error
  text outside a field uses `colors.expense` in some places and `scheme.error` in others.
- The gap under a sheet title is `sm`, `md`, or none. The action of a sheet sits in `footer` or in the content.
  Two sheets draw their own check icon instead of using `PickerRow`.
- The gap between form fields is `md` (KeywordRuleEdit, BudgetForm) or `lg` (AccountForm, CategoryForm). BudgetForm
  puts Save inside the scrolled content, against D2.
- The top and bottom padding of a list differs per screen.
- Skeletons have 3, 4, or 6 rows. The same load error shows `ic_receipt_long` or `ic_pie_chart`. Some load errors
  have a retry button, some do not.

**Why.** Agents write most UI here. An agent reads the doc and checks its work against it. When the doc is silent, the
agent guesses, and two agents guess differently. The owner wants a doc an agent can check every screen against, so
the screens stay consistent without a human spotting each case.

## Goals

1. Every visual decision that a feature screen makes has a rule in `docs/design-system.md`: text role, text color,
   spacing at every level, screen frame, sheet, dialog, form, button, loading, empty, and error state.
2. Where screens drifted more than once, code makes the rule hard to break: a semantic token, a component, or a
   Konsist rule.
3. A checklist at the end of the doc that `reviewer` and `coder` run on every screen they touch.
4. Every existing screen and sheet follows the new rules.

## Non-goals

- New colors, a new type scale, or new token values. The values in `FinoteSpacing`, `FinoteTypography`, and
  `FinoteColors` stay. v3 names roles and picks among existing values.
- A visual redesign. A screen looks the same or closer to its siblings, never new.
- Rules for the cash-entry keypad internals (its own component, already described).

## Anti-goals (a failure even if it works)

- A doc so long that an agent skims it. Each rule is one table row or one line.
- A wrapper component for every layout. Only the shapes that drifted twice get a component.
- A split of a readable file only to fit a new component.

## Constraints

- `docs/architecture.md` and the Konsist tests in `app/src/test/java/io/github/toanhp123/finote/architecture/` stay
  the enforcement point. New rules that a machine can check go into `DesignSystemKonsistTest`.
- Features import only `Text` and `Icon` from Material 3 (rule 1).
- A new public component needs `@FinotePreviews` and a screenshot test (existing process).
- Every change to the look of a screen updates its screenshot references, and someone opens the changed PNGs.
- Multi-language: no new hardcoded text. A new error string goes to all four `strings.xml`.

## Approaches

| | What | Trade-off |
|---|---|---|
| A | Only rules in the doc | Fast. Screens still hand-write values, only `reviewer` catches drift |
| B | Everything in code: semantic spacing tokens, frame components for every layout, Konsist bans raw tokens | Nothing can drift. Rewrites every screen and most screenshots |
| **C (picked)** | Rules for every area in the doc. Code only where drift repeated: semantic text styles, sheet header, form frame, loading and error states, list padding | Locks the repeat offenders, leaves block spacing to tiered tokens and `reviewer` |

The owner picked C on 2026-12-09.

## Design

### 1. Text roles (new section in the doc, plus tokens)

Add semantic text styles to `FinoteTypography`. Each maps to an existing style. A line that moves to a different
role may change size or weight a little (owner answer).

| Role | Token | Maps to | Color | Example |
|---|---|---|---|---|
| Screen title (top bar) | (in `FinoteTopBar`) | `titleLarge` | `onSurface` | every pushed screen |
| Heading inside content (form title, sheet title, page title) | `typography.heading` | `titleLarge` | `onSurface` | `BudgetForm`, `PickerPage`, every sheet |
| Section label (above a card or a group) | `typography.sectionLabel` (exists) | 13/18 semibold | `onSurfaceVariant` | `FinoteSection`, `DayHeader` |
| Field label (above a non-text control in a form: chips, picker) | `typography.fieldLabel` | `labelMedium` | `onSurfaceVariant` | `BudgetForm`, `AccountFormSection` |
| Field text (text that sits in or imitates a field) | `typography.fieldText` | `bodyLarge` | `onSurface` | `FinoteTextField`, `FinoteSearchField`, `SearchEntry` |
| Body | `typography.body` | `bodyMedium` | `onSurface` | notices, dialog text, sheet text |
| Long read (onboarding only) | `typography.bodyLong` | `bodyLarge` | `onSurface` | `SetupScreen` |
| Caption, helper, small print | `typography.caption` | `bodySmall` | `onSurfaceVariant` | hints, footnotes, chart legends |
| Row title, row subtitle | `rowTitle`, `rowSubtitle` (exist) | | `onSurface`, `onSurfaceVariant` | every row, including a log row |
| Empty state title, message | (in `FinoteEmptyState`) | `titleMedium`, `bodyMedium` | | |
| Amounts | `amountLarge`, `amountMedium`, `amountSmall` (exist) | | by `MoneyKind` | |
| Chip, button, tab label | (in the component) | | | |

- New Konsist rule 9: `typography.material.` does not appear in `ui/`, except `ui/common/`. A feature names a role.
  Today 87 uses in 50 feature files; each maps to a row above. A use that maps to no row is a finding to bring to the
  owner, not a reason for a new token.
- How to pick between two close roles: a label that names the control right under it is `fieldLabel`; any other
  small secondary text is `caption`.
- The plan carries the full map, one line per use (file:line, today's style, role), written before any code. The
  foundation branch does not decide it on the fly.
- Shared components that draw a role a feature also draws (the field label in `FinoteTextField`, the fee line in
  `TransactionRow`) use the role token, so a role changes in one place. A component's own internal styles (button
  label, chip label, empty-state title) stay Material names; rule 9 keeps `ui/common/` exempt.
- `titleSmall` in `CategoryPickerSheet` (a group label in a sheet) becomes `sectionLabel`. A log row title
  (`bodyLarge`) becomes `rowTitle`.

### 2. Text colors (new section in the doc)

| Meaning | Color |
|---|---|
| Primary text | `scheme.onSurface` |
| Secondary text (labels, captions, subtitles) | `scheme.onSurfaceVariant` |
| A de-emphasized row (hidden, archived) | its normal colors at `colors.mutedAlpha` on the whole row |
| Disabled | `colors.disabledAlpha` (components handle it) |
| An error message (a field error, a form error line) | `colors.expense`, the same red `FinoteTextField` uses |
| A status, not an error (over a budget limit) | the tone of its bar: `scheme.error` for `ProgressTone.Over`, `colors.warning` for `Warning` |
| A status with no bar (a trend: spending pace up or down) | `colors.expense` when bad for the user, `colors.income` when good, always with words or a sign |
| Accent text (a link-like action, an "open" hint, a highlighted count) | `scheme.primary` |
| Money | by `MoneyKind` inside `MoneyText` only |

This settles the `expense` and `scheme.error` split: error messages use `expense`, over-limit status keeps
`scheme.error` with its bar.

### 3. Spacing (D3 rewritten as a full ladder)

D3 grows into one table that covers every level. The existing rows stay. New rows:

| Tier | Token | Use |
|---|---|---|
| Field label and its control | `xs` 4 | "Category" label over chips |
| Between fields of one form group | `lg` 16 | every form screen and form sheet |
| Between groups of a form (the fields, a section of rows, a danger action) | `xl` 24 | `FinoteForm` spaces its children at this tier |
| Children of a dialog's `content` slot | `md` 12 | the same gap `FinoteDialog` puts between its own parts |
| Between stacked buttons of one group | `sm` 8 | Save and Cancel |
| Sheet title and the sheet content | `sm` 8 | drawn by the sheet header (part 4) |
| Sheet content and its footer | drawn by `FinoteBottomSheet` | no caller value |
| Top of a list under a top bar | `sm` 8 | pushed screens (`ScaffoldPadding.list`, part 5) |
| Bottom of a list | pushed screen: `sm` 8 + system bar; tab root: nav bar + `lg` 16 (already in `bar`) | every scrolled screen |
| Blocks of a long-read page | `xl` 24 between blocks, `sm` 8 inside a block | `SetupScreen` |

Rules that stay as written: inside a text block `xs`, inside a card `sm`/`md`, between cards `md`, day header and card
`md`, between sections `xl`, top control and content `xl`, side margin `lg`, section heading and card `sm`.

One fix inside an existing tier: elements stacked in a card are `sm`. `NetWorthScreen` summary card uses `md` and
moves to `sm`.

### 4. Sheets (new section, plus component change)

- `FinoteBottomSheet` gains `title: String? = null`. When set, the sheet draws it in `typography.heading`, as a
  heading, `sm` above the content. It scrolls with the content (as titles do today), so a 200% font never loses
  space to a pinned header. A sheet never draws its own plain title `Text`.
- A form inside a sheet (BudgetEdit) uses the sheet's `title` and `footer`, never `FinoteForm`: the sheet already
  scrolls and pads, and a scrolling column inside it crashes.
- An action that ends the sheet (Save, Apply, Clear, Done) goes in `footer`. Content holds only what the user picks
  or edits. This extends the D2 rule from "form sheets" to every sheet with an action.
- A pick in a sheet is a `PickerRow`. `PickerRow` gains `subtitle: String? = null` in the foundation branch, so
  `ParentPickerSheet` and `DeleteMoveSheet` keep their "hidden" subtitle and drop their own check icon.
- Rows that break out of the side padding keep the D2 rule (`escapeSidePadding`, `indent = lg - md`).

### 5. Screen frame (new section, plus a padding helper)

- `ScaffoldPadding` gains `list`: `sm` top, and `sm` + system bar at the bottom. Navigation picks it: the entry of
  a pushed list screen passes `padding.list` where it passes `padding.page` today (`TransactionsEntries.kt`,
  `SettingsEntries.kt`, `FinoteNavHost.kt`). The screen keeps receiving `PaddingValues` and stops adding its own
  `sm`. `bar` does not change (it already holds the `lg` gap above the nav bar, and the snackbar reads it).
- Final values: pushed list screen 8 top, 8 + system bar bottom. Tab root 0 top (the large top bar or the sticky
  `MonthSwitcher` sits there), nav bar + 16 bottom.
- A row in a `LazyColumn` keeps its side margin inside the row (D1, unchanged). A list of cards may put the side
  margin on the list `contentPadding` (Settings does); the card clips its own ripple.
- A sticky header has an opaque `colors.background`.

### 6. Loading, empty, and error states (new section, plus components)

- **Loading.** New `FinoteSkeletonList(rows: Int = 5, itemHeight: Dp = <row height>, modifier)` in `display/`:
  full-width blocks, `md` apart, `lg` side margin. The default height is a row with a leading avatar
  (`sizes.avatar` + 2 × `spacing.md`, 64dp); a list of cards passes the card height. A plain list shows the
  default 5 rows; under a hero or chart skeleton it shows 3 (plan review P11). Budget's categories are rows in one
  card, so Budget uses row blocks. Every list screen uses it. A screen whose first block is not a
  row (a chart, a hero card) puts its own block skeleton first, then `FinoteSkeletonList`. Overview keeps its hero
  skeleton (the invisible card trick).
- **Empty.** `FinoteEmptyState` as today. In a `LazyColumn` it is one item; outside a list it is centered in the
  space left.
- **Load error.** New `FinoteErrorState(onRetry, modifier)` in `display/`: `FinoteEmptyState` with one fixed icon
  (`ic_error`, new drawable if missing), the text `load_error` ("Could not load. Try again."), and a Retry button.
  Every screen that can fail to load uses it and always offers Retry.
- **Which screens.** Already have a retry intent: Budget, NetWorth, Transactions (they move to `FinoteErrorState`).
  Show an error with no retry: Search, Report, Tags (they get a retry intent). Swallow a load failure and show the
  empty state instead: Accounts, Categories, Inbox, Capture (they get an error state and a retry intent). The plan
  checks every other ViewModel that loads from storage and adds it to one of these lists.
- **Failure with data on screen.** When a reload of the same key fails (same month, same filter: a storage flow
  that errors after it has shown data), the data stays and a snackbar says `load_error` with a Retry action. When a
  load for a new key fails (a new month, a new filter), the screen shows `FinoteErrorState`, never the old key's
  data under the new title: last month's money under this month's name would read as current. Tags today keeps its
  list silently; its branch adds the snackbar.

### 7. Forms (new section, plus component)

- New `FinoteForm(footer, modifier, content)` in `layout/`: a column that scrolls, `lg` side margin, `xl` between
  children (each child is a group), and `footer` pinned under the scrolled area (the same pinning as the sheet
  footer). Fields inside one group sit `lg` apart (the group's own column). Save and the main action go in `footer`.
  A danger action (Delete, Archive) is the last child of the content.
- The form error line (an error that belongs to no single field) sits in the footer, above Save, so it is never
  scrolled off screen at 200% font.
- Full-screen forms use it: `AccountEditScreen`, `CategoryEditScreen`.
- `KeywordRuleEditScreen` is a `LazyColumn` (fields, then many category rows), so it cannot sit in a scrolling
  column. It keeps its `LazyColumn` with the same tiers (groups `xl`, fields `lg`) and puts Save in a pinned bar
  under the list, the same look as the `FinoteForm` footer (it is pinned already). Its Delete stays a top-bar icon:
  a named exception, because the last list item sits under a long category list that changes with the type tab.
  Rule: a form whose content ends in a long pick list keeps Delete in the top bar; every other edit screen puts it
  last in the content.
- `CategoryEditScreen` reorder mode has its own Done button; the `FinoteForm` footer is hidden in that mode.
- `BudgetEdit` is a sheet: see part 4. `BudgetForm` moves Save and its error line to the sheet `footer`. The footer
  is null while `isLoading` is true, so Save cannot write create defaults over an edit. BudgetEdit previews and
  screenshot tests render through `FinoteBottomSheet` (in preview mode it draws inline), so the title and footer
  stay in the images.
- A form title inside content (a form in a sheet or a page without a top bar) uses `typography.heading`.

### 8. Buttons (new section)

| Case | Rule |
|---|---|
| In a form footer, a sheet footer, an empty or error state | full width in a footer; wrap width in an empty or error state |
| In a row or a card | wrap width, `Ghost` or `Secondary` |
| Two stacked buttons | primary on top, the other below, `sm` apart |
| A danger action | `Danger` style, last, `xl` above it, never in a footer next to Save. `BudgetForm` Delete moves from `Secondary` to `Danger` (a visible change, accepted with the text roles) |

### 9. Icons (one line added)

An icon in content that is not a row leading icon uses `sizes.iconMd`; in a chip or a small badge, `sizes.iconSm`.
An empty leading slot is `Spacer(sizes.avatar)` (or `PickerRow(reserveLeading = true)`).

### 10. Screen checklist (new last section of the doc)

A short list of yes/no checks, one per area above, ending with "screenshots updated and opened". `reviewer` runs it on
every screen a branch touches; `coder` runs it before reporting done. Each item points to its section.

### Doc shape

The doc keeps its order (tokens, components, usage rules, decisions, overlays, money, risks) and adds the sections
above after "Usage rules". Each new section is a table or at most five lines. `docs/architecture.md` "Rules only
`reviewer` can check" gets one line that points to the checklist. `.claude/agents/reviewer.md` and
`.claude/agents/coder.md` cite only D1–D3 today; they change to "run the screen checklist in
`docs/design-system.md`", or the agents never run it.

## Rollout

1. **Foundation branch.** Doc rewrite, new tokens (`heading`, `fieldLabel`, `body`, `bodyLong`, `caption`),
   `FinoteBottomSheet.title`, `ScaffoldPadding.list`, `FinoteSkeletonList`, `FinoteErrorState`, `FinoteForm`, Konsist
   rule 9 added but its failing files listed in an allowlist that the next branches empty. Rule 9 gets a red proof:
   the test fails on a fixture or a temporary use before the allowlist makes it pass. `PickerRow.subtitle`, the
   `fieldText` role, and the agent file edits land here too. Screenshots for the new components.
2. **Screen branches**, one per area, each emptying its part of the allowlist and applying every section: Overview
   and Budget; Transactions, Search, Report; NetWorth; Settings and its sub-screens; edit forms; sheets; Setup and
   cash entry. Each branch: `coder` writes, `reviewer` runs the checklist, screenshots updated and opened, squash
   into `dev`.
3. The last branch removes every allowlist entry except `CashKeypad.kt` (permanent, with a comment).

## Owner answers (2026-12-09)

- **Text roles win over the current look.** Uses that fit no role (`labelLarge`, `labelSmall`, `titleSmall`,
  `headlineSmall`, `titleMedium`) and the `labelMedium` uses map to the roles by the pick rule in part 1, even when
  a line changes size or weight a little. This overrides the non-goal "a screen looks the same" for text only. A
  new role is added only when a use truly fits none (likely candidate: a tiny label on a chart or a progress bar,
  `labelSmall`, as `typography.micro`). The full map is in the plan, before any code.
- **Retry on every screen that can fail to load.** The exact screen lists are in part 6. New retry intents use the
  same restart as Budget (`retry` flow re-collected). Every load error shows `load_error` in all four
  `strings.xml`; the old per-screen error strings are removed when unused. Each screen branch adds a ViewModel test
  for the retry.

## Calls made after the builder check (owner to confirm while reading)

- **Keypad exception.** `cashentry/component/CashKeypad.kt` keeps a permanent entry in the rule 9 allowlist, with a
  comment that the keypad is out of scope. Every other entry is removed by the last branch.
- **Skeleton shape.** A skeleton mirrors the items it replaces (part 6): rows by default, a list of cards passes
  the card height. Budget uses row blocks (its categories are rows in one card). A form (BudgetEdit) keeps one skeleton block per field, not a list.
- **Sheet header.** `title: String?` covers a plain heading. A sheet whose header holds more than a title (the paged
  cash-entry sheet, a back arrow, an action in the header row) keeps its own header row, but its title uses
  `typography.heading` and sits `sm` above the content. The doc says so in the sheet section.
- **Tab root bottom padding.** `bar` as it is (nav bar + `lg`); no extra `sm` (changed after review S6).

## Review record (2 rounds, `reviewer`, 2026-12-09)

- Round 1: 14 findings (S1–S14). 13 fixed. S13 partly rejected: rule 9 stays out of `ui/common/`; shared
  components use a role token only where they draw a role a feature also draws. Reviewer accepted it in round 2.
- Round 2: 4 new findings (S15–S18), all fixed: KeywordRuleEdit keeps Delete in the top bar (named exception),
  stale data kept only for a same-key reload, old text about the map and sizes aligned, BudgetEdit footer null
  while loading and its screenshots render through the sheet.
- Open disputes: none.

## Left to the builder

- The exact branch split in step 2, if a different grouping makes smaller diffs.
- Whether `FinoteForm` reuses the sheet footer code or has its own pinned column.
- The wording of the checklist items.
- Whether `ic_error` already exists under another name.
