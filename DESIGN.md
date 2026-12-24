---
name: StaffRoll
description: Giao diện văn phòng lấy màu từ tờ lịch bloc
colors:
  xanh-gay-lich: "#0d3b2b"
  xanh-ngay-thuong: "#12503a"
  xanh-la: "#1a7a55"
  xanh-nhat: "#8cc4a8"
  xanh-chon: "#dcefe4"
  xanh-nen: "#eff7f2"
  do-chu-nhat: "#c21f30"
  do-dam: "#9c1524"
  ho-phach: "#8a5200"
  ho-phach-nen: "#fdf3de"
  giay: "#ffffff"
  muc: "#13231b"
  muc-phu: "#53655b"
  duong-ke: "#dbe4de"
typography:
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

# Design System: StaffRoll

## Overview

**Creative North Star: "Lịch bloc"**

Công việc nhân sự chạy theo tháng, nên giao diện mượn màu của tờ lịch bloc treo tường ở văn phòng Việt Nam: giấy trắng, ngày thường in xanh, Chủ nhật in đỏ. Không vẽ lại hình tờ lịch. Menu, bảng, form, thanh chọn tháng đều theo thói quen quen thuộc để dùng được ngay.

Giao diện chỉ có nền sáng, vì được dùng ban ngày trong văn phòng.

**Key Characteristics:**
- Thanh chọn tháng cạnh tiêu đề mọi trang có dữ liệu theo tháng.
- Nền giấy trắng, chia phần bằng đường kẻ và khoảng trống, không dùng thẻ.
- Màu đỏ hiếm, nên khi xuất hiện là đáng chú ý.

## Colors

Một họ màu xanh lá và một màu đỏ, trên giấy trắng.

