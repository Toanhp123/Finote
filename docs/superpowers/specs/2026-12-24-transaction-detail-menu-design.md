# Transaction detail and row menu — design

Date: 2026-12-24. Branch (planned): `feature/transaction-detail` from `dev`. Related: `2026-12-23-trash-design.md`, `2026-12-20-refund-design.md`, `2026-11-17-transfer-pairing-design.md`, `../research/2026-12-23-gestures-haptics.md`.

## Intent

Today a tap on a transaction opens the edit form. A user who only wants to look lands in a form with a keypad and a delete button. A tap on a balance correction asks to delete it at once, and a row of an archived account does nothing. The app has almost no other way to act on a row.

This branch splits the three jobs the edit form does now:

| The user does | They get |
|---|---|
| Tap a transaction | A sheet that only shows it, with "Sửa" |
| Long-press it, or tap ⋮ in the sheet | A menu of actions for that row |
| "Sửa" | The edit form, without the actions that moved to the menu |

## Decided with the user (2026-12-24)

- Tap shows, long press opens the menu. This replaces the approved rule "a long press selects and never opens a menu".
- The detail is a bottom sheet, not a page. The user saw it in a clickable mock.
- The menu follows a video the user sent: the page blurs and dims, the pressed row lifts in place, and the menu springs out beside it. A tap outside closes it. No emoji bar.
- Delete asks first, as today, and has no "Hoàn tác". Undo needs changes in the restore logic, so it waits for swipe to delete. Until then the trash is the way back. This branch leaves the core logic (balances, delete, restore) as it is.
- The detail shows the bank's notification ("Thông báo gốc"), closed at first. It was in the mock. No screen shows it for a booked row today.
- Transactions first. A detail page for accounts is a later branch and reuses the menu component.
- Several rows at once, swipe to delete, and better drag feedback (steps G1, G3, G4 of the research) are later branches.

## Calls made here (the user has not ruled on them)

- C1. The trash keeps "long press selects" in this branch. Its menu ("Khôi phục", "Chọn nhiều") is a debt line in the roadmap. Until then `docs/design-system.md` names the trash as the one exception.
- C2. "Đây là hoàn tiền" (turning an income into a refund) and the refund link of a refund stay in the edit form. They change the form and need Save.
- C3. "Đổi danh mục" reuses the edit sheet, opened on its category page, so the refund rules, the errors and the "apply to similar" offer are the ones that exist.
- C4. Splitting a transfer still asks first, with the dialog it has today.

## Goals and non-goals

- Goals: looking never risks a change; every action is reachable with and without the gesture; the actions call the use cases that exist; one implementation for the four lists.
- Non-goals: undo after a delete; a "Chọn nhiều" item; swipe; account detail; opening a linked refund or its spend from the detail; the notifications behind an auto-paired transfer; a user setting for the blur; any schema change.

## Approaches

**Where the detail lives**

1. **Bottom sheet (picked).** The list stays behind it, and a swipe down closes it, so looking at several rows is quick. The trash already has one. Cost: long content scrolls.
2. **A page.** More room than 5 to 9 lines need, and each look costs a page change.
3. **The edit form, locked.** Least new code, but the keypad and the fields still say "form".

**How the menu shows**

