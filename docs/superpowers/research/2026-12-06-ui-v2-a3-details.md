# UI v2 — hướng A3: nghiên cứu chi tiết

Ngày: 2026-12-06. Tiếp theo [khảo sát thị trường](2026-12-06-ui-v2-market-research.md). User chốt **A3**: Editorial Clean (kiểu Copilot, Wise), thanh điều hướng gắn đáy có nhãn, không blur ở thanh điều hướng. v2 gồm cả phần nhìn và thao tác, nhưng thao tác hiện ổn: trọng tâm là hoàn thiện UI.

Nguồn: dữ liệu `ui-ux-pro-max` (Google Fonts, palette, chart, UX), bài về typography fintech (tabular figures), xu hướng fintech 2026 (WANDR), mockup Gemini `.superpowers/brainstorm/finote-ui-1796491480/`, code theme hiện tại. Mục nào ghi **cần kiểm** thì chưa xác minh.

## 1. Chữ (typography)

Hiện tại: `FinoteTypography.material = Typography()` (Roboto mặc định). Số tiền có `tnum`, ký hiệu ₫ to bằng số.

**Ràng buộc riêng của Finote:**
- Font phải có bộ **tiếng Việt** đầy đủ dấu, và glyph **₫** (U+20AB).
- Phải có **tabular figures** (`tnum`), vì số tiền xếp cột.
- App có `zh-rCN`, `ja`: chữ Hán và Kana tự rơi về font hệ thống (Noto CJK). Font Latin mới chỉ cần đẹp khi đứng cạnh chúng.
- Local-first: **đóng gói font trong APK** (`res/font`), không dùng Downloadable Fonts (cần Play Services, lần đầu cần mạng).

**Ứng viên có bộ tiếng Việt** (theo dữ liệu Google Fonts):

| Font | Kiểu | Biến thiên (variable) | Ghi chú |
|---|---|---|---|
| **Inter** | Neo-grotesk, trung tính | Có (wght, opsz) | Chuẩn fintech (Wise, Revolut dùng chữ tương tự). Có `tnum`, có ₫. Đọc tốt ở cỡ nhỏ |
| **Be Vietnam Pro** | Neo-grotesk | Không (file tĩnh từng độ đậm) | Thiết kế bởi người Việt (Lâm Bảo), dấu tiếng Việt đặt rất chuẩn. `tnum`: **cần kiểm** |
| **Plus Jakarta Sans** | Geometric, mềm | Có | Hiện đại, hơi "startup". `tnum`: **cần kiểm** |
| **Manrope** | Geometric | Có | Số đẹp, có `tnum`. ₫: **cần kiểm** |
| IBM Plex Sans | Grotesk, nghiêm | Có | Hơi "doanh nghiệp" |

Loại vì không có tiếng Việt: DM Sans, Figtree, Geist, Outfit, Sora, Onest.

**Đề xuất:** Inter cho tất cả, hoặc Be Vietnam Pro nếu muốn bản sắc Việt rõ hơn. Chỉ đóng gói 3 độ đậm (400, 500/600, 700). Một file variable khoảng vài trăm KB. Dùng một họ font cho cả tiêu đề và thân bài: app dày số liệu không cần cặp font.

**Thang chữ đề xuất** (giữ tên `FinoteTheme.typography`):

| Vai trò | Cỡ / dòng | Độ đậm | Dùng cho |
|---|---|---|---|
| Tiêu đề màn (large title) | 28–30 / 36 | 700, tracking −0.5 | "Tổng quan", "Sổ", thu nhỏ vào top bar khi cuộn |
| `amountLarge` | 34–36 / 42 | 700, `tnum` | Số chính của màn |
| `amountMedium` | 20 / 28 | 600, `tnum` | Số phụ, tổng ngày |
| `amountSmall` | 15 / 20 | 600, `tnum` | Số trên dòng giao dịch |
| Tên dòng | 15–16 / 22 | 500 | Tên cửa hàng, danh mục |
| Phụ đề dòng | 13 / 18 | 400, màu phụ | Tài khoản · ghi chú |
| Nhãn nhóm | 13 / 18 | 600, màu phụ | "Hôm nay", "Chi theo nhóm" |

**Riêng tiếng Việt:**
- **Không viết HOA toàn bộ nhãn.** Mockup Gemini dùng "TÀI SẢN RÒNG": chữ hoa tiếng Việt chồng dấu (Ầ, Ặ) cao, khít dòng, khó đọc. Dùng chữ thường viết hoa đầu câu, độ đậm 600, màu phụ.
- Line-height thân bài ≥ 1.4 lần cỡ chữ để dấu trên và dưới không chạm dòng kề.
- Tiếng Việt dài hơn tiếng Anh khoảng 20–30%. Screenshot reference hiện chủ yếu chụp tiếng Anh: v2 nên chụp màn chính bằng `vi` (ngôn ngữ mặc định).

