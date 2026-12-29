# Roadmap — Finote

Bản v2, viết lại ngày 2026-11-15 sau khi rà toàn bộ luồng tiền và spec. Bản cũ (chi tiết các nhánh đã xong, ghi chú nghiên cứu SQLCipher, bảng nợ P2a gốc): `docs/roadmap-history.md`.

Nguồn: spec `docs/Tài liệu Đặc tả...(MVP).txt` mục 2.2, 3, 4, 5–9; `CLAUDE.md`; `docs/git-workflow.md`; `docs/architecture.md`.

## 1. Hiện trạng (2026-12-25)

- Đã xong và nằm trên `dev`: P0 (nền tảng), P1 (lõi dữ liệu, nhập tay), P2a–P2d (bắt thông báo, parser, OTA, đối ánh tài khoản, khử trùng, số dư đầu tự động, gộp và bỏ qua tài khoản, ghép chuyển khoản), nâng cấp clean architecture R1–R6, dọn dẹp nhánh 1–6. Chi tiết ở mục 8.
- Đoạn A xong: v0.2.0 phát hành 2026-11-23 (tag `v0.2.0`). Đoạn B: bước 13 (`feature/failed-inbox`), bước 14 (`feature/account-manage`) và bước 15 (`feature/category-ui`), bước 16 (`feature/merchant-normalize`) và bước 17 (`feature/dashboard`) và bước 18 (`feature/budget`) và bước 19 (`feature/net-worth`) xong. Bước 20 xong (`feature/tags`, `feature/fts-search`); đo tốc độ tìm kiếm trên máy thật còn chờ user (D7). Bước 20b–20f (UI v2) đã gộp vào `dev`; 20b còn chờ đo trên máy thật. `release/0.3.0` đã gộp vào `dev`. Bước 13b hoãn sang Đoạn C (2026-12-20). Đoạn C: bước 22 (`feature/refund`) xong: ghi hoàn tiền từ khoản chi, đánh dấu thu là hoàn, thông báo có chữ hoàn tiền thành dòng hoàn chưa gắn. Bước 23 (`feature/credit-card`) xong: dư nợ thẻ neo theo hạn mức còn lại, trả nợ thẻ là chuyển khoản, đọc biến động thẻ Techcombank. Bước 23b (`fix/future-balance`) xong: số dư chỉ tính giao dịch tới hết hôm nay, tự tính lại khi sang ngày mới. Bước 24 (`feature/recurring-plan`) xong: khoản định kỳ (tiền nhà, internet, gói đăng ký) nhắc đúng hạn, tự ghi trên tài khoản không theo dõi nếu user bật, chờ thông báo ngân hàng trên tài khoản có theo dõi, không ghi trùng. Chưa thử trên máy thật. Bước 26 (`feature/trash-purge`) xong, làm trước 13b và 25: thùng rác cho giao dịch, tài khoản, nhãn; khôi phục nhiều mục một lúc; xóa cứng sau 30 ngày. Chưa thử trên máy thật. Bước 26d (`feature/swipe-undo`) xong: vuốt để xóa giao dịch, "Hoàn tác" cho lần xóa cuối. Bước 26c (`feature/account-detail`) xong: sheet chi tiết và menu nhấn giữ cho tài khoản, form sửa tài khoản chỉ còn để sửa. Bước 26f (`feature/analysis-tab`) xong: tab Báo cáo giữ phần phân tích theo tháng, Tổng quan luôn là tháng này. Bước 26g (`feature/free-to-spend`) xong: "Còn tiêu được" sau các khoản định kỳ còn đến hạn; 26h–26j nối tiếp. Bước 25 và 27 (import, export) hoãn (2026-12-23); nội dung bản 0.4 còn chờ user chốt.
- Dogfood đóng 2026-11-23 (chỉ Techcombank): APK dogfood (R8) chạy ổn trên máy thật; `EncryptedDatabaseTest` qua trên máy thật; chưa gặp báo lệch số dư; luồng bình thường của bản sửa N-03 đã thử trên máy Vivo.
- Mẫu thật chỉ gom được của Techcombank (2026-11-22): user không có tài khoản VCB, MB, MoMo. Rule VCB, MB, MoMo chỉ kiểm trên mẫu tổng hợp (D4).
- DB version 18 (migration 17→18 của bước 24: bảng `recurring_plans` và `recurring_periods`; 16→17 của bước 23: cột `creditLimit`, `statementDay`, `dueDay`, `notification_logs.parsedAvailableCredit`; 15→16 của bước 22: cột `refundForTransactionId` và index; 14→15 của bước 20: bảng `transaction_fts` và trigger; 13→14 của bước 18; 12→13 của bước 16; 11→12 của bước 14), có migration thật: từ v8, thiếu migration hoặc hạ version thì app crash và giữ file; chỉ v1–v7 bị xóa.
- Màn hình đang có: danh sách giao dịch, sheet nhập tiền mặt (Chi, Thu, Chuyển; có chế độ sửa), màn chi tiết giao dịch và menu của dòng (sửa, đổi danh mục, ghi hoàn tiền, không phải chuyển khoản, xóa), vuốt một dòng để xóa và "Hoàn tác", setup quyền, Cài đặt (bắt thông báo, tài khoản: gộp, bỏ qua). Tài khoản: danh sách gom theo ngân hàng, sheet chi tiết và menu của dòng, tạo, sửa, sao chính, sắp xếp, lưu trữ, xóa, gộp, bỏ qua, số đã che. Quản lý danh mục: danh sách theo Chi, Thu và cha-con, tạo, sửa, đổi icon, ẩn, sắp xếp, xóa kèm chuyển giao dịch. Tổng quan: còn tiêu được trong tháng này sau các khoản định kỳ còn đến hạn (bước 26g), phần cần chú ý (cả khoản định kỳ chờ xác nhận và quyền đọc thông báo bị tắt), giao dịch gần đây, thẻ tài khoản và tài sản ròng (bước 26h). Báo cáo (bước 26f): theo tháng, nhịp chi so với cùng kỳ tháng trước (biểu đồ Vico), chi theo danh mục và cửa hàng, thu trừ chi 6 tháng; bấm một số mở danh sách có tổng khớp. Danh sách giao dịch hiện phí chuyển khoản, đánh dấu dòng ngoài báo cáo, tab "Tất cả" bỏ dòng của tài khoản bị bỏ qua. Thêm từ bước 13–20: hộp thư lỗi, ngân sách, tài sản ròng, nhãn, tìm kiếm. Bước 20b–20f đổi toàn bộ giao diện sang UI v2 và thiết kế lại Tổng quan. Bước 24 thêm Cài đặt → Định kỳ: danh sách (cần xác nhận, sắp tới, tạm dừng), sheet trả lời một kỳ, form tạo và sửa. Bước 26 thêm Cài đặt → Thùng rác: danh sách theo ngày xóa, nhấn giữ mở menu (khôi phục, chọn nhiều), nút "Chọn", sheet chi tiết, khôi phục.

## 2. Nguyên tắc làm việc

