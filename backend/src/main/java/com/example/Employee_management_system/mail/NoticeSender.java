package com.example.Employee_management_system.mail;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/** Gửi thư sau khi thao tác đã lưu xong, ở luồng khác để người dùng không phải chờ máy chủ thư. */
@Component
@RequiredArgsConstructor
class NoticeSender {

    private final AccountRepository accountRepo;
    private final Mailer mailer;

    /** Chỉ gửi tới email của tài khoản đang mở. Người chưa có tài khoản thì không mở được trang trong thư. */
    @Async
    @TransactionalEventListener
    public void on(Notice notice) {
        if (!mailer.isEnabled()) return;
        List<Mail> mails = accountRepo.findByEmployeeIdInAndEnabledTrueAndEmailNotNull(notice.employeeIds()).stream()
                .map(Account::getEmail)
                .map(to -> new Mail(to, notice.subject(), """
                        %s

                        Xem chi tiết: %s

                        Thư này được gửi tự động, bạn không cần trả lời.
                        """.formatted(notice.text(), mailer.linkTo(notice.page()))))
                .toList();
        mailer.send(mails, notice.subject());
    }

    @Async
    @TransactionalEventListener
    public void on(SecurityNotice notice) {
        if (notice.to() == null) return;
        mailer.send(List.of(new Mail(notice.to(), "Tài khoản của bạn vừa thay đổi", """
                %s

                Tên đăng nhập: %s

                Nếu không phải bạn làm, hãy báo ngay cho quản trị viên.
                """.formatted(notice.what(), notice.username()))), "thay đổi tài khoản");
    }
}
