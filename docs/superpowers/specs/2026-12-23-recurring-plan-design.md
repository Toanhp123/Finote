# Recurring plans (roadmap step 24): design

Date: 2026-12-23. Status: approved by the user (2026-12-23). Branch (planned): `feature/recurring-plan` from `dev`.
Source: spec 3.6 `RecurringPlan`, spec section 4 "Quản lý hóa đơn định kỳ"; `docs/roadmap.md` step 24, foundations N1, N3, N7, debt T4. Related: step 23b (future rows), step 25 (import, the other half of T4), step 26 (trash).

## Intent

The user has bills that repeat: rent, internet, Netflix, installments. The app should remind them before the due date and spare them typing the same row each time, without ever writing a payment twice.

The risk is T4: nothing today stops a recurring row and a bank notification from booking the same payment.

## Decided with the user (2026-12-23)

- **On an account fed by bank notifications, the app waits for the notification.** It never writes the row by itself there. A matching row marks the period paid. When the due date has passed without one, the app asks.
- On cash and other accounts without notifications, the user picks per plan: write automatically, or ask first.
- A "Recurring" entry in Settings: a list by due date; create, edit, pause, delete.
- Repeats by day, week, month or year. A due day of 31 falls on the last day of a short month and returns to 31.
- Reminder 1 day before by default, adjustable.
- A match needs the same account, direction and exact amount, at most 3 days from the due date. With another amount the user links the row by hand.
- After a long time without opening the app: automatic rows are written on their real due dates; periods that need an answer show one by one.

Everything else below is my call, open to correction.

## Non-goals

- Guessing plans from past transactions.
- Credit card due-date reminders and the 70% limit alert (N-50): the next branch, on top of this step's reminder worker.
- Fixing `BudgetAlertWatcher` (N-34): its own small branch. This step does not use that watcher.
- Duplicate checks for import (the rest of T4, step 25).
- Upcoming bills on Overview, a forecast, amounts in notifications, partial payments, an end date or a number of installments.
- Changing the category, merchant or note of a matched bank row.
- A "last day of the month" option: a bill due on the 31st starts on a 31st.

## Anti-goals

- One payment stands in the ledger twice because of a plan.
- A row the user deleted comes back.
- The app writes a payment dated in the future.
- A reminder shows an amount, or the same period is announced twice for the same reason.

## Approaches

**How a recurring row and a bank row meet**

- **A. Wait for the notification (picked by the user).** The ledger never holds a payment that did not happen. Cost: the row shows only when the bank reports it.
- B. Write on the due date, merge when the notification comes. The row is there at once, but the balance is wrong if the bank has not charged yet, and a different amount leaves a duplicate.

**Where the state of a period lives**

- **1. A table of periods (picked).** One row per plan and due date, with a unique key. It gives one place for "paid", "skipped" and "reminded", makes a repeated run harmless, and lets several late periods be answered in any order.
- 2. Only `nextDueDate` on the plan, as spec 3.6 lists. Smaller, but it holds one open period at a time, so late periods cannot be answered one by one, and undoing a match has nowhere to go.

**When matching runs**

- **a. A separate idempotent pass over stored rows (picked).** The booking path of notifications does not change, so this step cannot break it.
- b. Inside the booking transaction. Immediate, but every write path (settle, inbox, manual, pairing) would need the call.

## Data

DB version 17 → 18: two new empty tables, through an `AutoMigration`, with a migration test.

`recurring_plans`
- `id`, `name`, `amount` (Long VND, > 0), `type` (`EXPENSE`, `INCOME`, `TRANSFER`), `accountId`, `toAccountId?`, `categoryId?`, `merchantName?`.
- `frequency` (`DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY`), `intervalCount` (1..99), `startDate` (first due date), `nextDueDate` (first due date with no period row yet).
- `autoCreate` (property `shouldAutoCreate`, for the Konsist prefix rule), `autoWriteFrom` (date; see "Automatic writing"), `remindDaysBefore` (0, 1, 3 or 7), `isActive`, `createdAt`, `updatedAt`.