- Mỗi tính năng là một nhánh từ `dev`, squash vào `dev`. `reviewer` chạy một lần cho mỗi nhánh, trước khi squash. Spec và plan được `reviewer` phản biện hai vòng trước khi viết code.
- Thay đổi logic (parser, dedup, pairing, balance) phải chạy `testDebugUnitTest` qua `gradle-run`.
- Tiền là `Long` VND. Mọi thay đổi số dư và `AccountBalanceSnapshot` nằm trong một transaction.
- Xóa mềm bằng `deletedAt`. Chỉ WorkManager dọn thùng rác mới xóa cứng. Ngoại lệ: dòng `account_identifiers` là khóa so khớp, dòng `category_keyword_rules` là quy tắc, và dòng `budgets` là kế hoạch, không phải bản ghi; xóa cứng được khi user xóa số đã che, quy tắc, ngân sách hoặc danh mục. Dọn thùng rác cũng xóa cứng các dòng `account_identifiers` của tài khoản bị dọn. Dòng `budgets` cũng bị xóa cứng khi danh mục chuyển vào danh mục cha đã có ngân sách trong tháng đó. Dòng `recurring_plans` và `recurring_periods` cũng là kế hoạch: xóa cứng được khi user xóa, sửa hoặc tạm dừng khoản định kỳ.
- Không log nội dung thông báo, số dư, số tài khoản. Fixture test dùng dữ liệu giả.
- Instrumented test chỉ chạy khi user yêu cầu. Test Room chạy trong `testDebugUnitTest`.
- **Mới:** thứ tự nhánh theo ba ưu tiên: (1) đúng tiền, (2) nền móng dùng chung làm trước tính năng dùng nó, (3) Must-Have trước Should-Have.
- **Mới:** mỗi nhánh tính năng ghi rõ nó dùng nền móng nào ở mục 4. Nếu phải sửa nền móng thì sửa ở nhánh riêng trước, không vá trong nhánh tính năng.

## 3. Mốc phát hành

| Mốc | Nội dung | Điều kiện |
|---|---|---|
| v0.2 | Tự động bắt giao dịch, đã thử trên máy thật | Hết bước 12 ở mục 5, DoD spec mục 6 |
| v0.3 | Đủ Must-Have về UI: tài khoản, danh mục, dashboard; ngân sách, tài sản ròng, nhãn, tìm kiếm; UI v2 | Hết bước 21; user đo 20b trên máy thật |
| v0.4 | Dạy mẫu regex (beta), hoàn tiền, thẻ tín dụng, định kỳ, import/export, thùng rác | Hết bước 27 |
| v1.0 | Khóa app, hiệu năng, onboarding quyền, đạt spec mục 5–9 | Hết bước 33 |
| v1.x | Could-Have | Sau v1.0 |

Mỗi mốc: `release/x.y.z` từ `dev` → `main` (`--no-ff`) → tag → `dev` (`--no-ff`). v0.1 không phát hành riêng.

## 4. Phân tích kiến trúc: nền móng dùng chung

Rà code ngày 2026-11-15. Mỗi dòng là một chỗ mà nhiều tính năng sau cùng dựa vào. Làm sai thứ tự thì tính năng sau phải viết lại tính năng trước.

| # | Nền móng | Hiện tại | Tính năng cần nó | Làm ở |
|---|---|---|---|---|
| N1 | **Một đường ghi sổ** | Xong: mọi dòng sổ chèn qua `LedgerWriter.insert`; `book` dựng `Transaction` và chạy `TransactionRules` trước khi ghi | Ghép chuyển khoản, failed-inbox, định kỳ, import, hoàn tiền, tự gán danh mục, FTS | Bước 2 |
| N2 | **Form giao dịch dùng chung** | Sheet tạo mới Chi, Thu, Chuyển (đích, phí). Đã có chế độ sửa | Chuyển, sửa giao dịch, failed-inbox (điền sẵn từ log), hoàn tiền, nhãn, tách giao dịch | Bước 3, 4 |
| N3 | **Bộ so khớp** (matcher) | Ba bộ: `SettlementPlanner` (ngân hàng + ví, cùng chiều, 30 giây, trước khi ghi) và `TransferPairing.kt` (chuyển khoản, ngược chiều, 30 phút, khi ghi dòng thứ hai), `RecurringMatcher` (kỳ định kỳ với dòng sổ, cùng số tiền, lệch vài ngày; import dùng lại được) | Ghép chuyển khoản; so "ứng viên với sổ" cho bóc lại log, failed-inbox, định kỳ, import | Bước 5 (tách vị từ), bước 11 (ứng viên với sổ) |
| N4 | **Migration thật** | Xong: `applyMigrationPolicy`, test `MigrationPolicyTest` | Mọi nhánh thêm bảng hoặc cột sau khi có dữ liệu thật | Bước 6 |
| N5 | **Định danh tài khoản** | Xong: bảng `account_identifiers` `(packageName, kind, mask)`; gộp chuyển định danh | Thẻ ghi nợ, MoMo nguồn ngân hàng, màn tài khoản (liên kết 4 số cuối), thẻ tín dụng, thêm ngân hàng | Bước 10 |
| N6 | **Lõi báo cáo** (`domain/report`) | Xong: `ReportCalculator` đọc giao dịch, không đọc snapshot; tổng theo danh mục lá (`expenseByCategory`) cho ngân sách | Dashboard, ngân sách, hoàn tiền, merchant, tách giao dịch | Bước 17 |
| N7 | **Thông báo của app** (kênh, quyền `POST_NOTIFICATIONS`) | Xong: kênh `budget`; xin `POST_NOTIFICATIONS` ở lần lưu ngân sách đầu tiên; bấm thông báo mở thẳng tab Ngân sách. Bước 24 thêm kênh `recurring`, mở thẳng màn Định kỳ | Cảnh báo ngân sách, nhắc hóa đơn định kỳ, nhắc đòi tiền chi hộ | Bước 18 |
| N8 | **Ghi theo lô** | Mỗi lần ghi tính lại toàn bộ tài khoản, O(số giao dịch) | Import (nghìn dòng), định kỳ, hiệu năng 50.000 giao dịch | Bước 25 (lô), bước 30 (tính lại từ tháng sửa) |

Quy ước rút ra:
- **Snapshot chỉ phục vụ số dư và tài sản ròng.** Thu chi cho báo cáo đọc từ giao dịch qua N6. Không thêm cột báo cáo vào snapshot.
- **Bộ đọc snapshot phải tự kéo số dư tháng trước** cho tháng thiếu dòng (snapshot chỉ ghi khi có giao dịch).
- **Nơi duy nhất ẩn số dư là `MoneyText`.** Khóa app (bước 28) không phải sửa từng màn.
- **Export làm cuối P4**, khi schema đã ổn định; sao lưu Drive (P6) dùng lại định dạng export.

## 5. Lộ trình

Trạng thái: ✅ xong, 🔧 đang làm, ⬜ chưa làm, ⏸ chờ điều kiện.

### Đoạn A — Chốt v0.2 (Automation Core)

| # | Nhánh | Loại | Dùng | Trạng thái |
|---|---|---|---|---|
| 1 | `chore/ui-components` | Dọn dẹp 5 (A12–A15) | | ✅ `c635487` |
| 2 | `chore/ledger-write-path` | Nền móng N1 | | ✅ `5fd95a6` |
| 3 | `feature/cash-transfer` | Việc tồn P1 | N1, N2 | ✅ |
| 4 | `feature/transaction-edit` | Must-Have (CRUD giao dịch) | N1, N2 | ✅ |
| 5 | `feature/transfer-pairing` (P2d) | Must-Have | N1, N3 | ✅ |
| 6 | `chore/db-migrations` | Nền móng N4 | | ✅ |
| 7 | `chore/release-readiness` | Dọn dẹp 7 (A4, A17) | | ✅ |
| 8 | `feature/debug-log-screen` | Công cụ (bản debug và dogfood) | | ✅ |
| 9 | **Dogfood 1 tuần trên máy thật** | Cổng, không phải nhánh | | ✅ 2026-11-23 (chỉ Techcombank) |
| 10 | `fix/account-identity` | Sửa lỗi tiền L1, L2; nền móng N5 | N4 | ✅ N5 (L1, L2, N-06 ⏸ chờ mẫu VCB, MoMo) |
| 11 | `fix/double-booking` | Sửa lỗi tiền L3, L4 (A5); N3 | N1, N4 | ✅ `6de7196` |
| 11b | `fix/ledger-order` | Sửa lỗi tiền N-03 | N1, N3 | ✅ |
| 12 | `release/0.2.0` | | | ✅ tag `v0.2.0` |

