# Account detail and row menu — design

Date: 2026-12-24. Branch (planned): `feature/account-detail` from `dev`, after `feature/swipe-undo` is committed there. Roadmap step 26c. Pattern: `2026-12-24-transaction-detail-menu-design.md` ("26b" below). Related: `2026-11-24-account-manage-design.md`.

## Intent

A tap on an account in Settings → Accounts opens the edit form. That one page holds the name, the type, the balance, the star, the masked numbers, merge, ignore, archive and delete. A user who only wants to see the balance lands in a form, and an action on an account sits at the bottom of it.

This branch does for accounts what 26b did for transactions:

| The user does | They get |
|---|---|
| Tap an account | A sheet that only shows it, with "Xem giao dịch" and "Sửa" |
| Long-press it, or tap ⋮ in the sheet | A menu of actions for that account |
| "Sửa" | The edit form, with the fields and the masked numbers only |

## Decided with the user (2026-12-24)

- A compact sheet, seen in a mock next to a full page with a transaction list. The sheet has no transaction list.
- "Xem giao dịch" goes to the Transactions tab, filtered to the account.
- The menu, in this order: Sửa, Chỉnh số dư, Đặt làm tài khoản chính, Gộp vào…, Bỏ qua tài khoản, Lưu trữ tài khoản, Xóa tài khoản. Only what the account allows is listed.
- Q1. An account whose start balance is still provisional (the built-in cash account before its first correction, an account created from a notification, a bank account added with an empty start balance) has no "Chỉnh số dư": its start is typed in the form. A line in the sheet says so until the start is fixed. Not picked: offering "Chỉnh số dư" there too, which books an adjustment row instead of setting the start.
- Shown to the user with the mock and not objected to: an archived or ignored account keeps a menu, to bring it back; a bank group row still expands on a tap and has no menu; deleting still asks first, and there is no swipe; no change to the database or to how a balance is computed.

## Calls made here (the user has not ruled on them)

- C1. "Xem giao dịch" is hidden for an archived or ignored account. The tab's filter holds usable accounts only and drops any other choice. Search still finds those rows by text, but nothing lists them by account.
- C2. After "Xem giao dịch", Back goes to the Overview, as from any tab. It does not return to the accounts page.
- C3. Picking an action closes the sheet, as in 26b.
- C4. An action that acts at once says what it did, because the sheet is closed and the list may show nothing: starring does not mark the row, and archiving moves the row into a closed section. See "The questions and messages".
- C5. "Gộp vào…" is listed only when there is an account to merge into. The message "no other account of this bank" goes.
- C6. "Xem" on a merge suggestion opens the merge question over the list. Today it opens the edit form first.
- C7. The card summary moves from the form to the sheet.
- C8. The sheet closes on process death. A rotation keeps the sheet and an open question, and closes the menu.
- C9. "Sửa" sits above "Xem giao dịch". The mock had them the other way round; the design system puts the primary button on top.

## Goals and non-goals

- Goals: looking never risks a change; every action is reachable without the long press; the actions call the use cases that exist, with the questions and words they have today, except the two titles named below.
- Non-goals: undo for an account; swipe; a transaction list, chart or balance history in the sheet; opening the sheet from other screens (net worth, the drift banner, the Transactions tab); a star in the list; menus for categories, tags or bank groups; any schema change.

## Approaches

**What a tap opens**

1. **Compact sheet (picked by the user).** Quick to open and close, same as a transaction. The history is one more tap away.
2. **A page with the account's transactions.** Shows more, but is a fifth transaction list that needs the menu, the swipe and undo.
3. **Menu only.** Least work, but a tap still opens the form.

**Where the sheet, menu and questions live**

