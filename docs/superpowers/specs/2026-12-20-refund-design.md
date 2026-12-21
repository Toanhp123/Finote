# Refund / Offset (roadmap step 22): design

Date: 2026-12-20. Status: review rounds 1 and 2 applied; Q1 and Q2 settled; waiting for the user's approval.
Branch (planned): `feature/refund` from `dev`. Source: `docs/roadmap.md` section 5, step 22 (uses N1, N2, N6). Spec 3.3 (`refundForTransactionId`), spec 4 "Nghiệp vụ Hoàn tiền (Refund / Offset)" (Should-Have).

## Why

A refund is money that comes back for something already paid. Today the app books it as income, so a month shows "spent 300k, earned 300k" for a returned shirt, when the truth is "spent 0, earned 0". The spec calls this "thu nhập ảo" and asks for a refund linked to the original spend that lowers the spend instead.

What the user said (2026-12-20):

- Refunds reach them through the bank and in cash. Both ways of entry are needed.
- **Way B (from an income row):** a bank credit the app already booked as income is turned into a refund of a chosen spend.
- **Way A (from a spend):** on a spend, "Record refund" opens a form to enter a refund (for example cash handed back).
- A notification that says "hoàn tiền" in so many words is booked as a refund automatically.
- **No guessing of the original.** The app never picks an original by itself. Shops often refund by a plain bank transfer, which reads like any income and cannot be detected; the user converts those by way B.

## What exists today

The math is done and needs no change:

- `TransactionType.REFUND` exists. `ReportCalculator` puts a refund in its own category's bucket as a negative amount (`ReportCalculator.kt:117,195`), so it lowers that bucket, the month's spending, the pace curve and the budget (`BudgetReports` reads `expenseByCategory`). It never counts as income.
- `BalanceCalculator` adds a refund to the account like income (`:72`). `TransactionDay` adds it to the day net. Search totals subtract it from expense.
- The overview hero, search total line and report list already word a negative spend as "Hoàn nhiều hơn chi".

What is missing:

- Nothing creates a `REFUND`. There is no `refundForTransactionId` column (DB is at version 15).
- Four parser rules match a refund and book `INCOME`: VCB `card` (`GD|hoàn tiền`), MB `card` (`GD|hoan tien`, credit card), TCB `card` (`GD thành công|hoàn tiền`, credit card) and MoMo `refund` (fallback `INCOME`). None is checked on a real refund sample.
- `TransactionRules.checkCategory` and `KeywordMatcher.classify` treat `REFUND` as a type without a category. `InboxBooking` accepts only `EXPENSE` and `INCOME`.

## Goals

1. **Column.** `transactions.refundForTransactionId: String?`, the id of the spend this refund belongs to. Index on it, no foreign key (see Calls made). Migration 15 → 16 with a migration test.

2. **Refund rules** (domain, pure, tested). Definitions:
   - *The original* of a refund is the row its `refundForTransactionId` names, **if that row exists, is live and is an `EXPENSE`**. Otherwise the refund *reads as unlinked* (no link line, no category follow, no cap), whether the id is null, points to a deleted row, or points to a missing row.
   - *Room left on a spend X, for a row R* = `X.amount` minus the sum of the live refunds linked to X, **not counting R itself**. Exact math.

   Rules:
   - Only a `REFUND` may have `refundForTransactionId` (`Transaction.init`, like `toAccountId`). Every edit path checks this first and returns a `TransactionError`; `init` is never the first to refuse (same pattern as `checkFields`).
   - When a link is made or changed, the target must be a live `EXPENSE`, and the refund's amount must be ≤ the room left on it. No rule on the order of the two dates: a refund counts in its own month either way (the picker still lists only earlier spends, goal 6).
   - A refund's category, when set, is an `EXPENSE` category (`checkCategory`: `REFUND` expects `EXPENSE`).