1. **Lifted row with a menu beside it (picked, from the user's video).** It is clear which row the menu is about. Cost: a new overlay component, and a blur that must be tried on real devices.
2. **Bottom sheet menu.** Uses `FinoteBottomSheet` as it is, but it is far from the row.
3. **Material `DropdownMenu`.** Opens a new Android window, which the app avoids (`FinoteModalHost`), and does not show the row.

**Where the actions run**

1. **One ViewModel at the nav host (picked).** The four screens only report which row was pressed. The confirm dialogs and error messages must outlive the menu and the sheet, and the host already owns the snackbar.
2. **Each screen's ViewModel.** Four copies of delete and split.

## Which rows, which actions

The four lists are the transactions tab, the recent block of the overview, search, and the report list.

**Tap:** every row in the four lists opens the detail, including balance corrections and rows of archived, ignored or deleted accounts. All four screens filter some of these out today, in the row and again in the ViewModel (the overview only in `RecentBlock`); every one of these checks goes for the tap.

**Menu:** a row is *actionable* when every account it touches is usable (`Transaction.isOpenable`, which moves from `ui/transactions/logic` to `domain/transaction/service`). The lists know this before the press, from the accounts they already hold, and pass a long click only for an actionable row, so a read-only row neither vibrates nor announces a menu. Holding a read-only row and letting go opens its detail, like a tap. Its detail has no ⋮ and no "Sửa", but one line: "Tài khoản đã lưu trữ, bị bỏ qua hoặc đã xóa nên chỉ xem được."

| Action | Shown for | Does |
|---|---|---|
| Sửa | expense, income, transfer, refund | opens `EditTransaction(id)` |
| Đổi danh mục | expense, income, and a refund with no live original | opens the category page (below) |
| Ghi hoàn tiền | an expense with room left | opens `RecordRefund(id)` |
| Không phải chuyển khoản | a row with paired originals, whatever its type is now | asks, then splits |
| Xóa | every actionable row | asks, then deletes |

- The order is the table's. "Xóa" is last, in the danger color, under a divider when something is above it. A balance correction has only "Xóa".
- One pure function in `domain/transaction/service` returns the actions of a row, so the menu, the ⋮ and the tests share it. It reuses `RefundRules.roomLeft` and `RefundRules.originalOf`.
- The actions of a row need reads (linked refunds, paired originals, usable accounts). They are read when the menu is asked for. The menu opens after the read, never first empty and then filled. A read that finds no live row, or no action (its account was archived meanwhile), opens nothing; from ⋮ it also closes the detail. A tap or another long press while the read runs drops the late menu.

## The detail sheet

`TransactionDetail(id)` is a new `NavKey`, drawn with `SheetSceneStrategy.sheet()`. The four screens open it where they opened the editor. `isTabBarVisible` and `isEditorOnTop` list the sheet keys by name and both get the new key: the tab bar stays as it is behind the sheet, a second tap stacks nothing, and an editor replaces the detail.

Content, each line only when it has a value: title (the category, or the type as in the list row) with ⋮ at the end; the amount; the type; "Phí"; account; destination account; who got or sent the money; category; date; note; "Nhãn"; the reimbursement state; "Ngoài báo cáo"; "Đã hoàn X" on an expense; "Hoàn cho" with the original's name on a refund; "Thông báo gốc".

- A deleted account reads "Tài khoản đã xóa", as in the list.
- **Thông báo gốc** is for a row with a `notificationLogId`. It reuses `SourceNotificationBlock` of the inbox form: closed at first, with one line of the title and of the text, and it opens in place. It shows the stored title and text. It stays on the device, is never logged, and the state's `toString` hides it. No log, no block.
- The lines are the ones `TrashDetailSheet` draws. Its private `TransactionLines` moves to `ui/transactiondetail/component` and the trash imports it, in the trash's order. `accountName` moves with it, so the two features do not import each other. The refund, reimbursement, "Ngoài báo cáo" and notification lines are optional inputs the trash does not pass, and the "account comes back too" sentence stays in the trash, so the trash looks the same as before.
- `FinoteBottomSheet` takes only a text title, so it gets an optional trailing slot for ⋮. The title scrolls with the content, and ⋮ with it.
- "Sửa" is the one footer button. A balance correction has none; it is changed by deleting and reconciling again, as today.
- "Sửa" replaces the sheet with the editor. Back or Save returns to the list.
- ⋮ opens the same menu beside the button, over a dimmed sheet, with no lifted row and no blur. Picking an action closes the detail first, so the sheet never shows an old value.
- The sheet reads the row once. While it loads it shows a skeleton; a row that is gone closes it; a storage failure shows the error state with "Thử lại".

## The menu component

`ui/common/component/overlay`, with no knowledge of transactions, so accounts and the trash can use it. It takes the row that was pressed, a list of items (icon, label, danger, action) and a name for screen readers.

- **Look.** The page behind blurs and dims. The row is drawn again on top at the place it was pressed, on its own rounded surface, slightly larger. The menu is a rounded surface beside it, aligned to the row's start edge. It grows from the corner next to the row. Closing plays it backwards.
- **Blur** is applied to the content box inside `FinoteModalHost`, through a state the menu drives, because the menu is drawn beside that box and not above it. It exists from Android 12 (API 31). Older devices get the dim only. The dim alone must be enough to read the menu.
- **Place.** Below the row; above it when there is no room below; when neither side fits, the row moves up until the menu fits. Everything stays inside the system bars; only the lifted row may pass the top, when row and menu together are taller than the screen. The keyboard is ignored, because it is leaving. A menu taller than the screen (large font, landscape) scrolls.
- **Touch.** The finger that opened the menu is still down. Lifting it picks nothing. Dragging it onto an item does nothing either. A tap outside or Back closes the menu. The page cannot scroll while it is open.
- **Keyboard.** Search has it open. A long press hides it, clears the focus and opens the menu at once, without waiting for the keyboard. The lifted row follows its source's place while the menu is open. The keyboard does not come back when the menu closes. If the source row leaves the list, the menu closes.
- **Haptic.** `combinedClickable` plays the long press itself; the code adds none.
- **Accessibility.** It draws in the main window through `FinoteModalHost` and counts as an open overlay, so what is behind it is hidden from TalkBack. Focus goes to the first item. It handles Back itself, as `FinoteDialog` does. Its name for a screen reader is the row's title. The row announces its long press as "Mở menu thao tác". An item is at least `sizes.touchTarget` high with `Role.Button`.
- Motion uses `FinoteMotion`; new values become tokens there. A rotation or process death closes the menu.

Only the pressed row's drawing is lifted: the menu must not make the four lists recompose, and the rows' look must not change when no menu is open.

## The actions

**Đổi danh mục.** `EditTransaction` gets a flag for this mode, with a default, so a saved back stack still restores. The sheet opens on the category page and stays there until the save ends: the form never flashes. Picking a category, or "Không chọn danh mục" to clear it, saves at once through `UpdateTransactionUseCase` with every other field and the tags as stored (a refund whose original was purged keeps its place in or out of reports; the save rule is fixed for this in the same branch, for the edit form too), then shows the "apply to similar" offer when the form would. Picking the current category, or leaving the page with Back or the header arrow, closes the sheet and writes nothing. A second pick while the save runs does nothing. When the save fails, the sheet shows the full form with the error, and the mode is over: from then on it is the normal edit form.

**Ghi hoàn tiền.** The existing refund sheet.

**Không phải chuyển khoản.** The existing confirm dialog, then `UnpairTransferUseCase`. A failure shows a snackbar; an unusable account has its own sentence, the one the form uses.

**Xóa.** Asks first, then `DeleteTransactionUseCase`. The dialogs keep today's words: the one of the edit form ("Xóa giao dịch này?"), and for a balance correction the one of the transactions tab ("Xóa điều chỉnh này?"). They become one dialog in the menu's feature that picks its text by type. After a delete the row leaves the list and nothing else is said, as today. A failure shows "Không xóa được. Thử lại." and nothing changes. A second confirm while a delete runs does nothing.

## What leaves the edit form

In edit mode the form loses the delete icon with its dialog, "Không phải chuyển khoản" with its dialog, and "Ghi hoàn tiền" with its "Lưu thay đổi trước" hint. The intents, state fields, strings and tests that only served them go too. Add, refund and from-log modes do not change. The unpair and delete dialogs move to the menu's feature.

The transactions tab loses `DeleteAdjustmentDialog` and its intents, state and effect; its words move to the shared dialog. `isOpenableFromSearch` and its test go.

`CashEntryViewModel.kt` is at its 400-line limit, so these removals come before the category mode.

## Placement

- `domain/transaction/service`: the pure function for the actions of a row. A use case reads what it needs and returns the row with its actions. A use case returns the title and text of a transaction's notification; `UserKeywordRepository.getLog` already reads one log by id.
- `ui/transactiondetail`: Contract, ViewModel, Screen (the sheet).
- `ui/transactionmenu`: Contract, ViewModel and `TransactionMenuScreen.kt` with `TransactionMenuRoute`, which `FinoteNavHost` calls once. The four screens pass it a transaction id and the pressed row.
- No change to the schema, to how a balance is computed, to `DeleteTransactionUseCase`, to `domain/trash`, or to `FinoteSnackbarState`.

Nothing is logged: not the row, the notification text, or an error that could hold them.

## Testing

- The actions of a row: a table test over type, linked refunds, room left, live or deleted original, paired or not (a paired row now stored as an expense too), usable or not.
- The menu ViewModel: a row gone before the menu opens, a cancelled delete writes nothing, a double confirm, a failed delete, the dialog text of a balance correction, a split that fails.
- Category mode: saves the other fields and tags unchanged, same category writes nothing, a failure shows the form and a later pick there does not save by itself, the rule offer appears.
- The menu component (Compose test): placement below, above and moved; lifting the finger picks nothing; Back and a tap outside close; the page behind is hidden from accessibility.
- Navigation: a double tap stacks nothing; Edit replaces the detail; the tab bar does not move.
- Screenshots: detail (expense with everything, transfer, correction, read-only), menu below and above, the delete dialog, light, dark, large font.
- On a real device, by the user: how smooth the blur is, the haptic, TalkBack, a long press in search with the keyboard open. If the blur drops frames, it goes and the dim stays.

## Documents

- `docs/design-system.md`: gesture rule 1 becomes "Tap opens. A long press on a data row opens its menu. Drag exists only in reorder mode.", with the trash as the named exception (C1); rule 5 says a read-only row has a tap and no menu; rule 4 (delete at once with undo) stays for swipe and says that the menu asks first until undo exists; the "Today the app has" line and the haptics table follow; the menu is named as the one exception to "no shadows, no blur" and to "press never scales" (D1), and joins the surfaces that may use `raised`; the menu component and the shared detail lines join the component table; the Select mode section says how the mode starts until the trash has a menu.
- `docs/architecture.md`: the same exception in its lines on blur, `raised` and D1.
- `../research/2026-12-23-gestures-haptics.md`: a dated note at the top that rule 1 and the table in section 5 were replaced by this spec.
- `docs/roadmap.md`: a step for this branch, later steps for account detail and for undo together with swipe to delete, and the C1 debt line. The undo step starts from two facts found in review: a restore can ask about a period another row already paid even when nothing changed, and it can move the start balance of a provisional account.
- Strings in `vi`, `en`, `zh-rCN`, `ja`.