1. **A sub-feature drawn inside the accounts page (picked).** Only this page opens them, so the nav host, the tab bar rule and the back stack helpers stay as they are, and leaving the page (a budget alert, say) closes all of it. The trash already works this way.
2. **A `NavKey` for the sheet and a menu at the nav host, as in 26b.** That was needed because four lists in three tabs share one menu. Here it would add host code for one caller. Move to it when a second screen opens the sheet.
3. **Inside `AccountsSettingsViewModel`.** It already owns grouping, reorder and suggestions; the actions bring about ten more use cases.

**How the tab gets its filter**

1. **A one-time id held by the nav host, given to the tab's ViewModel when it is created (picked).** `Transactions` stays a `data object`, which the tab code compares by equality.
2. **An account id on the `Transactions` key.** Breaks "is this key a tab" in every place that asks.
3. **A second, pushed page that shows the list for one account.** Back would return to the accounts page, but it is the list the user chose not to have.

## The list

- A tap on an account row opens the sheet. A long press opens the menu with the row lifted. This holds for single rows, members of a bank group and rows of the archived section, muted or not.
- Only the account's own row is the source of the menu. The suggestion strip under it is not lifted and keeps its two buttons.
- A group header, "Đã lưu trữ" and the reorder mode have no menu.
- Both lists of rows get keys (the account id, the package of a group header, a constant for the archived header). Without them a row that arrives while the menu is open gives the lifted copy to another account.
- "+" still opens the form for a new account.

## The menu

One pure function in `domain/account/service` returns the actions of an account. The menu, the ⋮ and the sheet's "Sửa" share it.

| Action | Shown for | Does |
|---|---|---|
| Sửa | every account | opens `EditAccount(id)` |
| Chỉnh số dư | a usable account with a fixed start (`isUsable && isInitialized`) | opens the reconcile sheet |
| Đặt làm tài khoản chính | a usable account that is not primary | stars it at once |
| Gộp vào… | an account with a bank app and at least one merge candidate | picks the target, then asks |
| Bỏ qua tài khoản / Theo dõi lại | an account with a bank app | asks with the trash option / follows at once |
| Lưu trữ tài khoản / Bỏ lưu trữ | every account | at once |
| Xóa tài khoản | every account but the seeded cash account | asks, then deletes |

- "Usable" is `Account.isUsable`. `mergeCandidates` moves from `ui/settings/accountedit/logic` to `domain/account/service`, because the rule needs it.
- "Xóa" is last, red, under a divider.
- A provisional start (`isInitialized = false`) has no "Chỉnh số dư", as today: the form edits that start (Q1).
- An account both archived and ignored lists both ways back.
- The use cases keep refusing what they refuse today (the last usable account cannot be archived; an account with transactions or recurring plans cannot be deleted). The refusal is a snackbar with today's words.
- The menu needs no read of its own. As in the trash, the request (account id and `MenuSource`) is `remember` state of the page, and the items come from the function over the loaded accounts. The ViewModel is told that a menu was asked for (it cancels a question still reading and restarts an ended read) and which action was picked.
- When the account leaves the list, the menu, the sheet and an open question about it close.

## The sheet

Title: the account's name, with ⋮ at the end. Then, each line only when it has a value:

1. "Đã lưu trữ" or "Đã bỏ qua", when it is (both when both).
2. The balance, large. A card shows the summary lines the form has today instead: debt, available, used, next statement, next due. The debt stops at zero, so an overpaid card (a balance above zero) shows the balance line too.
3. Loại tài khoản.
4. Ứng dụng ngân hàng: its name, or the package name when the app is not in the list.
5. Số cuối trong thông báo: one entry per masked number, with its kind.
6. Hạn mức tín dụng, for a card.
7. "Tài khoản chính".
8. "Không tính vào tổng số dư".

