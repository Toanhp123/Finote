# Trash: restore and purge — design

Date: 2026-12-23. Branch (planned): `feature/trash-purge` from `dev`, after `feature/recurring-plan` is squashed. Source: spec 2.3 "Toàn vẹn dữ liệu", spec section 4 "Data Portability"; `docs/roadmap.md` step 26, debts N-19 and N-49. Related: step 24 (recurring periods), `2026-11-17-transfer-pairing-design.md`, `2026-12-20-refund-design.md`, `2026-11-09-account-merge-ignore-design.md`.

## Intent

Deleting is one tap and a confirmation, and today there is no way back, although the row is still stored. The user can see what they deleted, bring it back, and trust that the app cleans up by itself after 30 days.

## Decided with the user (2026-12-23)

- Import and export (steps 25 and 27) wait. This step goes first.
- The trash offers transactions, accounts and tags. A deleted category is not shown: its transactions moved to another category for good, so a restore would bring back an empty name. It is only purged.
- One mixed list, newest deletion first, with the days left on each row.
- Proposed to the user with the layout, no objection raised: several rows can be restored at once; restoring a transaction brings back its deleted account; no "delete forever" or "empty trash" button, because only WorkManager may hard-delete; a transfer the user split never shows; items deleted before this version get 30 days from the update; a restore that may upset a corrected balance or an answered period asks first.

## Goals and non-goals

- Goals: restore without wrong money; purge without broken links; nothing the user did not delete is ever listed.
- Non-goals: an Undo snackbar after a delete; restoring categories, budgets, keyword rules or recurring plans; purging `notification_logs`; search or filters inside the trash; a setting for the 30 days.

## Approaches

1. **One mixed list in Settings (picked).** What was just deleted is always on top. Cost: ignoring an account with its old rows can put hundreds of rows in it; multi-select answers that.
2. **One screen with three tabs.** Easier to filter, but two tabs are almost always empty.
3. **A "Deleted" part in each existing screen.** No new screen, but three screens change and the user must know where to look.

## What counts as trash

| Row with `deletedAt` set | Listed | Purged |
|---|---|---|
| Transaction the user deleted | yes | yes |
| Transfer the user deleted that auto-pairing made | yes | with its originals |
| Original folded into a transfer (`pairedIntoId` = the transfer) | no | when its transfer is purged, or no longer exists |
| Transfer dissolved by "Not a transfer" | no | yes |
| Account the user deleted | yes | yes, when nothing refers to it |
| Account merged into another (`mergedIntoId` set) | no | same rule |
| Tag | yes | yes |
| Category | no | yes, when nothing refers to it |

**Telling a dissolved transfer apart.** `TransferPairRepositoryImpl.unpair` soft-deletes the transfer and leaves no mark. Restoring it next to its revived originals would count the money twice. No mark is needed: a deleted row with `source = NOTIFICATION_PARSER`, `notificationLogId IS NULL` and no row whose `pairedIntoId` is its id is a dissolved transfer. Only `buildPairedTransfer` writes that source without a log, an edit keeps both fields, and a paired transfer the user deleted still has its originals. This holds for old and new splits, edited ones included. No column, no migration, no change to `unpair`; `DATABASE_VERSION` stays.
- It relies on `notification_logs` never being purged: a purge would null the log id (`SET_NULL`) and hide normal deleted rows. The branch adds that as a debt line for whoever adds a log purge.

## Restore

`RestoreTrashUseCase(items, confirmed: Set<RestoreWarning>)` handles one item and many the same way, in one `tx.write`. A failure leaves nothing restored. One case is left behind on purpose, a tag whose name is taken (step 7).

