# Tags and search — design (roadmap step 20)

Date: 2026-11-29. Branches: `feature/tags`, then `feature/fts-search`. Foundations used: N1 (one write path), N2 (shared transaction form), N6 (report rules).

Spec: 3.3 (`TransactionFts`), 3.4 (`Tag`, `TransactionTagCrossRef`), section 4 rows "Hệ thống Nhãn đa chiều" and "Search & Filter", section 8 (search under 50 ms with 50,000 transactions).

## 1. Intent

The user wants two things, agreed in the brainstorm on 2026-11-29:

- **A. Find a transaction again.** Example: "how much did I send Minh last month?". Type a word, see the matching rows, tap one to open the edit sheet.
- **B. Total a group of transactions.** Examples: "how much did Grab cost this month?", "how much did the Đà Lạt trip cost?". The result screen shows a total line.

Tags serve B across categories: tag every row of a trip, then filter by that tag to see its total. Tags have no report screen of their own. The search screen with a tag filter is the tag report.

## 2. Goals, non-goals, anti-goals

Goals:
- Attach zero or more tags to any transaction in the shared form (N2), in create and edit mode.
- Create a tag from the form's tag picker. Manage tags (rename, color, archive, delete) in Settings.
- Search screen, opened from the transaction list: text query plus filters for time range, account, category, tag.
- Search without diacritics: "pho" finds "Phở", "dien luc" finds "Điện lực", "duong" finds "Đường".
- Prefix match: "high" finds "Highlands".
- A query that is a number also matches the amount exactly: "50000", "50.000", "50k" find a 50,000 VND row.
- A total line at the top of the results: expense and income of the matched rows, by the report rules (section 6).
- The FTS query returns in under 50 ms with 50,000 transactions, measured on a real phone by the user (D7).

Non-goals (this step):
- No tag chips on `TransactionRow` in the list. Tags show in the edit sheet and as a filter.
- No tag report screen, no tag chart on Overview.
- No saved searches, no search history.
- No fuzzy or typo-tolerant search.
- No search in category names or account names. Those are filters.

Anti-goals (a failure even if it works):
- The total line disagrees with Overview or the report list for the same rows and month.
- A transaction whose text changed (edit, keyword rule, pairing) is not found by its new text, or is still found by its old text.
- Search text, notes or amounts reach Logcat.

## 3. Constraints

- Room 3.0.3, SQLCipher 4.20.0. D1 is now settled: **FTS4**. Reason: Room tests run on Robolectric with `AndroidSQLiteDriver`, whose SQLite is not sure to have FTS5; the app's SQLCipher has both. FTS4 runs the same in tests and on the phone.
- `remove_diacritics=2` is required, not optional: `1` does not strip stacked Vietnamese marks (`ộ`, `ế`, `ở`). The first task of `feature/fts-search` proves `2` works under Robolectric and SQLCipher; if Robolectric refuses it, stop and report before building more.
- `transactions` has a `String` primary key, so its rowid is implicit. The app never runs `VACUUM`. VACUUM could renumber implicit rowids; then the triggers (which delete by `docid = old.rowid`) would delete the wrong index row. A comment next to the triggers says: never `VACUUM` without rebuilding `transaction_fts`.
- Writers of `merchantName` and `note` go through more than the mapper. `TransactionDao.setCategory` rewrites `merchantName` in SQL (keyword rule "apply to similar"). Any index fed from Kotlin would miss it. The index is fed by SQL triggers instead.
- DB version 14 → 15. Migration with a test (N4).
- Soft delete. A soft-deleted row stays in the index; queries filter `deletedAt IS NULL`.
- Privacy: no query text, note, merchant or amount in logs. `toString` of new models hides them, as `Transaction.toString` does.

## 4. Approaches considered

1. **Room external-content FTS4 on `merchantName`, `note`, tokenizer `unicode61` with `remove_diacritics`.** Least code; Room keeps the index in sync. But `unicode61` does not fold "đ" to "d" (đ is its own letter, not d plus a mark). "duong" would miss "Đường". Rejected: Vietnamese users often type without accents.
2. **Index a normalized text (folded "đ", lower case) in FTS4.** **Picked.** Search without accents works fully. Costs one FTS table, triggers and a migration with a backfill.
3. **No FTS, `LIKE '%q%'` on a normalized column.** Simple, but a full scan of 50,000 rows risks the 50 ms target, and the spec names FTS. Rejected.

My call within approach 2: the brainstorm said "a `searchText` column computed in the mapper". The setCategory SQL path (section 3) would leave that column stale. So the normalized text is computed by SQL triggers on `transactions` and stored only in the FTS table. There is no new column on `transactions`. The user-visible behavior is the same.

## 5. Search index

Table `transaction_fts`, an `@Fts4` Room entity `TransactionFtsEntity` (Konsist: entities end in `Entity`), contentful, not external content:
- `transactionId` TEXT, listed in `notIndexed`. Used for the join.
- `body` TEXT. The folded text: `coalesce(merchantName, '') || ' ' || coalesce(note, '')` (a NULL would blank the whole body), with `đ`→`d` and `Đ`→`D` by `replace()`. Case and other diacritics are folded by the tokenizer.
- Tokenizer `unicode61`, argument `remove_diacritics=2` (section 3).

