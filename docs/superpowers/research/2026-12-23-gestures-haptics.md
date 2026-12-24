# Cử chỉ và rung: app lớn làm thế nào, Finote nên làm gì

Ngày: 2026-12-23. Trạng thái: user đã duyệt bộ quy tắc (mục 4) ngày 2026-12-23. G3 và G4 còn cần spec riêng. Liên quan: [spec thùng rác](../specs/2026-12-23-trash-design.md).

**Cập nhật 2026-12-24:** quy tắc 1 ở mục 4 và bảng ở mục 5 đã được thay: nhấn giữ một giao dịch mở menu của dòng đó, không còn là chọn nhiều. Xem [spec màn chi tiết và menu giao dịch](../specs/2026-12-24-transaction-detail-menu-design.md). Quy tắc hiện hành nằm ở `docs/design-system.md`.

Cách làm: đọc trang trợ giúp và tài liệu chính thức, đối chiếu với code. Không cài và không bấm thử app nào. Điều gì chỉ thấy qua kết quả tìm kiếm thì ghi **chưa kiểm**.

## 1. App lớn làm gì

| App | Nhấn giữ một dòng | Vuốt | Lối vào không cần cử chỉ | Nguồn |
|---|---|---|---|---|
| YNAB (Android) | Hiện ô chọn ở mọi dòng. Thanh dưới có đổi danh mục, xóa, nhân bản... | Vuốt trái hiện nút Xóa, bấm rồi còn hỏi lại | Không thấy nêu trên Android | [Sửa và xóa giao dịch](https://support.ynab.com/en_us/how-to-edit-and-delete-transactions-BJG4oS1s) |
| YNAB (iOS) | Mở menu của dòng | Như trên | Nút Select | như trên |
| Copilot (iOS) | Vào chế độ chọn nhiều, thanh sửa ở dưới, có Chọn tất cả | Không nêu | Không nêu | [Sửa hàng loạt](https://help.copilot.money/en/articles/7668990-bulk-editing-transactions) |
| Monarch (mobile) | Không nêu | Không nêu | Biểu tượng ô chọn ở góc trên | [Sửa giao dịch](https://help.monarch.com/hc/en-us/articles/360048393532-Editing-Transactions) |
| Todoist | Chọn công việc (**chưa kiểm**) | Hai chiều, người dùng tự chọn hành động | Menu ba chấm (**chưa kiểm**) | [Hành động vuốt](https://www.todoist.com/help/todoist/features/how-to-change-your-swipe-actions-D5DQOQz6) |
| Gmail | Không kiểm | Có, đổi được trong cài đặt, có hoàn tác (**chưa kiểm**) | Không kiểm | kết quả tìm kiếm |
| Google Keep | Chọn ghi chú. Kéo sắp xếp chỉ có khi đang ở kiểu xếp Tùy chỉnh, và có người dùng bị nhầm hai việc này (**chưa kiểm**) | Không kiểm | Không kiểm | kết quả tìm kiếm |

Rút ra:
- Trên Android, nhấn giữ một dòng dữ liệu là để **chọn**. YNAB và Material cùng làm vậy.
- Thanh hành động nằm **dưới** màn hình, kèm số mục đã chọn.
- YNAB phải hỏi lại khi xóa vì xóa là mất hẳn. Finote sẽ có thùng rác nên không cần hỏi: xóa ngay và cho "Hoàn tác".

## 2. Quy tắc chính thức

- **Chọn nhiều** ([Material 2, Selection](https://m2.material.io/design/interaction/selection.html)): nhấn giữ để vào chế độ chọn, sau đó chạm để chọn thêm; dấu tích thay cho biểu tượng. Không dùng giữ-và-kéo để quét chọn nếu app đã dùng nó để di chuyển mục. Material 3 không có trang tương đương mà tôi tìm được.
- **Rung** ([Android](https://developer.android.com/develop/ui/views/haptics/haptics-principles)): càng ít càng tốt; dùng hằng số có sẵn; việc lặp nhiều thì rung rất nhẹ; cùng một thao tác phải rung giống nhau trong cả app.
- **Kéo thả** ([WCAG 2.5.7](https://www.w3.org/WAI/WCAG22/Understanding/dragging-movements.html), mức AA): phải có cách làm bằng chạm, không cần kéo. Hỗ trợ riêng cho trình đọc màn hình hay bàn phím là chưa đủ. Chuẩn này viết cho web; ở đây dùng làm mốc.
- **Vuốt ngang** ([Android](https://developer.android.com/training/gestures/gesturenav)): vuốt từ hai mép màn hình là lệnh Back của hệ thống.

## 3. Finote đang ở đâu

| Việc | Hiện trạng | Đánh giá |
|---|---|---|
| Sắp xếp tài khoản, danh mục | Bấm nút để vào chế độ sắp xếp, kéo bằng tay nắm (`ReorderHandle`) | Đúng hướng: không lẫn với chọn |
| Rung | Không có lệnh rung nào trong code | Thiếu |
| Dòng đang được kéo | Bị làm **mờ** (`mutedAlpha`) | Ngược cảm giác: dòng đang cầm phải nổi lên |
| Sắp xếp không cần kéo | Có "Lên", "Xuống" nhưng chỉ cho trình đọc màn hình | Chưa đạt mốc 2.5.7 |
| Chọn nhiều | Chưa có | Spec thùng rác sẽ có đầu tiên |
| Xóa giao dịch | Mở phiếu, bấm Xóa, xác nhận | An toàn nhưng chậm |
| Hoàn tác | Snackbar đã hỗ trợ nút; mới dùng ở hộp thư chờ | Dùng lại được |

## 4. Quy tắc (đã duyệt)

1. **Một cử chỉ, một nghĩa trong cả app.** Chạm: mở. Nhấn giữ một dòng dữ liệu: chọn. Kéo: chỉ có trong chế độ sắp xếp. Không dùng nhấn giữ để mở menu.
2. **Cử chỉ là lối tắt, không phải lối duy nhất.** Mỗi cử chỉ có một nút nhìn thấy được làm cùng việc, và một hành động cho trình đọc màn hình.
3. **Vuốt chỉ một chiều**, từ phải sang trái, và chỉ để xóa. Không cho tùy chỉnh. Chiều còn lại để trống.
4. **Hoàn tác được thì không hỏi trước.** Vuốt xóa thì xóa ngay, hiện "Hoàn tác". Xóa nhiều mục thì vẫn hỏi một lần, kèm số lượng.
5. **Đang chọn nhiều thì tắt vuốt.** Dòng không mở được (tài khoản đã lưu trữ hoặc bỏ qua) thì không có cử chỉ nào.
6. **Không tranh mép màn hình với Back.** Không khai báo vùng loại trừ cử chỉ.

### Bảng rung

| Lúc | `HapticFeedbackType` | Ai gọi |
|---|---|---|
| Nhấn giữ để chọn | `LongPress` | `combinedClickable` tự rung (`hapticFeedbackEnabled = true` mặc định). Code không gọi thêm, nếu không sẽ rung hai lần |
| Nhấc dòng lên để kéo | `GestureThresholdActivate` | `ReorderHandle` |
| Dòng đổi chỗ | `SegmentFrequentTick` | danh sách sắp xếp |
| Thả dòng | `GestureEnd` | `ReorderHandle` |
| Vuốt qua ngưỡng xóa | `GestureThresholdActivate` | dòng vuốt được |
| Chạm, cuộn, mở màn, lưu xong | không rung | |

Ba dòng về kéo theo đúng ví dụ mẫu của [thư viện Reorderable](https://github.com/Calvin-LL/Reorderable) mà app đang dùng (3.1.0). Compose đi theo cài đặt rung của hệ thống, nên app không cần công tắc riêng (**cần kiểm** trên máy thật).

## 5. Áp vào từng màn

| Màn | Chạm | Nhấn giữ | Vuốt | Kéo |
|---|---|---|---|---|
| Thùng rác | xem chi tiết | chọn nhiều | không | không |
| Danh sách giao dịch | mở | chọn nhiều: xóa, đổi danh mục | xóa, có Hoàn tác | không |
| Tìm kiếm, danh sách trong báo cáo | mở | chưa làm | chưa làm | không |
| Tổng quan (gần đây) | mở | không | không | không |
| Tài khoản, danh mục | mở | không | không | trong chế độ sắp xếp |
| Nhãn, quy tắc, định kỳ, ngân sách | mở | không | không | không |

Ba điều trong bảng này là lựa chọn của tôi, không phải do nguồn bắt buộc: Tìm kiếm và báo cáo để sau, Tổng quan không có cử chỉ, và danh sách ngắn trong Cài đặt giữ nguyên.

**Sửa một đề xuất trước.** Tôi từng đề xuất giữ rồi kéo để sắp xếp ngay trên danh sách thường. Nay tôi khuyên không làm:
- Nhấn giữ sẽ có hai nghĩa trong cùng một app. Đó là chỗ người dùng Keep bị nhầm.
- Danh sách tài khoản thường và lúc sắp xếp là hai bố cục khác nhau (nhóm ngân hàng mở ra hoặc gộp thành một dòng), nên ngón tay không thể kéo tiếp từ bố cục này sang bố cục kia.

Thay vào đó, trong chế độ sắp xếp, **giữ bất kỳ chỗ nào trên dòng cũng kéo được** (`longPressDraggableHandle`). Tay nắm vẫn kéo ngay không cần giữ.

## 6. Chia việc

| Bước | Nội dung | Phụ thuộc | Cỡ |
|---|---|---|---|
| G1 | Kéo thả: rung, dòng nổi lên thay vì mờ, giữ cả dòng để kéo, chạm tay nắm mở "Lên / Xuống" | không | nhỏ |
| G2 | Thùng rác: chọn nhiều, mẫu dùng chung | bước 24 vào `dev` | đã có trong spec |
| G3 | Giao dịch: chọn nhiều để xóa và đổi danh mục | G2 | vừa |
| G4 | Giao dịch: vuốt để xóa, Hoàn tác | G2 (dùng phần khôi phục) | vừa |

G3 và G4 đụng tiền: xóa hàng loạt phải tính lại số dư trong một giao dịch cơ sở dữ liệu, và đổi danh mục phải theo luật hoàn tiền. Cần spec riêng.

Quy tắc ở mục 4 vào `docs/design-system.md` cùng với G1 hoặc G2, nhánh nào làm trước.

## 7. Chưa biết

- Cảm giác rung trên máy thật. Máy rẻ có thể rung thô.
- `SwipeToDismissBox` trong thẻ theo ngày: mỗi ngày là một mục của `LazyColumn` chứa nhiều dòng, nên hiệu ứng dòng biến mất phải thử.
- App tài chính Việt Nam (Money Lover, MISA, MoMo): không tìm được tài liệu nói về cử chỉ. User có máy thì bấm thử sẽ nhanh hơn.
