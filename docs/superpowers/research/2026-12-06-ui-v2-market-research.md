# Khảo sát UI/UX app tài chính cá nhân — chuẩn bị UI v2

Ngày: 2026-12-06. Mục đích: học cách các app phổ biến bố trí màn hình và luồng, để chốt hướng UI v2 của Finote.

Nguồn: bài review và trang trợ giúp công khai (Copilot, Monarch, Money Lover, Monefy, Wallet, bài xu hướng fintech 2026 của WANDR, UXDA, Radiant), cộng hiểu biết chung về các app. Chưa cài từng app để chụp màn. Chi tiết nào cần chắc thì kiểm lại trên máy trước khi chép.

## 1. Từng app

| App | Điểm mạnh về UI/UX | Học được gì |
|---|---|---|
| **Copilot Money** (iOS) | Được coi là đẹp nhất nhóm: chữ, chuyển động, màu, độ dày thông tin đều có chủ ý. Dashboard có biểu đồ chi tiêu cộng dồn trong tháng, tổng ngân sách, khoản định kỳ sắp tới, và **giao dịch mới cần xem lại** (chấm xanh "chưa xem"). Sửa danh mục ngay trên dòng, không mở chi tiết. Mỗi loại giao dịch có nhãn nhỏ (T chuyển, I thu, R định kỳ) | Hộp "mới cần xem lại" hợp với Finote (giao dịch tự bắt). Biểu đồ cộng dồn so tháng trước. Sửa nhanh danh mục trên dòng |
| **Monarch Money** | Dashboard gồm các widget, user chọn và sắp xếp. Biểu đồ Sankey thu → chi được ưa chuộng. Lọc giao dịch nhiều điều kiện, hiện tổng chi, thu, ròng của kết quả lọc | Dashboard dạng khối. Báo cáo dòng tiền. Tổng cho kết quả lọc |
| **YNAB** | Chú trọng hành vi: số "Ready to assign" nổi bật nhất, mỗi danh mục một dòng có thanh và màu trạng thái (xanh, vàng, đỏ). Dày thông tin nhưng gọn | Ngân sách dạng dòng gọn, không phải thẻ to. Màu trạng thái có nghĩa |
| **Money Lover** (VN, phổ biến nhất) | Nút + nổi để thêm giao dịch. Ví (wallet) ở đầu, đổi ví nhanh. Danh sách theo ngày, có tổng ngày. Báo cáo theo tháng, tuần, năm. Có widget thêm nhanh ở màn hình chính. Giao diện quen với người Việt nhưng bị chê cũ, nhiều quảng cáo | Widget và lối tắt thêm nhanh. Quen thuộc với user Việt: nhóm theo ngày, số tiền nằm bên phải |
| **MISA MoneyKeeper** (VN) | Nhiều tính năng, form nhập dài. Giao diện dày, nhiều màu xanh dương | Bài học ngược: đừng nhồi mọi trường vào form chính, để "thêm chi tiết" gập lại |
| **Monefy** | Một ý duy nhất: thêm khoản chi trong 1 giây. Màn chính là biểu đồ tròn, quanh vòng là icon danh mục; bấm icon là nhập số tiền ngay. Hai nút lớn − và + | Nhập nhanh theo danh mục. Màn chính dễ hiểu trong 1 giây |
| **Wallet (BudgetBakers)** | Dashboard gồm thẻ tùy chỉnh (số dư, xu hướng, chi theo danh mục, dòng tiền). Android native, Material | Chứng minh Material cũng đẹp được nếu có thứ bậc rõ |
| **Spendee** | Màu sắc tươi, biểu đồ tròn lớn, ảnh minh họa. Cảm giác trẻ | Màu danh mục rực tạo sức sống |
| **Revolut / app ngân hàng mới (Cake, Timo)** | Số dư lớn trên cùng, nút hành động ngay dưới, rồi giao dịch gần đây. Nền tối hoặc gradient đậm, icon thương hiệu cho cửa hàng | Thứ tự đã quen: số dư → hành động → gần đây. Logo hoặc chữ cái đầu của cửa hàng làm dòng giao dịch dễ nhận ra |

## 2. Mẫu chung (xu hướng 2026)