**2. `chore/ledger-write-path`** — một cửa ghi cho mọi nguồn (tay, thông báo, điều chỉnh).
- `book` của settlement dựng `Transaction` domain và đi qua cùng rule và cùng hàm ghi với nhập tay. Không tự dựng `TransactionEntity`.
- Model cấm `toAccountId` ở giao dịch không phải `TRANSFER`. SQL "chạm tài khoản" kiểm `type = 'TRANSFER'` cho vế `toAccountId`, khớp `Transaction.touches`.
- Không đổi hành vi. Test hiện có phải xanh nguyên.
- Lý do làm trước: bước 3, 4, 5 đều thêm người ghi mới.

**3. `feature/cash-transfer`** — thêm Chuyển vào sheet (tài khoản đích, phí).
- Sheet trở thành form giao dịch dùng chung (N2): Chi, Thu, Chuyển.
- Lý do: rút ATM là cách tiền vào ví tiền mặt; ví tiền mặt không có thông báo nên P2d không ghép được.

**4. `feature/transaction-edit`** — mở một giao dịch, sửa số tiền, ngày, tài khoản, danh mục, ghi chú; xóa mềm.
- Dùng lại form của bước 3 ở chế độ sửa. `UpdateTransactionUseCase` đã có.
- Chốt chặn tổ hợp sai (`TransactionError.InvalidTransfer`) hiện nằm trong `AddManualTransactionUseCase`. Đường sửa dựng `Transaction` ở chỗ khác nên phải dùng chung chốt chặn đó, không để `Transaction.init` ném lỗi.
- Bước 3 chưa thử trên máy thật: bàn phím số và focus ở trang phí, TalkBack đọc ô đích và ô phí, sheet cao lên ở chế độ Chuyển. Thử cùng lúc với form sửa.
- Giữ nguyên `postBalance`, `source`, `notificationLogId` khi sửa.
- `postBalance` bị xóa khi đổi tài khoản hoặc ngày.
- Lý do đặt trước dogfood: không sửa được thì không chữa được giao dịch tự bắt sai.

**5. `feature/transfer-pairing` (P2d, Module 7)** — spec `docs/superpowers/specs/2026-11-17-transfer-pairing-design.md`.
- Ghi sổ như cũ (chờ 30 giây), rồi ghép ngay trong transaction ghi dòng thứ hai: một trừ ở tài khoản A và một cộng cùng số tiền ở tài khoản B, cách nhau tối đa 30 phút (hai chiều) → một `TRANSFER`, hai dòng gốc xóa mềm với `pairedIntoId`, log `PAIRED_TRANSFER`. Chịu được máy giữ thông báo lâu (Xiaomi).
- Chỉ ghép khi bằng tiền, cả hai dòng từ thông báo và chưa bị sửa; thẻ tín dụng chỉ ghép ở phía cộng (trả nợ thẻ từ tài khoản khác). Phí nhập tay.
- Cột `toPostBalance`, `toTimestamp`: mốc số dư bên nhận, chỉ dùng khi thứ tự trong sổ khớp thứ tự thật (kiểm lúc đọc).
- Nút "Không phải chuyển khoản" trong sheet sửa tách lại hai dòng gốc; hai dòng đó không bao giờ tự ghép lại. Nhãn "Tự ghép" trên list.
- N-18: thông báo có giờ vô lý `FAILED` ngay lúc lập kế hoạch (`invalid_time`).
- Bộ so khớp nằm ở `TransferPairing.kt` (`pairingTime` là chỗ duy nhất đổi khi đọc giờ ngân hàng).

**6. `chore/db-migrations`** — bỏ `fallbackToDestructiveMigration`.
- Schema sau bước 5 là mốc gốc. Từ đây mỗi thay đổi có migration và test migration.
- Đặt ngay trước dogfood để dữ liệu thật không mất.

**7. `chore/release-readiness`** (A4, A17) — `assembleRelease` trong gate, keep rule cho Room, serialization, SQLCipher JNI; loại `app_setup.xml` khỏi backup.
- Kết quả: không cần thêm keep rule, bản release build qua R8. Lý do: `optimization.packageScope` chỉ gồm `androidx`, `kotlin`, `kotlinx`, nên R8 không đụng code của app, Dagger, SQLCipher. Nới `packageScope` thì phải thêm keep rule cho Room `_Impl`, Hilt và tên lớp worker trước.
- Chưa chạy APK release trên máy thật: bước 9 xác nhận.

**8. `feature/debug-log-screen`** — màn chỉ có ở bản debug và dogfood, xem `notification_logs` (trạng thái, lý do lỗi, rule khớp). Nội dung vẫn không ra Logcat.

**9. Dogfood** — cài bản release lên máy thật, dùng 1 tuần. Việc phải làm:
- Cài bản `dogfood` (`assembleDogfood`): giống release, ký bằng khóa debug. Bản release ký khóa Play sau này không cài đè được lên bản này.
- Gom mẫu thật (đã ẩn danh) của Techcombank vào corpus. User không có tài khoản VCB, MB, MoMo.
- Mẫu Techcombank kiểm: L3 (thông báo đăng lại, thêm dòng; A5), N-05, N-20, N-23, APK release trên máy thật.
- L1, L2, N-06 không kiểm được bằng Techcombank. Xin mẫu VCB (thẻ ghi nợ) và MoMo (nguồn ngân hàng) từ người quen, dạng ảnh chụp, che số tài khoản. Không có thì để mở, không chặn v0.2.
- App không đẩy thông báo ra ngoài thì nhập tay (D15).
- Lưu ý: bản cài ngoài Play trên Android 13+ cần "Allow restricted settings" mới cấp được quyền đọc thông báo.

**10. `fix/account-identity`** (L1, L2, nợ N-01, N-02, N-05, N-06, N-08; N5).
- Một tài khoản có nhiều định danh: số tài khoản, số thẻ, số ví. Đề xuất bảng định danh riêng thay cho một cặp cột trên `Account`; gộp tài khoản thành chuyển định danh (D13).
- Rule nói rõ 4 số cuối là của ai: tài khoản, thẻ, hay nguồn tiền của ví.
- Làm ngay (không cần mẫu ngân hàng khác): bảng định danh (D13), N-01, N-02, N-05, N-08, N-21. Thiết kế chốt trên mẫu Techcombank.
- Chờ mẫu VCB, MoMo: L1, L2, N-06. Bảng định danh phải để sẵn chỗ cho số thẻ và nguồn tiền của ví. Chưa có mẫu thì làm ở nhánh sau, không chặn bước 12.
- Màn tài khoản (bước 14) và thẻ tín dụng (bước 23) xây trên mô hình này.
- Đã làm (spec `docs/superpowers/specs/2026-11-22-account-identity-design.md`): bảng `account_identifiers` `(packageName, kind, mask)`, migration 8 → 9, rule có `maskKind`, gộp chuyển định danh và chỉ gộp cùng loại, writer chọn lại tài khoản trong transaction ghi; N-01 (phần `parseMoney`), N-02, N-05, N-08, N-21. `EncryptedDatabaseTest` qua trên máy thật (2026-11-23).