`recurring_periods`
- `id`, `planId`, `dueDate`, `status` (`OPEN`, `PAID`, `SKIPPED`), `transactionId?`, `isWriteBlocked` (default false), `rejectedTransactionIds` (comma-separated ids, default empty), `remindedAt?`, `askedAt?`, `createdAt`, `updatedAt`.
- Unique `(planId, dueDate)`. Unique `transactionId`: one row pays one period.

Dates are ISO `yyyy-MM-dd` text, not epoch ms: a due date is a calendar day and must not move when the time zone changes. This differs from spec 3.6. Two of its columns are left out: `lastExecutedAt` (the periods hold it) and `dayOfMonth` (it is the day of `startDate`).

Foreign keys: `RESTRICT` to accounts and categories like the other tables; periods `CASCADE` from their plan; `transactionId` is `SET NULL`.

`toString()` of entities, models, drafts and UI state hides name, amount and merchant.

## Rules

### Schedule

- Due date number n (from 0) is computed from `startDate`, never from the previous one, so it cannot drift: `startDate` + n × interval days or weeks; for months and years, the month of `startDate` + n × interval months (or 12 × interval), on day `min(day of startDate, length of month)`.
- `startDate` is today or later when a plan is created and whenever its schedule is edited, so a plan never writes rows from before it existed.
- **Window**, used by matching and below: `window = min(3, (d − 1) / 2)`, integer division, d = the shortest number of days between two due dates of the plan. 0 for daily, 3 for weekly and longer. The automatic windows of one plan never overlap.
- **Restart** (used by a schedule edit and by resume): `nextDueDate` = the first due date from today on that has no period row and is more than `window` days after the last period that is `PAID`, `SKIPPED` or write-blocked. The form shows the resulting next due date, because it can be later than the date the user picked. So a payment matched early is not asked for again when the date moves by a day.

### Tracked account

An account is tracked when `bankPackageName` is not null. A transfer plan is tracked when either side is. This is read at every run, not stored: linking an account to a bank later stops automatic writing at once. The test is deliberately wide: an app that is linked but sends no notification (D15) ends in a question, not in a double row.

### The sync pass

`SyncRecurringUseCase`, one run at a time in the process (`Mutex`). Today comes from the clock once, at the start.

**Phase 1, one write transaction for all active plans:**
1. **Open periods.** Insert every due date up to today + max(`remindDaysBefore`, window), and move `nextDueDate`. A plan with an unusable account (archived, ignored or deleted) opens nothing; its `nextDueDate` only moves to the first due date from today on, and `autoWriteFrom` becomes today, so a period opened before the account went away turns into a question. The plan goes on by itself when the account comes back, and the missed dates are not made up.
2. **Reopen** `PAID` periods whose row is gone or soft-deleted, on paused plans too, and clear `transactionId`:
   - The row was hidden by transfer pairing (`pairedIntoId` set): a normal open period again, reminders included.
   - Otherwise the user deleted it: also `isWriteBlocked = true`, and an empty `remindedAt` or `askedAt` becomes 0 ("never announce"). The app neither writes it again nor sends any reminder for it.
3. **Match** the `OPEN` periods of all active, usable plans.

**Phase 2, one write transaction per written row:** see "Automatic writing".

A plan whose dates or sums fail (`ArithmeticException`, `DateTimeException`) is skipped; the others go on.

### Match

- A candidate is live, linked to no period, not `ADJUSTMENT`, not in the period's `rejectedTransactionIds`, with the same type, the same `accountId` (and `toAccountId` for a transfer), the same amount, and a local date at most `window` days from the due date. The source does not matter: a row that a deleted plan wrote also counts.
- Pairs are taken nearest date first, then the earlier due date, then the older plan, then row `createdAt` and id, over all plans together.
- The pure matcher lives in `domain/recurring/service`. It is the "candidate against the ledger" part of N3 that import can reuse.

### Automatic writing

A row is written for an `OPEN` period when all of these hold: the plan is active, its accounts are usable and untracked, `autoCreate` is on, `isWriteBlocked` is false, and `autoWriteFrom ≤ dueDate ≤ today`.