**Ký hiệu ₫ nhỏ hơn số:** `MoneyText` tách chuỗi từ `formatMoney` thành `AnnotatedString`: phần ký hiệu cỡ khoảng 60–65% và màu phụ. Vị trí ₫ do locale quyết định (`vi`: "12.450.000 ₫", `en`: "₫12,450,000"), nên tách theo ký tự U+20AB, không theo vị trí. Chỉ áp cho `amountLarge` và `amountMedium`; số trên dòng giữ nguyên.

## 2. Màu và bề mặt

Hiện tại: toàn bộ scheme sinh từ seed `#006A6A` (TonalSpot), nền ám xanh xám. Dynamic Color bật trên Android 12+.

**Đề xuất:**
- **Tắt Dynamic Color**, khóa bảng màu Finote (đã đề xuất, user chưa phản đối).
- **Nền và chữ trung tính, tách khỏi teal.** Teal `#006A6A` chỉ còn là màu nhấn: nút chính, mục đang chọn ở thanh điều hướng, đường biểu đồ tháng này.

| Vai trò | Sáng | Tối | Ghi chú |
|---|---|---|---|
| Nền màn | trắng ngà ấm (~`#F6F6F3`) | gần đen trung tính (~`#0F1011`) | Tránh trắng tinh và đen tuyền |
| Thẻ (card) | `#FFFFFF` | ~`#18191B` | Phân lớp bằng màu, không đổ bóng |
| Bề mặt nổi (sheet, nav) | `#FFFFFF` | ~`#202124` | |
| Viền mảnh (hairline) | đen 6–8% alpha | trắng 8% alpha | Thay `glass.stroke = scheme.outline` (`#6F7979`) |
| Chữ chính | ~`#111214` | ~`#F2F2F2` | ≥ 4.5:1 |
| Chữ phụ | ~`#5E6266` | ~`#A0A4A8` | Phải ≥ 4.5:1 trên cả nền và thẻ: **cần đo** bằng `ContrastTest` |

Giá trị hex chỉ là điểm bắt đầu, chốt khi dựng mockup.

- Thu, chi, chuyển, cảnh báo giữ cố định như bây giờ, nhưng **đo lại tương phản** trên nền mới.
- **Ô nhập và nút phụ:** bỏ viền xám đậm, dùng nền tonal (xám rất nhạt trên thẻ trắng) và nhãn nhìn thấy được. Viền đậm chỉ hiện khi focus hoặc lỗi. WCAG 1.4.11 cần 3:1 cho ranh giới nhận ra được component: ô nhập có nhãn và nền khác thẻ thì đạt cách hiểu thông thường; **cần chốt trong spec** cách `ContrastTest` kiểm cái mới.
- **Hero gradient bỏ.** A3 dùng thẻ trắng cho số chính. `brushes.hero` và quy tắc "gradient mỗi màn một lần" bị xóa.
- **Kính mờ (glass):** thanh điều hướng bỏ blur (A3). Còn sheet và snackbar: đề xuất cũng bỏ, dùng bề mặt nổi đặc, để toàn app có một kiểu bề mặt. Lợi thêm: bớt chi phí blur, liên quan N-37 (sheet giật). **Cần user chốt.**
- **Bóng đổ:** giữ "phẳng, không bóng". Hairline + chênh màu đủ tách lớp. Bóng nhẹ ở chế độ sáng dễ trông bẩn trên máy màn hình kém.

## 3. Bố cục và component

**Thanh điều hướng (A3):**
- Gắn đáy, nền bằng bề mặt nổi, hairline ở cạnh trên. 4 tab có nhãn: Tổng quan, Sổ, Ngân sách, Cài đặt.
- Cao 64dp (kiểu "short navigation bar" của Material 3 Expressive) thay cho 80dp cổ điển: gọn hơn, vẫn đủ 48dp chạm.
- Mục chọn: pill nền teal nhạt sau icon, icon và nhãn đậm hơn. Màu không là tín hiệu duy nhất.
- `FinoteScaffold` không còn phải chừa padding cho thanh nổi: nội dung dừng ngay trên thanh.

**Tiêu đề màn:** large title ở đầu nội dung, cuộn lên thì thu vào top bar nhỏ (kiểu iOS, Wise). Nút + ở góc phải top bar.

