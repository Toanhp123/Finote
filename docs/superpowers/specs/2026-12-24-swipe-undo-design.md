# Swipe to delete with Undo — design

Date: 2026-12-24. Branch (planned): `feature/swipe-undo` from `dev`, after `feature/transaction-detail` is squashed. Source: `docs/roadmap.md` step 26d, debts N-61, N-63, N-64. Related: `2026-12-23-trash-design.md`, `2026-12-24-transaction-detail-menu-design.md`, `../research/2026-12-23-gestures-haptics.md`.

## Intent

Deleting a transaction takes a long press, a menu item and a dialog, and the only way back is the trash. The user wants to delete by swiping a row, and to take the last delete back at once when it was a slip. They called this part "quite dangerous", so the rule of the branch is: Undo gives back exactly what was there, or it changes nothing and says so. The few cases that escape this are named under Known limits.

## Decided with the user (2026-12-24)

- A swipe far enough, then lifting the finger, deletes. No revealed button. No question.
- Rows that swipe: spend, income, refund, transfer. A balance correction never swipes. A read-only row (an account that is archived, ignored or deleted) never swipes.
- Swipe works in the four transaction lists: Transactions, Search, the report list, and the recent block of Overview.
- A fee row has no swipe: in the report list of transfer fees, and among the rows of "Đã chi". It shows the fee, but it is the whole transfer, so a swipe there would delete the transfer. Its long-press menu stays. (The user settled this for the fee list; "Đã chi" follows for the same reason, found while building.)
- "Xóa" in the row menu also deletes at once and offers Undo. Deleting a balance correction and "Không phải chuyển khoản" still ask first.
- Only the last delete can be undone. A new delete replaces the message of the one before; the earlier rows are in the trash.
- When something the undo depends on changed in the meantime, the app does not undo. It sends the user to the trash, which explains and asks.
- The user asked to settle the debts N-61, N-63 and N-64 here too.

## Calls made here (shown to the user or minor; not ruled on one by one)

- C1. The threshold is 40% of the row's width. Speed does not count: a short, fast flick does nothing.
- C2. The message stays about 10 seconds.
- C3. A deleted correction gets no Undo, as today; the trash is the way back.
- C4. N-62 (the edit form and a changed time zone) is a separate small fix branch. It has nothing to do with deleting.
- C5. Refunds stuck out of reports before this version are not repaired: they cannot be told apart from refunds whose excluded spend was purged, which keep the flag on purpose.

## Goals and non-goals

- Goals: delete in one gesture; undo is exact or refused; one implementation for the four lists; a long press means the same in the whole app.
- Non-goals: undo of several deletes; undo of an edit, a split or a restore; swipe in the trash or in Settings lists; a second swipe direction; a setting; any schema change.

## Approaches

**How Undo works**

1. **An exact undo of its own (picked).** The delete hands back a receipt, and the undo puts the row back from it. Cost: a second way to bring a row back, beside the trash.
2. **The trash restore.** Least code. But it is built for a row deleted days ago. It may ask about a recurring period that another row already paid before the delete, recomputes a provisional start balance, and marks the row as touched, so it never auto-pairs again. All three happen even when nothing changed.
3. **Hide the row, delete when the message ends.** No restore at all. But every balance, report and list must know about hidden rows, and an app killed in between never deletes.

**The gesture**

1. **A small swipe row of our own on the building blocks of `detectHorizontalDragGestures` (picked).** The stock detector looks only at the sideways distance, so one fast and mostly vertical move could be taken from the list and delete. Our row decides by position only, and it reports a lift and a cancel apart. `Modifier.draggable` reports both as a stop, so a cancelled touch past the threshold would delete.
2. **`SwipeToDismissBox` of Material 3.** It also dismisses on speed, which C1 rules out.

## Delete