- `autoWriteFrom` is set to today when the plan is created, resumed, or saved with another account or with `autoCreate` newly on. So such a change never writes a pile of old periods; they stay as questions.
- Each write runs in its own transaction: read the period and the plan again, run the match for it again, and write only when it is still open and has no match.
- When an account of the row (both, for a transfer) holds a live `ADJUSTMENT` later than the row's time, the app does not write: the corrected balance may already include the payment. The period gets `isWriteBlocked = true` and becomes a question.
- A refusal (`Outcome.Err`) or an overflow sets `isWriteBlocked = true` too, so the period becomes a question instead of failing at every pass. Other periods go on.
- Accepted with a `shortcut:` comment: every insert rebuilds the account (N8 is step 30), so a daily plan after a year away is slow once.

### What a written row holds

- It goes through `AddTransactionUseCase` (rules, timestamps and `LedgerWriter`), source `RECURRING`, both for an automatic write and for "Record payment". `MANUAL` would change the default account of the cash sheet.
- Amount, type, accounts, category and merchant from the plan; the plan's name as the note; fee 0.
- Time: `manualTimestamp(dueDate, clock)`, so noon for a past day. Never before the due date comes, so step 23b's cutoff is not involved.
- `isPairable` already refuses this source, so it is never auto-paired.

### Answers

The answer sheet of an `OPEN` period, in this order:

1. **Already in the ledger?** Up to three rows that may be this payment, each with "This is it", and "See more" for the rest. They are live rows of the same account and type within 31 days of the due date, unlinked, nearest amount first, any amount. A linked row is listed in one case only: it is linked to the next period of this plan and dated after this due date and before the next one (due Dec 1, paid Dec 5, matched to Dec 8). Choosing it moves the link, and the next period opens again.
2. **Record payment**: amount and date (at most today), filled from the plan. On a tracked account only from `dueDate + window + 1`, whatever happened to the period before: until then the notification may still come. While a notification log is `PENDING`, Record on a tracked account refuses with "still reading notifications".
3. **Skip this period**.

**Transfers the ledger holds as one half.** A bank row of a transfer can be a plain `EXPENSE` of the source or `INCOME` of the destination, which never matches a transfer plan. For a transfer plan the list in 1 also shows these rows.
- "This is it" is offered on an `EXPENSE` only when the destination is untracked and holds no `INCOME` of that amount within 34 days of the due date (31 plus 3, so a second half that comes just after midnight still counts), and has no live `ADJUSTMENT` later than the row: the corrected balance may already include the money. It says that the row becomes a transfer to the plan's other account, then changes it through `UpdateTransactionUseCase` and links it, in one transaction. The account and the day stay, so the row keeps its bank balance.
- For an expense or income plan, a live transfer of the plan's amount in the plan's direction (out of its account, or into it) is shown with the same note: auto-pairing may have turned the payment into a transfer. Record then asks first.
- An `EXPENSE` of the source is shown with a note, while the destination is tracked, only at the plan's amount: its daily spending is not this transfer. An `INCOME` of the destination is shown at any amount.
- Record compares with the amount the user typed, not only with the plan's: a card payment changes every month.
- In every other case the row is shown with a note: the money is already in the ledger, and the user edits the rows by hand. Converting one of two halves would count the money twice, and converting an `INCOME` would drop its bank balance reading.

**Every answer** reads the period again inside its write and does nothing, with a message, when it is no longer `OPEN`. Record also runs the match first: a match is linked and nothing is written. It asks for confirmation when:
- a row in list 1 has exactly the typed amount (asked again when another such row appears before the user confirms), or
- one of the accounts has a live `ADJUSTMENT` later than the recorded time (same reason as `adjustmentGate` in the failed inbox).

For a `PAID` period, **Not this one** unlinks the row: the period opens again, the row's id joins `rejectedTransactionIds`, `isWriteBlocked = true`, and the marks are set as for a deleted row. Matching stays on, so the real notification next day still finds it. It is not offered on a `RECURRING` row: the user deletes that row instead. A bank row that was turned into a transfer stays a transfer, and the message says so. For a `SKIPPED` period, **Reopen** sets the same block and mark.

### Known limits

