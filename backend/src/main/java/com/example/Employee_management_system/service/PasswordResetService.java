package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.PasswordReset;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.mail.Mail;
import com.example.Employee_management_system.mail.Mailer;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.PasswordResetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Đặt lại mật khẩu bằng link gửi tới email của tài khoản. */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    // Giao diện ghi cùng con số này, xem LoginPage.jsx
    private static final Duration LIFETIME = Duration.ofMinutes(30);
    /** Để người lạ không gửi được hàng loạt thư tới hộp thư của người khác */
    private static final int MAX_PER_HOUR = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AccountRepository accountRepo;
    private final PasswordResetRepository resetRepo;
    private final AccountService accountService;
    private final Mailer mailer;
    private final TransactionTemplate transaction;

    /**
     * Chạy ở luồng khác, nên request trả lời giống nhau và nhanh như nhau dù tài khoản có tồn tại hay không.
     * Không gửi được vì lý do gì cũng không báo cho người gọi.
     */
    @Async
    public void sendLink(String username) {
        if (!mailer.isEnabled()) return;
        // Lưu xong mới gửi, để link trong thư chắc chắn dùng được
        Optional<Mail> mail = transaction.execute(status -> createLink(username.trim().toLowerCase(Locale.ROOT)));
        mail.ifPresent(m -> mailer.send(List.of(m), "đặt lại mật khẩu"));
    }

    private Optional<Mail> createLink(String username) {
        Account account = accountRepo.findByUsername(username).flatMap(a -> accountRepo.findForUpdate(a.getId())).orElse(null);
        if (account == null || !account.isEnabled() || account.getEmail() == null) return Optional.empty();

        Instant now = Instant.now();
        Instant anHourAgo = now.minus(Duration.ofHours(1));
        if (resetRepo.countByAccountIdAndCreatedAtAfter(account.getId(), anHourAgo) >= MAX_PER_HOUR) return Optional.empty();
        resetRepo.deleteCreatedBefore(anHourAgo);

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        resetRepo.save(PasswordReset.builder().accountId(account.getId()).tokenHash(hash(token))
                .createdAt(now).expiresAt(now.plus(LIFETIME)).build());
        return Optional.of(new Mail(account.getEmail(), "Đặt lại mật khẩu", """
                Có người vừa yêu cầu đặt lại mật khẩu cho tài khoản %s.

                Mở link này để đặt mật khẩu mới. Link dùng được một lần, trong %d phút:
                %s

                Nếu không phải bạn yêu cầu, hãy bỏ qua thư này. Mật khẩu của bạn vẫn như cũ.
                """.formatted(account.getUsername(), LIFETIME.toMinutes(),
                // Phần sau dấu # không được trình duyệt gửi lên máy chủ, nên token không nằm trong log của nginx
                mailer.linkTo("/dat-lai-mat-khau?token=" + token))));
    }

    /** Mọi link của tài khoản hết dùng được và mọi thiết bị bị đăng xuất. */
    @Transactional
    public void reset(String token, String newPassword) {
        String hash = hash(token);
        PasswordReset reset = resetRepo.findByTokenHash(hash).orElseThrow(PasswordResetService::invalidLink);
        // Khóa rồi mới xem link còn dùng được không, để hai request cùng lúc chỉ một cái thành công
        Account account = accountRepo.findForUpdate(reset.getAccountId()).orElseThrow(PasswordResetService::invalidLink);
        if (!account.isEnabled() || !resetRepo.existsByTokenHashAndExpiresAtAfter(hash, Instant.now())) throw invalidLink();
        accountService.recoverPassword(account, newPassword);
    }

    private static BadRequestException invalidLink() {
        return new BadRequestException("Link đặt lại mật khẩu không đúng, đã dùng rồi hoặc đã hết hạn. Hãy yêu cầu link mới.");
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
