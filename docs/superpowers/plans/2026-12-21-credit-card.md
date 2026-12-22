# Credit Card Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the credit card's debt match the bank: the card anchors on (limit − available limit) from each notification, card payments pair into transfers, and the user can set the limit, statement day and due day and see the card's summary.

**Architecture:** Three account columns and one log column (migration 16 → 17). A new `available` parser group travels on the log. `book()` turns it into the row's `postBalance` for a card with a limit, so every existing anchor, chain, drift, pairing and merge path works for cards once their `CREDIT_CARD` skips go. A limit change shifts the stored readings in one write. Pure math (reading, summary, next dates) lives in `domain/account/service/CreditCard.kt`.

**Tech Stack:** Kotlin, Compose + Material 3, Room 3 + SQLCipher, Hilt, WorkManager, JUnit4 + Robolectric + Turbine, Konsist.

**Spec:** `docs/superpowers/specs/2026-12-21-credit-card-design.md` (read it first; goal numbers below refer to it).

## Global Constraints

- Money is `Long` VND; every sum and difference uses `Math.addExact` / `Math.subtractExact`. `StorageCalls` maps only `SQLException`: a use case that can overflow catches `ArithmeticException` itself and returns a domain error (as `ReconcileBalanceUseCase` returns `TransactionError.AmountOverflow`).
- Every balance change runs in one write transaction (`tx.write` / `storageWrite`); inserts go through `LedgerWriter`.
- Soft delete only. No card digits, limit, available amount, balance or debt in Logcat or `toString` (override `toString` on every new class that holds one).
- Fixtures use fake digits. The user's real card digits never enter the repo.
- A remote OTA rule never overwrites an `isUserCustom = true` rule.
- Every new string in `values/`, `values-en/`, `values-zh-rCN/`, `values-ja/` (D9). The ViewModel never builds user text.
- Layers, names and limits: `docs/architecture.md`, enforced by Konsist in `app/src/test/java/io/github/toanhp123/finote/architecture/`.
- UI tokens and components: `docs/design-system.md`. UI tasks invoke `ui-ux-pro-max:ui-ux-pro-max` and `compose-state-and-effects`.
- Gradle through the `gradle-run` skill: `'.\gradlew.bat'` from Bash, `.\gradlew.bat` from PowerShell.
- Commit scopes: `parser`, `dedup`, `pairing`, `balance`, `db`, `notif`, `ui`, `ota`, `build`, or none (`docs: …`). The pre-commit hook runs spotless and detekt.
- `coder` never commits; the controller commits each task after it passes. Per-task `reviewer` only on tasks marked "risky: review".
- No screenshot rendering per task: the branch end does it.
- Skills per task (CLAUDE.md table): Room or Robolectric tests → `using-robolectric-correctly` (Tasks 1, 2, 8, 9); suspend or ViewModel tests → `testing-coroutines-with-runtest` (Tasks 3, 7, 8, 11, 12); coroutines in production code → `kotlin-concurrency-and-flow` (Task 7); `Flow` assertions → `testing-flows-with-turbine` (Tasks 11, 12). Every coding task → `ponytail:ponytail`.
- Sample numbers in tests and fixtures are fake (the user's real amounts and limits never enter the repo).
- DB version goes 16 → 17. `RuleFeedCodec` is **not** changed.

## Review Focus

1. **A limit edit followed by an unpair or a trash restore gives no false drift.** Test in Task 8: `limit edit then unpair leaves no drift`.
2. **Two equal card spends a minute apart both book.** Tests in Task 3: `two equal card spends with different available both book`; `two equal card spends across two runs both book`.
3. **The user types the debt as they read it in the bank app, and the card ends negative.** Tests in Task 12: `card reconcile of 1200000 books the card to minus 1200000`; `card reconcile shows a difference of 0 when the debt matches`; Task 11: `card create with debt 500000 stores minus 500000`; `provisional card start of debt 500000 saves minus 500000`.
4. **The bank side of a card payment arriving first still pairs.** Test in Task 5: `bank expense first then card income pairs`.
5. **A hand-made card is reused by the first notification instead of a second card.** Test in Task 11: `first card notification attaches to the hand-made card`.

---

### Task 0: Branch

- [x] **Step 1:** Confirm `feature/refund` is squashed into `dev` (`git log --oneline -3 dev` shows the refund squash). If not, stop and tell the user.
- [x] **Step 2:** In the worktree `D:\dev\Finote-credit-card` (branch `feature/credit-card`, no commits of its own): `git merge --ff-only dev` (`git_guard` blocks any command with `rebase dev`). Check `DATABASE_VERSION = 16`. Done 2026-12-22.
- [x] **Step 3:** `git add -- docs/superpowers/specs/2026-12-21-credit-card-design.md docs/superpowers/plans/2026-12-21-credit-card.md` and commit `docs: add credit card design and plan`.

---

### Task 1: Columns, migration 16 → 17, account rules (risky: review)

**Files:**
- Create: `data/database/migration/Migration16To17.kt`, schema `17.json` (generated)
- Modify: `AccountEntity.kt`, `domain/account/model/Account.kt`, `AccountMapper.kt`, `NotificationLogEntity.kt`, `FinoteDatabase.kt` (`DATABASE_VERSION = 17`), `data/database/migration/MigrationPolicy.kt` (`FINOTE_MIGRATIONS`), `domain/account/error/AccountError.kt`, `domain/account/service/AccountRules.kt`, `ui/settings/accountedit/logic/AccountEditMessages.kt` (exhaustive `when`), `res/values*/strings.xml`
- Test: `MigrationPolicyTest` (same pattern as `v15 rows get a null refund link`), `AccountRulesTest`, `AccountMapperTest`

**Interfaces:**
- Produces: `Account.creditLimit: Long? = null`, `Account.statementDay: Int? = null`, `Account.dueDay: Int? = null` (last params); same on `AccountEntity`. `NotificationLogEntity.parsedAvailableCredit: Long? = null`.
- Produces: `AccountError.CardFieldOnNonCard`, `AccountError.InvalidCreditLimit` (≤ 0), `AccountError.InvalidCardDay` (outside 1..31), `AccountError.CreditLimitCleared`, `AccountError.AmountOverflow` (used by Task 8).
- Produces: `AccountRules.checkNew(account)` also returns `NoBankApp` for a `CREDIT_CARD` without `bankPackageName`; `checkNew` and `checkUpdate(account)` also run `checkCardFields(account)`; new `AccountRules.checkCardUpdate(old: Account, new: Account): AccountError?` = `checkCardFields(new)` or `CreditLimitCleared` when `old.creditLimit != null && new.creditLimit == null`.
- Migration SQL: `ALTER TABLE accounts ADD COLUMN creditLimit INTEGER`, `… statementDay INTEGER`, `… dueDay INTEGER`, `ALTER TABLE notification_logs ADD COLUMN parsedAvailableCredit INTEGER`. Old rows keep `NULL`.

- [ ] **Step 1: Write failing tests:** `migration 16 to 17 adds card and log columns as null`; `card fields on a bank account is CardFieldOnNonCard`; `credit limit 0 is InvalidCreditLimit`; `statement day 32 is InvalidCardDay`; `due day 0 is InvalidCardDay`; `card with limit and days 1 and 31 is allowed`; `new card without bank app is NoBankApp`; `clearing a set limit is CreditLimitCleared`; `mapper round trips the three card fields`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** columns, migration, rules, errors and their strings (4 locales). `toString` of `Account` stays id and type only.
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS. Check the generated `17.json` matches the migration SQL.
- [ ] **Step 5: Commit** `feat(db): add credit card columns`.

---

### Task 2: `available` parser group on the log

**Files:**
- Modify: `domain/notification/model/ParsedFields.kt`, `domain/notification/service/NotificationParser.kt`, `data/notification/mapper/NotificationLogMapper.kt`, `NotificationCaptureRepositoryImpl.kt` (capture write and reparse write), `NotificationLogDao.kt` (`updateFailedOutcome` gains `parsedAvailableCredit`)
- Test: `NotificationParserTest`, `NotificationLogMapperTest` (create if missing), `RuleFeedCodecTest`, `NotificationCaptureRepositoryImplTest`

**Interfaces:**
- Produces: `ParsedFields.availableCredit: Long? = null` (last param), parsed in `applyRule` as `group("available")?.let(::parseMoney)`. `ParsedFields.toString` does not print it.
- The inbox booking path (`FailedInboxRepositoryImpl`) is not changed.

- [ ] **Step 1: Write failing tests:** `available group fills availableCredit`; `rule without available leaves it null`; `log mapper round trips availableCredit`; `capture stores availableCredit on the log`; `reparse stores availableCredit on the log`; `codec loads a rule with an available group`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** Run the tests above, then `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(parser): read the available credit group`.

---

### Task 3: Card reading at booking and in the repost check (risky: review)

**Files:**
- Create: `domain/account/service/CreditCard.kt`
- Modify: `data/notification/repository/NotificationSettlementRepositoryImpl.kt` (`book()`, line ~113), `domain/notification/service/SettlementPlanner.kt` (`:108`, `:160`, `:171`, `:202`)
- Test: `domain/account/service/CreditCardTest.kt`, `NotificationSettlementRepositoryImplTest`, `SettlementPlannerTest`

**Interfaces:**
- Produces: `fun cardReading(creditLimit: Long?, availableCredit: Long?): Long?` = `availableCredit − creditLimit` (`Math.subtractExact`) when `creditLimit != null` and `availableCredit != null && availableCredit > 0`; else null. Both are positive, so it cannot overflow.
- `book()`: `postBalance = if (account.type == AccountType.CREDIT_CARD) cardReading(account.creditLimit, parsed.availableCredit) else parsed.postBalance`, using the `AccountEntity` that `accountFor` returned inside the same write, before `findPair`.
- Planner: a private `NotificationLog.balanceSignal(): Long? = parsed?.availableCredit ?: parsed?.postBalance`, used in place of `parsed?.postBalance` at the four places (the settled roots' sets in `KeyClusters.init` at `:160` included).

- [ ] **Step 1: Write failing tests:** `card reading is available minus limit`; `card reading is null without a limit`; `card reading is null for available 0`; settlement: `card spend with limit books postBalance available minus limit`; `card spend without limit books null postBalance`; `card rule with a balance group still books only the reading`; `bank spend keeps its parsed balance`; planner: `two equal card spends with different available both book`; `two equal card spends across two runs both book` (spend 1 in `settled`); `card repost with same available is a repost`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(balance): book a card reading from the available limit`.

---

### Task 4: Cards anchor, start and drift (risky: review)

**Files:**
- Modify: `domain/account/service/BalanceAnchor.kt` (`:34` skip, KDoc `:27`), `ProvisionalStart.kt` (`:20-22` skip, KDoc `:10`), `BalanceDriftDetector.kt` (`:32` skip, KDoc `:26`), `data/transaction/repository/LedgerWriter.kt` (KDoc `:69`)
- Test: `BalanceAnchorTest`, `ProvisionalStartTest`, `BalanceDriftKeyTest`, `LedgerWriterColdStartTest`, `NotificationSettlementRepositoryImplTest`, `AccountMergeTest` (`merge keeps a credit card start`, `:386`, flips here)

**Interfaces:**
- Removes every `AccountType.CREDIT_CARD` early return in the three files. No new API.

- [ ] **Step 1: Flip and add tests:** each existing "credit card is skipped / never drifts / keeps its start" test becomes its card-anchors counterpart: `card anchors on its newest reading`; `young card takes its start from readings`; `old card with a mismatched reading drifts`; `card without readings has no anchor`; settlement end to end: `first card spend with limit sets the card start so the balance equals the reading`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** (delete the skips, rewrite the KDoc lines).
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(balance): let credit cards anchor and drift`.

---

### Task 5: Card payment pairs into a transfer (risky: review)

**Files:**
- Modify: `domain/transaction/service/TransferPairing.kt` (`findTransferPartner`, KDoc `:24-28`), `docs/superpowers/specs/2026-11-17-transfer-pairing-design.md` (L56, L119), `docs/roadmap.md` (L102)
- Test: the transfer-pairing tests (`TransferPairingTest`), `NotificationSettlementRepositoryImplTest`, `TransferPairRepositoryImplTest`

**Interfaces:**
- Replace `ok(id)` with a role check: a row may pair when its account is usable and either not a card, or a card and the row is `INCOME`.

```kotlin
fun allowed(row: Transaction): Boolean {
    val account = usableAccounts[row.accountId] ?: return false
    return account.type != AccountType.CREDIT_CARD || row.type == TransactionType.INCOME
}
// pair only when allowed(row) && allowed(it); a card row is always the INCOME side, so two cards never pair
```

- [ ] **Step 1: Write failing tests:** `card income and bank expense pair into a transfer to the card`; `bank expense first then card income pairs`; `card expense and bank income do not pair`; `two cards do not pair`; `card refund does not pair`; settlement: `card payment push after the bank alert books one transfer with toPostBalance as the card reading`; `unpair of a card payment restores both rows`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement**, update the KDoc and the two docs.
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(pairing): pair a card payment into a transfer`.

---

### Task 6: TCB card alert rule, MB available group, re-signed feed (risky: review)

**Files:**
- Modify: `data/notification/seed/SystemParserRule.kt` (new `tcb.rule("card_alert", …, accountType = "CREDIT_CARD")` next to the kept `card`; `mb.card` gains `(?<available>$MONEY)` on `Han muc con lai`; the kept `tcb.card` gains `(?<available>$MONEY)` on `Hạn mức khả dụng`; TCB version 3 → 4, MB version +1), `rules/v1/feed.json` (regenerated), `app/src/test/resources/fixtures/notification_corpus.json`
- Test: `SystemParserRulesTest`, `NotificationParserCorpusTest` (`mismatches` at `:72-90` also scores `availableCredit`), `CommittedRuleFeedTest`, `NotificationSettlementRepositoryImplTest`

**Interfaces:**
- The rule reads title + content as the other TCB rules do (`tcb.alert` shows how title and content are joined). Pattern pieces (one group name each, never repeated):
  - title: `\A(?<sign>[+-]) (?:[A-Z]{3} $MONEY/)?VND (?<amount>$MONEY)`
  - mask: `(?:Credit card|Card number): \d[ .]*(?<mask>\d{4})`
  - available: `Available limit: VND (?<available>$MONEY)`
  - merchant (optional line): `Payment at (?<merchant>.+?)(?: on \d{2}/\d{2}/\d{4} at [\d:]+)?$`
  - lines between them are skipped (`Converted amount`, the fee line).
- Fixtures (fake digits and fake amounts): the masked push from `2026-11-23-failed-inbox-design.md:15-21` as a real sample (id prefix `real_`, so the strict real-sample test at `NotificationParserCorpusTest.kt:118` covers it); synthetic: a VND push (title `- VND 50,000`, id `tcb-card-alert-vnd`), a payment push (title `+ VND 500,000`, no `Payment at` line, id `tcb-card-alert-payoff`).

- [ ] **Step 1: Write failing tests:** `tcb card alert foreign push parses sign amount mask available merchant`; `tcb card alert vnd push parses`; `tcb card alert payoff push parses as income without merchant`; `tcb card alert without the VND part does not match`; `old tcb card refund sample still books REFUND`; `old tcb card fills available`; `mb card fills available`; corpus: the three fixtures; settlement: `tcb card alert on a card with a limit books the reading`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** the rule, the MB group and the versions. Update the existing `InboxPrefillTest` / `MoneySignalsTest` / `FailedInboxTest` only if the push now parses where they expect a failure (move their sample to a still-unmatched shape, keep their intent).
- [ ] **Step 4: Re-sign the feed.** Check `~/.finote/finote-rules.pem` exists; if not, stop and ask the user. Run `testDebugUnitTest --tests "*RuleFeedSigningTool*" -PsignRuleFeed=true` through `gradle-run`; then `CommittedRuleFeedTest` must pass.
- [ ] **Step 5:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 6: Commit** `feat(parser): read the techcombank card alert`.

---

### Task 7: Re-parse failed logs after a system rule upgrade (risky: review)

**Files:**
- Create: `domain/notification/repository/RuleUpgradeRepository.kt`, `data/notification/repository/RuleUpgradeRepositoryImpl.kt` (SharedPreferences, same pattern as `RuleUpdateSettingsRepositoryImpl`), `domain/notification/usecase/ReparseAfterRuleUpgradeUseCase.kt`
- Modify: `work/SettleWorker.kt`, `di/NotificationRepositoryModule.kt` (bind the repository; if the binding lives in `di/RuleUpdateModule.kt` for the sibling `RuleUpdateSettingsRepository`, put it there)
- Test: `ReparseAfterRuleUpgradeUseCaseTest`, `RuleUpgradeRepositoryImplTest`, `SettleWorkerTest`

**Interfaces:**
- `interface RuleUpgradeRepository { suspend fun getPendingPackages(): Set<String>; suspend fun markSeen() }`. The impl builds a stamp from `SystemParserRules` (`id:version` sorted, joined); `getPendingPackages()` returns the packages of `SystemParserRules` when the stored stamp differs (or is missing), else empty; `markSeen()` stores the current stamp.
- `ReparseAfterRuleUpgradeUseCase.invoke()`: `getPendingPackages()`; if not empty, `ReparseFailedLogsUseCase(packages)` then `markSeen()`. A failure leaves the stamp unchanged (next run retries).
- `SettleWorker.doWork()` runs it first, before `settle()` in the same `doWork`, inside its own `try` (rethrow `CancellationException`), so a failure never blocks settling. Its own `scheduleAfterCapture` is dropped while the worker runs (`KEEP`), which is why the settle in the same run must follow it; `MainActivity` calls `settleNow()` on every open, so the reparse runs on the first open after the update.

- [ ] **Step 1: Write failing tests:** `changed stamp re-parses system packages once`; `same stamp does nothing`; `missing stamp re-parses`; `reparse failure keeps the stamp`; `settle worker reparses before it settles`; `reparse failure still settles`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(notif): re-parse failed logs after a rule upgrade`.

---

### Task 8: Limit change shifts the readings (risky: review)

**Files:**
- Modify: `domain/account/repository/AccountRepository.kt`, `data/account/repository/AccountRepositoryImpl.kt` (builds its own `LedgerWriter(db, clock)`), `data/transaction/local/dao/TransactionDao.kt`, `domain/account/usecase/SaveAccountUseCase.kt`, `data/transaction/repository/LedgerWriter.kt` (make the provisional start step callable: `suspend fun coldStart(accountId: String)`), the test `FakeAccountRepository`
- Test: `AccountRepositoryImplTest` (Robolectric Room), `SaveAccountUseCaseTest`

**Interfaces:**
- `AccountRepository.update` also takes `statementDay` and `dueDay` (KDoc contract updated); it still never takes `creditLimit`.
- New `AccountRepository.setCreditLimit(id: String, limit: Long, now: Long)`, inside the caller's write:
  1. read the account row; Δ = `limit − old` when old is not null (`Math.subtractExact`), else 0;
  2. when Δ ≠ 0: read **all** rows of the account, deleted ones included, with `postBalance` (own rows) or `toPostBalance` (transfers into it) not null (new DAO query `getReadingRowsOfAccount(accountId)`); shift in Kotlin with `Math.subtractExact`; write back changing **only** `postBalance` (own rows) and `toPostBalance` (transfers into it): `updatedAt` stays, or a waiting card income stops being pairable (`isPairable` needs `updatedAt == createdAt`), and the sender-side `postBalance` of a transfer into the card is not touched;
  3. store the limit; `ledger.coldStart(id)` (a no-op when initialized); `ledger.rebuild(setOf(id))`.
- `SaveAccountUseCase`: after `checkUpdate`, run `AccountRules.checkCardUpdate(old, account)`; call `setCreditLimit` when `account.creditLimit != old.creditLimit`, **before** `setInitialBalance` (which sets `isInitialized = true`, after which `coldStart` does nothing). Catch `ArithmeticException` around the write and return `AccountError.AmountOverflow`.

- [ ] **Step 1: Write failing tests:** `limit edit shifts own readings and transfers into the card`; `limit edit shifts deleted rows too`; `first limit shifts nothing`; `clearing a set limit is refused`; `limit typo on a provisional card is repaired start included`; `limit edit then unpair leaves no drift`; `shifted card income keeps updatedAt and still pairs`; `limit edit leaves the sender balance of a transfer into the card alone`; `limit shift overflow returns AmountOverflow` (stored reading near `Long.MIN_VALUE`); `statement and due day are saved by update`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4:** `testDebugUnitTest`, expect PASS.
- [ ] **Step 5: Commit** `feat(balance): shift card readings on a limit change`.

---

### Task 9: Merge keeps card fields

**Files:**
- Modify: `data/account/repository/AccountMergeRepositoryImpl.kt` (`withMergedStart`)
- Test: the merge tests (`AccountMergeTest`)

**Interfaces:**
- The returned target row takes `creditLimit = target.creditLimit ?: source.creditLimit`, same for `statementDay`, `dueDay`.

- [ ] **Step 1: Write failing tests:** `merge of two cards keeps the target limit`; `merge fills a missing target limit from the source`; `merge of two cards re-anchors on the newest reading`.
- [ ] **Step 2–4:** FAIL, implement, PASS (`testDebugUnitTest`).
- [ ] **Step 5: Commit** `feat(db): keep card fields on merge`.

---

### Task 10: Card summary and next dates

**Files:**
- Modify: `domain/account/service/CreditCard.kt`
- Test: `CreditCardTest`

**Interfaces:**
- `data class CardSummary(val debt: Long, val available: Long?, val usedPercent: Int?, val nextStatement: LocalDate?, val nextDue: LocalDate?)` with a `toString` that prints none of the money.
- `fun cardSummary(account: Account, today: LocalDate): CardSummary`: debt = max(0, −balance); available = limit − debt; usedPercent = debt × 100 / limit rounded half up (exact math; an overflow gives `usedPercent = null`); null fields when the input is null.
- `fun nextDayOfMonth(day: Int, today: LocalDate): LocalDate`: on or after today, clamped to the month's length. Callers pass `LocalDate.now(clock)` (device zone).

- [ ] **Step 1: Write failing tests:** `debt of a negative balance`; `positive balance has debt 0`; `over the limit gives available below 0 and used above 100`; `used percent rounds half up`; `used percent overflow is null`; `no limit gives null available and used`; `day 31 in February is the last day`; `today equal to the day is today`; `December to January`.
- [ ] **Step 2–4:** FAIL, implement, PASS.
- [ ] **Step 5: Commit** `feat(balance): add card summary math`.

---

### Task 11: Account screens for cards (risky: review)

**Files:**
- Modify: `ui/settings/accountedit/` (`AccountEditContract.kt`, `AccountEditViewModel.kt` (390 lines: a few lines only, logic goes to `logic/`), `logic/AccountDraft.kt`, `logic/StartBalanceInput.kt`, `logic/AccountLabels.kt`, `component/AccountFormSection.kt`), new `component/CardSection.kt` (limit, days, summary), `ui/settings/accounts/` (`AccountsSettingsContract.kt`, `AccountsSettingsViewModel.kt`, `logic/AccountGroups.kt`, `component/AccountRow.kt`, `component/AccountGroupRow.kt` (`:43`: no `MoneyText` when `total` is null)), `res/values*/strings.xml`, previews in `app/src/screenshotTest/.../settings/accountedit/` and `.../settings/accounts/` (added, not rendered)
- Test: `AccountDraftTest`, `StartBalanceInputTest`, `AccountEditViewModelTest`, `AccountsSettingsViewModelTest`, `CreateAccountUseCaseTest`, `AccountGroupsTest`, `AccountResolverTest`

**Interfaces:**
- `AccountDraft` gains `creditLimit: Long?`, `statementDay: Int?`, `dueDay: Int?`; `toDraft` and both branches of `toAccount` carry them.
- `AccountDraft.startBalance` stays **signed**. Debt mode converts only at the field edge, with one pure helper in `logic/StartBalanceInput.kt`: `fun balanceFromInput(value: Long, type: AccountType): Long` (`Math.negateExact` for `CREDIT_CARD`, any sign) and `fun inputFromBalance(balance: Long, type: AccountType): Long`. `startToSave`, `isDirtyAgainst` and `loadedStart` keep comparing signed values, so a rename of a provisional card is not a start change. Task 12 reuses the helper.
- `lockedBy` (create mode) clears the three card fields when the type changes away from `CREDIT_CARD`.
- The bank-app check for a new card is in `AccountRules.checkNew` (Task 1); the create screen shows its `NoBankApp` message.
- `Clock` is injected into `AccountEditViewModel` and `AccountsSettingsViewModel`; each state carries what it shows, computed by a `logic/` function: the edit state a `CardSummary?`, the list state a next-due `LocalDate?` per card id.
- `AccountLabels`: `CREDIT_CARD -> R.string.account_type_credit_card` ("Thẻ tín dụng"); the create screen offers it.
- `groupAccounts`: the group `total` leaves out `CREDIT_CARD` members; `total` becomes `Long?`, null (total hidden) when every member is a card.
- `AccountRow`: subtitle "Đến hạn dd/MM" from `nextDayOfMonth(dueDay, today)` when set (ignored label keeps priority).

- [ ] **Step 1:** Invoke `ui-ux-pro-max:ui-ux-pro-max` and `compose-state-and-effects`.
- [ ] **Step 2: Write failing tests:** `card create with debt 500000 stores minus 500000`; `provisional card start of debt 500000 saves minus 500000`; `rename of a provisional card keeps it provisional`; `switching type away from card clears card fields`; `card create without bank app shows NoBankApp`; `first card notification attaches to the hand-made card` (resolver); `card draft round trips limit and days`; `group total leaves cards out`; `group of only cards has no total`; `list state carries next due date of a card`; `edit screen hides summary lines without values`; `limit cleared shows the CreditLimitCleared error`.
- [ ] **Step 3: Run, expect FAIL.**
- [ ] **Step 4: Implement** and add previews: create card, edit card with summary, edit card without limit, list with a TCB group holding a card.
- [ ] **Step 5:** `assembleDebug` and `testDebugUnitTest`, expect PASS. Run the `ui-ux-pro-max` pre-delivery checklist (`references/pro-rules.md`): touch targets ≥ 48 dp, TalkBack labels on the card fields, 200 % font.
- [ ] **Step 6: Commit** `feat(ui): edit credit card fields`.

---

### Task 12: Reconcile a card as a debt; card as transfer target (risky: review)

**Files:**
- Modify: `ui/transactions/component/ReconcileSheet.kt` (both callers: `AccountEditScreen.kt:304`, `TransactionListScreen.kt:164`), `ui/settings/accountedit/logic/StartBalanceInput.kt` (reused), `res/values*/strings.xml`, the cash entry transfer target list if it hides cards (`ui/cashentry/component/AccountList.kt`), a preview in `app/src/screenshotTest/.../transactions/`
- Test: `StartBalanceInputTest` (the sheet's pure value helpers), `ReconcileBalanceUseCaseTest` (or `TransactionRepositoryReconcileTest`), `CashEntryViewModelTest` (transfer target)

**Interfaces:**
- For a `CREDIT_CARD`, the sheet's label is "Dư nợ thực tế"; "Trong app" shows the debt (`inputFromBalance`); the difference is shown in debt terms, `inputFromBalance(differenceOf(balanceFromInput(value, type), appBalance), type)` (debt 1,200,000 in the app, 1,300,000 typed → +100,000); `onSubmit` receives `balanceFromInput(value, type)` for any evaluated value (zero and `NotPositive` included). Put the sheet's value math in pure functions next to the helper so it is tested without Compose.

- [ ] **Step 1: Write failing tests:** `card reconcile of 1200000 books the card to minus 1200000`; `card reconcile shows a difference of 0 when the debt matches`; `card reconcile of a higher debt shows a positive difference`; `card reconcile of 0 minus 200000 books plus 200000`; `bank reconcile is unchanged`; `card reconcile of debt clears the drift`; `transfer target list offers a card`.
- [ ] **Step 2–4:** FAIL, implement, PASS (`assembleDebug`, `testDebugUnitTest`); pre-delivery checklist.
- [ ] **Step 5: Commit** `feat(ui): reconcile a card by its debt`.

---

### Task 13: Branch end

- [ ] **Step 1:** `updateDebugScreenshotTestDefaultTestSuite` through `gradle-run`; open the changed PNGs once.
- [ ] **Step 2:** Update `docs/roadmap.md`: section 5 step 23 ✅ with spec and plan links; section 1 (DB version 17, cards); section 6 debt lines: due reminders and the 70 % utilization alert (N7); manual "pair these two rows" for a late card payment; English card refund wording once a sample exists; check the first real TCB card push with "Copy mẫu" (user). Commit `docs: mark credit card step done`.
- [ ] **Step 3:** Dispatch `reviewer` (mode `branch`) with the spec, this plan and the PNG list.
- [ ] **Step 4:** Fix findings through `coder`, re-review.
- [ ] **Step 5:** `qualityGate` through `gradle-run`; read the summary.
- [ ] **Step 6:** Ask the user before the squash into `dev`.