`DeleteWithUndoUseCase(id)` in `domain/trash` (it needs accounts and recurring periods, which already depend on `domain/transaction`). In one `tx.write` it reads the receipt and the row's category, then calls `DeleteTransactionUseCase` and passes its error on. It returns the receipt with the category, which the message names, or null when the row was already deleted. The category is read before the delete and in the same unit, so a failed read means nothing was deleted. `DeleteTransactionUseCase` alone stays the path for corrections.

`DeleteReceipt` holds:

- `row`: the row as it was, with its old `updatedAt`;
- `deletedAt`;
- `starts`: `initialBalance` and `isInitialized` of each account the row touches;
- `periods`: the recurring periods the row paid (`getPeriodsPaidBy`).

It lives only in the memory of `TransactionMenuViewModel`, replaced by the next delete. Its `toString` holds no data. A process death loses it; the trash has the row.

## Undo

`UndoDeleteUseCase(receipt)`, in one `tx.write`. It returns `Ok`, `Changed` or `AmountOverflow` (an error type in `domain/trash/error`). An error rolls everything back, so the row stays in the trash.

**Checks.** Any of these gives `Changed`:

| Check | Why |
|---|---|
| The stored row is missing, or is still deleted but differs from `receipt.row` with `deletedAt` and `updatedAt` set by this delete | Something else moved it, for example an account merge |
| An account the row touches is missing or deleted | The trash can bring it back with the row |
| `initialBalance` or `isInitialized` of a touched account differs from `starts` | The start was set, or recomputed, without the row |
| `correctionWarnings` for this row is not empty | A correction or a merge was made without the row |
| A period in `periods` is now paid by another row, or skipped | The row would pay twice |
| A plan with the row's route and amount has a period, due within the plan's `matchWindow` of the row's date, that is `PAID` by another row with `period.updatedAt >= deletedAt` | It was paid because the row was missing, for example written automatically on a new day. The message can outlive a night: its timer stops while the phone sleeps. A period that lists the row in `rejectedTransactionIds` is skipped: the row could not pay it |
| Step 4 below unlinks a refund | The refunds no longer fit the spend |

A row that is already live again (restored from the trash meanwhile) gives `Ok` and writes nothing. An archived or ignored account is no reason to refuse.

**Writes.**

1. The row goes back as `receipt.row`, old `updatedAt` included, so a bank row that could still auto-pair still can.
2. No cold start: `starts` was checked, so the start is already right. Each touched account is rebuilt once.
3. A period from `periods` that a recurring sync reopened meanwhile is stored as it was in the receipt. One that no longer exists (its plan was deleted or changed) is left out.
4. `refitRefunds(target, comingBack = {row.id})` runs with the row as the target when it is a spend, and with `refundForTransactionId` when it is a refund. It runs after the row is live, because it reads live refunds only. When it unlinks anything the undo returns `Changed`, which rolls back. `refitRefunds` changes a little for all its callers: it syncs category and flag only when a kept refund differs from the spend. Today it always writes, and would stamp a new `updatedAt` on refunds nothing happened to.

No recurring sync runs after it: nothing it would settle has changed.

The tags of a row are never removed by a delete, so they need no step.

## The gesture

One component in `ui/common/component`, around `TransactionRow`, used by the four lists.