**11. `fix/double-booking`** (L3, L4; thay cho `fix/notification-text-lines`). Spec `docs/superpowers/specs/2026-11-23-double-booking-design.md`.
- Log lưu `notificationKey` (`sbn.key`), migration 9 → 10. Cùng key, cùng số tiền, chiều, 4 số cuối, cách gốc của cụm tối đa 10 phút, số dư không mâu thuẫn → đăng lại. Số dư khác nhau luôn là hai giao dịch.
- So "ứng viên với sổ" (N3): `isCoveredByAdjustment` — có dòng điều chỉnh sau log và một số dư ngân hàng nằm giữa hai mốc → log `FAILED` với `adjusted_after`, kiểm trong transaction ghi. Failed-inbox và import dùng chung hàm này; định kỳ có kiểm tra riêng (`hasAdjustmentAfter`).
- Bước 13 phải hiện cặp ngân hàng + ví `adjusted_after` thành một mục.

**11b. `fix/ledger-order`** (N-03). Spec `docs/superpowers/specs/2026-11-23-ledger-order-design.md`.
- Lệch số dư xét theo chuỗi số dư ngân hàng thay cho thứ tự thông báo: hai thông báo đến sai thứ tự không còn báo lệch giả.
- Banner không còn số tiền, chỉ nói số dư có thể lệch; nút mở sheet nhập số dư thật. App không tự tính số điều chỉnh (D16). Chênh lệch 0 thì ghi nhận, banner ẩn đến khi sổ hoặc dòng ngân hàng mới đổi.
- Số dư đầu của tài khoản mới là tạm trong 30 phút, sau đó mới khóa.

### Đoạn B — v0.3 (đủ Must-Have, báo cáo)

| # | Nhánh | Loại | Dùng | Trạng thái |
|---|---|---|---|---|
| 13 | `feature/failed-inbox` | Should-Have | N1, N2, N3 | ✅ |
| 14 | `feature/account-manage` | Must-Have | N5 | ✅ [spec](superpowers/specs/2026-11-24-account-manage-design.md) |
| 15 | `feature/category-ui` | Must-Have | | ✅ [spec](superpowers/specs/2026-11-25-category-ui-design.md) |
| 16 | `feature/merchant-normalize` | Should-Have | N1 | ✅ [spec](superpowers/specs/2026-11-25-merchant-normalize-design.md) |
| 17 | `feature/dashboard` | **Must-Have** (bản cũ ghi nhầm Should-Have) | N6 | ✅ [spec](superpowers/specs/2026-11-25-dashboard-design.md) |
| 18 | `feature/budget` | Should-Have | N6, N7 | ✅ [spec](superpowers/specs/2026-11-27-budget-design.md) |
| 19 | `feature/net-worth` | Should-Have | | ✅ [spec](superpowers/specs/2026-11-28-net-worth-design.md) |
| 20 | `feature/tags` ✅, `feature/fts-search` ✅ | Should-Have | N2 | ✅ [spec](superpowers/specs/2026-11-29-tags-search-design.md) |
| 20b | `feature/ui-v2-foundation` | UI v2 | | ✅ `d3805fb7`. Đóng N-37 (dialog và sheet vẽ trong cửa sổ chính). Đã squash trước khi đo; user còn phải đo trên máy thật trước bước 21: atrace (không khung nào quá 16 ms), IME trên sheet ở chữ 100% và 200%, Back dự đoán trên sheet và dialog (gồm sheet `EditTransaction` trong `NavDisplay`), TalkBack, bàn phím của hộp thoại thẻ (`requestFocusAfterOpen`). Nếu atrace trượt thì ghi lại N-37. [spec](superpowers/specs/2026-12-06-ui-v2-design.md), [plan](superpowers/plans/2026-12-06-ui-v2-foundation.md) |
| 20c | `feature/ui-v2-components` | UI v2 | | ✅ Đóng N-25, N-38, N-39, N-40, N-44. [plan](superpowers/plans/2026-12-07-ui-v2-components.md) |
| 20d-1 | `fix/ui-v2-gaps` | UI v2 | | ✅ Đóng N-41, N-45, N-46. [spec](superpowers/specs/2026-12-07-ui-v2-screens-design.md), [plan](superpowers/plans/2026-12-07-ui-v2-gaps.md), [plan màn hình](superpowers/plans/2026-12-07-ui-v2-screens.md) |
| 20d-2 | `feature/ui-v2-screens` | UI v2 | | ✅ [spec](superpowers/specs/2026-12-07-ui-v2-screens-design.md), [plan](superpowers/plans/2026-12-07-ui-v2-screens.md) |
| 20e | `chore/icons-filled` | UI v2 | | ✅ Đóng N-47: 12 icon viền rỗng, `ic_school`, `ic_directions_car` và `ic_error` thay bằng bản đặc (FILL 1) của Material Symbols. `card_giftcard` là alias của `redeem` trong Symbols, nên `ic_card_giftcard` dùng `featured_seasonal_and_gifts` để hai icon khác nhau |
| 20f | `chore/ds-display-additions`, `feature/overview-redesign` | UI v2 | | ✅ `f0bce9b6`, `72a6e966`. Thiết kế lại màn Tổng quan, 2 nhánh (nhánh 2–6 gộp ngày 2026-12-17). [spec](superpowers/specs/2026-12-16-overview-redesign-design.md), [plan 1](superpowers/plans/2026-12-16-ds-display-additions.md), [plan 2](superpowers/plans/2026-12-17-overview-redesign.md) |
| 21 | `release/0.3.0` | | | ✅ tag `v0.3.0` (2026-12-20). Phần đo 20b trên máy thật còn mở |

- **13. `failed-inbox`**: hộp thư thông báo lỗi trong Cài đặt: liệt kê log `FAILED` có dấu hiệu tiền (lọc quảng cáo), bấm để mở form điền sẵn (N2) thành giao dịch tay; từ khóa quảng cáo của user (ẩn, khôi phục); chấm đỏ trên tab Cài đặt và banner "N giao dịch chưa ghi được · Xem" ở danh sách giao dịch. Không có bộ dạy mẫu (đã tách sang 13b, nay ở Đoạn C). Spec `2026-11-23-failed-inbox-design.md`. Mã xong, chờ user dogfood.
- **14. `account-manage`**: tạo, sửa tài khoản; liên kết app ngân hàng + 4 số cuối (N5); `setInitialBalance` (đặt `isInitialized = true` và tính lại); gắn sao tài khoản chính (`isPrimary`); gợi ý gộp khi tài khoản tự tạo giống tài khoản cũ; nhóm tài khoản theo ngân hàng: dòng nhóm hiện tổng số dư (cộng các tài khoản cùng app, không lưu), bấm vào mở các tài khoản con, mỗi tài khoản có số dư riêng (ý user 2026-11-22).
- **15. `category-ui`**: quản lý cây 2 cấp, biểu tượng, màu.
- **16. `merchant-normalize`**: bảng `CategoryKeywordRule`; tự gán danh mục và chuẩn hóa tên cửa hàng ngay trên đường ghi sổ (N1). Đặt trước dashboard, vì giao dịch từ thông báo hiện không có danh mục thì biểu đồ theo danh mục vô nghĩa.
- **17. `dashboard`**: dựng `domain/report` (N6) rồi mới vẽ. Luật thu chi: bỏ `TRANSFER`, `ADJUSTMENT`, dòng `excludeFromAnalytics`; phí tính là chi; để sẵn chỗ cho hoàn tiền giảm chi. Biểu đồ: Vico + Compose Canvas.
- **18. `budget`**: bảng `Budget`; chi theo danh mục lấy từ N6; kết chuyển `carryOverAmount`; cảnh báo tại ngưỡng và 100%, dùng `lastAlertSentThreshold`. Dựng N7 ở đây.
- **19. `net-worth`**: đọc `AccountBalanceSnapshot`, tự kéo số dư cho tháng thiếu dòng; loại `excludeFromNetWorth`, tài khoản bỏ qua. Mã xong: thẻ trên Tổng quan và màn hình riêng có biểu đồ cột. Chưa thử trên máy thật; đo 16 ms do user (D7).
- **20. `tags`, `fts-search`**: gắn nhãn trong form (N2); `transaction_fts` (FTS4) trên `merchantName`, `note` (D1), nạp bằng trigger SQL. Màn tìm kiếm mở từ danh sách giao dịch và từ Cài đặt → Nhãn. `SearchBenchmarkTest` (instrumented) chờ user chạy trên máy thật; trượt 50 ms thì thử tùy chọn FTS4 `prefix=`.