**Danh sách (gom nhóm):**
- Mỗi ngày là một khối: nhãn ngày và tổng ngày ở trên, các dòng trong một thẻ, hairline giữa dòng (đã có `FinoteRowList`, chỉ cần bỏ `FinoteCard` khỏi `TransactionRow`).
- Dòng giao dịch: icon danh mục 40dp bên trái, tên đậm 500, phụ đề nhạt, số tiền căn phải. Cao khoảng 60–64dp.
- **Monogram cửa hàng:** vòng tròn chữ cái đầu, màu lấy theo hash tên trong `CategoryPalette`. Dùng ở "Cửa hàng nổi bật" và dòng không có danh mục.

**Ngân sách:** tổng ngân sách là một khối riêng nổi bật (còn lại, còn lại mỗi ngày). Từng danh mục là một dòng gọn trong một thẻ, không còn mỗi mục một thẻ. Thanh tiến độ dày 6dp, có **vạch mốc hôm nay** (ngày trong tháng / số ngày) để biết đang chi nhanh hay chậm. Bấm dòng để sửa, bỏ bút chì ở mọi mục.

**Trạng thái trống:** luôn có câu giải thích và một nút hành động (`FinoteEmptyState` đã hỗ trợ `message`, `action`, nhưng màn chính chưa truyền).

**Icon:** emoji trong mockup chỉ là chỗ giữ chỗ. Dùng một bộ vector thống nhất (nét tròn, cùng độ dày). Bộ hiện tại cần rà xem có đồng nhất không: **cần kiểm**.

## 4. Biểu đồ

Áp cho `FinoteLineChart` (nhịp chi tiêu) và `FinoteColumnChart` (tài sản ròng):
- Tháng này: đường teal 2.5dp, **vùng tô** teal từ khoảng 20% alpha xuống 0. Tháng trước: đường xám **nét đứt**, không tô.
- Chấm tròn ở điểm **hôm nay**, kèm nhãn trực tiếp. Không cần chú giải tách rời.
- 2–3 đường lưới ngang rất nhạt (hairline). Không trục dọc.
- Cột: bo đỉnh khoảng 4dp, cột tháng hiện tại màu teal, cột khác xám nhạt.
- Câu tóm tắt bằng chữ ("+12% so với cùng kỳ") đặt trên biểu đồ. TalkBack đọc câu đó, không đọc từng điểm.

## 5. Chuyển động

- Đổi tháng: số chính cuộn dọc theo hướng đi (tháng sau trượt lên, tháng trước trượt xuống), khoảng 200–250ms.
- Đổi tab: fade-through nhanh khoảng 150–200ms, không trượt ngang.
- Sheet và dialog: sửa giật N-37 là điều kiện để mọi chuyển động khác trông mượt.
- Tôn trọng cài đặt "Xóa hiệu ứng" của Android (`animator duration scale` = 0).
- Thoát nhanh hơn vào (đã có trong `FinoteMotion`: `expandExit` nhanh hơn `expandEnter`).

## 6. Ảnh hưởng tới code (ước lượng)

| Lớp | File chính | Việc |
|---|---|---|
| Token | `FinoteTypography`, `color/BrandColors`, `color/FinoteColors`, `FinoteBrushes`, `FinoteTheme`, `FinoteSizes` | Font, bảng màu trung tính, bỏ Dynamic Color, hairline, bỏ hero gradient |
| Component | `FinoteNavBar`, `FinoteScaffold`, `FinoteTopBar`, `FinoteCard`, `FinoteTextField`, `FinoteChip`, `FinoteSegmented`, `FinoteButton`, `TransactionRow`, `MoneyText`, `BalanceHeroCard`, `FinoteProgressBar`, `FinoteLineChart`, `FinoteColumnChart`, `CashKeypad`, `Selectors` | Bỏ viền xám, nav gắn đáy, large title, ₫ nhỏ, biểu đồ, thanh tiến độ có mốc |
| Màn | Tổng quan, Sổ, Ngân sách, Tài sản ròng, Nhập tiền | Bố cục lại theo mục 3 |
| Test | `ContrastTest`, `DesignSystemKonsistTest`, ~430 ảnh screenshot | Đo lại tương phản, sinh lại ảnh, duyệt bằng mắt |
| Tài liệu | `docs/design-system.md` | Viết lại phần token, glass, hero, nav |

## 7. Đã chốt (2026-12-06, qua mockup `.superpowers/brainstorm/1525-1796539493/content/a3-font-tone.html`)

1. Font: **Inter**.
2. Nền: **ấm** (trắng ngà sáng, gần đen ấm khi tối).
3. Sheet và snackbar: **đặc**, bỏ kính mờ ở mọi nơi. Haze không còn dùng.