Triggers on `transactions`. One shared function holds their SQL (`CREATE TRIGGER IF NOT EXISTS`). It runs in the migration, and in one `RoomDatabase.Callback` (`onCreate` and `onOpen`; not `onDestructiveMigration`: Room calls it after dropping the tables and before recreating them, so `transactions` does not exist yet, and its destructive path skips `onCreate`, so `onOpen` creates the missing triggers). That callback is added in every place that builds the database: `createFinoteDatabase`, `InMemoryDatabaseRule`, and `MigrationPolicyTest`'s open helper. A test fails if a fresh DB has no triggers.
- AFTER INSERT: insert `(docid = new.rowid, transactionId = new.id, body = fold(new))`.
- AFTER UPDATE OF `merchantName`, `note`: delete by `docid = old.rowid`, insert again.
- AFTER DELETE: delete by `docid = old.rowid`. (Hard delete comes with trash purge, step 26.)

`docid` is the transactions rowid so a trigger deletes by key, not by a scan. The read query joins on `transactionId`.

Migration 14 → 15: create the table and triggers, then backfill with `INSERT INTO transaction_fts(docid, transactionId, body) SELECT rowid, id, <fold> FROM transactions`. The `docid` must be set, or the triggers would later delete the wrong rows. The migration test edits an old row after migrating and checks the old text is gone and the new text is found.

Query:
- Tokens: fold the user's text in Kotlin (`đ`→`d`, `Đ`→`D`), then take the runs of letters and digits (`[\p{L}\p{N}]+`), the same split `unicode61` makes. Each token becomes `"token*"` (the star inside the quotes; FTS4 reads `"token"*` as a whole-token match, not a prefix); all must match (FTS4 default AND). Quotes, `-`, `*` and other symbols never reach `MATCH`, so no user text can break the query. No token left → no `MATCH`.
- Shape: `t.id IN (SELECT transactionId FROM transaction_fts WHERE transaction_fts MATCH :q)`, never a join, so it can sit inside an `OR`.
- A number query: `(t.id IN (...) OR t.amount = :n)`, only when the whole query is one number. Parse: digits with `.` or `,` as thousands separators in groups of three, optional `k` or `K` (×1,000), no decimals. `0`, a minus sign, a bad grouping, or a value past `Long` (`multiplyExact`) → not a number, text only. "grab 50k" is text only.
- Filters in the same SQL: `timestamp` range, account (source, or destination of a transfer, as `Transaction.touches`), category (a parent also matches its children), tags as `EXISTS (SELECT 1 FROM transaction_tag_cross_ref r WHERE r.transactionId = t.id AND r.tagId IN (:tagIds))` (any of the selected tags; a join would repeat rows), `deletedAt IS NULL`.
- With no account chosen, rows whose source (`accountId`) is an ignored account are hidden, like the "All" tab (`ObserveTransactionListUseCase`) and `ReportCalculator`; a transfer into an ignored account stays. An empty ignored set must not become `NOT IN ()`: filter in Kotlin as the list does, or skip the clause. The account filter lists the same accounts as the list's tabs.
- Order like the list: `timestamp DESC, createdAt DESC, id DESC`. Returned as a `Flow`, so edits refresh results.

## 6. Total line

Computed from the matched rows by a new function in `ReportCalculator`, so it uses the same rules as Overview:
- Expense: `EXPENSE` amounts, minus `REFUND` amounts, plus fees. A fee belongs to the source account: with an account filter set, a transfer's fee counts only when that account is its source (same rule as the list's `netOf`).
- Income: `INCOME` amounts.
- Left out: transfer principal, `ADJUSTMENT`, rows with `isExcludedFromAnalytics`.
- The rows still show in the list. The total line says it counts expense and income only.
- A negative expense (refunds larger than spending, from step 22) is shown the way the report screens show it, not as "Chi −x".
- Overflow throws `ArithmeticException` like the other report sums (`sumExact`).

Test: a filter of one month and one top-level category gives the same expense as `ReportCalculator.rows` for that bucket; a child category matches `MonthReport.expenseByCategory[childId]`.

## 7. Tags

Data: the tables `tags` and `transaction_tag_cross_ref` and `TagDao` already exist (unused). No schema change in `feature/tags`. New: domain model `Tag`, `TagRepository`, use cases, mapper.

Rules:
- Name: trimmed, 1..40 chars, unique among live tags ignoring case. A clash is a typed error (`Outcome`), not a crash.
- Color: the palette of the category and account screens. `feature/tags` first moves `ColorPicker` and `Swatch` into `ui/common/component/` and uses it on all three screens. This pays part of debt N-30 instead of making a third copy.
- Archive: hidden from the picker's quick list; still shown on transactions that have it and in the search filter. A transaction being edited keeps its archived tags shown and selected in the picker (like `keptCategoryId`), so the user can untick them.
- Delete: soft delete (`deletedAt`). The cross-ref rows stay; a deleted tag no longer shows on transactions or in filters. Saving a transaction's tags from the form never removes the cross-ref of a deleted tag (the form cannot show it), so trash restore (step 26) can bring it back.
- Tag edits on a transaction are written in the same `@Transaction` as the row's save, through the ledger write path (N1) for new rows and the update path for edits.