DoD (spec mục 8): tìm kiếm dưới 50 ms và biểu đồ tài sản ròng dưới 16 ms với 50.000 giao dịch, đo trên máy thật (D7). Không chặn v0.3: `SearchBenchmarkTest` đang treo (N-30), nên đo dời sang bước 30 và phải đạt trước v1.0.

### Đoạn C — v0.4 (nghiệp vụ nâng cao, dữ liệu)

| # | Nhánh | Dùng | Ghi chú |
|---|---|---|---|
| 22 ✅ | `feature/refund` | N1, N2, N6 | Xong 2026-12-21. Spec `docs/superpowers/specs/2026-12-20-refund-design.md`, plan `docs/superpowers/plans/2026-12-20-refund.md`. `REFUND`, `refundForTransactionId`; giảm chi của danh mục gốc, không cộng vào thu |
| 23 ✅ | `feature/credit-card` | N5, bước 5 | Xong 2026-12-22. Spec `docs/superpowers/specs/2026-12-21-credit-card-design.md`, plan `docs/superpowers/plans/2026-12-21-credit-card.md`. `creditLimit`, `statementDay`, `dueDay`; trả nợ thẻ là một `TRANSFER`; dư nợ neo theo hạn mức còn lại trừ hạn mức |
| 23b ✅ | `fix/future-balance` | N1 | Xong 2026-12-22. Đóng T2, chốt D11. [spec](superpowers/specs/2026-12-22-future-balance-design.md), [plan](superpowers/plans/2026-12-22-future-balance.md). Số dư chỉ tính giao dịch tới hết hôm nay; tính lại khi sang ngày mới, kể cả lúc app đang mở |
| 24 ✅ | `feature/recurring-plan` | N1, N3, N7 | Xong 2026-12-23. [spec](superpowers/specs/2026-12-23-recurring-plan-design.md), [plan](superpowers/plans/2026-12-23-recurring-plan.md). Mỗi khoản có một dòng cho mỗi kỳ; kỳ khớp với giao dịch trong sổ thì thành đã trả, nên không ghi trùng. Chưa thử trên máy thật: nâng cấp 17→18 với SQLCipher, giờ nhắc trên Vivo/Xiaomi |
| 26 ✅ | `feature/trash-purge` | N1 | Xong 2026-12-23, làm trước 13b và 25. Đóng N-19, N-49. [spec](superpowers/specs/2026-12-23-trash-design.md), [plan](superpowers/plans/2026-12-23-trash.md). Cài đặt → Thùng rác: giao dịch, tài khoản, nhãn (không có danh mục); khôi phục một hoặc nhiều mục, hỏi trước khi số dư có thể sai; xóa cứng sau 30 ngày. Chưa thử trên máy thật |
| 26b ✅ | `feature/transaction-detail` | | Xong 2026-12-24. [spec](superpowers/specs/2026-12-24-transaction-detail-menu-design.md), [plan](superpowers/plans/2026-12-24-transaction-detail-menu.md). Chạm một giao dịch mở màn chi tiết chỉ để đọc; nhấn giữ (hoặc ⋮) mở menu: sửa, đổi danh mục, ghi hoàn tiền, không phải chuyển khoản, xóa. Form sửa chỉ còn để sửa. Sửa kèm: hoàn tiền chưa gắn không còn lọt vào báo cáo khi sửa. Chưa thử trên máy thật |
| 26c ✅ | `feature/account-detail` | | Xong 2026-12-24. [spec](superpowers/specs/2026-12-24-account-detail-design.md), [plan](superpowers/plans/2026-12-24-account-detail.md). Chạm một tài khoản mở sheet chi tiết chỉ để đọc, có nút "Xem giao dịch" mở tab Giao dịch lọc sẵn theo tài khoản đó; nhấn giữ (hoặc ⋮) mở menu: sửa, chỉnh số dư, đặt làm chính, gộp, bỏ qua, lưu trữ, xóa. Form sửa chỉ còn để sửa. Chưa thử trên máy thật |
| 26d ✅ | `feature/swipe-undo` | N1 | Xong 2026-12-24. Đóng N-61, N-63, N-64. [spec](superpowers/specs/2026-12-24-swipe-undo-design.md), [plan](superpowers/plans/2026-12-24-swipe-undo.md). Vuốt một giao dịch để xóa ở bốn danh sách; menu cũng xóa ngay; "Hoàn tác" khoảng 10 giây cho lần xóa cuối, trả sổ về đúng như trước khi xóa, và từ chối nếu có gì đã thay đổi (khi đó khôi phục từ thùng rác). Khoản chỉnh số dư và dòng phí chuyển khoản trong báo cáo không vuốt được. Thùng rác có menu của dòng. Chưa thử trên máy thật |
| 26e ✅ | `feature/transaction-row-detail` | | Xong 2026-12-25. [spec](superpowers/specs/2026-12-25-transaction-row-detail-design.md). Item giao dịch lấy nơi chi hoặc ghi chú làm tên, danh mục ở dòng hai, mỗi dòng một hàng chữ; cùng một tên ở bốn danh sách, menu, thông báo đã xóa và thùng rác. Màn chi tiết giữ phần item lược bớt. Chưa thử trên máy thật |
| 26f ✅ | `feature/analysis-tab` | N6 | Xong 2026-12-25. [spec](superpowers/specs/2026-12-25-overview-and-reports-design.md), [plan](superpowers/plans/2026-12-25-overview-and-reports-stage-1.md) (chung cho 26f–26j). Tab Báo cáo mới giữ phần phân tích theo tháng: Chi tiêu (tóm tắt, nhóm, nhịp chi, nơi chi) và Dòng tiền (ròng, thu trừ chi 6 tháng, tài sản ròng); nhớ tháng và phần đang xem khi sang tab khác. Tổng quan luôn là tháng này. Chưa thử trên máy thật |
| 26g ✅ | `feature/free-to-spend` | N6, bước 24 | Xong 2026-12-25. Đóng N-66. Spec và plan chung với 26f. Tổng quan nói còn tiêu được bao nhiêu đến hết tháng sau khi trừ các khoản định kỳ còn đến hạn, kèm mức mỗi ngày, thanh ngân sách hai phần và sheet liệt kê các khoản đó; tab Ngân sách dùng cùng mức mỗi ngày. Khoản đã trả mà xóa giao dịch thì tính lại là chưa trả ngay. Chưa thử trên máy thật |
| 26h ✅ | `feature/overview-today` | | Xong 2026-12-26. Spec và plan chung với 26f. "Cần chú ý" tối đa 4 dòng: quyền đọc thông báo bị tắt, khoản định kỳ chờ xác nhận, ngân sách danh mục, giao dịch chưa phân loại. Thẻ tài khoản cuộn ngang: các tài khoản một ngân hàng chung một thẻ, thẻ tín dụng luôn có thẻ riêng kèm ngày đến hạn; dưới cùng là tài sản ròng. Chưa thử trên máy thật |
| 26i ✅ | `feature/neutral-expense` | | Xong 2026-12-26. Spec và plan chung với 26f. Khoản chi thường giữ dấu trừ và lấy màu chữ; đỏ chỉ còn cho vấn đề: quá hạn, vượt ngân sách, chi nhanh hơn, tài sản ròng giảm, lỗi, xóa |
| 26j ✅ | `feature/hide-amounts` | | Xong 2026-12-26. Spec và plan chung với 26f. Nút con mắt ở Tổng quan ẩn mọi số tiền và nội dung thông báo ngân hàng trong app, nhớ qua các lần mở; form nhập hoặc xác nhận số tiền vẫn hiện. Bước 28 dựng khóa trên `AmountPrivacyRepository` |
| 26k ✅ | `feature/income-report` | N6 | Xong 2026-12-29. Spec chung với 26f, [plan](superpowers/plans/2026-12-29-overview-and-reports-stage-2.md) (chung cho 26k–26l). Phần Thu nhập trong tab Báo cáo: "Đã thu" so với cùng kỳ tháng trước, nguồn thu mở được danh sách giao dịch, thu 6 tháng với trung bình các tháng trước. Từ ngày cuối tháng trở đi thì so trọn với cả tháng trước. Chưa thử trên máy thật |
| 26l ✅ | `feature/category-report` | N6 | Xong 2026-12-29. Trang danh mục có thanh ngân sách, 6 tháng gần đây và chi theo danh mục con, trên danh sách giao dịch. Danh mục con chưa chi thì không hiện. Ngân sách đọc lỗi thì chỉ mất thanh ngân sách. Chưa thử trên máy thật |
| 13b | `feature/regex-sandbox` (beta) | N2 | Should-Have. Hoãn từ v0.3 (2026-12-20) để phát hành v0.3 sớm. Xem ghi chú dưới bảng |
| 25 | `feature/import-csv` → `import-xlsx` | N1, N3, N8 | Hoãn (2026-12-23). Ghi theo lô, tính lại số dư một lần; so ứng viên với sổ. Khôi phục từ thùng rác chỉ dò lại số dư đầu tạm tính cho dòng `NOTIFICATION_PARSER` (`TrashRepositoryImpl.restoreLedger`), chưa làm cho dòng `IMPORT` |
| 27 | `feature/export` → `release/0.4.0` | | Hoãn (2026-12-23). `.json` mã hóa và `.xlsx`; làm cuối để schema đã ổn định. Khi phát hành: `feed.json` phải lên `main` cùng lúc với app mới, vì bản 0.3.0 bật tự cập nhật rule sẽ ghi trả nợ thẻ thành một khoản thu và một khoản chi |

