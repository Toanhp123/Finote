# Brief: thiết kế lại màn Tổng quan (Overview) và 8 thành phần design system

2026-12-11 · @Toàn

Đây là đầu vào để phiên Claude Code của repo Finote rà soát với code, rồi đi theo quy trình của repo (brainstorming → spec → review 2 vòng → plan → review 2 vòng → `coder` → `reviewer`). Nó chưa phải spec đã chốt. Nền: nhánh `dev` @ `566a1ad`. Mock tương tác: [Màn Tổng quan, bản đề xuất](https://claude.ai/artifact/Um5x89WMUKsWbEeiWfT2iK).

Ký hiệu:

- **[Code]**: đọc từ code tại `566a1ad`. Claude Code cần xác nhận lại.
- **[Đề xuất]**: thiết kế mới, chưa có trong code. Được phép phản biện.
- **[Cần kiểm]**: chưa chắc; phải đọc code hoặc thử trước khi tin.
- **[Hỏi Toàn]**: chỉ Toàn quyết được.

## 0. Cách dùng tài liệu này

Đặt file Markdown vào repo, ví dụ `docs/briefs/2026-12-11-overview-redesign-brief.md`, rồi mở một phiên Claude Code mới và gửi:

```text
Đọc @docs/briefs/2026-12-11-overview-redesign-brief.md.

Bước 1, chỉ đọc, không sửa code: rà từng mục [Code] với code thật trên dev. Trả về một bảng: mục, đúng/sai/khác, bằng chứng (file:dòng). Rồi liệt kê mọi chỗ trong mục 4 đến 6 mà builder sẽ phải đoán. Dùng reviewer (mode spec, round 1), không dùng general-purpose.

Bước 2: các câu [Hỏi Toàn] đã chốt ở mục 9; chỉ hỏi tôi những gì bước 1 thấy còn mở, mỗi lần một câu, có lựa chọn.

Bước 3: chạy superpowers:brainstorming với brief này và câu trả lời của tôi, viết spec vào docs/superpowers/specs/, chạy vòng review 2 lượt như CLAUDE.md. Chưa viết code.
```

Vì sao làm vậy, theo hướng dẫn chính thức của Anthropic:

- Nói rõ cái Claude không tự thấy được từ code: lý do thiết kế, quy tắc, điều đã chốt.
- Cho Claude một phép kiểm trả về đúng/sai (test, `qualityGate`, ảnh screenshot so với mock) và đòi bằng chứng: lệnh đã chạy và kết quả, ảnh đã mở.
- Spec viết trước, build ở phiên mới, review đối chiếu với spec và bỏ qua chuyện phong cách.

## 1. Mục tiêu và lý do

Mục tiêu: màn Tổng quan trả lời trong 3 giây câu "tháng này mình còn tiêu được bao nhiêu, có gì cần xử lý không", rồi mới đến phân tích.

Vấn đề hiện tại [Code + đánh giá]:

- Ngân sách đã có trong app (`domain/budget`) nhưng `ui/overview/` không đọc ngân sách nào.
- Thẻ nhịp chi chỉ có đường cong và một câu %, không có mốc ngân sách, không có nhãn ngày.
- Chỉ có một tháng, không thấy xu hướng nhiều tháng.
- Ngoài thẻ chính, gần như mọi chữ là caption xám nhỏ; mức tăng giảm chỉ là chữ màu; biểu đồ không có nhãn hay cách đọc số.
- Nhóm hiện 5 dòng (`TOP_BUCKETS = 5`), nơi chi hiện 5 dòng (`TOP_MERCHANTS = 5`): màn dài.

Ba vai để kiểm thiết kế. Đây là đóng vai dựa trên tính năng hiện có, không phải dữ liệu người dùng thật.

- **Minh, mới đi làm, có đặt ngân sách:** mở app buổi trưa để biết tối nay tiêu được bao nhiêu. Cần số "còn tiêu được" to nhất, trên cùng.
- **Lan, lo chi tiêu gia đình, trả tiền mặt, chưa đặt ngân sách:** ghi tay nhiều lần mỗi ngày. Cần nút ghi gần ngón cái, và màn vẫn đủ ý khi không có ngân sách.
- **Tuấn, làm tự do, thu nhập không đều:** cần thấy tháng nào chi vượt thu, và nhóm nào tăng bao nhiêu tiền.

## 2. Phạm vi

Trong phạm vi: màn `ui/overview/`; 8 thành phần mới hoặc mở rộng trong `ui/common/component/`; use case mới cho dữ liệu; chuỗi mới trong cả 4 `strings.xml`; cập nhật `docs/design-system.md`.

Ngoài phạm vi: đổi màn Ngân sách, Giao dịch, Tài sản ròng (chỉ thêm lối đi tới); đổi Room schema (nếu cần cột mới thì dừng lại và hỏi); widget, thông báo, onboarding.

## 3. Hiện trạng đọc từ code [Code]

| Thứ | Ở đâu | Ghi chú |
|---|---|---|
| State | `OverviewContract.kt`: `OverviewState(month, currentMonth, hasTransactions, report: MonthReport?, categoriesById, isBucketListExpanded, netWorth: NetWorthCardUi)` | `NetWorthCardUi` = `Loading`, `Hidden`, `Shown(total, change)` |
| Intent | `Resumed`, `PreviousMonth`, `NextMonth`, `ToggleBuckets`, `RetryClicked`, `NetWorthClicked`, `BucketClicked(filter)`, `MerchantClicked(name)` |  |
| Effect | `OpenNetWorth`, `OpenReport(month, filter)`, `LoadFailed` |  |
| ViewModel | `OverviewViewModel.kt` (246 dòng) | Đã có `@Suppress("LongParameterList")`; retry, same-key reload |
| Use case đang dùng | `ObserveMonthReportUseCase(month)`, `ObserveHasTransactionsUseCase`, `ObserveCategoriesUseCase`, `ObserveNetWorthUseCase(currentMonth)` | Báo cáo tháng đọc `input(month - 1, month)` |
| Báo cáo tháng | `MonthReport(income, expense, net, buckets, merchants, expenseByCategory, pace, hasFutureRows)` | `Pace(percent, thisMonth, lastMonth)` cộng dồn theo ngày |
| Tính toán | `ReportCalculator.kt`: `monthReport`, `rows(input, month, filter)`, `totals` | `TOP_MERCHANTS = 5` |
| Ngân sách | `ObserveBudgetMonthUseCase(month)`; `BudgetMonth(total: BudgetStatus?, categories)`; `BudgetStatus(spent, carry, available, state, percent, remaining)` | Chưa dùng ở Overview |
| Giao dịch | `ObserveTransactionListUseCase(accountId, pendingOnly)` → `List<TransactionDay>` |  |
| Tài sản ròng | `NetWorthMonth(month, total, change)` | Theo tháng, không có số theo ngày |
| Màn | `OverviewScreen.kt` (384 dòng; giới hạn 400) | Top bar có nút +, `ActionButtons`, `PaceCard`, `BucketList`, `MerchantList` |
| Thẻ chính | `BalanceHeroCard(label, amount, income, net, month, footer)` | Chưa có chỗ cho ngân sách |
| Biểu đồ | `FinoteLineChart(series, dayCount, contentDescription, today)`; `ChartLine { Primary, Muted }`; `FinoteColumnChart(columns)` | Vico. Biểu đồ không vẽ số tiền |
| Scaffold | `FinoteScaffold(topBar, bottomBar, isBottomBarVisible, snackbarState, content)` | Không có slot nút nổi |
| Test | `OverviewScreenshots.kt`; ảnh mẫu trong `app/src/screenshotTestDefaultDebug/` | `qualityGate` gồm spotless, detekt, lint, unit, screenshot, assemble |

## 4. Màn sau thiết kế lại [Đề xuất]

Khung giữ nguyên [Code]: `FinoteLargeTopBar`, `MonthSwitcher` dính dưới top bar, `LazyColumn` cách khối `xl`, lề `lg` vẽ một lần, `FinoteNavBar`.

| # | Khối | Thành phần | Dữ liệu | Ẩn khi |
|---|---|---|---|---|
| 1 | Còn tiêu được | `BalanceHeroCard` + slot `budget` mới + `NetWorthFooter` (+ `FinoteDeltaChip`, `FinoteSparkline`) | `MonthReport`, `BudgetMonth.total`, `NetWorthCardUi` | Không ẩn |
| 2 | Cần chú ý | `FinoteSection` (+ nút tiêu đề) + `BudgetRow` + `FinoteListRow` | Nhóm có `state != NORMAL`; số chưa phân loại | Không có mục |
| 3 | Nhịp chi | `PaceCard` + `FinoteStatPair` + `FinoteDeltaChip` + `FinoteLineChart` | `Pace`, `BudgetMonth.total.available` | Không có giao dịch |
| 4 | Chi theo nhóm | `BucketList` (top 3) + `FinoteShareBar` + `FinoteDeltaChip` | `buckets`, mức đổi cùng kỳ | Không có chi |
| 5 | Giao dịch gần đây | `FinoteSection` + `TransactionRow` | `ObserveTransactionListUseCase` | Không có giao dịch |
| 6 | Thu trừ chi 6 tháng | `FinoteColumnChart` (chọn cột) + dòng đọc số | Thu, chi 6 tháng | Ít dữ liệu [Hỏi Toàn] |
| 7 | Nơi chi nhiều nhất | `MerchantList` (top 3) + `ViewAllRow` | `merchants` | Không có nơi chi |
| — | Nút nổi Ghi chi tiêu | `FinoteFab` qua slot `FinoteScaffold` |  | Tháng cũ? [Hỏi Toàn] |

Bỏ nút + trên top bar và hàng `ActionButtons`. "Chuyển tiền" vào màn thêm giao dịch [Cần kiểm].

**Khối 1, thẻ chính.** Có ngân sách tổng: nhãn "Còn tiêu được", số `remaining` cỡ `amountLarge` (âm thì "Đã vượt", màu `expense` [Hỏi Toàn]); caption "Khoảng X mỗi ngày" = `remaining / số ngày còn lại kể cả hôm nay`, làm tròn xuống nghìn, ẩn khi `remaining <= 0`; `FinoteProgressBar(fraction = spent / available, tone theo state, marker = hôm nay / số ngày)`; caption "Đã dùng P% ngân sách Y · Vạch = hôm nay" (`budget_marker_hint` có sẵn). Không có ngân sách: giữ "Đã chi", thêm dòng "Đặt ngân sách tháng". Tháng cũ: bỏ "mỗi ngày" và marker. Chân thẻ đổi chữ thành "Tài sản ròng hôm nay", thêm `FinoteDeltaChip` và sparkline 6 tháng.

**Khối 2, Cần chú ý.** Tối đa 3 dòng: nhóm `OVER`, nhóm `WARNING` theo `percent` giảm dần, rồi "N giao dịch chưa phân loại" (mở `OpenReport(month, ReportFilter.Uncategorized)`). Nút tiêu đề "Ngân sách ›". Không có mục thì ẩn cả khối.

**Khối 3, Nhịp chi.** Có ngân sách: "Chi nhanh hơn (chậm hơn) nhịp ngân sách X", nhịp = `available × hôm nay / số ngày`. Không có ngân sách: giữ câu % hoặc đổi sang số tiền [Hỏi Toàn]. `FinoteStatPair` "Tháng này" + chip, "Cùng kỳ tháng trước". Biểu đồ thêm `ChartLine.Budget` và nhãn ngày 1, 15, cuối tháng.

**Khối 4, Chi theo nhóm.** `TOP_BUCKETS` 5 → 3, giữ mở và thu gọn tại chỗ. `FinoteShareBar` gồm mọi nhóm, caption "N nhóm, 3 nhóm đầu chiếm P%". Mỗi dòng: số tiền, "P%" + chip ▲/▼ số tiền so với cùng kỳ.

**Khối 5, Giao dịch gần đây.** 3 dòng mới nhất mọi tài khoản + "Xem tất cả (N)" mở tab Giao dịch. Chỉ hiện ở tháng hiện tại [Hỏi Toàn].

**Khối 6, Thu trừ chi 6 tháng.** Mỗi cột là `income - expense` một tháng; tháng đang xem là cột cuối. Câu chính nói tháng nào chi nhiều hơn thu. Chạm cột: cột chọn tô `primary` (âm thì `expense`), dòng đọc số ghi tháng, số ròng, "Thu X · Chi Y". Mặc định chọn tháng đang xem.

**Khối 7, Nơi chi nhiều nhất.** Hiện 3, mở thêm tới 5. Dòng phụ "x lần trong tháng" cần thêm `count` vào `MerchantTotal` [Hỏi Toàn].

| Trạng thái | Yêu cầu |
|---|---|
| Đang tải | Hero tự vẽ skeleton, rồi `FinoteSkeletonList` 3 dòng |
| Chưa có giao dịch | Giữ `emptyItems`; nút nổi vẫn hiện |
| Chưa đặt ngân sách | Hero "Đã chi" + "Đặt ngân sách tháng"; khối 2 chỉ còn chưa phân loại; không có đường ngân sách |
| Tháng cũ | Không có "mỗi ngày", không có marker |
| Lỗi tải tháng mới | `FinoteErrorState` (giữ nguyên) |
| Tải lại cùng tháng lỗi | Giữ dữ liệu, snackbar (giữ nguyên) |
| Tối, cỡ chữ 200% | Có screenshot `@FinotePreviews`; không cắt số tiền |

## 5. Thành phần mới cho design system [Đề xuất]

Mọi thành phần theo "Add a token or a component" trong `docs/design-system.md`: một file đúng nhóm, chỉ dùng token, có `@FinotePreviews` và `@PreviewTest`, chuỗi từ `strings.xml`. API dưới đây là bản nháp.

| Thành phần | Nhóm | API nháp | Quy tắc chính |
|---|---|---|---|
| A. `FinoteDeltaChip` | `display/` | `(amount: Long?, percent: Int?, tone: DeltaTone)`; `DeltaTone { Good, Bad, Neutral }` | Viên `full`, cao 24, nền tone 12%; tone theo nghĩa, không theo dấu; không bấm được; luôn có mũi tên và dấu |
| B. `FinoteStatPair` | `finance/` | `(first: StatItem, second: StatItem)`; `StatItem(label, amount, kind, swatch, badge)` | Hai cột, số cỡ `amountMedium` qua `MoneyText`; cỡ chữ 200% xuống hai dòng |
| C. `FinoteShareBar` | `display/` | `(segments: List<ShareSegment(value, colorArgb)>, contentDescription)` | Cao 12 hoặc `barHeight` 6 [Hỏi Toàn]; khe 2dp; bỏ phần `<= 0`; một node semantics |
| D. `FinoteLineChart` mở rộng | `display/` | `xLabels: List<Int>`, `ChartLine.Budget` | Nhãn `labelSmall`; Budget chấm tròn màu `colors.warning.color`; giữ cao 160 [Cần kiểm Vico] |
| E. `FinoteColumnChart` mở rộng | `display/` | `selectedIndex: Int?`, `onSelect: ((Int) -> Unit)?` | Dòng đọc số nằm ngoài biểu đồ; vùng chạm 48dp, `Role.Button`, `selected` [Cần kiểm Vico] |
| F. `FinoteSparkline` | `display/` | `(points: List<Long>, tone: DeltaTone, contentDescription)` | 56×24, nét 2, không trục; ít hơn 2 điểm thì không vẽ |
| G. `FinoteSection` mở rộng | `display/` | `action: SectionAction?`; `SectionAction(label, onClick)` | Chữ `primary` + chevron, vùng chạm 48, không làm hàng cao thêm |
| H. `FinoteFab` + slot | `control/`, `layout/` | `FinoteFab(text, iconRes, onClick)`; `FinoteScaffold(floatingAction)` | Cao 56, góc 16, `primaryContainer`, viền hairline, không bóng; chừa khoảng trống cuối danh sách |

Sau khi thêm, cập nhật bảng "Components" và "Usage rules" trong `docs/design-system.md`.

## 6. Dữ liệu và ViewModel [Đề xuất]

- **Ngân sách:** gọi `ObserveBudgetMonthUseCase(month)`. [Code] hàm này gọi `EnsureBudgetMonthUseCase` khi `month` là tháng hiện tại (`ObserveBudgetMonthUseCase.kt:34`); [Cần kiểm] việc ghi đó an toàn khi hai màn cùng gọi. Lỗi ngân sách chỉ ẩn phần ngân sách.
- **Mức đổi theo nhóm:** báo cáo tháng đã đọc tháng trước, nên tính thêm `bucketsSamePeriodLastMonth` trong `ReportCalculator.monthReport` mà không thêm truy vấn. "Cùng kỳ" như `Pace`; tháng cũ so cả tháng [Hỏi Toàn].
- **Thu trừ chi 6 tháng:** use case mới `ObserveMonthTotalsUseCase(month, count = 6)` dựa trên `ObserveReportInputUseCase(from, toInclusive)`. Test: tháng đang xem khớp `MonthReport`.
- **Sparkline tài sản ròng:** 6 tháng từ `ObserveNetWorthUseCase`. Không thêm số dư theo ngày trong đợt này.
- **Gần đây và chưa phân loại:** lấy 3 giao dịch đầu từ `ObserveTransactionListUseCase(null, false)` [Cần kiểm: có tải cả lịch sử không]; đếm chưa phân loại qua `rows(..., ReportFilter.Uncategorized)` hoặc thêm `uncategorizedCount` vào `MonthReport`.
- **Giới hạn kiến trúc:** tách mỗi khối thành file trước khi thêm (màn đang 384/400 dòng); gộp use case thành `ObserveOverviewUseCase` hay giữ riêng [Hỏi Toàn / `architect`]; `toString()` không lộ số tiền hay tên nơi chi.

## 7. Thứ tự làm, chia nhánh nhỏ [Đề xuất]

Theo `docs/git-workflow.md`. Mỗi nhánh tự xanh `qualityGate`, có ảnh screenshot đã mở xem.

1. `chore/ds-display-additions`: DeltaChip, StatPair, ShareBar, Sparkline + preview + screenshot + doc.
2. `chore/ds-chart-additions`: nhãn ngày, `ChartLine.Budget`, chọn cột.
3. `chore/ds-fab-section-action`: `FinoteFab`, slot scaffold, action của `FinoteSection`; chuyển `BudgetRow` sang `common/component/finance/`.
4. `feature/overview-data`: ngân sách, mức đổi theo nhóm, `ObserveMonthTotalsUseCase`, chưa phân loại, gần đây. Test JVM trước, chưa đổi UI.
5. `feature/overview-redesign`: tách file, khối 1–3, nút nổi, bỏ `ActionButtons` và nút +, top 3.
6. `feature/overview-trend`: khối 4–7, sparkline.

## 8. Tiêu chí nghiệm thu

Hành vi:

- Có ngân sách tổng: số to nhất là "Còn tiêu được", bằng `BudgetStatus.remaining`.
- Không có ngân sách: hero "Đã chi" và dòng "Đặt ngân sách tháng" mở màn sửa ngân sách.
- "Cần chú ý" tối đa 3 dòng, đúng thứ tự; không có mục thì không hiện.
- Nhóm và nơi chi hiện đúng 3 dòng khi gập; "Xem tất cả (N)" đúng N.
- Chạm một cột 6 tháng: dòng đọc số đổi đúng tháng; TalkBack đọc tháng và số.
- Không có nút + trên top bar, không có hàng hai nút; nút nổi mở màn thêm chi tiêu.
- Không có số tiền nào vẽ bên trong biểu đồ.

Test (bằng chứng là tóm tắt JSON của `gradle-run`):

- Unit test `ReportCalculator` cho mức đổi cùng kỳ (hoàn tiền, tháng 31 so với 30 ngày, tháng 2).
- Unit test `ObserveMonthTotalsUseCase` khớp `MonthReport`.
- ViewModel test (`runTest`, Turbine): có/không ngân sách, lỗi ngân sách, chọn cột, toggle, retry.
- Screenshot sáng, tối, cỡ chữ 2 cho từng thành phần mới và cho Overview ở 5 trạng thái.
- Đã mở xem mọi PNG mới hoặc đổi, đối chiếu với mock.
- `qualityGate` xanh trước khi squash vào `dev`.
- "Screen checklist" trong `docs/design-system.md` toàn có.

Review: `reviewer` đối chiếu diff với spec đã chốt, báo thiếu sót về đúng sai, bỏ qua chuyện phong cách.

## 9. Câu hỏi đã chốt

Toàn đồng ý cả 9 câu ngày 16/12/2026. Các mục [Hỏi Toàn] ở trên theo đúng các câu trả lời này.

1. Ngân sách âm: ghi "Đã vượt X" (số dương, màu `expense`), giống chữ "Vượt" của màn Ngân sách (`budget_word_over`).
2. Không có ngân sách: câu nhịp chi giữ % như hiện tại (`overview_pace_up`), không thêm chuỗi.
3. Thanh dưới mỗi nhóm: giữ `primary` (`ProgressTone.Normal`); màu nhóm chỉ dùng ở `FinoteShareBar`.
4. "Giao dịch gần đây": chỉ hiện khi xem tháng hiện tại.
5. Nút nổi: luôn hiện, cả ở tháng cũ, không ẩn khi cuộn.
6. Biểu đồ 6 tháng: ẩn khi dưới 2 tháng có giao dịch.
7. "x lần trong tháng" ở nơi chi: không làm đợt này; không đổi `MerchantTotal`.
8. Use case: giữ riêng từng cái, dùng `@Suppress("LongParameterList")` đã có.
9. Bỏ "Chuyển tiền" khỏi Overview: đồng ý; màn ghi chép (`cashentry/component/TypeRow.kt`) đã có lựa chọn `TRANSFER`.

## 10. Rủi ro và chỗ cần kiểm

- Vico có hỗ trợ chọn cột và nhãn trục như mô tả không.
- `ObserveBudgetMonthUseCase` ghi dữ liệu khi đọc tháng hiện tại.
- Đọc toàn bộ danh sách giao dịch chỉ để lấy 3 dòng có thể chậm.
- Ảnh screenshot mẫu làm trên Windows có thể lệch trên CI Linux.
- Chuỗi mới phải có ở cả 4 ngôn ngữ; số tiền luôn qua `MoneyText`.

## 11. Nguồn và tài liệu liên quan

- [Màn Tổng quan, bản đề xuất (mock)](https://claude.ai/artifact/Um5x89WMUKsWbEeiWfT2iK)
- [Đánh giá màn Tổng quan, 7 đề xuất](https://claude.ai/artifact/3jV1FZZxy1bD6cYucAxtEa)
- [Best practices for Claude Code](https://code.claude.com/docs/en/best-practices)
- [Claude Code best practices, Anthropic Engineering](https://www.anthropic.com/engineering/claude-code-best-practices)
- Trong repo: `docs/design-system.md`, `docs/architecture.md`, `docs/git-workflow.md`, `docs/superpowers/specs/2026-11-25-dashboard-design.md`, `2026-11-27-budget-design.md`, `2026-12-09-design-system-v3-design.md`.
