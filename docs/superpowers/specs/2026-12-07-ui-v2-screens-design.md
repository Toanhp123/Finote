# UI v2 screens (step 20d) — design

Addendum to `2026-12-06-ui-v2-design.md` (section 6, "Branch 3"). That spec stays the source for what each screen looks like. This file records only what was decided on 2026-12-07 for step 20d, including the answers to Gemini's review of the same day.

## Intent

Ship 0.3 with v2 on every main screen. Close the v2 debts that block it (N-41, N-45, N-46).

## Approaches

- A. One branch: debts, create-mode entry and seven screens. One review, but a very large diff.
- **B. Two branches (picked by the user):** first `fix/ui-v2-gaps` for the shared components, then `feature/ui-v2-screens`. Matches roadmap rule 2: a foundation is fixed in its own branch before the feature that uses it, and component screenshots settle before screen screenshots.
- C. Three or more branches (split the screens too). Lightest reviews, but more gates and squashes than this work needs.

Both branches start from `dev` after the 20c squash is committed. This file is not part of that squash. Roadmap row 20d becomes two rows, 20d-1 and 20d-2.

## Branch 20d-1 — `fix/ui-v2-gaps`

Shared components only. No screen layout changes.

**N-41** (`FinoteLargeTopBar`, `FinoteTitleCollapse`)
- The large title collapses only when the body can scroll.
- When the body stops being scrollable while collapsed (a filter or month change leaves a short list or the empty state), the title expands again.
- The hidden small title of `FinoteLargeTopBar` takes one line (ellipsis). `FinoteTopBar` keeps `maxLines = 2` for the pushed screens; the limit is a parameter, not a global change.

**N-45** (`FinoteNavBar`, `Selectors.kt`, `FinoteSegmented`)
- At 200% font a one-word label never breaks mid-word. Today's `maxLines = 2` hides the overflow from auto size, so a label without a space gets `maxLines = 1` with auto size and a lower floor; a label with spaces keeps two lines and wraps at the space.
- The floor must stay readable. Where a cell is too narrow even at the floor (the three-cell row of `Selectors.kt` on a 360dp screen), the row may reflow (for example wrap to two rows at large font) instead of shrinking further. No clipped glyph anywhere.
- Nav labels get horizontal padding so neighbours never touch.
- Tests: the four `en` nav labels, a one-word segmented label, a multi-word label with one long word, at 200%.

**N-46** (`FinoteLineChart`, `FinoteColumnChart`)
- The today dot and the "Hôm nay" label are never clipped at any of the four edges and the label never sits on the primary line, including the peak-at-last-day and zero-at-first-day cases. The plot may get inner padding for this; the today overlay must then use the same mapping.
- The column chart grid draws behind the columns and stays aligned with the plot area above the bottom axis.

Done when: the cases above show in regenerated screenshots (`en` and `vi`, 200% font included), every changed PNG looked at, the N-41/N-45/N-46 rows struck from `docs/roadmap.md` section 6, `qualityGate` green.

## Branch 20d-2 — `feature/ui-v2-screens`

Everything in the main spec's "Branch 3", in this order: create-mode entry, Overview, Transactions, Report list and Search, Budget, Net worth, Cash entry.

### Create-mode entry

- New nav key `AddTransaction(type: TransactionType)`, drawn by the same editor entry as `EditTransaction`. `+` and "Ghi chi tiêu" pass `EXPENSE`, "Chuyển tiền" passes `TRANSFER`. Only `EXPENSE`, `INCOME`, `TRANSFER` are valid; the key rejects the others.
- `CashEntryViewModel.Factory.create` gains the start type. Create mode already exists (`create(null)`, used by the quick tile); only the preselected type is new.
- `isTabBarVisible` skips `AddTransaction` as it skips `EditTransaction`: over a tab the bar **stays visible** under the sheet's scrim.
- Opening does nothing while any editor (`AddTransaction` or `EditTransaction`) is on top, in both directions. `closeEditor` accepts both keys.
- Tests: bar visible over a tab, no double stack either way, Back closes it, closing `AddTransaction(EXPENSE)` then opening the same key again starts with an empty amount (fresh view model).
- `NavBackStack.kt` is at the detekt function limit: share one helper for both editor keys, or move them to their own file.