- **13b. `regex-sandbox` (beta)**: dạy mẫu cho thông báo chưa có rule: user bôi đen số tiền, số dư, 4 số cuối; app sinh regex rule `isUserCustom = true` rồi gọi `ReparseFailedLogsUseCase`. Mở từ một mục trong hộp thư lỗi. Gắn nhãn beta. Còn phải bàn: ngân hàng chưa có rule bị `NotTracked` nên không có dòng `FAILED` để dạy.

### Đoạn D — v1.0 (production)

| # | Nhánh | Ghi chú |
|---|---|---|
| 28 | `feature/app-lock` | Must-Have. `BiometricPrompt`, `FLAG_SECURE`, làm mờ ở Recent Apps. Phần ẩn số tiền qua `MoneyText` làm ở bước 26j |
| 29 | `feature/onboarding-permission` | Hướng dẫn Android 13+ và tắt tối ưu pin; thêm bước vào màn setup có sẵn; sửa nợ N-13 |
| 30 | `feature/perf` | Tính lại số dư từ tháng bị sửa (N8); báo lệch bằng truy vấn DAO; cold start dưới 1,2 giây; nhập tiền mặt dưới 0,5 giây; đo DoD tìm kiếm và tài sản ròng (D7); sửa nợ N-09, N-14, N-30 |
| 31 | Chính sách quyền riêng tư | Bắt buộc trước khi lên Google Play |
| 32 | `chore/audit` | Test đối soát: công thức số dư khớp mọi tài khoản, mọi thời điểm; chặn xóa DB khi mất khóa sau v1.0; sửa nợ N-12, N-15 |
| 33 | `release/1.0.0` | Đạt toàn bộ spec mục 5–9 |

### Đoạn E — sau v1.0 (Could-Have)

- Sao lưu Google Drive (dùng định dạng export).
- Thêm rule cho ACB, VPBank, TPBank, BIDV, VietinBank, ZaloPay, ShopeePay.
- Tách giao dịch (`isSplitParent`, `parentTransactionId`) và ngoại tệ (`originalAmount`, `exchangeRate`). Cả hai đổi công thức ở N6 và bộ tính số dư.
- Đính kèm ảnh hóa đơn.

Won't-Have trong MVP: OCR hóa đơn, sổ nợ và chia tiền nhóm, đồng bộ đa thiết bị, chứng khoán, vàng, crypto.

## 6. Sổ nợ

Một chỗ duy nhất. Mỗi dòng có nhánh sẽ sửa. Sửa xong thì xóa dòng.

### Lỗi có thể sai tiền (rà ngày 2026-11-15)

| Mã | Vấn đề | Chỗ | Sửa ở |
|---|---|---|---|
| L1 | Thẻ ghi nợ VCB: rule `vcb_card` kiểu ngân hàng, lấy 4 số cuối của thẻ và đọc "Số dư khả dụng" → tạo tài khoản thứ hai có số dư đầu bằng số dư tài khoản chính; tài sản tính hai lần. Suy từ regex, cần mẫu thật | `SystemParserRule.kt`, `AccountResolver.kt` | Bước 10 |
| L2 | MoMo trả bằng nguồn ngân hàng: 4 số cuối là của nguồn tiền → tạo ví MoMo thừa. Thông báo ngân hàng trễ quá 30 giây hoặc ngân hàng chưa có rule thì khoản chi ghi hai lần hoặc vào ví sai, không có cảnh báo. Có hai tài khoản MoMo thì thông báo nhận tiền (không có 4 số cuối) bị `ambiguous_account`. Cần mẫu thật. Ưu tiên thấp: MoMo có thể không đẩy thông báo hệ thống (D15) | `SystemParserRule.kt` (`MOMO_PAY_SOURCE`), `AccountResolver.kt` | Bước 10 |

### Nợ thiết kế (phải chốt trước nhánh dùng nó)

| Mã | Vấn đề | Sửa ở |
|---|---|---|
| T4 | Không có khóa chống trùng giữa import và sổ. Bước 11 đã dựng `isCoveredByAdjustment` (log với dòng điều chỉnh), bước 24 đã so kỳ định kỳ với giao dịch trong sổ; còn thiếu so dòng import với giao dịch thường | Bước 25 |

### Nợ nhỏ

