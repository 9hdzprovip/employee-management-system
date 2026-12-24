package com.example.Employee_management_system.mail;

import java.util.List;

/**
 * Một việc cần báo cho nhân viên qua email. Phát bằng ApplicationEventPublisher trong transaction của việc đó;
 * NoticeSender chỉ gửi khi transaction đã lưu xong. Thư có thể bị người khác đọc hoặc chuyển tiếp,
 * nên không ghi số tiền, giấy tờ hay lý do từ chối, chỉ dẫn link về trang web.
 *
 * @param page trang của giao diện để xem chi tiết, ví dụ "/toi"
 */
public record Notice(List<Long> employeeIds, String subject, String text, String page) {

    public Notice(Long employeeId, String subject, String text, String page) {
        this(List.of(employeeId), subject, text, page);
    }
}
