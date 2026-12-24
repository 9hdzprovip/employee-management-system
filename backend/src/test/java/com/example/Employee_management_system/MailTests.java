package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.dto.LeaveDecisionDTO;
import com.example.Employee_management_system.dto.LeaveRequestCreateDTO;
import com.example.Employee_management_system.dto.OvertimeRequestCreateDTO;
import com.example.Employee_management_system.dto.ProfileRequestCreateDTO;
import com.example.Employee_management_system.dto.ProfileRequestDecisionDTO;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.mail.Notice;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.*;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.TaskDecorator;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Đặt lại mật khẩu qua email và thông báo. Máy chủ thư là giả, còn lại chạy thật, kể cả gửi ở luồng khác. */
@SpringBootTest(properties = {"spring.mail.host=thu.test", "app.mail.from=nhansu@congty.test", "app.url=https://nhansu.congty.test/"})
@AutoConfigureMockMvc
class MailTests {

    private static final String PASSWORD = "mat-khau-123";
    private static final String NEW_PASSWORD = "mat-khau-moi-456";
    private static final String EMAIL = "an@congty.test";

    record Sent(String to, String subject, String text) {
    }

    /** Giữ thư lại thay vì gửi đi. */
    static class FakeMailServer extends JavaMailSenderImpl {
        final List<Sent> sent = new CopyOnWriteArrayList<>();
        volatile boolean down;

        @Override
        protected void doSend(MimeMessage[] messages, Object[] originals) {
            if (down) throw new MailSendException("Máy chủ thư hỏng");
            for (MimeMessage m : messages) {
                try {
                    assertEquals("nhansu@congty.test", ((InternetAddress) m.getFrom()[0]).getAddress());
                    sent.add(new Sent(m.getRecipients(Message.RecipientType.TO)[0].toString(), m.getSubject(), (String) m.getContent()));
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }

    // Tự đếm việc chưa xong: getTaskCount() của ThreadPoolExecutor chỉ gần đúng, bỏ sót việc vừa rời hàng đợi mà chưa bắt đầu chạy
    private static final AtomicInteger PENDING = new AtomicInteger();

    @TestConfiguration
    static class Config {
        @Bean
        TaskDecorator countPending() {
            return task -> {
                PENDING.incrementAndGet();
                return () -> {
                    try {
                        task.run();
                    } finally {
                        PENDING.decrementAndGet();
                    }
                };
            };
        }

        @Bean
        FakeMailServer mailServer() {
            return new FakeMailServer();
        }
    }

    @Autowired private FakeMailServer server;
    @Autowired private MockMvc mockMvc;
    @Autowired private AccountService accountService;
    @Autowired private AccountRepository accountRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private PasswordResetRepository resetRepo;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private LeaveService leaveService;
    @Autowired private OvertimeService overtimeService;
    @Autowired private ProfileRequestService profileRequests;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private TransactionTemplate transaction;

    private Long an;
    private Long accountId;
    private Long bossId;

    @BeforeEach
    void setUp() {
        clean();
        an = saveEmployee("An", "0900000001");
        bossId = accountService.create(new AccountCreateDTO("boss", PASSWORD, Role.ADMIN, null, "boss@congty.test")).getId();
        accountId = accountService.create(new AccountCreateDTO("an", PASSWORD, Role.EMPLOYEE, an, " An@CongTy.test ")).getId();
        waitForMail();
        server.sent.clear();
    }

    @AfterEach
    void clean() {
        waitForMail();
        server.down = false;
        jdbc.update("DELETE FROM audit_logs");
        accountRepo.deleteAll();
        employeeRepo.deleteAll();
    }

    private Long saveEmployee(String name, String phone) {
        return employeeRepo.save(Employee.builder().name(name).gender("Nam").phone(phone).position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2020, 1, 1)).build()).getId();
    }

    /** Chờ các luồng gửi thư làm xong, để kiểm tra được cả việc không có thư nào. */
    private void waitForMail() {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (PENDING.get() > 0) {
            assertTrue(System.nanoTime() < deadline, "Gửi thư quá lâu");
            Thread.onSpinWait();
        }
    }