- Lines use `DetailLine`. The content follows the database while the sheet is open.
- The balance is the stored one, signed and neutral in color, as in the list.
- A usable account with a provisional start has one line under the balance: "Số dư tạm tính. Bấm Sửa để nhập số dư đầu." A card says "dư nợ" in both places (Q1).
- Footer: "Sửa" (primary) above "Xem giao dịch" (secondary), both full width, `sm` apart.
- "Sửa" closes the sheet and opens the form page. Back or Save returns to the list.
- ⋮ opens the same menu beside the button, over a dimmed sheet, with no lifted row and no blur.
- The masked numbers are a second read. When only that one fails, their line is left out.

## Loading and failures

The actions ViewModel observes the accounts by itself, next to the list's.

- The list owns the message for a failed load. The actions ViewModel says nothing when a reload fails, and keeps the accounts it has (same-key rule).
- A storage error ends a collector for good. The actions ViewModel starts it again on resume and on the next tap, long press or suggestion.
- With no accounts loaded at all, the sheet shows a skeleton while reading and the error state with "Thử lại" after a failure. A long press opens the menu when the read ends well; when it fails, the request is dropped, so a later read opens nothing, and the message is the usual load error.
- A restart follows a collector that has ended. A suggestion, and a tap on an account the actions ViewModel does not hold, always read again: the list may know a newer account. `LoadRetry` cancels the running collector first, so two never run at once.

## View transactions

- "Xem giao dịch" puts the account id in a small holder of the nav host (its own file), closes the sheet and picks the Transactions tab, which replaces the stack. When that tab is already current it does nothing: a second tap during the page fade must not leave an id behind for the next visit.
- The holder is plain `remember` state, never saved. After process death the tab restores its own saved chip.
- The tab's ViewModel takes the id when it is created, as `Search(tagId)` does, and stores it as the saved choice before the list is first read. So the unfiltered list never shows first. The entry then clears the holder.
- The stack was replaced, so the ViewModel is always a new one. Leaving the tab and returning shows "Tất cả" again, as today.
- The chip row scrolls to the selected chip whenever the choice or the list of account ids changes and that chip is not fully visible. A new balance does not count, or a booked notification would undo a scroll by hand. Today it never scrolls. This also helps after a tap on a half-hidden chip.
- An account that stopped being usable meanwhile falls back to "Tất cả", which the list does already.

## The questions and messages

The reconcile sheet, the ignore dialog with its trash option, the merge target picker, the merge dialog and the delete dialog keep their look, words and guards, except the two titles below. The ignore, target and delete ones move with the actions, one file each in `component/`. `ReconcileSheet` stays in `ui/transactions/component`, which the tab uses too.

- A question is about the account it was opened for, by id, not about "the open sheet".
- A second confirm while a write runs does nothing: the question is cleared before the write starts. The reconcile sheet stays open until the save worked, as today, and ignores a second Save while it runs (new: the form has no such guard).
- "Bỏ qua" and "Gộp vào…" read numbers before their question opens. A tap, a long press, another action, a suggestion or the reorder mode cancels a question that is still reading, so it cannot open over another account.
- The ignore and delete dialogs name the account in the title, because no form behind them does: "Bỏ qua %1$s?", "Xóa %1$s?".
- "Xem" on a suggestion passes both account ids. When one of them is gone, the message is "Tài khoản không còn nữa".
- "Bỏ qua" with the option ticked and nothing to trash must not trash. The guard moves along with its test.
- Messages: "Đã xóa tài khoản", "Đã gộp tài khoản" as today; new: "Đã đặt %1$s làm tài khoản chính", "Đã lưu trữ %1$s", "Đã bỏ lưu trữ %1$s", "Đã bỏ qua %1$s", "Đang theo dõi lại %1$s". Archiving, ignoring or deleting the primary account, or merging it into an ignored one, removes the star, as today, and nothing brings it back. So any action that leaves no primary account adds "Hiện chưa có tài khoản chính." to its message. A storage failure says "Không thực hiện được. Thử lại sau." and changes nothing.
- An account that vanishes because of its own delete or merge gives one message, not two. One that vanishes for another reason closes what is open, with "Tài khoản không còn nữa" only when the sheet or a question was open.