- It moves with the finger from end to start only. The other direction does not move the row.
- Behind the row a red surface with the delete icon shows. The icon gets stronger once the threshold is passed.
- Passing the threshold forward plays `GestureThresholdActivate`, each time.
- Lifting past the threshold: the row slides out and the delete runs. Lifting before it, or a cancelled gesture: the row goes back and nothing happens.
- While it slides out the row takes no input. It comes back when the delete is reported as failed, or was undone before the list dropped the row. No timer decides that. If the list cannot reload, the row stays out until the list does, and once the delete is reported as done its place shows the plain card, not the red surface.
- "Out" is a plain `remember` inside the row, never saved and never kept as a set of ids in a ViewModel: a row restored from the trash must not be drawn as out. The come-back signal belongs to one swipe, not to an id for good, so the same row can be swiped again.
- Nothing leaves a row half open. A list update in the middle of a drag does not interrupt it: the lift decides. When the row loses its swipe in the middle of a drag, it returns to its place. (A restarted `pointerInput` calls neither the end nor the cancel callback, so a list update must not restart it.)
- A gesture belongs to the row it began on. When a row is removed and the next one moves up under the finger, the finger must be lifted first.
- Once the long press has fired, that touch can no longer swipe. A finger that drifts sideways must not delete the row under its open menu. `combinedClickable` consumes those moves, but only while the row has its long click, so the row also keeps its own flag.
- It must not take the vertical scroll, the tap or the long press of the row. A touch that first moves more up or down than sideways belongs to the list until it ends. No gesture exclusion at the screen edge.
- The row has a screen reader action "Xóa" that does the same. The visible way is the menu, also behind ⋮ in the detail.
- `Transaction.isSwipeable(usableAccountIds)` in the domain, next to `isOpenable`, decides: openable and not an `ADJUSTMENT`. The lists do not repeat the rule.
- The lists get one small holder with both row actions, open the menu and delete, in place of today's `onOpenMenu` parameter (`OverviewScreen.kt` and `TransactionListScreen.kt` are close to the 400-line limit). `TransactionMenuViewModel` runs the delete for the swipe and for the menu.

## The message

```
Đã xóa Ăn uống, 45.000đ            Hoàn tác
```

- It names the row by its category, or by its type when it has none, as the lists do, and by the amount of the whole transaction (`transaction.amount`), also where a report row shows only a share. The offer holds the row and its category; the route words it. The offer's `toString` holds no data. A long title wraps.
- The offer is state of `TransactionMenuViewModel`, not an effect, so a rotation shows the message again. It ends when the message times out or is acted on.
- The Undo intent carries the row's id, and the offer is taken before the write starts. A late tap never undoes another row, and a second tap does nothing.
- It ends after `SnackbarDuration.Long`; today a message with an action stays until it is dismissed.
- It goes ahead of every other message. `SnackbarHostState` queues on a mutex, so dismissing the current one would only let the next in line through: `FinoteSnackbarState` must order them itself. A message with an action that it pushed aside (a load error with "Thử lại") shows again after it, so the only Retry is not lost.
- A new delete replaces the offer. Deleting a correction ends it, because only the last delete can be undone. A delete that fails, or that finds the row already deleted, leaves it, and so does a split.
- It belongs to the nav host, so it stays when the user changes page.
- After Undo works there is no message: the row is back. A second tap does nothing.
- `Changed`: "Dữ liệu đã thay đổi nên không hoàn tác được. Hãy khôi phục trong Thùng rác."
- `AmountOverflow` or a storage error: "Không hoàn tác được. Hãy khôi phục trong Thùng rác."
- From the detail's ⋮ the detail closes first, as today.
- Strings in `vi`, `en`, `zh-rCN`, `ja`.

## The debts

**N-64.** `unlinkRefunds` also clears `excludeFromAnalytics`. The flag came from the spend, so it goes with the link. All callers go through `refitRefunds`: a restore, and a split of an auto-paired transfer. The comment in `UpdateTransactionUseCase` that names N-64 changes with it; the rule there stays, for purged spends.

**N-63.** A question of the menu (delete a correction, split a transfer) closes when an alert replaces the back stack (`openTabFromAlert`: a tab, or the recurring settings). It must survive a rotation, and it must not close because the detail under it closes: `ask()` itself closes the detail, so "the top of the stack changed" is the wrong signal.

**N-61.** In the trash a long press opens the row's menu, like in the transaction lists, with "Khôi phục" and "Chọn nhiều".

