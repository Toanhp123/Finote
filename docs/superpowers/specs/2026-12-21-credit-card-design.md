# Credit card (roadmap step 23): design

Date: 2026-12-21. Status: review rounds 1 and 2 applied; approved by the user.
Branch: `feature/credit-card` from `dev`, cut **after** `feature/refund` is squashed into `dev` (this branch needs DB version 16 and the refund branch's parser rule changes). Source: `docs/roadmap.md` section 5, step 23 (uses N5, step 5). Spec 3.1 (`creditLimit`, `statementDay`, `dueDay`), spec 4 "Nghiệp vụ Thẻ tín dụng (Credit Card)" (Should-Have).

## Why

The user has one Techcombank account and one Techcombank credit card. Today the card's money is wrong:

- No system rule matches a real TCB card notification (see Real samples). A card spend lands in the failed inbox. If the user books it from there, it goes onto whatever account they pick, usually the TCB bank account.
- A card that does exist (made by the resolver or by a merge) starts its debt at 0. Debt carried from before the app was installed is never counted, so net worth is too high by that amount.
- A card never anchors and never drifts (`findBalanceAnchor`, `provisionalStart` and `BalanceDriftDetector` all skip `CREDIT_CARD`). A missed notification leaves the debt wrong for good, with no warning.
- Paying the card from the bank account books a bank **expense** and a card **income**. Both are wrong. The spends were already counted when the card was swiped, so the month shows the money spent twice, and "income" grows by the payment.
- The user cannot see the limit, how much of it is used, or when the statement closes and payment is due.

Success: the card shows the same debt as the bank app. A payment moves money from the account to the card without touching spending or income. The user sees the next statement date and due date.

## What other apps do (research 2026-12-21)

- **Actual Budget, Copilot Money:** a card is an account whose balance goes negative. A payment is an internal transfer, kept out of the budget and the reports. Finote already models a card this way (signed balance, one formula).
- **YNAB:** adds a "Credit Card Payment" category that money moves into at swipe time. That fits envelope budgeting, but Finote budgets are spend limits. Not taken.
- **Masareef** (reads bank SMS, the closest to Finote): the user enters the limit. The bank's "available limit" in each message becomes what the card owes (limit − available).
- **Money Plus** (Android, NotificationListenerService, SQLCipher, like Finote): warns that limit − available can differ from the real debt because of holds and pre-authorizations. It detects the gap and tells the user instead of correcting it. It also shows utilization and alerts above 70 %.

Taken: the card is a negative account; payments are transfers; debt anchors on limit − available; a gap goes through the drift banner that the user confirms (decision D16), never an automatic correction.

## Real samples

**Pushed notification** (user, 2026-11-23; masked in `docs/superpowers/specs/2026-11-23-failed-inbox-design.md:15-21`; already used by `InboxPrefillTest`, `MoneySignalsTest` and `FailedInboxTest`). This is the shape the listener receives:

```
title:   - KRW 11,111/VND 1,111,111
content: 1% Foreign Transaction Fee (Conditions Apply)
         Credit card: 1 .... .... 1111
         Converted amount: VND 1,111,111
         Available limit: VND 111,111
         Payment at (JOO)SAMPLESIKDANG on 11/11/1111 at 11:11:11
```

**Bank-app history** (user, 2026-12-21; copied from the history screen, not a push; card digits faked):

```
Card number: 4 .... .... 1234
0% Foreign Transaction Fee (Conditions Apply)
Amount: - KRW 60,000
Converted amount: VND 1,200,000
Available limit: VND 3,000,000
Payment at SAMPLE MERCHANT SEOUL
```

```
Card number: 4 .... .... 1234
Amount: + VND 500,000
Available limit: VND 900,000
Paying off credit card balance on 11/11/1111
```

What they show:

- **Sign and amount come from the push title:** `± KRW x/VND y` for a foreign spend, `± VND y` for a VND one (inferred). The push has no `Amount:` line.
- The mask label is `Credit card:` in the push and `Card number:` in the history.
- `Available limit` is always present. There is no balance.
- The push merchant line ends in ` on dd/mm/yyyy at hh:mm:ss`. The merchant group stops before it. The time is not read (N-20 still holds).
- The payment's push shape is unknown. Its history line reads "Paying off credit card balance". The account side is an ordinary TCB account alert, which `tcb.alert` already parses.
- The statement-ready notification (`real_2fcf8bd4`) is ignored today and stays ignored.

## What exists today

- `accounts` has no `creditLimit`, `statementDay` or `dueDay` (DB version 16 after the refund branch).
- `AccountType.CREDIT_CARD` exists. Only the resolver creates a card, from a rule with `accountType = "CREDIT_CARD"` (`tcb.card`, `mb.card`). The create screen never offers the type (`AccountLabels.kt:16`), and a card shows as "Ngân hàng".
- `ParsedFields.postBalance` comes from the `balance` group. It is stored on the log as `notification_logs.parsedPostBalance` and settlement books from the log.
- Failed-inbox booking writes `postBalance = null` with source `MANUAL` (`FailedInboxRepositoryImpl.kt:160`). This does not change.
- `RuleFeedCodec` has no allowlist of group names. A rule with `available` loads as is.
- Reconcile accepts a signed balance, but the keypad cannot start an expression with a minus (`AmountExpression.kt:83-91`). The only way to type a negative balance is `0−X`.
- The repost check in `SettlementPlanner` tells a repost from a second real payment by `parsed.postBalance` (`:108`, `:160`, `:171`, `:202`).

## Goals

1. **Columns.** Migration 16 → 17 with a migration test:
   - `accounts.creditLimit: Long?`, `accounts.statementDay: Int?`, `accounts.dueDay: Int?`.
   - `notification_logs.parsedAvailableCredit: Long?`.
   - The migration also clears `postBalance` on credit card rows, because older versions stored a figure that is not a debt reading.

   Domain rules: only a `CREDIT_CARD` may carry the three account fields; `creditLimit > 0`; both days in 1..31. Each rule gets its own `AccountError` and a UI string in all 4 locales. `AccountRepository.update` writes the new fields, and so does `SaveAccountUseCase`.

2. **`available` group.** A rule may declare `(?<available>…)`. `ParsedFields` gains `availableCredit: Long?`. It goes onto the log (mapper both ways) on capture and on reparse. The inbox booking path is unchanged. Add one `RuleFeedCodec` test for a rule with `available`.

3. **Card reading becomes a bank balance.** This happens in `book()`, while the `Transaction` is built and before `findPair`, using the account row read in the same write. Two conditions must hold: the target is a `CREDIT_CARD` with a `creditLimit`, and the log's `availableCredit` is greater than 0. Then the row gets `postBalance = availableCredit − creditLimit` (`Math.subtractExact`). Otherwise `postBalance` stays null. A card row never takes a parsed `balance` group: a user or OTA card rule with one would anchor the card on a figure the limit shift cannot fix.
   - `availableCredit` is not stored on the transaction.
   - A reading of 0 is not a reading: the card may be over its limit.
   - Because the value is set before pairing, a paired transfer carries it as `toPostBalance`.

4. **Cards anchor and drift.** Remove the `CREDIT_CARD` skips in `findBalanceAnchor`, `provisionalStart` and the drift detector. From then on a card behaves like a bank account. A young card takes its start from its readings. An old card shows the drift banner when the ledger and the newest reading disagree. The app never books the gap by itself (D16).

5. **Debt is typed as a positive number.** For a `CREDIT_CARD`, every field where the user types a card balance asks for the debt as a positive number and negates it before saving:
   - the reconcile sheet ("Dư nợ thực tế"),
   - the start field of a provisional card,
   - the create screen ("Dư nợ hiện tại").

   In debt mode, whatever value comes out is negated, zero and negative results included. An overpaid card is typed as `0−X` in the reconcile sheet and becomes a positive balance, with no income row. The two form fields take digits only: there the minus goes in front of a typed number. A test for each field.

6. **TCB card rules.**
   - A new rule id `tcb.card_alert` matches the **pushed** shape only. The history shape lives only on the bank app's screen; the listener never receives it, so it is not a fixture.
     - Sign and amount come from the title, with one `amount` group behind an optional foreign prefix: `(?<sign>[+-]) (?:[A-Z]{3} [\d,.]+/)?VND (?<amount>…)`. A group name may appear only once; a rule that repeats one fails to compile and is skipped.
     - The mask comes from `(?:Credit card|Card number): \d …(?<mask>\d{4})`.
     - `Converted amount` is skipped. `available` comes from `Available limit`.
     - The merchant comes from `Payment at (?<merchant>…?)(?: on \d{2}/\d{2}/\d{4} at …)?$`.
   - The rule must pass the push fixture, an inferred VND push (`- VND 50,000` title), and an inferred payment push (`+ VND …` title, no `Payment at` line).
   - The old Vietnamese `tcb.card` rule stays, with its `refund` group (the only refund wording known), and gains the `available` group on `Hạn mức khả dụng`, which the corpus already labels.
   - English card refunds book as `INCOME` until a real sample exists.
   - The TCB bank version goes to 4 (it is 3 on the refund branch). `mb.card` gains the `available` group on "Han muc con lai", so the MB version goes up by one. Re-sign the feed, and update the corpus and `CommittedRuleFeedTest`.
   - A push that still misses lands in the failed inbox, never as a wrong amount.

7. **Card payment is a transfer.** `findTransferPartner` allows one card case: a card `INCOME` row with a non-card `EXPENSE` row (same amount, 30-minute window, all other rules as today). `ok()` checks the row's role, not only its account, so both arrival orders pair: the card side first, or the bank side first.
   - The pair becomes a `TRANSFER` from the account to the card.
   - A card `EXPENSE` never pairs, and two cards never pair. `REFUND` rows stay out (`isPairable`).
   - Accepted risk: a card `INCOME` that is not a payment (cashback, merchant reversal) and a bank `EXPENSE` of the same amount within 30 minutes pair wrongly. Balances stay right; the user unpairs.
   - A payment that posts more than 30 minutes after the bank side stays `EXPENSE` + `INCOME`. There is no manual "pair these two". This goes to the debt ledger.
   - The sheet's Transfer tab must offer a card as target. Check, and fix if it does not.

8. **Repost check reads the card reading.** `SettlementPlanner` uses `availableCredit ?: postBalance` wherever it uses `postBalance` to tell a repost from a second payment, the settled roots' balance sets (`:160`) included. The available limit changes with every spend, so it tells two equal card spends apart.

9. **Card setup.**
   - The create screen offers the type "Thẻ tín dụng". A card needs a bank app, as a masked number does. With it, the first card notification of that app attaches its mask to the only card of the app that holds no identifier yet (`AccountResolver.kt:47`), so it does not create a second card. Test both.
   - Edit screen: limit, statement day, due day. The type label is "Thẻ tín dụng" everywhere (`AccountLabels`).
   - **Limit edit shifts the readings.** When the limit changes by Δ = new − old, all in one `@Transaction`:
     - Δ comes from the account row read inside that write, not from the screen's copy.
     - Every row of the card with a reading shifts, **deleted rows included** (an unpair or a trash restore brings them back): its own rows get `postBalance −= Δ`, transfers into the card get `toPostBalance −= Δ`. The rows are read, shifted in Kotlin with `Math.subtractExact`, and written back. Never an SQL `SET x = x - :d` (SQLite turns an overflow into a REAL).
     - A provisional card then runs the same start step as `LedgerWriter.coldStart` (`provisionalStart` and `isStartLocked`), so its start follows the fixed readings. Then the account is rebuilt.
     - Result: a typo on a provisional card is repaired exactly, where a wrong limit would otherwise chain cleanly and never raise a banner. On an initialized card the fix shows the drift banner, and a reconcile settles it (D16).
     - After a real bank limit raise, readings from before the raise are off by Δ. The newest reading, which sets the anchor, is right. A card does not drift while its newest reading matches the ledger. An edit made before the first reading after the raise can show the banner until that reading arrives; on a provisional card the start moves too, so the debt is off by Δ until a reconcile.
   - Setting a limit for the first time (old = null) shifts nothing: past rows have no reading.
   - **A limit, once set, can be changed but not cleared.** Clearing and setting again would leave readings computed with the old limit unshifted. New `AccountError` for it.

10. **Card summary** (edit screen). The math is domain code, pure, and tested:
    - debt = max(0, −balance);
    - available = limit − debt (may go below 0);
    - used = debt × 100 / limit, rounded half up, may go above 100 %;
    - next statement date and next due date.

    A line with no value is hidden. The accounts settings list row gets a subtitle with the next due date when `dueDay` is set (not on an archived card). The group total of a bank app in that list leaves `CREDIT_CARD` accounts out (decided with the user); a group that holds only cards shows no total (plan review P19).

11. **Next dates.** The next date on or after today whose day is `statementDay` (or `dueDay`), clamped to the month's last day. "Today" comes from the injected `Clock` in the device zone. Tests: the 31st in February, today being that day, December to January.

12. **Merge keeps the card fields.** In `AccountMergeRepositoryImpl.withMergedStart`, the target keeps its own non-null `creditLimit`, `statementDay` and `dueDay`, and takes the source's where its own are null. A test with two cards, for example a reissued card with new last 4 digits. Readings stay as they are on a merge, also when the two limits differ: each was computed with its own card's limit, so it is already a debt. If the source's limit was wrong, correct it before the merge.


13. **Docs and KDoc.** Update every place that says cards never anchor or never pair:
    - roadmap L102;
    - transfer-pairing spec L56 and L119;
    - `BalanceAnchor.kt:27`, `ProvisionalStart.kt:10,21`, `BalanceDriftDetector.kt:26`, `LedgerWriter.kt:69`, `AccountLabels.kt:16`.

14. **Re-parse after a system rule bump.** When the set of system rule versions differs from the one stored last time (a stamp in preferences), the settle worker runs `ReparseFailedLogs` for the system rule packages once before it settles, then stores the stamp. The seeder itself cannot call a use case (it is a Room callback). Today only the OTA path and ad-keyword delete re-parse (`UpdateParserRulesUseCase:52`, `DeleteAdKeywordUseCase:23`), and auto-update is off by default, so old FAILED card logs would sit in the inbox after the app update.

## What happens to existing data

- **Card spends the user booked by hand from the inbox onto the bank account** stay where they are. The app does not move them. The user can delete them or change their account.
- **Old FAILED card logs** are re-parsed once after the rule upgrade (Goal 14), and booked onto the card (a new one, made by the resolver, unless the user already created a card for the TCB app). The card has no limit yet at that moment, so their readings are null; the next notification after the user sets the limit anchors.
- **Cards already on a device** (from the synthetic rules) have null readings: migration 16→17 clears `postBalance` on credit card rows, because older versions stored a figure that is not a debt reading. Nothing changes until a reading arrives.

## Non-goals

- Due-date reminder notifications and the 70 % utilization alert (both would use N7; later).
- Statement balance, minimum payment, interest, past statement cycles, and statement import as an anchor (step 25).
- Foreign currency amounts (Could-Have: `originalAmount`, `exchangeRate`).
- Reading the statement-ready notification, or the time in the merchant line.
- A manual "pair these two rows" action.

## Constraints

- Money is `Long` VND. Every sum and difference uses `Math.addExact` / `Math.subtractExact`. An overflow while saving an account returns `AccountError.AmountOverflow`.
- Balance changes run inside one `@Transaction`.
- No card digits, limit, available amount or balance in Logcat or in `toString`. Fixtures use fake digits; the user's real digits never enter the repo.
- A remote OTA rule never overwrites an `isUserCustom = true` rule.

## Approaches

- **A (chosen by the user): anchor on limit − available.** The user enters the limit once. Each reading becomes a bank balance, and gaps go through the drift banner. Debt is right from the first reading and stays right. A missed notification shows up as drift.
- **B: debt entered by hand.** The user types the current debt, and the app adds and subtracts rows, ignoring available. Simpler, but one missed notification leaves the debt wrong for good, as today.
- **C: show available only.** Display the bank's figure without touching the balance. Net worth stays wrong. Dropped.

## Decided with the user

- Approach A. Gaps go through the drift banner and are never booked by the app (2026-12-21).
- **Accounts list group total leaves cards out**, as the bank app does: a card shows its own debt, and the group total of its bank app sums only the non-card accounts. Net worth still subtracts card debt (assets − debts). The limit is never an asset anywhere (2026-12-21).
- Spec approved (2026-12-21).

## Calls made in this document (not asked)

- **Compute `postBalance` at booking; keep only the log's raw value.** This reuses every anchor, chain, drift and pairing path as is. A limit edit shifts the stored readings (Goal 9), so a typo is repaired.
- **A reading of 0 is no reading.**
- **No limit, no anchor.** A card without a limit behaves as today. The user may reconcile by hand.
- **Manual card creation is in scope, with a bank app required.**
- **The old `tcb.card` rule stays**, for its refund wording.
- **A set limit cannot be cleared** (review F17), so no reading is ever left computed with a limit the app no longer knows.
- **The settle worker re-parses FAILED logs after a rule upgrade** (review F21), so the user does not have to tap "update rules".
- **Reconcile in debt mode negates any value** (review F19), so an overpaid card needs no fake income row.

## Open questions for the user

- **More samples (not blocking).** A VND card spend push and a card payment push, through "Copy mẫu" in the failed inbox. The rule is written to cover them, and a miss goes to the inbox.

## Left to the builder

- The exact regex, as long as it passes the fixtures in Goal 6.
- Where the summary sits on the edit screen, following `docs/design-system.md`.

## Tests

- Migration 16 → 17; account rules for the three fields; `AccountRepository.update` and save write them.
- Parser: the push fixture, a VND push, a payment push, a foreign push without the `/VND` part (no match), and the old `tcb.card` refund sample still `REFUND`. Codec loads a rule with `available`.
- Seeder: a system rule version bump re-parses FAILED logs once; no bump, no re-parse.
- Log mapper round trip of `availableCredit`; capture and reparse write it.
- Booking: `postBalance = available − limit`; no limit → null; available 0 → null; a paired payment carries the reading as `toPostBalance`.
- Anchor and drift on a card: a young card takes its start; an old card with a mismatch drifts; reconcile with a positive debt clears it.
- Limit edit: Δ shifts `postBalance` and `toPostBalance`, deleted rows included; first limit shifts nothing; clearing a set limit is refused; a typo on a provisional card is repaired, start included; limit edit then unpair gives no drift; overflow → `AccountError.AmountOverflow`.
- Pairing: card `INCOME` + bank `EXPENSE` → `TRANSFER` into the card, in both arrival orders; card `EXPENSE` + bank `INCOME` → no pair; card + card → no pair.
- Repost: two equal card spends with different available limits within 10 minutes both book.
- Resolver: a hand-made card with a bank app takes the first notification's mask.
- Merge of two cards keeps the fields as Goal 12 says.
- Summary math and next dates, as Goals 10 and 11 say.
- Tests that flip from "card skipped" to "card anchors" or "card pairs": `BalanceAnchorTest`, `ProvisionalStartTest`, `BalanceDriftKeyTest`, the transfer-pairing tests, `NotificationSettlementRepositoryImplTest`, `LedgerWriterColdStartTest`, the merge tests.
- Screens: create a card; edit limit and days; reconcile a card; summary lines hidden when empty. Screenshots of the card edit screen, the reconcile sheet for a card, and the list row.

## Roadmap after this branch

- Section 6, new debt lines: due reminders and the utilization alert (N7); a manual "pair these two rows" for a late card payment; English card refund wording once a sample exists.
- Section 1: DB version 17.
- Section 5: step 23 ✅.