    private ResultActions send(String url, String json) throws Exception {
        return mockMvc.perform(post(url).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void forgot(String username) throws Exception {
        send("/auth/forgot-password", "{\"username\":\"" + username + "\"}")
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        waitForMail();
    }

    private ResultActions reset(String token, String password) throws Exception {
        return send("/auth/reset-password", "{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}");
    }

    private ResultActions tryLogin(String password) throws Exception {
        return mockMvc.perform(post("/auth/login").with(csrf()).param("username", "an").param("password", password));
    }

    /** Lấy token trong thư gần nhất và xóa hộp thư. */
    private String takeToken() {
        Sent mail = server.sent.get(server.sent.size() - 1);
        Matcher m = Pattern.compile("https://nhansu\\.congty\\.test/#/dat-lai-mat-khau\\?token=([\\w-]{43})\\s").matcher(mail.text());
        assertTrue(m.find(), mail.text());
        server.sent.clear();
        return m.group(1);
    }

    @Test
    void aLinkResetsThePasswordOnceAndSignsOutEverywhere() throws Exception {
        MockHttpSession session = (MockHttpSession) tryLogin(PASSWORD).andReturn().getRequest().getSession();
        forgot(" AN ");
        assertEquals(1, server.sent.size());
        assertEquals(EMAIL, server.sent.get(0).to());
        assertEquals("Đặt lại mật khẩu", server.sent.get(0).subject());
        String token = takeToken();
        assertTrue(resetRepo.findAll().stream().noneMatch(r -> r.getTokenHash().contains(token)), "Chỉ được lưu mã băm");

        // Mật khẩu không hợp lệ thì link vẫn còn dùng được
        reset(token, "ngan").andExpect(status().isBadRequest());
        tryLogin(PASSWORD).andExpect(status().isNoContent());

        reset(token, NEW_PASSWORD).andExpect(status().isNoContent());
        tryLogin(PASSWORD).andExpect(status().isUnauthorized());
        tryLogin(NEW_PASSWORD).andExpect(status().isNoContent());
        mockMvc.perform(get("/auth/me").session(session)).andExpect(status().isUnauthorized());
        reset(token, PASSWORD).andExpect(status().isBadRequest());

        waitForMail();
        assertEquals(List.of("Tài khoản của bạn vừa thay đổi"), server.sent.stream().map(Sent::subject).toList());
        Map<String, Object> log = jdbc.queryForMap("SELECT * FROM audit_logs WHERE action = 'ACCOUNT_PASSWORD_RECOVERED'");
        assertNull(log.get("actor_username"), "Không được ghi anonymousUser");
        assertEquals("an", log.get("target"));
    }

    @Test
    void theAnswerDoesNotRevealWhichAccountsExist() throws Exception {
        accountService.create(new AccountCreateDTO("khongemail", PASSWORD, Role.HR, null));
        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, false, an), bossId);
        // forgot() kiểm tra mọi trường hợp đều trả lời giống nhau
        forgot("khong-co");
        forgot("khongemail");
        forgot("an");
        assertEquals(List.of(), server.sent);
        assertEquals(0, resetRepo.count());
    }