- A notification that comes after the user recorded the payment by hand (4 days late or more) books a second row. The drift banner shows it when the bank sends a balance. Automatic replacement was left out because it deletes a money row on a guess. The same happens when the user records the payment by hand and later books its failed notification from the inbox.
- An automatic plan on an account without a bank link, while the bank's notifications go to a second account of the same bank, books the payment once in each. After the user merges the two, both rows stand in one account and the drift banner may not show it, because the merge takes its start from the bank balance. The user has to delete one.
- Two plans with the same account, type and amount: when one is deleted, a row it leaves behind can pay the next period of the other.
- Restoring a deleted row (step 26) can double a period answered since.
- Record looks for a row of the same amount only within 31 days of the due date. A payment made later than that and already in the ledger is not noticed.
- Moving the first date 4 days or more after a period that is already paid opens another one in the same month, and an automatic plan writes it. The save message shows the next date.
- A late unpaid period stays when the schedule changes, so the old and the new date can both ask for one bill. The user skips the old one.
- Changing the account after today's row was written leaves that row. When the new account's bank then sends the same payment, both rows stand.
- When a question and the next period's reminder fall due in the same run, that reminder is marked and not sent.

### Editing, pausing, deleting

- Amount, category, merchant, name and accounts: the new values apply to open periods and later ones. Rows already in the ledger do not change.
- Schedule (frequency, interval, first date): `OPEN` periods due today or later are removed, then Restart. Late and write-blocked periods stay.
- Pause: `OPEN` periods due after today are removed, except write-blocked ones; no new periods, matching, writing or reminders. Late periods stay and can still be answered. Resume is Restart with `autoWriteFrom` = today: dates that passed during the pause are not made up.
- Delete: hard-deletes the plan and its periods after a confirmation, and cancels its notification. Ledger rows stay.
- Pause and delete cancel the notification after the sync, which waits for a running one, so a reminder that was about to go out is cancelled too. A schedule edit cancels before the sync, because that sync may send a new one.

### Accounts and categories

- Deleting an account that a plan uses is refused with a new `AccountError.HasRecurringPlans` and a message.
- Merging moves plans to the target, like transactions. When a transfer plan links the two accounts, the merge is refused with a new `MergeRejection` and its own text. All three callers of `countTransfersBetween` (`MergeAccountsUseCase`, `AddAccountIdentifierUseCase`, `ObserveMergeSuggestionsUseCase`) take the plan check too.
- Deleting a category moves its plans to the chosen target, or clears `categoryId` when there is none (`CategoryRepository.deleteAndMove`). The delete sheet counts plans like budgets.

## Triggers

- After `SettleWorker` settles, so a period turns paid soon after the notification. A failure is left to the next run and never changes the worker's result.
- When the app comes on screen and when the day changes, from the existing `BalanceRefresher` loop, after the balances. Not every minute; a round that failed is tried again a minute later.
- When the Recurring screen opens, so a payment just typed in the cash sheet is seen.
- After a plan is saved or resumed, and after an answer.
- `RecurringWorker`, a daily periodic worker without constraints, first run at the next 09:00 local time. Enabled while an active plan exists, cancelled otherwise. WorkManager may run it late; a run that succeeded sets the next one to 09:00 again, so delays do not add up. On Vivo or Xiaomi without Autostart it may not run until the app opens (N-23). The form says that reminders can be late.

## Reminders (N7)

- New channel "Recurring" beside "Budget". A port `RecurringNotifier` in the domain, its adapter in `ui/common/notification`. The locale and permission helpers are shared with the budget adapter, not copied. The open-tab request of `MainActivity` and `AlertNavigation.kt` knows only Budget today and gets a destination.
- **Upcoming**, once per period: from `dueDate − remindDaysBefore` through the due date, while `OPEN`. Not for a plan that repeats every single day. An automatic plan offers 1, 3 or 7 days, not 0: the row is written on the day itself. Automatic writing sends no notice of its own.
- **Needs an answer**, once per period: on an untracked account from the due date, when the app will not write it; on a tracked account from `dueDate + window + 1`.
- "Needs an answer" is sent only by the pass of `RecurringWorker`, and only while no notification log is `PENDING`. With the app open the list already shows it, and after days with a dead listener the missed notifications are read before anything is asked.
- When both are due in one run, only the second is sent. The marks are written in the transaction and the notifications go out after the commit. Both sit in one non-cancellable block, so a stopped activity or worker does not lose them.
- One notification per plan, replaced by a newer one, and cancelled when its period is no longer `OPEN`.
- The text holds the plan name and the day, never an amount; private on the lock screen. A tap opens the Recurring screen above Settings.
- The permission is asked when the first plan is saved, once, with its own flag: someone who said no for budgets may want bills. When notifications or the channel are off, the screen shows a banner like Budget.