Form (N2): a "Tags" selector in the shared sheet opens a new page `CashEntryPage.TAGS`: live non-archived tags as chips, multi-select, plus "New tag" (name and color). Chips use the house components in `docs/design-system.md`. It shows in all three modes: create, edit, and booking from the failed inbox. The selector sits with the note, not as a new full row, so the sheet does not grow taller in Transfer + edit mode (roadmap step 4 note). The builder checks Chi and the tallest case (Transfer, edit, auto-paired, source text) at 200% font; if three cells do not fit, the tag cell takes its own row in every mode.

Settings: a "Tags" screen listing tags (archived ones in their own section). Tapping a row opens the search screen filtered by that tag (intent B). A trailing "more" button opens an action sheet (Material `DropdownMenu` is banned in feature UI) with rename and recolor (one dialog), archive, and delete. Dialogs live in their own files under the feature `component/` (house rule).

Pairing (step 5) and unpairing: a notification row loses `isPairable` once edited, so origin rows almost never carry tags at pairing time. Still, pairing copies the union of both origin rows' tags onto the new `TRANSFER`. "Not a transfer" copies every cross-ref of the transfer onto both origin rows with `INSERT OR IGNORE`, in the same write as the unpair. No tag is lost either way.

`toString` of `TagEntity`, `Tag`, and the search state hides names and the query.

## 8. Search screen

- Entry: a search icon in the transaction list's top bar.
- Top: text field with focus on open (a new house component in `ui/common/component/`, since `FinoteTextField` needs a label and Material `TextField` is banned; add `ic_search.xml`).
- Under it, filter chips with the current `FinoteChip`: time, account, category, tag. Time choices: all time (default), this month, last month, this year. No custom range in this step: a trip that spans two months is found by its tag with "all time". Each chip opens a picker; a set chip shows its value; the picker has a "Clear" action (no ✕ on the chip, so `FinoteChip` is unchanged).
- Then the total line (section 6), then results grouped by day, reusing `TransactionRow` and its day header with the day net hidden (the total line covers it).
- Tap opens the edit sheet only when `isOpenable` allows it (archived or ignored accounts are read-only), as in the list and report screens. An `ADJUSTMENT` row in the results does not open.
- A row matched by its note still shows its usual subtitle (merchant first). Accepted trade-off of reusing `TransactionRow`.
- Empty states: nothing typed and no filter → a hint; no match → "no results".
- Typing is debounced (about 150 ms) before the query runs.

Sketch:

```
[←] [ pho bo                    ✕ ]
[Thời gian ▾] [Tài khoản ▾] [Danh mục ▾] [#Đà Lạt]
Chi 1.250.000 ₫ · Thu 0 ₫   (chỉ tính chi và thu)
── Hôm nay ──
  Phở Thìn      -65.000
── 27/11 ──
  ...
```

## 9. Branch split

1. `feature/tags`: shared `ColorPicker` move, domain, repository, form picker, Settings screen, pairing rule, tests. No migration. The Settings row tap opens search, so until `feature/fts-search` lands it opens the edit dialog instead.
2. `feature/fts-search`: FTS table, triggers, migration 14 → 15 with test, search query, total line, search screen, tag filter, benchmark test.

Each branch: `coder` writes code and tests, `reviewer` checks the branch, `qualityGate`, squash into `dev`.

## 10. Verification

- Unit (Robolectric Room, in `testDebugUnitTest`): index follows insert, update by form, `setCategory` rewrite, pairing, soft delete; folding ("duong" finds "Đường", "pho" finds "Phở", "o" folds "ộ"); prefix; user text with `"`, `-`, `*` does not throw; number parsing edge cases; each filter; a row with two selected tags shows once; total line equals the report rules; migration 14 → 15 backfills with the right `docid`; a fresh DB has the triggers.
- Benchmark: an instrumented test that seeds 50,000 fake rows into a SQLCipher file DB built by `createFinoteDatabase` (not in-memory, so decryption cost counts; files removed after, as `EncryptedDatabaseTest` does) and times the FTS query. The user runs it on a real phone (D7). Device tests install the `.debug` app only, so the dogfood app is safe. It reports a time and is not part of `qualityGate`. If it misses 50 ms, the first fallback is the FTS4 `prefix=` option.

## 11. Left to the builder

- Exact Room annotations for the FTS entity, and whether Room's schema check accepts the extra triggers (it should; triggers are not validated).
- Package layout of tag and search code, following `docs/architecture.md`.
- Debounce mechanics, picker layouts, string keys in all four languages.
- Roadmap update: D1 moves to "Đã chốt" (FTS4), step 20 status.