### Screen calls (from the review)

- **Overview:** the hero card always draws its header with the month switcher, also while loading or on error (skeleton or retry below it), so the user can always change month. Switcher buttons keep 48dp; at 200% font the header may wrap to two lines. Only the net worth line is tappable (`Role.Button`, ripple clipped to the card's bottom corners); the card itself is not. The label stays "Ròng" (`balance_net`): right when spending is above income, and it is today's string. Empty state: one action, "Bật bắt thông báo" when capture is off, else "Ghi chi tiêu"; the two buttons below the card are hidden in the empty state. The two buttons keep equal height when one wraps. `+` is the standard `FinoteIconButton`. `BucketList`'s share bar moves to `FinoteProgressBar`.
- **Month change motion:** the main number slides on month change (main spec section 5). Add the token to `FinoteMotion`; Overview and Budget use it.
- **Transactions:** the search field is a button that looks like a field and opens `SearchScreen` (`Role.Button`, 48dp, clear TalkBack label); the search icon leaves the top bar. The banners, the search field and the chips scroll inside the `LazyColumn`, so the list never disappears under fixed content. Empty states: `all` and `account` offer "Ghi chi tiêu"; `pending` has no action. The error state gets Retry, like the other tabs.
- **Report list:** grouped by day with today's `DayHeader`; the view model gets `Clock` for "Hôm nay"/"Hôm qua". No per-day net (rows of the fee list are fees). Summary amount uses `shrinkToFit`. Search already uses `transactionDays`: it only gets checked and a `vi` screenshot.
- **Budget:** the month switcher stays above the total card, so a month with no total budget can still be left. The total card covers every state of today: normal, over ("Vượt …"), nothing left ("Hết"), and the carry line. The today marker shows only for the current month, with a text hint. Containers do not clip the marker's overhang. Row content: see the decision below.
- **Net worth:** month rows move into one card and keep their padding and merged semantics.
- **Cash entry:** no label above values in the three-cell row (it would worsen N-45). `SourceNotificationBlock` and `CoveredNotice` on the sheet use `colors.fill` or a hairline instead of `FinoteCard`, so they do not sink in dark mode; checked by eye on screenshots.
- `vi` screenshots also for Report list and Search. The `ui-ux-pro-max` pre-delivery checklist runs again before the reviewer.

### Budget category row (user, 2026-12-07)

- The main spec lists icon, name, state, bar. Today's row also shows "Đã chi / Hạn mức", percent and the carry line. Decided: keep "Đã chi / Hạn mức" as a small second line (the limit is otherwise only visible in the edit sheet), drop the percent, keep the carry line only when non-zero. At 200% font the state moves under the name.

### Decisions of 2026-12-07 (user, after the plan review)

- Overview with no transactions: month switcher, hero card at 0 ₫ with the net worth row, then the empty state. The two buttons stay hidden.
- "Bật bắt thông báo" opens Setup (`openSetup`), as the listener banner in Transactions does.
- The month switcher stays outside the hero card, sticky above it, in every state after the first answer. This replaces "the hero card always draws its header with the month switcher" above; the goal (the month can always change) is the same. The card gets only a footer slot, for the net worth row.
- Budget row: the second line shows spent over `available` (limit plus carry), as today, so it matches the bar and the state. This refines "Đã chi / Hạn mức" in the row decision above.
- Month change (Overview, Budget): the card stays while the new month loads, its figures dimmed; the main number slides when the new figures arrive. A skeleton shows only on the first load.
- Budget keeps the today marker on every category bar (main spec), not only on the total card.

## Non-goals

- No change to Settings or CRUD screen layouts (main spec).
- N-42, N-43 only if a branch touches that code anyway. N-29 and N-47 stay out.

## Left to the builder

- How the collapse detects "can scroll", and the exact auto-size floor, within the rules above.
- Where the today label goes (above, below, left, right of the dot) and how the grid gets behind the columns.
