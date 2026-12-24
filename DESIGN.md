---
name: Quản lý nhân viên
description: Giao diện văn phòng theo hình ảnh tờ lịch bloc
colors:
  xanh-gay-lich: "#0d3b2b"
  xanh-ngay-thuong: "#12503a"
  xanh-la: "#1a7a55"
  xanh-nhat: "#8cc4a8"
  xanh-chon: "#dcefe4"
  xanh-nen: "#eff7f2"
  do-chu-nhat: "#c21f30"
  do-dam: "#9c1524"
  giay: "#ffffff"
  muc: "#13231b"
  muc-phu: "#53655b"
  duong-ke: "#dbe4de"
typography:
  display:
    fontFamily: "Be Vietnam Pro, Segoe UI, sans-serif"
    fontSize: "3.75rem"
    fontWeight: 800
    lineHeight: 1
    letterSpacing: "-0.04em"
  headline:
    fontFamily: "Be Vietnam Pro, Segoe UI, sans-serif"
    fontSize: "1.75rem"
    fontWeight: 800
    lineHeight: 1.2
    letterSpacing: "-0.02em"
  title:
    fontFamily: "Be Vietnam Pro, Segoe UI, sans-serif"
    fontSize: "1rem"
    fontWeight: 600
  body:
    fontFamily: "Be Vietnam Pro, Segoe UI, sans-serif"
    fontSize: "0.9375rem"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontFamily: "Be Vietnam Pro, Segoe UI, sans-serif"
    fontSize: "0.8125rem"
    fontWeight: 600
rounded:
  md: "5px"
components:
  button-primary:
    backgroundColor: "{colors.xanh-ngay-thuong}"
    textColor: "{colors.giay}"
    rounded: "{rounded.md}"
    padding: "7px 16px"
    height: "40px"
  button-primary-hover:
    backgroundColor: "{colors.xanh-gay-lich}"
  button-danger:
    backgroundColor: "{colors.do-chu-nhat}"
    textColor: "{colors.giay}"
    rounded: "{rounded.md}"
---

# Design System: Quản lý nhân viên

## Overview

**Creative North Star: "Lịch bloc"**

Công việc nhân sự chạy theo tháng, nên giao diện mượn tờ lịch bloc treo tường ở văn phòng Việt Nam: giấy trắng, số lớn, ngày thường in xanh, Chủ nhật in đỏ. Hình ảnh này chỉ đóng góp màu, chữ và một chi tiết đặc trưng. Menu, bảng, form vẫn theo thói quen quen thuộc để dùng được ngay.

Giao diện chỉ có nền sáng, vì được dùng ban ngày trong văn phòng.

**Key Characteristics:**
- Tờ lịch tháng ở đầu mọi trang có dữ liệu theo tháng.
- Nền giấy trắng, chia phần bằng đường kẻ và khoảng trống, không dùng thẻ.
- Màu đỏ hiếm, nên khi xuất hiện là đáng chú ý.

## Colors

Một họ màu xanh lá và một màu đỏ, trên giấy trắng.

### Primary
- **Xanh ngày thường** (#12503a): nút chính, chữ số trên tờ lịch, đường kẻ đầu bảng, cột đang chọn.
- **Xanh gáy lịch** (#0d3b2b): cột menu, thông báo nổi.
- **Xanh lá** (#1a7a55): thanh biểu đồ, viền khi focus.
- **Xanh nhạt** (#8cc4a8): cột không được chọn, ngày nghỉ có phép.

### Secondary
- **Đỏ Chủ nhật** (#c21f30): nghỉ không phép, tiền phạt, tài khoản bị khóa, thao tác xóa, lỗi.

### Neutral
- **Xanh chọn** (#dcefe4) và **xanh nền** (#eff7f2): dòng đang chọn, khung nhập liệu bên phải.
- **Mực** (#13231b), **mực phụ** (#53655b), **đường kẻ** (#dbe4de).

### Named Rules
**The Chủ nhật Rule.** Màu đỏ chỉ dành cho điều bất lợi hoặc không hoàn tác được, và luôn đi kèm chữ, dấu trừ hoặc tên cột.

## Typography

Be Vietnam Pro cho toàn bộ giao diện, vì dấu tiếng Việt rõ. Các chữ số của font này rộng hẹp khác nhau, nên **trong bảng** chữ số lấy từ Figtree (`--numbers`) để các cột tiền thẳng hàng.

### Hierarchy
- **Display** (800, 3.75rem): số tháng trên tờ lịch. Trang đăng nhập dùng 13rem cho số ngày.
- **Headline** (800, 1.75rem): tên trang.
- **Title** (600, 1rem): tên phần.
- **Body** (400, 0.9375rem/1.5): nội dung. Đoạn văn rộng tối đa 60–70ch.
- **Label** (600, 0.8125rem): tiêu đề cột bảng.

## Layout

Menu trái 13.5rem, nội dung rộng tối đa 78rem. Khung nhập liệu 23.5rem mở bên phải để vẫn thấy bảng. Dưới 68rem khung này đè lên nội dung; dưới 48rem menu chuyển lên đầu trang. Bảng tự ẩn cột phụ (`minor`) theo bề rộng của vùng chứa, không phải của màn hình.

## Elevation & Depth

Mặt phẳng. Bóng đổ chỉ dành cho thứ nằm trên mặt giấy: tờ lịch, bảng chọn tháng, hộp thoại, thông báo, và khung nhập liệu trên màn hình nhỏ.

## Shapes

Bo góc 5px, hộp thoại 8px. Đường đứt nét chỉ dùng cho đường xé của tờ lịch và ô thả file.

## Components

- **Tờ lịch tháng (đặc trưng):** bấm vào số để mở lưới 12 tháng, mũi tên dưới đường xé để lùi hoặc tiến. Đổi tháng thì tờ cũ bị xé đi trong 320ms.
- **Menu:** trang đang mở là thẻ trắng nối liền vào mặt giấy.
- **Bảng:** đường kẻ đầu bảng 2px, tiêu đề cột bấm để sắp xếp. Số căn phải, đơn vị ghi ở tên cột.
- **Khung nhập liệu (`Panel`):** thêm, sửa, tải file. Lỗi hiện ngay trên nút lưu.
- **Hộp thoại (`Dialog`):** chỉ để xác nhận thao tác mất dữ liệu và đổi mật khẩu.
- **Trạng thái:** đang tải hiện khung chờ, lỗi có nút "Thử lại", trang trống nói rõ bước tiếp theo.

## Do's and Don'ts

### Do:
- **Do** ghi giá trị cạnh mọi thanh và cột biểu đồ.
- **Do** đặt tên nút theo việc nó làm: "Tính lại lương", không phải "Xác nhận".

### Don't:
- **Don't** dùng màu đỏ để trang trí hoặc nhấn mạnh.
- **Don't** thêm lưới thẻ số liệu, thẻ lồng thẻ, gradient hay avatar chữ cái.
- **Don't** mở hộp thoại cho việc làm được trong khung nhập liệu.