| Mã | Vấn đề | Sửa ở |
|---|---|---|
| N-01 | Rule hệ thống chưa đọc được số dư âm (thấu chi): `MONEY` không bắt dấu `-`. `parseMoney` đã sẵn sàng | Khi có mẫu thấu chi thật (thêm `-?` vào nhóm balance, tăng version) |
| N-06 | `vcb_card` có thể đọc hạn mức thẻ tín dụng thành số dư (nợ #8 cũ) | Bước 10 |
| N-09 | `HttpParserRuleFeed` đọc chặn trên dispatcher của worker | Bước 30 |
| N-11 | Fake `FakeRuleUpdateSettingsRepository` mặc định bật tự cập nhật (thật: tắt); Konsist lách được bằng tên đầy đủ và hàm top-level trong `di` | Khi chạm tới |
| N-12 | Konsist chưa bắt `useWriterConnection { withTransaction }` và `::StorageException`; `return` trong `immediateTransaction` bỏ qua COMMIT | Bước 32 |
| N-13 | `SetupEffect.Finished` là tên sự kiện; tên ngân hàng viết cứng trong 4 file strings (nợ #5, #7 cũ) | Bước 29 |
| N-14 | `MainActivity` inject thẳng `SetupRepository`, đọc prefs trên main thread; `settleNow()` chạy mỗi `onCreate` (nợ #6 cũ) | Bước 30 |
| N-15 | Hash dòng bí mật dò ngược được OTP 6 số (nợ #4 cũ); OTA một khóa ghim, chưa xoay khóa | Bước 32 |
| N-16 | Chuỗi `ja`, `zh-rCN` do máy viết, cần người bản ngữ xem | Trước bước 33 |
| N-17 | Mục nhỏ của audit 2026-11-10: test mẫu, dependency thừa, test dùng đồng hồ thật | Bước 32 |
| N-20 | Ghép theo giờ thông báo đến máy; đọc giờ ngân hàng trong nội dung (nhóm `time`, định dạng từng ngân hàng, cột ở log, đổi `pairingTime`) | Sau bước 9 |
| N-23 | Listener chết trên Vivo/Xiaomi khi Autostart tắt: chỉ sống lại khi mở app (`rebindIfDisconnected`). Thông báo user xóa trước lúc đó thì mất, chỉ còn báo lệch số dư bắt được. Cần: màn Capture báo listener đang dừng (không chỉ quyền), hướng dẫn bật Autostart theo hãng máy | Bước 29 |
| N-24 | Nút Copy mẫu (`masked()`) chỉ che chữ số; tên người chuyển trong ghi chú vẫn lộ. Che tên chung thì phá dạng ghi chú (chữ hoa). Tạm thời: đổi tên bằng tay trước khi đưa mẫu vào corpus | Khi có cách che theo rule |
| N-26 | Mốc "đã xác nhận" (`drift_ack.xml`) lưu SHA-256 của `accountId:T:L`, không phải số dư rõ, nhưng số dư ít entropy nên đọc được file prefs (máy root) thì dò ngược được. Hướng sửa: HMAC bằng khóa Keystore, hoặc thay `L` bằng dấu vết không chứa tiền (số dòng, `updatedAt` lớn nhất) | Bước 32 |
| N-27 | Cặp ví + ngân hàng lỗi trước khi có `partner_failed` hiện thành hai mục trong hộp thư lỗi (không gộp được) | Khi có mẫu MoMo |
| N-29 | Tạo danh mục ngay từ bộ chọn trong sheet nhập tiền mặt (kiểu Money Lover), hoãn từ bước 15 | Sau bước 15 |
| N-30 | `SearchBenchmarkTest` treo trên máy thật (CPU 0%) giữa dòng 40.000 và 45.000 khi seed 50.000 dòng trong một `withWriteTransaction`; chưa rõ nguyên nhân (JDWP bị chặn, chưa có stack). Vì vậy chưa chứng minh trên SQLCipher: "dien" tìm ra "Điện" và thời gian dưới 50 ms. Đã chứng minh: migration 14 → 15 tạo FTS4 `remove_diacritics=2` chạy được | Bước 30, cùng lần đo D7 (thử seed nhỏ hơn, hoặc chia transaction) |
| N-31 | `EncryptedDatabaseTest` (androidTest) còn assert `user_version` = 9; phải là `DATABASE_VERSION` | Khi chạm tới |
| N-48 | Bước "Áp dụng cho giao dịch tương tự?" chưa có "Chọn từ ghi chú" (bôi đen đoạn chữ làm từ khóa). Trước đây ghi nhầm mã N-31 | Bước 13b |
| N-50 | Thẻ tín dụng: chưa nhắc ngày đến hạn và chưa cảnh báo khi dùng quá 70% hạn mức (dùng lại N7) | Nhánh riêng `feature/card-due-reminder` |
| N-51 | Thẻ tín dụng: thông báo trả nợ đến trễ, ngoài cửa sổ ghép, thành hai dòng rời; chưa có nút "ghép hai dòng này" bằng tay. Cũng vậy khi trả từ ngân hàng app không theo dõi: dòng thẻ vẫn là thu, nên thu của tháng bị cao, còn số dư vẫn đúng | Khi gặp thật |
| N-52 | Rule thẻ Techcombank: chưa có mẫu hoàn tiền tiếng Anh; số dư của `tcb.alert` còn nhận số bị cắt bởi dấu chấm (`...`); cần kiểm thông báo thẻ thật đầu tiên bằng "Copy mẫu" | Khi có mẫu thật |
| N-53 | Sửa hạn mức trước thông báo đầu tiên sau khi ngân hàng tăng hạn mức: banner lệch hiện nhầm; thẻ có số dư đầu còn tạm thì dư nợ lệch đúng phần chênh tới khi đối soát. Banner đã ẩn trước lúc sửa hạn mức vẫn ẩn tới thông báo sau | Khi gặp thật |
| N-54 | Ô dư nợ đầu của thẻ không gõ được dạng `0−X` khi trả dư: phải gõ số rồi thêm dấu trừ ở đầu, hoặc đối soát sau | Khi chạm tới |
| N-55 | Màn chi tiết log (`LogDetailSheet.kt`) chưa hiện hạn mức còn lại đọc được từ thông báo thẻ | Khi chạm tới |
| N-56 | Gộp một thẻ có hạn mức sai hoặc đã cũ, khi thẻ đó giữ số đọc mới nhất, cho dư nợ sai mà không có banner tới thông báo sau; phải sửa hạn mức trước khi gộp | Khi gặp thật |
| N-57 | Sheet sửa ngân sách mở qua nửa đêm cuối tháng: lưu thì sheet đóng, không báo gì, mất hạn mức vừa gõ (`NotCurrentMonth`). `BudgetEditViewModel` lấy tháng qua tham số mặc định đọc đồng hồ của `ObserveBudgetMonthUseCase` | Khi chạm tới |
| N-58 | Đổi múi giờ khi app đang mở: "hôm nay" đổi ngay nhưng danh sách giao dịch và báo cáo vẫn nhóm theo ngày của múi giờ cũ tới khi dữ liệu thay đổi; số dư theo tháng cũng giữ ranh giới tháng cũ tới lần tính lại sau | Khi chạm tới |
| N-59 | `notification_logs` không bao giờ được dọn: `rawText` giữ mãi trên máy. Khi dọn không được làm mất `transactions.notificationLogId`: thùng rác nhận ra chuyển khoản đã tách nhờ "dòng `NOTIFICATION_PARSER` không có log" (`TrashDao`) | Trước v1.0 |
| N-60 | Số dư đầu còn tạm tính (`provisionalStart`): một dòng thông báo không có số dư làm app thôi nối chuỗi số dư. Nếu hai thông báo có số dư lại lệch thứ tự thì số dư đầu có thể sai tới lần đối soát | Khi gặp thật |
| N-65 | Sheet trả lời khoản định kỳ (`PeriodAnswerSheet.kt`) chưa đặt tên giao dịch bằng `transactionTitle`: khoản không có nơi chi và ghi chú hiện "Chưa phân loại" dù có danh mục, chuyển khoản có nơi chi hiện nơi chi. State của sheet chưa có danh mục | Khi chạm tới sheet này |
| N-67 | Tổng quan đọc bảng giao dịch bằng ba luồng riêng (báo cáo, ngân sách cùng khoản định kỳ, gần đây), Báo cáo bốn, trang danh mục hai. Không làm sai "còn tiêu được", chỉ tốn công đọc. Khi chưa đặt ngân sách, số đã chi và dòng khoản sắp đến hạn có thể lệch nhau trong chốc lát, không trừ vào nhau. Sửa: một lần đọc chung cho cả màn | Bước 30, cùng N8 |
| N-34 | `BudgetAlertWatcher` dừng hẳn khi luồng `observeChanges` ném `StorageException` một lần: hết cảnh báo ngân sách tới khi app khởi động lại, không thử lại. App scope không có `CoroutineExceptionHandler` | Nhánh riêng `fix/budget-alert-retry`, trễ nhất bước 30 |

## 7. Quyết định

### Đã chốt

| Mã | Nội dung |
|---|---|
| D2 | Khóa SQLCipher: 32 byte ngẫu nhiên, bọc bằng Android Keystore (AES-GCM), không bắt sinh trắc học. DB và khóa bọc loại khỏi Auto Backup |
| D3 | `targetSdk` 37 (spec ghi 35) |
| D4 | Corpus tổng hợp ~60 mẫu làm baseline; chỉ tiêu 98% thật đo trên mẫu dogfood Techcombank (sửa 2026-11-22: không có mẫu VCB, MB, MoMo). Ghi chú v0.2: rule VCB, MB, MoMo chưa kiểm trên mẫu thật |
| D6 | Hilt |
| D8 | Room 3, Navigation3 |
| D9 | Ngôn ngữ: `vi` (mặc định), `en`, `zh-rCN`, `ja`. Màn chọn ngôn ngữ trong app chưa làm |
| D10 | Mất khóa Keystore: xóa DB và khóa bọc, tạo DB rỗng. Chi tiết từng loại lỗi ở `roadmap-history.md` |
| D11 | Giao dịch ngày tương lai không tính vào số dư hiện tại; số dư tính tới hết hôm nay. [spec](superpowers/specs/2026-12-22-future-balance-design.md) |
| D12 | P2d: ghép sau khi ghi, cửa sổ 30 phút hai chiều; chỉ ghép khi bằng tiền; phí nhập tay |
| D13 | Định danh tài khoản: bảng riêng `account_identifiers` `(packageName, kind, mask)`, kind `ACCOUNT`/`CARD`/`WALLET`; rule khai `maskKind`, null thì suy từ `accountType`. Chốt 2026-11-22, spec `2026-11-22-account-identity-design.md` |
| D15 | App không đẩy thông báo hệ thống (chỉ báo trong app, như MoMo theo quan sát của user 2026-11-22) thì user nhập tay. Không tìm cách bắt khác. Rule MoMo giữ nguyên, chưa kiểm trên mẫu thật |
| D14 | Failed-inbox ở v0.3 (bước 13), để v0.2 chỉ gồm Must-Have. Chốt 2026-11-23 |
| D1 | FTS4 (chốt 2026-11-29): test Room chạy trên Robolectric, SQLite ở đó không chắc có FTS5; FTS4 chạy giống nhau ở test và trên máy. Bộ tách từ `unicode61` với `remove_diacritics=2`; chữ "đ" tự gấp bằng trigger (spec `2026-11-29-tags-search-design.md`) |
| D16 | App không tự tính số tiền điều chỉnh; banner lệch số dư hỏi số dư thật (spec `2026-11-23-ledger-order-design.md`) |

### Còn mở

| Mã | Câu hỏi | Đề xuất | Chốt trước |
|---|---|---|---|
| D5 | XLSX cùng lúc với CSV? | CSV trước | Bước 25 |
| D7 | Ai chạy benchmark trên máy thật? | User, ở bước 30. `SearchBenchmarkTest` đã có, đang treo (N-30) | Bước 30 |

## 8. Đã xong

Chi tiết từng nhánh: `docs/roadmap-history.md` và `git log dev`.

| Phase | Nhánh | Commit trên `dev` |
|---|---|---|
| P0 | `gradle-catalog`, `quality-gate`, `app-shell`, `mvi-base` | xong 2026-11-02 |
| P1 | `db-schema`, `db-encryption`, `balance-engine`, `transaction-crud` | xong 2026-11-04 |
| P1 | `account-crud` | `443a03a` |
| P1 | `category-seed` | `2b2fa6f` |
| P1 | `design-system` | xong 2026-11-03 |
| P1 | `cash-entry` (Chi, Thu, Tile, Shortcut) | `7ee3df0` |
| P1 | `reconciliation` | `0629eb5` |
| P1 | `transaction-list` | `7d66551` |
| P1 | `reimbursement-flag` | `58dcfbd` |
| P2a | `notif-capture` | `1f03be2` |
| P2b-1 | `parser-engine` (12 rule; corpus VCB, MB, MoMo 100%) | `29a94e2` |
| P2b-2 | `rule-ota` (ký ECDSA, mặc định tắt) | `2956fae` |
| P2c | `account-dedup-balance` | `c5ea2b5` |
| P2c | `account-merge-ignore` | `0e68c87` |
| Dọn dẹp 1 | `fix/balance-adjust` (A1, A3) | `991301c` |
| Dọn dẹp 2 | `fix/settle-stuck-logs` (A2, A7) | `92cf798` |
| Dọn dẹp 3 | `chore/domain-account-rules` (A8, A9, A11, A20) | `03b3f1b` |
| Dọn dẹp 6 | `chore/test-hygiene` (A18, A19) | `7eb1b2e` |
| R1 | Thư mục theo vai trò cho domain và data | `f53ef23` |
| R2 | `TransactionRunner`, `StorageException` | `8396d68` |
| R3–R6 | Lỗi có kiểu (`Outcome`) cho danh mục, tài khoản, giao dịch, thông báo | `c8b3f06`, `2431e59`, `fb12678`, `8a6c77e` |
| | Test rollback khi tràn số cho mọi đường ghi | `57e9fa4` |
| Dọn dẹp 4 | `chore/ui-overlay-api` (A10, A6, A16) | `97278c5` |
| Dọn dẹp 5 | `chore/ui-components` (A12–A15) | `c635487` |
| Bước 2–8 | ghi sổ một đường, Chuyển, sửa giao dịch, P2d, migration, release-readiness, màn log | xem `git log dev` |
| Bước 10 | `fix/account-identity` (N5) | `7383c9d` |
| Bước 11 | `fix/double-booking` (L3, L4) | `6de7196` |
| Bước 11b | `fix/ledger-order` (N-03) | `25492b9` |
| Bước 12 | `release/0.2.0` | `main`: `b1d5f49` (PR #3); `dev`: `efd59a9` |
| Nợ N-42, N-43 | `fix/overlay-back` (Back lúc hộp thoại đang đóng, test overlay) | ✅ đã gộp vào dev |

Ghi chú vận hành còn hiệu lực:
- Feed rule `rules/v1/feed.json` ký ECDSA P-256; khóa riêng ở `~/.finote/finote-rules.pem` (ngoài repo). Ký lại: `testDebugUnitTest --tests '*RuleFeedSigningTool*' -PsignRuleFeed=true`. Feed phải lên `main` cùng hoặc trước bản phát hành đầu có OTA.
- Test Room dùng DB không mã hóa; mã hóa kiểm bằng instrumented test.
- Có remote `origin`: phát hành theo release flow mới ở `docs/git-workflow.md` (PR vào `main`, tag sau khi PR merge).