1. **Read again**, through the query that feeds the list. An item that is no longer in the trash (restored or purged meanwhile) is left out.
2. **Ask first.** The checks below run on the picked rows. When they find a reason that is not in `confirmed`, the use case returns `NeedsConfirmation(reasons)` and writes nothing; a reason carries the number of rows or the accounts it is about. A reason that appears while the dialog is open asks again, like `RecordPeriodUseCase`. "Live after" means live now or picked in this restore.
   - **Corrected balance.** For a picked transaction, any of these three; each is its own `RestoreWarning` with its own sentence:
     - an `ADJUSTMENT`, live after, of an account it touches, with `createdAt >= row.deletedAt`, when the row was before that correction's cutoff (the start of the day after `createdAt`). It was made without the row;
     - an account merged into one it touches (`mergedIntoId`) with `deletedAt >= row.deletedAt`: the merge set the start from the live rows only;
     - the row is an `ADJUSTMENT` itself: its amount fitted the rows of its own moment.
   - **Answered period.** `matchPeriods` runs once over all picked transactions and the open periods (one paid by a row that stays in the trash counts as open), and gives each period at most one row. For every picked row left over, the app asks when a period of a plan with the row's route and amount, due within the plan's `matchWindow` of the row's date, is already taken: it is `PAID` by another row that is live after, or another picked row just got it.
   - **Same bank account twice.** An account that comes back, picked or brought by a transaction, has the same `bankPackageName` (not null) and `type` as another account that is live after. Both could be one real account, and net worth would count it twice. The reason names both.
3. **Accounts.** Each picked account, and each deleted account a picked transaction touches, becomes live again. It keeps `isArchived`, `isIgnored` and its place in the order; it does not become the primary one. A masked number that a new account took over since stays with the new one.
4. **Transactions.** `deletedAt` is cleared and `updatedAt = max(now, createdAt + 1)`, so a restored notification row never auto-pairs. Archived and ignored accounts accept a restore: the row was theirs, and deleting it was allowed too. `TransactionRules` does not run.
5. **Refunds** (see below).
6. **Balances.** For both accounts of each restored row that came from a notification, with or without a bank balance, `LedgerWriter.coldStart` runs first, once every row is live, as when the row was first booked: a provisional start may have been recomputed without the row since. A manual row or an adjustment never triggers it. It does nothing on an account whose start is fixed. Then every touched account, restored ones included, is rebuilt once, not once per row.
7. **Tags.** One by one, newest deletion first: `deletedAt` is cleared when no live tag has the name (`TagRules`), tags restored a moment ago included. The links to transactions were never removed, so they show again. A tag whose name is taken stays in the trash.
8. After the commit, `SyncRecurringUseCase.syncAfterCommit()`: an open period that the row pays is linked at once.

The success value is `Restored(count, extraAccounts, unlinkedRefunds, skippedTags)`: `count` is the picked items that came back, `extraAccounts` the accounts that came along.

`ArithmeticException` becomes `AmountOverflow` and rolls everything back. A `StorageException` shows the usual storage message.

### Refund links (N-49)

The rule runs for each live spend whose set of live refunds a restore changed: the spend came back, or a refund of it did. It also runs in `UnpairTransferUseCase` for each revived original that is an expense. There it is silent: no money moves, and the case needs a refund on a row that was then paired.

- Go through its live refunds: those that were live before, then the ones coming back, each group oldest first. Keep the link while the sum stays within the spend's amount. Clear `refundForTransactionId` on the ones that no longer fit; they stay as unlinked refunds, so no money disappears.
- The kept ones take the spend's category and analytics flag (`syncLinkedRefunds`).
- A refund whose target is live but no longer an `EXPENSE` loses its link: the user changed the type while the refund was in the trash.
- A refund whose spend is still deleted keeps its link. It reads as unlinked today, and links again when the spend comes back.

## Purge

`PurgeTrashUseCase`, called by `TrashPurgeWorker` once a day, in one write transaction.

An item is due when `max(deletedAt, trashStart) + 30 days <= now`. `trashStart` is the first time this version ran: the use case stores it when it is missing and then deletes nothing in that run. So items deleted long ago still get 30 days in which the user can see them.

Order, because the foreign keys are `RESTRICT`:

1. Due transactions with `pairedIntoId` null (dissolved transfers included).
2. Originals whose transfer no longer exists. An original of a transfer that is live, or in the trash and not due, stays.
3. `refundForTransactionId` that points at a row that no longer exists is cleared.
4. Due accounts with no row left in `transactions` or `recurring_plans`. Their `account_identifiers` go first; snapshots cascade.
5. Due categories, children before parents, with no transaction, rule, budget, plan or child left.
6. Due tags. The cross-refs cascade.

