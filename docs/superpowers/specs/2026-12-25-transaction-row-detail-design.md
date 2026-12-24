# Transaction row and detail content — design

Date: 2026-12-25. Branch (planned): `feature/transaction-row-detail` from `dev`. Follows `2026-12-24-transaction-detail-menu-design.md`.

## Intent

The list row tries to say everything: its second line joins accounts, labels and the merchant or note with "·", and wraps without limit. The detail sheet then mostly repeats the row, as a flat list of equal lines. The row should answer "what was this, and how much". The detail should answer the rest.

## Decided with the user (2026-12-25)

- D1. The row's title is what the money was for: the merchant or the note. The category is the second line. The user picked this from a mock ("kiểu B") over the category as the title.
- D2. Rows must look even, not ragged ("tránh thập thò"). The user left the way to do it open.
- D3. "Tự ghép" stays on the row in the Transactions list, as well as in the detail: it is good UX. It takes the note slot under the amount, after the fee, so a paired transfer with a fee says it only in the detail.
- D4. After the first screenshots the user asked for the look of the mock: a line under the head, "Chờ trả" and "Chi hộ · Chờ trả" as an amber tag, the title in row size so the amount stands out, and plain (not bold) values. Other states share one quiet line. The read-only sentence goes last, where "Sửa" would be. The trash sheet looks the same.

The user has seen a mock of the row and the detail, and has not objected to its detail part. Everything under "Calls" is ours.

## Goals and non-goals

- Goals: a row is understood at a glance; at normal font size every row has the same height; the detail repeats nothing and shows what the row leaves out.
- Non-goals: schema or parser changes, cleaning up bank text, new filters or settings, a way to exclude a row from reports, changes to the menu or swipe.
- Anti-goal: a fact that leaves the row and is then shown nowhere.

## The row

```
[icon]  Highlands Coffee            −45.000đ
        Cà phê & Ăn vặt

[icon]  Ăn trưa cả nhóm dự án      −320.000đ
        Ăn uống                      Chờ trả

[icon]  Chuyển khoản              2.000.000đ
        Vietcombank → MoMo        Phí −1.000đ
```

| Row | Title | Second line |
|---|---|---|
| Expense, income, refund with a merchant or note | merchant, else note | category, or "Chưa phân loại" |
| The same types with neither | category, or "Chưa phân loại" | account |
| Transfer | "Chuyển khoản" | "A → B" |
| Balance adjustment | "Điều chỉnh số dư" | account |

- A name is trimmed, and a blank one counts as missing. Merchant before note is the order `PeriodAnswerSheet` and `RefundLinkText` already use.
- A transfer or adjustment that has a category keeps the type as its title. Its category and note are in the detail.
- The icon and its color still come from the category.

**Even rows (D2)**

- The title and the second line each take exactly one line, cut with "…". The full text is in the detail.
- The amount is level with the title and one small note may sit under it. With no note the amount stays where it is, so amounts never move up or down.
- A row holds one note at most, the first that applies: the fee, "Chờ trả", "Hoàn tiền", "Tự ghép" (transactions list only, D3). The fee stays because the day total includes it.
- A large font, or an amount too wide for the row, still puts the end side under the text, as today.

**What leaves the row:** the account (when there is a name), "Đã trả", and "Ngoài báo cáo". A row left out of reports stays muted. Muting is only visual, so TalkBack still hears "Đã trả" or "Ngoài báo cáo" as the state of the row.

The four lists (transactions, overview, search, reports) follow this. The report list still shows the row's share as its amount, and no fee.

## The detail sheet

```
[icon]  Highlands Coffee                  ⋮
        −45.000đ
        Đã hoàn 15.000đ
-------------------------------------------
Danh mục                    Cà phê & Ăn vặt
Tài khoản                       Vietcombank
Thời gian                 20/12/2026, 08:15
Ghi chú             Cà phê sáng với nhóm dự án
Nhãn                       Du lịch, Công việc

[ Thông báo gốc                           ]
[                  Sửa                    ]
```

- **Head:** the category icon, the same title as the row but in full, ⋮, and the amount as the largest text. The status lines sit under the amount, each only when it applies: "Hoàn tiền", "Chi hộ · Chờ trả" or "Chi hộ · Đã trả", "Không tính vào báo cáo" (also for a "Chi hộ" row), "Đã hoàn X", "Tự ghép".
- **Facts, in order:** fee, category, account, destination account, date or time, note, tags, "Hoàn cho". A line with no value is not drawn.
- **No repeats:** the text used as the title is not a fact line too. A merchant title drops the merchant line, a note title drops the note line, and a category title drops the category line. A merchant is therefore never a line of its own on an expense, income or refund.
- **Uncategorized:** a named row with no category shows "Danh mục: Chưa phân loại".
- **Time:** a row booked from a notification shows date and time. Any other row shows the date only, because a manual entry for another day is stored as noon.
- **"Tự ghép"** is for a row with paired originals, also when the row is read-only and so has no "Không phải chuyển khoản" action.
- **Original notification**, "Sửa", ⋮, the read-only sentence, loading and error stay as they are.

**A fact line** puts the label at the start and the value at the end of one line. If both do not fit on one line, the value goes under the label, start-aligned, as today. This changes `DetailLine` itself, so the account sheet and the trash get the same look.

## Calls made here (the user has not ruled on them)

- C1. **One name everywhere.** The menu, the "Đã xóa …" message and the trash name a transaction as the row does. Otherwise a user deletes "Highlands Coffee" and finds "Cà phê & Ăn vặt" in the trash. The trash row gets the same title and second line, and its end side keeps the days left. The trash sheet gets the new facts, but not the parts that need extra reads ("Đã hoàn X", "Hoàn cho", "Tự ghép", the notification).
- C2. In the "Đã xóa …" message a long name is cut to one short piece with "…", so the amount and "Hoàn tác" stay in view.
- C3. The account leaves the row even in the "Tất cả" list. The account chips and the detail answer it. Cost: two rows with the same name from two accounts look alike.
- C4. The note slot shows plain small text. Only "Chờ trả" is an amber tag (D4), without vertical padding, so it cannot change the row height.

## Constraints

- Merchant names, notes and amounts never reach a log.
- New text goes in all four languages. All sizes and colors are theme tokens.
- Row title, second line and note come from one shared function, not from four copies in the screens.
- `docs/design-system.md` is updated for `TransactionRow`, `DetailLine` and `FinoteListRow` if it changes.

## Approaches

1. **Name first, category second (picked by the user).** Says what the money was for. Cost: names differ in length and bank text can be ugly; the one-line cut limits that.
2. **Category first.** Even and always present, but several rows a day read the same.
3. **Keep the row, only cut it to one line.** Least work, but the cut would hide the merchant, which comes last today.

For even rows: reserving the second end line (picked) is one small change inside `TransactionRow`. Moving the fee and status into the second line would cut "A → B" on a phone. A fixed row height would clip large fonts.

## Tests

- Unit: title, second line and note for each type, with merchant, note, both, neither, blank text, no category, deleted account; the order of the note slot; the fee hidden from the destination account.
- Compose: a row with and without a note has the same height and the same amount position; a long title stays on one line; TalkBack state of a muted row; a fact line stacks when it does not fit; the detail does not repeat its title; time only for a row from a notification.
- Screenshots once, at the end of the branch: the four lists, the detail, the trash and the account sheet, in light, dark, large font and Vietnamese.

## Left to the builder

Names and places of functions, how the detail learns that a row has paired originals, the exact cut length in C2, and token choices within the design system.