## What leaves the edit form

Gone in edit mode: the card summary, "Chỉnh số dư", the star row, merge, ignore, follow again, archive and delete, with the intents, state, strings and tests that only served them. `EditAccount.mergeTargetId` goes, since the suggestion no longer passes through the form.

Staying: the fields, the start balance, "Không tính vào tổng số dư", the masked numbers with their two dialogs, and Save. An archived account can still be edited; its hint moves to the masked numbers block and becomes "Bỏ lưu trữ để sửa số cuối", because the form no longer corrects a balance.

One merge stays in the form: adding a masked number that another account holds offers to merge into that account, after saving a pending edit. So `MergeDialog` is used by both features and takes plain callbacks and a top-level type for its content (source, target, count, dropped start). The form closes with "Đã gộp tài khoản" as today.

Creating an account does not change.

## Placement

- `domain/account/service`: the actions of an account, and `mergeCandidates`. The action type goes in `domain/account/model`.
- `ui/settings/accountactions`: Contract, ViewModel and Screen with one Route that draws the sheet, the menu and the questions. An `accountsEntry` taken out of `settingsEntries`, which is at the length limit, draws it beside the list and holds the menu request.
- One direction only: `accountactions` imports from `accountedit`, never the reverse. `MergeDialog` with its type, the error messages and the labels of types and kinds stay in `accountedit`. `cardSummaryOf` moves to `accountactions/logic`, its only user now.
- `ui/settings/accounts`: the row reports a tap, a long press with its `MenuSource`, and a suggestion. No action runs there.
- `ui/transactions`: the account given at creation and the chip scroll. `TransactionListScreen.kt` is near its line limit, so the scroll stays in `TransactionFilterChips.kt`.
- No change to the schema, to `data`, to any use case, to `ui/transactionmenu`, or to the common overlay components.

`toString` of the new state, intents and questions hides names, balances and masked numbers; the existing `toString` test moves along. Nothing is logged.

## Testing

- The actions of an account: a table test over type, bank app or none, usable, archived, ignored, both, primary, provisional, with and without a merge candidate, and the seeded cash account.
- The actions ViewModel: the tests of the moved actions move from `AccountEditViewModelTest` and must still cover the same cases. New: a failed first read and its retry; a failed reload that stays silent and recovers; a question still reading is cancelled by a tap, a menu and the reorder mode; a failed read drops the menu request; the messages, with and without a lost star; the account vanishes under the menu, the sheet and a question; a double confirm; an own delete gives one message; a suggestion opens the merge question; a failed write leaves the state usable.
- The form: a masked number held by another account still offers the merge and saves a pending edit first; nothing of the removed actions remains.
- The list (Compose test): a tap opens the sheet, a long press opens the menu, a group header and the reorder mode have no long press, the strip's buttons still work, and a row inserted while the menu is open leaves the menu on its account.
- Transactions tab: with a source that emits at once, the unfiltered list never shows; the choice does not come back after a chip is picked or a rotation; it falls back when the account is unusable; the chip scrolls into view. Navigation: "Xem giao dịch" leaves the stack `[Overview, Transactions]`; asked twice, then leaving the tab and returning shows "Tất cả".
- Screenshots at the end of the branch: sheet (bank account, card, archived, provisional cash), menu on a row and from ⋮, the shorter form; light, dark, large font.
- On a real device, by the user: the lift of a row inside a card, TalkBack, and the jump to the Transactions tab.

## Documents

- `docs/design-system.md`: the row menu section names accounts and its actions function; rule 5 gets the difference that a muted account row has a menu, because its actions bring it back, while a transaction of such an account has none; the "Today the app has" line; the state section names the actions ViewModel and who owns its load error.
- `docs/roadmap.md`: step 26c done, sections 1 and 5.
- Strings in `vi`, `en`, `zh-rCN`, `ja`.