An account or category that something still refers to is skipped and tried again the next day. The search index follows through its delete trigger. A paid period loses its `transactionId` through `SET_NULL`; the next sync reopens it, as after any delete.

**Scheduling.** `WorkTrashPurgeScheduler` enqueues unique periodic work, 24 hours, `KEEP`, no constraints. `MainActivity.onCreate` calls it next to `settleNow()`. A `StorageException` returns `Result.retry()`; any other exception is not caught, as in `RecurringWorker`, and the next day runs again.

**Where `trashStart` lives.** SharedPreferences `trash_start` behind a repository, like `drift_ack`, excluded from backup in `backup_rules.xml` and both sections of `data_extraction_rules.xml`. Losing it only gives every item another 30 days.

## Screen

Settings gets a last group "Dữ liệu" with one row, "Thùng rác". It opens `ui/settings/trash`.

```
←  Thùng rác                        Chọn
Mục đã xóa được giữ 30 ngày.

Hôm nay
  Cà phê                     -45.000đ
  Tiền mặt · Ăn uống     Còn 30 ngày
  Du lịch
  Nhãn                   Còn 30 ngày
12 tháng 12
  Ví cũ
  Tài khoản              Còn 19 ngày
```

- Grouped by the local day of `deletedAt`, newest first. The amount uses `MoneyText`. Kind is always a word.
- Days left: from today to the local day the item is due. Zero or less reads "Sẽ xóa hôm nay". Before `trashStart` is stored, today stands in for it.
- **Tapping a row** opens a sheet: for a transaction its type, amount, fee, accounts, who got or sent the money (when known, for a spend, an income or a refund), category, date, note, tags and the day it was deleted; for an account or a tag its name and that day. One action in the footer, "Khôi phục"; it closes the sheet. A line says so when a deleted account comes back with the transaction.
- **Selecting.** A long press on a row starts the mode with that row selected. `combinedClickable` plays the long-press haptic itself, so the code must not play a second one; this is the first long press in the app, added at the user's request (2026-12-23). "Chọn" in the top bar starts it too, so the mode can be found without the gesture. The row announces the long press to a screen reader (`onLongClickLabel`). It follows the approved gesture rules (`../research/2026-12-23-gestures-haptics.md`, section 4). This is the first multi-select in the app, so the pattern goes into `docs/design-system.md`:
  - The leading slot of every row, which holds its icon, shows a check mark or an empty circle instead. Nothing shifts.
  - The whole row is one `toggleable` with `Role.Checkbox`. A tap toggles; it opens no sheet.
  - The top bar shows "Đã chọn N", "Chọn tất cả" and a close icon, like the reorder mode. "Khôi phục (N)" is a `FinoteButton` in a footer under the list, padded like the footer of `FinoteForm`, disabled at 0. The app has one `FinoteScaffold`, in the nav host, and its `bottomBar` is the tab bar.
  - Close and Back leave the mode. An item that disappears leaves the selection. A successful restore ends the mode.
- **The row** is built on `FinoteListRow`, not `TransactionRow`, which cannot show a check in front or the days left. In the select mode it gets `onClick = null` and the `toggleable` in its `modifier`, so it has one role. Outside the mode the tap and the long press are one `combinedClickable`, passed the same way.
- **Confirming.** `NeedsConfirmation` opens a dialog with one sentence per reason. It names the effect, for example "Số dư đã được chỉnh sau khi xóa 2 giao dịch này. Khôi phục sẽ làm số dư thay đổi." For an account that comes back beside another of the same bank it names both and says that net worth may count the money twice. The buttons are "Khôi phục" and "Hủy".
- **After.** One snackbar says how many came back. It adds a sentence for each that applies: accounts that came along, refunds that lost their link, tags left behind because their name is taken.
- Loading, empty, error, retry and the same-key snackbar follow `docs/design-system.md`. Strings in `vi`, `en`, `zh-rCN`, `ja`.

