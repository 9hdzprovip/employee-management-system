# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Users

Suy ra từ mã nguồn và yêu cầu của chủ dự án, chưa phỏng vấn người dùng:

- **Nhân sự / kế toán:** ngồi máy tính ở văn phòng. Mỗi tuần hoặc mỗi tháng nhập file từ máy chấm công, xử lý các ngày bất thường, tính lương và kiểm tra lại từng người.
- **Quản trị viên:** làm như nhân sự, thêm việc cấp tài khoản và đặt lại mật khẩu cho người chưa có email.
- **Trưởng phòng:** xem ngày công, duyệt đơn nghỉ phép và tăng ca của người trong phòng mình.
- **Nhân viên:** thỉnh thoảng mở, thường bằng điện thoại, để xem ngày công, lương và gửi đơn nghỉ phép, tăng ca.

## Product Purpose

Quản lý hồ sơ nhân viên, chấm công theo tháng và bảng lương ở một chỗ. Thành công là mỗi tháng nhân sự biết ngay việc nào chưa xong, và nhân viên tự xem được lương mà không phải hỏi.

## Operating Context

Mọi việc xoay quanh tháng: nhập file chấm công, kiểm tra các ngày bất thường, tính lương, xem lại. Nhập lại chấm công không tự tính lại lương.

## Capabilities and Constraints

- Ba quyền: Quản trị viên, Nhân sự, Nhân viên. Nhân viên chỉ xem được dữ liệu của mình. Trưởng phòng, dù có quyền nào, xem thêm được ngày công của phòng mình nhưng không xem được lương.
- Công thức lương: lương cơ bản ÷ 26 × số ngày được trả lương + tăng ca theo hệ số (150%, 200%, 300%) + phụ cấp, thưởng − bảo hiểm bắt buộc − thuế thu nhập cá nhân − khấu trừ. Các tháng trả lương trước khi có cách tính này giữ công thức cũ. Các con số đổi được theo tháng ở trang Cấu hình lương.
- Lưu chấm công từng ngày. Các tháng cũ chỉ có số tổng.
- Gửi email khi có máy chủ thư: link đặt lại mật khẩu, kết quả duyệt đơn, tin có phiếu lương. Thư không ghi số tiền.
- Đồ án môn học Project I.

## Brand Commitments

Tên hệ thống là **StaffRoll**: *staff* là nhân viên, *roll* gợi cả điểm danh (*roll call*) lẫn bảng lương (*payroll*). Dòng phụ: "Nhân sự, chấm công và tiền lương".

Giao diện, thông báo và chú thích trong mã nguồn đều bằng tiếng Việt.

## Product Principles

1. Tháng là đơn vị làm việc: luôn thấy đang xem tháng nào.
2. Nói rõ việc cần làm tiếp theo, không chỉ hiện số liệu.
3. Con số đọc được ngay, không phải rê chuột.
4. Thao tác xóa hoặc ghi đè phải nói rõ sẽ mất gì.

## Accessibility & Inclusion

Tương phản chữ tối thiểu 4,5:1, dùng được bằng bàn phím, tôn trọng cài đặt giảm chuyển động. Màu sắc không bao giờ là dấu hiệu duy nhất.