1. **Một con số chính mỗi màn**, to nhất màn. Số phụ được gom lại và làm nhạt đi (WANDR: "dày thông tin nhưng trung thực", số quan trọng không lẫn được).
2. **Màn chính chỉ ra một việc tiếp theo** thay cho lưới nút: "3 giao dịch mới cần xem", "Ăn uống sắp hết ngân sách".
3. **Màu dùng có nghĩa**, không để trang trí: xanh thu, đỏ chi, vàng sắp chạm hạn mức.
4. **Chuyển động có mục đích**: số chạy khi đổi tháng, thẻ trượt theo hướng điều hướng.
5. **Dòng giao dịch dễ nhận ra**: icon danh mục hoặc logo cửa hàng, tên đậm, số tiền căn phải, chữ số đều (tabular).
6. **Thêm nhanh ở khắp nơi**: FAB, widget, Quick Settings tile, phím tắt.
7. **Biểu đồ có ngữ cảnh**: vùng tô dưới đường, mốc "hôm nay", nhãn trực tiếp trên đường, không chỉ hai đường trơn.
8. Dark mode và trợ năng là mặc định, không phải tính năng thêm.

## 3. Finote hiện tại so với các mẫu trên

Đánh giá từ ảnh `OverviewFullPreview` và `BudgetFullPreview` (screenshot test).

| Vấn đề | Chỗ thấy | Mẫu nên theo |
|---|---|---|
| Hai con số "chính" tranh nhau: tài sản ròng ₫12,4tr và Đã chi ₫8,45tr đều to | Tổng quan | Một số chính (mục 2.1) |
| Biểu đồ chỉ có hai đường thẳng trơn, không vùng tô, không trục, không mốc hôm nay; chiếm nhiều chỗ, ít thông tin | Tổng quan | Mục 2.7, Copilot |
| Thẻ trắng giống nhau trên nền xám xanh, không có điểm nhấn: cảm giác "Material mặc định" | Mọi màn | Thứ bậc bề mặt, màu có nghĩa |
| Tiêu đề màn ("Overview", "Budget") nhỏ, nét thường, không có cá tính | Mọi màn | Tiêu đề lớn, đậm (large title) |
| Khoảng trống lớn quanh bộ chọn tháng, phần dưới màn trống | Tổng quan, Ngân sách | Nhịp khoảng cách chặt hơn |
| Ngân sách: mỗi mục một thẻ to, bút chì sửa ở mọi thẻ, 3–4 dòng chữ mỗi thẻ | Ngân sách | YNAB: dòng gọn, bấm dòng để sửa |
| Không có "việc tiếp theo" trên màn chính (giao dịch mới tự bắt, hộp thư lỗi, lệch số dư) | Tổng quan | Copilot "cần xem lại", mục 2.2 |
| Dòng cửa hàng không có icon hay logo | Top merchants | Mục 2.5 |

Phần tốt nên giữ: hệ token chặt, `MoneyText` với dấu và màu, chữ số tabular, Konsist chặn tự đặt giá trị. v2 chủ yếu đổi token, bố cục, và thêm vài component; không viết lại nền móng.

## 4. Đối chiếu báo cáo Gemini (`ui_ux_evaluation.md`, 2026-12-06)

Đã kiểm trong code. Đúng:
- Không có nút + trong app. `CashEntryActivity` chỉ mở từ Quick Settings tile và shortcut. Lỗi UX lớn nhất.
- `glass.stroke` (`scheme.outline`, xám đậm) làm viền cho 8 component: TextField, Chip, Segmented, Button, SearchField, CashKeypad, Selectors, glass. Đây là nguồn cảm giác "wireframe".
- `TransactionRow` tự bọc `FinoteCard`: mỗi giao dịch một thẻ rời ("card soup").
- `FinoteTypography` dùng `Typography()` mặc định (Roboto). Nền lấy thẳng từ TonalSpot seed `#006A6A` nên ám xanh xám.

Lỗi thời: "chừa icon Search" — `TransactionListScreen` đã có nút tìm kiếm (bước 20).

Thêm vào danh sách vấn đề ở mục 3: nút +, viền xám, card soup, font mặc định, ký hiệu ₫ to bằng số. Chi phí lớn nhất của v2 là duyệt lại ~430 ảnh screenshot reference, nên chốt mockup trước khi code.

## 5. Câu hỏi để chốt hướng

- Phong cách: (A) sáng, gọn, chữ đậm kiểu Copilot; (B) Material You tươi màu kiểu Wallet, Spendee; (C) tối và gradient kiểu Revolut, Cake.
- Màn chính là gì: tổng quan tháng (như bây giờ), hay danh sách giao dịch có "cần xem lại" ở đầu (kiểu Copilot)?
- Giữ Dynamic Color (màu theo hình nền máy) hay dùng màu thương hiệu cố định cho bản sắc rõ hơn?
