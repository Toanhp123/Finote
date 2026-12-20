# Giật khi mở và đóng dialog, sheet (đo ngày 2026-12-05)

Đầu vào cho nhánh sửa. Chưa có code sửa.

## Triệu chứng

Trang Cài đặt → Thẻ, bấm `+`. Form thêm thẻ và bàn phím hiện cùng lúc thì bị giật. User thấy giật rõ nhất ở lần đầu sau khi bật app.

## Cách đo

- Máy: V2507A, Android 16 (SDK 36), màn 60/90/120/144Hz (lúc thao tác chạy 120Hz, mỗi khung có 8,3ms). Bàn phím Gboard.
- Bản: dogfood (`io.github.toanhp123.finote`), R8, dexopt `speed-profile`.
- Công cụ: `adb shell atrace -t 40 gfx view wm am dalvik input res sched -a <pkg>`, rồi đọc các slice trên luồng chính. Đo thêm bằng `dumpsys gfxinfo <pkg> framestats`.
- Lần đo chính: user tự thao tác, 3 lần tắt hẳn rồi bật app, tổng 14 lần mở dialog.

## Số liệu

| | Khung 1 | Khung 2 |
|---|---|---|
| Lần mở đầu sau khi bật app (3 lần) | 50–55ms | 13–22ms |
| Các lần mở sau | 38–55ms | 9–19ms |
| Đóng dialog | 24–30ms (`Compose:onForgotten`) | — |

Bên trong khung 1 của mỗi lần mở:

- `Compose:onRemembered` mất 22–35ms. Đây là lúc tạo cửa sổ dialog.
- `relayoutWindow first=true` (cửa sổ `type=2`) mất 4–10ms. Đây là layout đầu tiên của cửa sổ mới.
- Phần còn lại là lần vẽ đầu.

Các khoản do code còn nguội đều nhỏ, mỗi khoản vài ms trên cả phiên: `VerifyClass`, `OpenDexFiles` 4ms, lock contention 1–6ms.

## Gốc rễ

1. **Mỗi lần mở là một cửa sổ Android mới.** `FinoteDialog` dùng `UnstyledDialog` của composeunstyled 2.10.2. `PlatformModal` (`Modal.android.kt`) tạo `ComponentDialog`, `AbstractComposeView`, `setContentView` và `dialog.show()` bên trong một `DisposableEffect`, tức chạy đồng bộ trong một khung. Khi đóng thì `dismiss()` và dispose composition, cũng trong một khung. Vì vậy lần nào mở hay đóng cũng giật, không riêng lần đầu.
2. **Bàn phím được gọi ngay trong khung bị đứng.** `TagFields` (`TagEditDialog.kt`) gọi `requestFocus()` ở `LaunchedEffect` ngay lần compose đầu. Bàn phím bắt đầu trồi lên trong lúc dialog chưa vẽ xong. Dialog dùng `safeDrawingPadding()`, nên khi hết đứng nó nhảy lên để đuổi theo inset của bàn phím. Vì thế mắt thấy giật rõ.
3. **Lần đầu sau khi bật app chỉ nặng hơn một chút.** Khung 1 luôn ở mức cao (50–55ms), và khung 2 đôi khi nặng hơn (tới 22ms). Chưa đo được phần do Gboard nguội.

## Phạm vi ảnh hưởng

- `FinoteDialog` có 30 chỗ gọi.
- `FinoteBottomSheet` dùng modal bottom sheet của composeunstyled, cũng tạo cửa sổ theo cách đó. Khả năng cao cũng giật, nhưng chưa đo.

## Hướng sửa (chưa chốt, cần brainstorm)

- **A. Vẽ dialog và sheet ngay trong cửa sổ chính.** Dùng một lớp overlay ở gốc màn hình, giống `InlineOverlay` nhưng chạy thật. Bỏ hẳn việc tạo và gỡ cửa sổ. Phải tự lo nút Back, bẫy focus, semantics `dialog()` cho TalkBack, inset của bàn phím, và nằm trên cả thanh điều hướng.
- **B. Hoãn focus tới khi dialog hiện xong.** Rẻ, nhưng khung 50ms vẫn còn. Chỉ làm cú giật khó thấy hơn.
- **C. Giữ cửa sổ sống giữa các lần mở,** chỉ ẩn và hiện. Phải sửa hoặc thay thư viện.

## Kiểm lại sau khi sửa

Đo lại bằng cùng lệnh atrace. Đạt khi không còn khung nào trên 16ms quanh lúc mở và đóng dialog. Đo cả lần đầu sau khi bật app.