## Screens

```
‹ Định kỳ                              [+]
Cần xác nhận
  Tiền nhà        3.000.000đ
  Đến hạn 01/12 · Quá hạn 4 ngày     ›
Sắp tới
  Netflix           260.000đ
  25/12 · Chờ thông báo Techcombank  ›
  Internet          220.000đ
  01/01 · Tự ghi                     ›
Tạm dừng
  Gym               500.000đ         ›
```

- **List** (`ui/settings/recurring`). Three groups, empty ones hidden. "Needs an answer": one line per `OPEN` period that is due and will not be written by the app, from the due date (untracked) or `dueDate + window + 1` (tracked), paused plans included; the questions of a plan whose account cannot be used are hidden, because Record is refused there, and come back when it has a usable account. "Upcoming": one line per active plan with its next open or future due date; between the due date and the question a tracked plan shows "waiting for the notification", and a plan with an unusable account says so. "Paused": the other plans. Empty, loading and error states use the house components.
- Tapping a line of the first group opens the answer sheet. Tapping a plan opens **Edit** (`ui/settings/recurringedit`): the form, the last 12 periods with their status, and Pause and Delete. An open period there opens the same answer sheet; before its question is due, Record is hidden on a tracked account.
- The form: type, name, amount, account (and destination), category, repeat, first due date, reminder, automatic writing. On a tracked account the automatic switch is replaced by a line that says the app waits for the bank's notification.
- Status is always a word, never only a color. Amounts use `MoneyText`. Strings in `vi`, `en`, `zh-rCN`, `ja`.
- Dialogs and sheets sit in their own files under `component/`.

## Tests

- Schedule: the 31st through February and back, a leap year, yearly on Feb 29, interval 3, no drift over 24 periods; Restart with today, a paid early period and a daily plan.
- Matcher: edges of the window, daily and weekly plans, two plans with one row, a wrong amount, an adjustment, a rejected row, a row from a deleted plan.
- Sync (Room): running twice changes nothing; no writing on a tracked account; a manual row the day before stops the automatic one; catching up several periods with their real dates and a correct balance; a deleted row does not return; after an unlink the real row still matches; pairing that hides a matched row reopens the period with its reminders; an account linked to a bank later stops automatic writing; an unusable account and its return, with a period opened before; pause and resume on the due day; pause and resume with a write-blocked period; a refused write becomes a question; an adjustment after the due date blocks the write.
- Edits: turning `autoCreate` on, changing the account, pausing over a due date, and moving the date by a day after an early payment write no old or second row.
- Answers: a period paid meanwhile, a double tap, an exact-amount row, last month's row does not ask, moving a link from the next period, turning a bank expense into the transfer with its bank balance kept, no conversion when the other half is in the ledger, Record while a log is `PENDING`.
- Late notification after settle marks the period paid through `SettleWorker`.
- Reminders: once each, only the later one when both are due, none while a log is `PENDING`, cancelled when paid, no amount in the text.
- Merge, account delete, category delete, and the migration 17 → 18.

## Docs in the same branch

- `CLAUDE.md`, `docs/architecture.md`, `docs/roadmap.md` section 2: rows of `recurring_plans` and `recurring_periods` are plans, not records, and may be hard-deleted. The user agreed to this exception (2026-12-23).
- `docs/architecture.md`, "Callers outside `ui`": `RecurringWorker` and the new steps of `SettleWorker` and `BalanceRefresher`.
- Roadmap: step 24 done; T4 narrowed to import; N-50 and N-34 point to their own branches instead of step 24; a note on step 26 that purging a transaction clears `transactionId`, that a purged account must have no plan, and that a restore can double an answered period.

## Left to the builder

Class names, exact layout and wording within the design system, and how the pass loads candidates (a date range over the open periods is enough).