## Placement

- `domain/trash`: `TrashItem` (transaction, account, tag; each with `deletedAt`), `TrashError`, `TrashRepository`, `TrashStartRepository`, `ObserveTrashUseCase`, `RestoreTrashUseCase`, `PurgeTrashUseCase`, and pure services for the due date and the three questions.
- The refund rule is pure and joins `RefundRules`.
- `data/trash`: the DAO with the queries that span tables, and the repositories. `TrashRepository` owns the bulk restore of rows (clear `deletedAt`, cold start, one rebuild per account through `LedgerWriter`): `TransactionRepository.update` rebuilds on every call.
- `work`: `TrashPurgeWorker`, `WorkTrashPurgeScheduler`. `MainActivity` injects the scheduler class itself, like `BalanceRefresher`; nothing in `domain` calls it, so it has no port.

## Known limits

- A phone clock set far ahead when the worker runs purges early, and so does one that was far behind when the item was deleted and is right again. The app has no trusted clock.
- A clock far ahead on the very first run stores a start in the future. After the clock is right again nothing is purged until that date, and the rows show too many days left. No data is lost.
- An account that a hidden original still names stays while the transfer of that original lives, and shows "Sẽ xóa hôm nay" until then.
- WorkManager may run late on phones that restrict it. An item can stay past 30 days; a late run never makes it go early.
- A correction made by editing the start balance of an account leaves no `ADJUSTMENT`, so the restore does not ask.
- An account whose provisional start was fixed while the row was in the trash keeps that start. The drift banner shows it at the next bank balance.
- A period that the user paid with a row of another amount is not recognised: restoring the old payer does not ask.

## Tests

- Restore: balance and snapshots of both accounts of a transfer; a deleted account comes back with its row; many rows rebuild each account once and, on accounts with a fixed start, give the same balance as one by one; an overflow writes nothing; a bank row restored to a provisional account whose start moved meanwhile ends at the bank's balance, also when the restored row itself has no bank balance, and when several rows that together lock the start come back at once; a restored notification row is no pairing candidate.
- Asking: an adjustment made after and before the delete; one picked together with the row; an adjustment restored alone; a row dated later on the day of the correction, and on a later day; a merge after the delete; a period paid by a live row, by a trashed row, two rows for a period whose payer stays in the trash, a row linked by hand to a far period, by a row in the same restore, and with a second open period; two picked rows that fit one open period; an account of the same bank live or picked. Nothing is written until confirmed, and a new reason asks again.
- Refunds: spend back with refunds that fit, and that no longer fit; refund back over the cap; refund back while its spend is deleted; a spend and its refund together; a spend that became an income; unpair with a refund on the revived expense.
- Listing: originals, dissolved transfers (plain, and edited in date, account or type before the split), merged accounts and categories never show; a deleted auto-paired transfer does.
- Purge: 30 days exactly, and one millisecond less; the first run deletes nothing; originals stay while their transfer lives and go with it; refund links cleared; an account with an identifier; a category with a child; a skipped account goes the next day; the search index holds no row of a purged transaction.
- The purge runs with foreign keys on, on a database that holds every kind of link at once.
- Tags: a taken name, and two picked tags with one name.
- `ViewModel`: a long press starts the mode with one row; selection, confirm, partial tag failure, retry.
- Screenshots once, at the end of the branch.

## Docs to change in the branch

- `docs/roadmap.md`: step 26 before 13b and 25, steps 25 and 27 deferred; close N-19 and N-49; add the `notification_logs` purge debt; section 1. The contents of release 0.4 without import and export are the user's call.
- `CLAUDE.md` and roadmap section 2: the purge also hard-deletes the `account_identifiers` of a purged account.
- `docs/architecture.md`: the purge as an exception in the storage rules, with the identifiers; a `TrashPurgeWorker` row in "Callers outside `ui`".
- `docs/design-system.md`: the approved gesture rules and haptics table (section 4 of the gestures research); the multi-select pattern; Trash joins the screens with a same-key reload (a fixed key).