### Primary
- **Xanh ngày thường** (#12503a): nút chính, tháng đang chọn, đường kẻ đầu bảng, cột đang chọn.
- **Xanh gáy lịch** (#0d3b2b): cột menu, thông báo nổi.
- **Xanh lá** (#1a7a55): thanh biểu đồ, viền khi focus.
- **Xanh nhạt** (#8cc4a8): cột không được chọn, ngày nghỉ có phép.

### Secondary
- **Hổ phách** (#8a5200): dấu tam giác và nhãn báo việc cần xem lại, chưa phải lỗi. Nền nhạt (#fdf3de) chỉ dùng cho nhãn.
- **Đỏ Chủ nhật** (#c21f30): nghỉ không phép, tiền phạt, tài khoản bị khóa, thao tác xóa, lỗi.

### Neutral
- **Xanh chọn** (#dcefe4) và **xanh nền** (#eff7f2): dòng đang chọn, khung nhập liệu bên phải.
- **Mực** (#13231b), **mực phụ** (#53655b), **đường kẻ** (#dbe4de).

### Tranh đăng nhập
- **Ánh đèn** (#f8e0a8, #fcefcf), **gỗ** (#b98a55), màu da và màu tóc chỉ dùng trong tranh `OfficeScene` và ô cửa ở trang trống, không dùng cho giao diện.

### Named Rules
**The Chủ nhật Rule.** Màu đỏ chỉ dành cho điều bất lợi hoặc không hoàn tác được, và luôn đi kèm chữ, dấu trừ hoặc tên cột.

## Typography

Be Vietnam Pro cho toàn bộ giao diện, vì dấu tiếng Việt rõ. Các chữ số của font này rộng hẹp khác nhau, nên **trong bảng** chữ số lấy từ Figtree (`--numbers`) để các cột tiền thẳng hàng.

### Hierarchy
- **Headline** (800, 1.75rem): tên trang.
- **Title** (600, 1rem): tên phần.
- **Con số chính** (800, 2.25rem): quỹ lương ở Tổng quan, lương thực nhận ở Lương của tôi. Mỗi trang nhiều nhất một số.
- **Body** (400, 0.9375rem/1.5): nội dung. Đoạn văn rộng tối đa 60–70ch.
- **Label** (600, 0.8125rem): tiêu đề cột bảng.

## Layout

Menu trái 14.5rem, nội dung rộng tối đa 78rem. Khung nhập liệu 23.5rem mở bên phải để vẫn thấy bảng. Dưới 68rem khung này đè lên nội dung; dưới 48rem menu chuyển lên đầu trang. Bảng tự ẩn cột phụ (`minor`) theo bề rộng của vùng chứa, không phải của màn hình.

## Elevation & Depth

Mặt phẳng. Bóng đổ chỉ dành cho thứ nằm trên mặt giấy: lưới chọn tháng, hộp thoại, thông báo, và khung nhập liệu trên màn hình nhỏ.

## Shapes

Bo góc 5px, hộp thoại 8px. Đường đứt nét chỉ dùng cho ô thả file.

## Components

- **Thanh chọn tháng (`MonthPicker`):** cao bằng nút (2.5rem). Mũi tên hai bên để lùi hoặc tiến, bấm vào tên tháng để mở lưới 12 tháng. Đang xem tháng khác thì có thêm nút "Về tháng này". Thanh chọn năm ở trang Ngày lễ dùng chung khung này.
- **Logo (`logo.svg`):** một ô cửa sáng đèn có người bên trong, lấy từ tranh đăng nhập.
- **Trang đăng nhập (`LoginPage`):** đăng nhập, quên mật khẩu và đặt lại mật khẩu dùng chung khung này; chuyển qua lại thì tranh không chạy lại.
- **Ô mật khẩu (`PasswordField`):** có nút con mắt để hiện hoặc ẩn mật khẩu.
- **Tranh đăng nhập (`OfficeScene`):** toà văn phòng lúc chiều tối, mỗi ô cửa sáng đèn là một người đang làm việc. Vẽ bằng SVG, mảng màu phẳng. Khi mở trang, đèn các phòng lần lượt bật lên trong khoảng 1,4 giây.
- **Menu:** chia nhóm theo việc (Nhân sự, Thời gian làm việc, Tiền lương, Hệ thống, Cá nhân, Phòng của tôi), mỗi trang có biểu tượng Lucide và số đơn đang chờ duyệt. Chỉ có một nhóm thì không ghi tên nhóm. Trang đang mở là thẻ trắng nối liền vào mặt giấy. Màn hình thấp thì chỉ danh sách trang cuộn.
- **Các con số đầu trang (`Figures`):** nhãn nhỏ ở trên, giá trị ở dưới. `lead` viết lớn số đầu tiên. Không đóng khung từng số.
- **Ba bước của tháng (`progress`):** thanh tiến trình ở Tổng quan: xanh là xong, hổ phách là cần kiểm tra, xám là chưa làm. Việc khác đang chờ nằm trong danh sách "Cần xử lý" ngay dưới, hợp đồng quá hạn đứng đầu.
- **Nhãn tình trạng (`Tag`):** dấu tròn kèm chữ. Chỉ `warn` (cần xử lý) và `bad` (bất lợi) có nền màu; `good` và `idle` không có, để lướt bảng dài là thấy ngay dòng cần xem.
- **Bảng:** đường kẻ đầu bảng 2px, tiêu đề cột bấm để sắp xếp. Số căn phải, đơn vị ghi ở tên cột. Số 0 viết mờ (`Count`). Ô có nhiều mức thì ghi tên từng mức, không gộp thành "150% / 200% / 300%".
- **Lịch từng ngày (`DayCalendar`):** một tháng của một người, tuần bắt đầu từ thứ hai. Vạch trên mỗi ngày dùng cùng màu với bảng chấm công và luôn có chữ Làm, Phép, Lễ, Vắng; tên ngày lễ ghi ở dưới lịch. Dưới đó là giờ vào, giờ ra, số phút muộn hoặc sớm. Ngày cần kiểm tra có dấu tam giác màu hổ phách, chú thích ở dưới lịch. Nhân sự bấm vào ngày để sửa, nhân viên chỉ xem.
- **Từng khoản lương (`PayLines`):** tên khoản, cách tính ghi nhỏ ở dưới, số tiền căn phải. Khoản trừ có dấu trừ, cùng màu chữ thường; chỉ tiền phạt của các tháng cũ dùng màu đỏ.
- **Khung nhập liệu (`Panel`):** thêm, sửa, tải file. Lỗi hiện ngay trên nút lưu.
- **Nhập từ máy chấm công (`PunchImportPanel`):** chọn file, xem trước, rồi mới nhập. Nút ghi rõ số ngày công sẽ lưu.
- **Thêm khoản cho nhiều người (`BulkPayItemsPanel`):** nhập mức chung, danh sách bên dưới hiện số tiền của từng người để sửa hoặc bỏ chọn. Nút ghi rõ số người, tổng tiền ở đầu danh sách. Cuối khung là các khoản đang có trong tháng, xóa được cả nhóm khi nhập nhầm.
- **Sửa một ngày (`DayPanel`):** nói vì sao cần kiểm tra và đang tính là gì, có nút giữ nguyên đặt tên theo kết quả ("Đúng là vắng", "Không tăng ca"). Form điền sẵn giá trị hợp lý; lưu xong tự sang ngày tiếp theo.
- **Hộp thoại (`Dialog`):** để xác nhận thao tác mất dữ liệu, đổi mật khẩu hoặc email nhận thư, và vài thiết lập ngắn (lương cơ bản, giờ làm việc).
- **Trạng thái:** đang tải hiện khung chờ, lỗi có nút "Thử lại", trang trống nói rõ bước tiếp theo, kèm ô cửa có con mèo của tranh đăng nhập (`OfficeWindow`). Mất kết nối thì là ô cửa tắt đèn. Bộ lọc không khớp thì không có tranh.

## Do's and Don'ts

### Do:
- **Do** ghi giá trị cạnh mọi thanh và cột biểu đồ.
- **Do** đặt tên nút theo việc nó làm: "Tính lại lương", không phải "Xác nhận".

### Don't:
- **Don't** dùng màu đỏ để trang trí hoặc nhấn mạnh.
- **Don't** tô nền màu cho tình trạng bình thường.
- **Don't** thêm lưới thẻ số liệu, thẻ lồng thẻ, gradient hay avatar chữ cái.
- **Don't** mở hộp thoại cho việc làm được trong khung nhập liệu.