3. **Linked refund follows its original.** While the original is live, every live linked refund has the original's `categoryId` and `isExcludedFromAnalytics`. Enforcement, inside the same write transaction in every case:
   - Saving a linked `REFUND` (any edit, a conversion, a new way-A row): the use case reads the original and sets both fields from it, ignoring the form. `UpdateTransactionUseCase.withEdit` today forces `isExcludedFromAnalytics = false` and `reimbursementStatus = NONE` on non-expenses (`:72-73`); a linked refund takes the original's flag instead, and keeps `reimbursementStatus = NONE`.
   - Writers that change a spend's `categoryId` or flag also rewrite its live linked refunds: `UpdateTransactionUseCase` (edit sheet) and `ApplyRuleToPastUseCase` through `TransactionDao.setCategory` (bulk apply of a keyword rule). `CategoryDao.moveTransactions` (category delete or move) needs nothing: original and refund share the category id, so they move together. The plan lists every writer of `categoryId` found by a search, and each gets a test.

4. **Way A: "Record refund" on a spend.** In the edit sheet of a live `EXPENSE` with room left > 0, a row "Ghi hoàn tiền". It opens a new nav key `RecordRefund(originalId)`, which **replaces** the current editor entry on the back stack (Back returns to the screen under the sheet). The refund mode shows: amount prefilled with the room left; account prefilled with the original's, or empty when that account is not usable (archived, ignored) so the user picks one; date now; note empty; the original as a read-only line "Hoàn cho: <title> · <amount> · <date>"; category shown, not editable; **no type row**. Saving inserts a new `REFUND` through `LedgerWriter.insert` (N1). Process death: the key carries `originalId`; the view model rebuilds from it like `AddTransaction`.

5. **Way B: "This is a refund" on an income.** In the edit sheet of a live `INCOME`, a row "Đây là hoàn tiền" opens the original picker (goal 6) as a page of the sheet. Choosing a spend turns the row into a `REFUND` linked to it (goal 3 sets category and flag). Choosing "Không có khoản gốc" turns it into an unlinked `REFUND` with `categoryId = null`; the user may then pick an expense category. The row keeps its id, amount, account, time, note, merchant, tags, `source`, `notificationLogId` and `postBalance`. An amount above the room left is refused with a message. No "apply to similar?" rule offer when the category comes from a link (`ruleOfferFor`, `RuleOfferState.kt:52`).

6. **Original picker** (a page inside the sheet). Live `EXPENSE` rows with room left ≥ the refund amount, timestamp ≤ the refund's and within 180 days before it, newest first; rows whose `merchantName` equals the refund's (case-insensitive, both non-blank) come first. A first entry "Không có khoản gốc". The app never selects for the user. A spend older than 180 days cannot be linked: use "Không có khoản gốc" and pick a category.

7. **Edit sheet of a refund row.** **No type row** (a refund changes type only through "Không phải hoàn tiền"). A link line: the original's title (tap: replace the editor entry with `EditTransaction(originalId)`), or "Chưa gắn khoản gốc · Gắn" (opens the picker page). Actions: change the link (picker page), "Bỏ liên kết" (stays a refund, unlinked, keeps its category, which becomes editable; `isExcludedFromAnalytics` set to false in the same save, since the sheet has no row to show it on a refund), "Không phải hoàn tiền" (back to `INCOME`, link removed, `categoryId = null`). Category: editable only while unlinked.

8. **Edit sheet of a spend with refunds.** "Đã hoàn <sum>" under the amount. Tap opens a page of the sheet listing the linked live refunds (newest first); tapping one replaces the editor entry with `EditTransaction(refundId)`.

9. **Unsaved edits and navigation.**
   - Choosing a spend in way B, "Bỏ liên kết", "Không phải hoàn tiền" and changing the link only change the form. Save writes everything (amount, note, type, link, …) in one write transaction through the single update path. Way B and the two refund actions need a link field and `REFUND` in what the update path carries (`TransactionEdit` today has neither); the plan names the use case.
   - *Unsaved changes* = the edit built from the form differs from the edit built from the loaded row: amount, account, category, date, note, reimbursement, tags, type and link.
   - The rows that replace the editor entry ("Ghi hoàn tiền", the link line, a row of the "Đã hoàn" page) are disabled while the form has unsaved changes, with the hint "Lưu thay đổi trước". So no edit is lost and no discard dialog is needed.
   - `openEditor` keeps its double-tap guard; replacing is a new helper next to it in `NavEditors.kt`. `isEditorOnTop` and `closeEditor` also know `RecordRefund`.

10. **Edits that would break the rules are refused** (new `TransactionError` values, message in the sheet, checked inside the write transaction):
    - lowering a spend's amount below the sum of its live linked refunds;
    - changing the type of a spend that has live linked refunds;
    - raising a refund's amount past the room left (definition in goal 2).

