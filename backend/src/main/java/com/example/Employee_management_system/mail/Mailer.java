package com.example.Employee_management_system.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Gửi thư qua SMTP. Chưa cấu hình máy chủ thư thì mọi thứ khác vẫn chạy, chỉ là không có thư nào được gửi. */
@Slf4j
@Component
public class Mailer {

    private static final String SENDER_NAME = "Quản lý nhân viên";

    private final JavaMailSender sender;
    private final String from;
    private final String url;

    Mailer(ObjectProvider<JavaMailSender> sender, @Value("${spring.mail.host:}") String host,
           @Value("${spring.mail.username:}") String username, @Value("${app.mail.from:}") String from,
           @Value("${app.url:http://localhost:5173}") String url) {
        this.from = from.isBlank() ? username : from;
        // Biến môi trường để trống vẫn làm Spring tạo JavaMailSender, nên phải tự xem host
        this.sender = host.isBlank() || this.from.isBlank() ? null : sender.getIfAvailable();
        this.url = url.replaceAll("/+$", "");
        if (!host.isBlank() && this.from.isBlank()) {
            log.warn("Có máy chủ thư nhưng thiếu địa chỉ gửi (app.mail.from), nên không gửi thư");
        }
    }

    public boolean isEnabled() {
        return sender != null;
    }

    /** Link tới một trang của giao diện. Lấy từ cấu hình chứ không từ header Host, vì người gửi request sửa được header. */
    public String linkTo(String page) {
        return url + "/#" + page;
    }

    /**
     * Không ném lỗi: thư hỏng không được làm hỏng việc đã xong. Gửi nhiều thư thì chỉ kết nối một lần.
     *
     * @param about việc cần báo, để ghi log. Log không có địa chỉ và nội dung thư.
     */
    public void send(List<Mail> mails, String about) {
        if (!isEnabled() || mails.isEmpty()) return;
        try {
            sender.send(mails.stream().map(this::toMessage).toArray(MimeMessage[]::new));
        } catch (MailSendException e) {
            int failed = e.getFailedMessages().isEmpty() ? mails.size() : e.getFailedMessages().size();
            log.warn("Không gửi được {}/{} thư ({}): {}", failed, mails.size(), about, reason(e));
        } catch (MailException e) {
            log.warn("Không gửi được {} thư ({}): {}", mails.size(), about, reason(e));
        }
    }

    // Lời báo lỗi của máy chủ thư có thể kèm địa chỉ người nhận
    private static String reason(MailException e) {
        Throwable cause = e.getMostSpecificCause();
        return e.getClass().getSimpleName() + (cause == e ? "" : ", " + cause.getClass().getSimpleName());
    }

    private MimeMessage toMessage(Mail mail) {
        MimeMessage message = sender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(from, SENDER_NAME);
            helper.setTo(mail.to());
            helper.setSubject(mail.subject());
            helper.setText(mail.text());
            return message;
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new MailPreparationException(e);
        }
    }
}