    @Test
    void linksStopWorkingWhenTheyExpireOrTheAccountChanges() throws Exception {
        forgot("an");
        String expired = takeToken();
        PasswordReset row = resetRepo.findAll().get(0);
        resetRepo.deleteAll();
        resetRepo.save(PasswordReset.builder().accountId(accountId).tokenHash(row.getTokenHash())
                .createdAt(row.getCreatedAt()).expiresAt(Instant.now().minusSeconds(1)).build());
        reset(expired, NEW_PASSWORD).andExpect(status().isBadRequest());
        reset("khong-co-that", NEW_PASSWORD).andExpect(status().isBadRequest());

        forgot("an");
        String beforeEmailChange = takeToken();
        accountService.changeOwnEmail(accountId, PASSWORD, "khac@congty.test");
        reset(beforeEmailChange, NEW_PASSWORD).andExpect(status().isBadRequest());

        waitForMail();
        forgot("an");
        String beforeLock = takeToken();
        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, false, an), bossId);
        reset(beforeLock, NEW_PASSWORD).andExpect(status().isBadRequest());
        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, true, an), bossId);
        accountService.resetPassword(accountId, PASSWORD);
        reset(beforeLock, NEW_PASSWORD).andExpect(status().isBadRequest());
        tryLogin(PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void atMostThreeLinksAnHour() throws Exception {
        for (int i = 0; i < 5; i++) forgot("an");
        assertEquals(3, server.sent.size());
        // Yêu cầu mới không làm hỏng link cũ, để người lạ không phá được việc đặt lại mật khẩu
        Matcher m = Pattern.compile("token=([\\w-]+)").matcher(server.sent.get(0).text());
        assertTrue(m.find());
        reset(m.group(1), NEW_PASSWORD).andExpect(status().isNoContent());
        assertEquals(0, resetRepo.count(), "Các link còn lại cũng phải hết dùng được");
    }

    @Test
    void oneLinkUsedTwiceAtOnceWorksOnce() throws Exception {
        forgot("an");
        String token = takeToken();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> use = () -> reset(token, NEW_PASSWORD).andReturn().getResponse().getStatus();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> f : pool.invokeAll(List.of(use, use))) codes.add(f.get());
            codes.sort(null);
            assertEquals(List.of(204, 400), codes);
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void ownersChangeTheirEmailWithTheirPassword() throws Exception {
        MockHttpSession session = (MockHttpSession) tryLogin(PASSWORD).andReturn().getRequest().getSession();
        for (String body : List.of("{\"email\":\"moi@congty.test\"}", "{\"currentPassword\":\"sai\",\"email\":\"moi@congty.test\"}",
                "{\"currentPassword\":\"" + PASSWORD + "\",\"email\":\"a,b@congty.test\"}")) {
            mockMvc.perform(put("/auth/email").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(put("/auth/email").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"" + PASSWORD + "\",\"email\":\"moi@congty.test\"}")).andExpect(status().isNoContent());
        mockMvc.perform(get("/auth/me").session(session)).andExpect(jsonPath("$.email").value("moi@congty.test"));
        waitForMail();
        assertEquals(List.of(EMAIL, "moi@congty.test"), server.sent.stream().map(Sent::to).sorted().toList(), "Báo cho cả hai địa chỉ");
        assertEquals("Đổi sang email khác", jdbc.queryForObject("SELECT description FROM audit_logs WHERE action = 'ACCOUNT_EMAIL_CHANGED'", String.class));

        mockMvc.perform(put("/auth/email").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminsLeaveOrClearTheEmailWhenUpdating() {
        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, true, an), bossId);
        assertEquals(EMAIL, accountService.getById(accountId).getEmail());
        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, true, an, ""), bossId);
        assertNull(accountService.getById(accountId).getEmail());
        assertThrows(BadRequestException.class, () -> accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, true, an, "abc"), bossId));
    }

    @Test
    void employeesHearAboutDecisions() {
        LocalDate day = LocalDate.now().plusMonths(1);
        while (day.getDayOfWeek().getValue() != 3) day = day.plusDays(1);
        Long leave = leaveService.submit(an, new LeaveRequestCreateDTO(day, day, "Chuyện riêng tư")).id();
        Long overtime = overtimeService.submit(an, new OvertimeRequestCreateDTO(day.plusDays(1), 2.0, "Gấp")).id();
        Long profile = profileRequests.submit(an, new ProfileRequestCreateDTO("An Mới", null, null, null, null)).id();
        waitForMail();
        assertEquals(List.of(), server.sent, "Gửi đơn thì chưa báo gì");

        leaveService.decideAsHr(null, leave, new LeaveDecisionDTO(false, "Lý do kín"), "boss");
        overtimeService.decideAsHr(null, overtime, new LeaveDecisionDTO(true, null), "boss");
        profileRequests.decide(null, profile, new ProfileRequestDecisionDTO(true, null), "boss");
        overtimeService.cancelAsHr(overtime, "Đổi kế hoạch", "boss");
        waitForMail();
        assertEquals(List.of("Yêu cầu sửa thông tin đã được duyệt", "Đơn nghỉ phép bị từ chối", "Đơn tăng ca đã bị nhân sự hủy", "Đơn tăng ca đã được duyệt"),
                server.sent.stream().map(Sent::subject).sorted().toList());
        assertTrue(server.sent.stream().allMatch(m -> m.to().equals(EMAIL)));
        assertTrue(server.sent.stream().noneMatch(m -> m.text().contains("Lý do kín") || m.text().contains("An Mới")));
        assertTrue(server.sent.stream().anyMatch(m -> m.text().contains("https://nhansu.congty.test/#/nghi-phep-cua-toi")));

        // Tự rút đơn thì không báo cho chính mình
        server.sent.clear();
        Long own = leaveService.submit(an, new LeaveRequestCreateDTO(day, day, "Đổi ý")).id();
        leaveService.withdraw(an, own, "an");
        waitForMail();
        assertEquals(List.of(), server.sent);
    }

    @Test
    void nothingIsSentWhenTheWorkIsRolledBackOrTheAccountIsLocked() {
        Notice notice = new Notice(List.of(an), "Thử", "Thử.", "/toi");
        transaction.executeWithoutResult(status -> {
            events.publishEvent(notice);
            status.setRollbackOnly();
        });
        waitForMail();
        assertEquals(List.of(), server.sent);

        accountService.update(accountId, new AccountUpdateDTO(Role.EMPLOYEE, false, an), bossId);
        transaction.executeWithoutResult(status -> events.publishEvent(notice));
        waitForMail();
        assertEquals(List.of(), server.sent);
    }

    @Test
    void aBrokenMailServerDoesNotBreakTheWork() throws Exception {
        server.down = true;
        accountService.changeOwnPassword(accountId, PASSWORD, NEW_PASSWORD);
        forgot("an");
        tryLogin(NEW_PASSWORD).andExpect(status().isNoContent());
        assertEquals(List.of(), server.sent);
    }
}