11. **Notifications: a `refund` named group.** A rule marks the refund wording with a new named group, for example `(?:GD|(?<refund>ho[àa]n ti[ềe]n))`. In `NotificationParser`: when the type resolved as today is `INCOME` and the `refund` group matched, the type is `REFUND`; otherwise as today. Applied to VCB `card`, MB `card`, TCB `card` and MoMo `refund` (which keeps fallback `INCOME`). No rule split, no new fixed type: `ParserRuleMapper` and `RuleFeedCodec` stay as they are. An old install ignores the unknown group and keeps booking `INCOME`, so the hosted feed stays valid for it. Raise the `Bank.version` of VCB, MB, TCB and MoMo so seeded installs rewrite the rules (`isUserCustom` rules untouched by `applyRules`); regenerate and sign the committed feed with `RuleFeedSigningTool` (`-PsignRuleFeed=true`, key at `~/.finote/finote-rules.pem`); without it `CommittedRuleFeedTest` (feed = seed) goes red. The plan has this as its own step. The booked row is an unlinked `REFUND`, category from `KeywordMatcher` against `EXPENSE` categories. Doc changes: add `(?<refund>…)` to the named-group list in `CLAUDE.md` (with the user's OK) and to the group comment in `SystemParserRule.kt`.

12. **Failed inbox.** A log parsed as `REFUND` that fails (ambiguous account, unusable account, adjusted after) opens the booking sheet with a read-only type label "Hoàn tiền" (no type row) and expense categories; it books an unlinked `REFUND`. `InboxBooking` accepts `REFUND`. Wallet + bank dedup (`SettlementPlanner`, `:249`) compares `parsed.type`, so a `REFUND` log never dedups with an `INCOME` log; accepted, since a MoMo refund lands in the wallet.

13. **Bulk apply of keyword rules.** `TransactionDao.getUncategorizedFromNotifications` also takes `REFUND` rows with `refundForTransactionId IS NULL`, matched against `EXPENSE` categories. (A refund whose original is deleted keeps its copied category, so it is not uncategorized.)

14. **List row.** A refund shows as money in (`MoneyKind.Income`, already so). The label "Hoàn tiền" sits after the accounts and before the note, like the auto-paired label (`TransactionRowText.kt:33`).

15. **Strings.** Every new string in all four locales (`vi`, `en`, `zh-rCN`, `ja`; D9), refusal messages included. Title of a spend in "Hoàn cho", the picker and the "Đã hoàn" page: `merchantName`, else the note when not blank, else the category name, else "Chi tiêu".

## Non-goals

- No automatic link, score or suggestion of an original (user's decision). The picker only orders the list.
- No detection of refunds sent as a plain transfer, or of "hoàn tiền" in the free note of an account alert (see open question Q1).
- No `REFUND` tab in the type row of the cash entry sheet. A refund is created by way A, by way B, by a notification, or from the inbox. A cash refund for something bought before the app was installed: enter it as income, then way B with "Không có khoản gốc".
- No backfill of income rows already booked by the old refund rules.
- No change to reports, budgets, balance, net worth or search math.
- Refund of an income or of another refund. (A spend never has a fee: `checkFields` refuses a fee on non-transfers.)
- A refund counted in the original's month. A refund lowers the spending of the month it arrives in; past months stay as they were.

## Constraints

- Money is `Long` VND. Every sum of refunds uses exact math.
- Every balance change runs in one `@Transaction`; inserts go through `LedgerWriter` (N1). Converting a row (way B, "Không phải hoàn tiền") changes no balance (income and refund add the same way) but goes through the normal update path, which rebuilds the account.
- Soft delete only. A refund whose original is deleted keeps `refundForTransactionId` and reads as unlinked (goal 2). Deleting a spend with refunds needs no extra confirm.
- No refund text, amount or merchant in Logcat.
- Transfer pairing ignores `REFUND` (`TransferPairDao.getPairCandidates` takes `EXPENSE` and `INCOME`). Today a card refund booked as `INCOME` can pair with a spend on another account into a false transfer; booking it as `REFUND` ends that.

## Approaches

1. **A `REFUND` row with `refundForTransactionId`, category copied from the original and kept in step (chosen).** Matches spec 3.3. The report, budget and balance code already handles it. An unlinked refund still has a category.
2. **A negative `EXPENSE`.** Breaks `amount > 0` and every place that sums. Rejected.
3. **No copied category; read it from the original at report time.** An unlinked refund (auto from a notification, or bought before install) would have no category, and `ReportCalculator`, `BudgetReports` and search would need a join. Rejected.

The user approved approach 1 on 2026-12-20.

For the parser, a `refund` named group (goal 11) was chosen over splitting each card rule and adding a fixed type `REFUND`: the split would make the committed feed (which must equal the seed) unreadable to every older install, and old installs would lose parsing of card refunds.

## Decided with the user

- Both ways of entry (A and B). Automatic refund rows from "hoàn tiền" notifications, unlinked. No guess of the original.
- Partial and multiple refunds; total capped at the original (proposed, user agreed with the summary).
- Category follows the original; refund counts in the month it arrives; original older than install → unlinked with a chosen category; deleting the original keeps the refund (proposed, user agreed with the summary).

## Open questions for the user

- **Q1.** A Techcombank account alert whose free note contains "hoàn tiền" (for example `ND: SHOPEE HOAN TIEN DON 123`): book it as a refund automatically? Yes catches shops that write it; no avoids a friend's "hoan tien an trua" lowering spending. **Decided by the user (2026-12-20): no.** Such an alert stays income; way B covers it.
- **Q2.** Goal 11 adds a `refund` group to the named-group list in `CLAUDE.md` ("Notification parsing"). **Decided by the user (2026-12-20): yes.** `CLAUDE.md` updated with the spec.

## Calls made in this document (not asked)

- No foreign key for `refundForTransactionId`, only an index: `pairedIntoId` sets the precedent, and a `RESTRICT` key would block the step 26 purge. Spec 3.3 calls it a foreign key; this is a deliberate gap.
- The analytics flag (`isExcludedFromAnalytics`) follows the original as the category does: refunding a reimbursed spend must not lower personal spending.
- Picker window 180 days, merchant match first.
- "Không phải hoàn tiền" clears the category rather than guessing an income one.
- Rows that leave the sheet are disabled while it has unsaved changes (goal 9) instead of a discard dialog.
- Strings: "Ghi hoàn tiền", "Đây là hoàn tiền", "Hoàn cho", "Chưa gắn khoản gốc", "Gắn", "Bỏ liên kết", "Không phải hoàn tiền", "Không có khoản gốc", "Đã hoàn", "Hoàn tiền", "Lưu thay đổi trước", plus the refusal messages. Final wording in the plan.

## Left to the builder

- How the refund mode and the two new pages fit into `CashEntryContract` and the existing page set (`PickerPage`, `TextPage`, …), following `compose-state-and-effects` and `docs/design-system.md`.
- Names of the new use cases and `TransactionError` values.
- The DAO queries for room left and for the picker.

## Tests

- Rules: room left (exact, at the limit, one over, excluding the edited row, relinking), multiple refunds, deleted or missing original reads unlinked, `refundForTransactionId` on a non-refund returns an error (no throw), refund with an income category refused.
- Use case / repository (Robolectric Room): way A insert; way B convert keeps id, `postBalance`, `notificationLogId`, tags and the balance; a note edit on a linked refund keeps the original's flag; original's category change (edit sheet and bulk apply) rewrites live linked refunds; each refusal in goal 10; "Không phải hoàn tiền" back to income.
- Migration 15 → 16 test.
- Parser: synthetic VCB, MB, TCB, MoMo refund samples book `REFUND`; the spend samples still book `EXPENSE`; a `-` sign with the refund group stays `EXPENSE`; `CommittedRuleFeedTest` green with the re-signed feed; an old-format codec reads the new feed (the group is ignored).
- Keyword matcher: a refund gets an `EXPENSE` category. Bulk apply picks up unlinked refunds.
- Inbox: a `REFUND` log books an unlinked refund.
- ViewModel: way A prefill (room left, unusable account → empty), picker order (merchant first), refusal message, navigation rows disabled while dirty.
- Screenshots once at branch end: refund mode, picker, link line, "Đã hoàn" page, refund row in the list.

## Roadmap after this branch

- Section 5 step 22 ✅; section 1 updated; DB version 16.
- New debt line for step 26: restoring a spend re-checks the cap and re-syncs (or unlinks) its refunds; the purge clears `refundForTransactionId` that point at purged rows.