- "Khôi phục" does what the button of the sheet does, questions included.
- "Chọn nhiều" starts the select mode with that row selected. "Chọn" in the top bar stays.
- In the select mode a row has no long press, as today.
- The menu closes when its item leaves the trash.
- It uses `FinoteContextMenu`. The rows of the trash need a key, so that a menu source follows its item. When an earlier item leaves, a row can move to the next card of 20 and its menu closes; that is accepted.

## Known limits

- A refund always follows its spend. When one of them is edited while the other is deleted, the undo gives the refund the category and analytics flag its spend has now.
- The plan line sees the plan as it is now. When the plan writes a payment while the row is deleted, and the user then deletes the plan or changes its amount or account before the undo, both rows count.
- Two plans with the same route and amount: a payment for one of them while the row is deleted also refuses the undo. Nothing is written, and the trash has the row.
- While a row is deleted, the other half of a transfer may arrive. It finds no partner, and an undo leaves two rows. Restoring from the trash has the same limit.
- An undo hidden behind a sheet that the user opens within the 10 seconds may time out. The trash has the row.
- A message without an action is dropped when an undo message pushes it aside. So when an undo is refused and the user deletes another row within the few seconds that the refusal shows, the reason is gone. The first row is still in the trash.

## Tests

- Undo, each compared with the full state before the delete (row, balances, snapshots, tags, periods, refunds): a spend, an income, a refund, a transfer with a fee, an auto-paired transfer, a bank row on an account with a provisional start, a future-dated row.
- Undo asks nothing and moves nothing where the trash restore would: a row that looks like the payer of a period another row paid; a provisional start that a recompute would move. A bank row is still a pairing candidate after it.
- Compared state leaves out the `updatedAt` of accounts and snapshots, which every rebuild sets.
- `Changed`, and nothing written, for each line of the check table. For the plan line, two sequences: the day changes and the plan writes its payment; the plan's schedule is edited, which makes new periods, and one is paid. A period another row paid before the delete does not refuse. An undo after a restore from the trash is `Ok`.
- A sync between delete and undo: the period is paid by the row again, also one linked by hand.
- A random test: delete then undo any row of a random ledger gives the same ledger.
- N-64: an unlinked refund of an excluded spend counts in reports, by restore and by split. `FakeTransactionRepository.unlinkRefunds` copies the SQL and must clear the flag too.
- `FakeTransactionRunner` does not roll back, so "nothing written" for the refund line runs on Room.
- `TransactionMenuViewModel`: swipe and menu both delete without a question; a second delete replaces the offer; a late tap for the first row does nothing; a double tap undoes once; the cases where the offer stays or ends; a correction still asks and gets no Undo.
- The swipe row: past and before the threshold, a fast short flick, back before lifting, the wrong direction, a cancelled gesture, a tap and a long press still work, the screen reader action, a failed delete brings the row back and it can be swiped again, a row restored from the trash shows normally, a list update in mid-drag, and a long press followed by a drag past the threshold deletes nothing and keeps the menu.
- The message: it passes waiting ones, a pushed-aside Retry comes back, it shows again after a rotation, it times out.
- Navigation: an alert closes the question; a rotation does not.
- Trash: the menu's two actions, no long press in the select mode.
- Screenshots once, at the end of the branch: a row before and past the threshold, the message, the trash menu.
- On a real device, by the user: the feel of the threshold and the haptic, a swipe near the screen edge with gesture navigation.

## Docs to change in the branch

- `docs/design-system.md`: gesture rules 1, 4 and 5 (the trash is no exception any more; the row menu deletes at once), the "Today the app has" line, the haptics table, Row menu, Select mode, and the messages: the undo message and its order, beside the rule that a load error stays until the user acts.
- `docs/roadmap.md`: step 26d, close N-61, N-63 and N-64.

## Clean-up in the branch

`MenuConfirmKind.DELETE` and the plain-delete part of `DeleteConfirmDialog`, with its strings, have no use any more and go. `inbox_snack_undo` already holds "Hoàn tác" and is shared under a neutral name.
