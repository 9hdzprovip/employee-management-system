package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.dto.DepartmentDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.AuditService;
import com.example.Employee_management_system.service.BaseSalaryService;
import com.example.Employee_management_system.service.DepartmentService;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.PayrollMonthService;
import com.example.Employee_management_system.service.PayrollSettingService;
import com.example.Employee_management_system.service.SalaryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Không đặt @Transactional ở đây: test cần thấy việc rollback thật của service
@SpringBootTest
@AutoConfigureMockMvc
class AuditLogTests {

    private static final String MONTH = "2026-11";
    private static final String PASSWORD = "mat-khau-123";
    private static final String NEW_PASSWORD = "mat-khau-moi-456";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transaction;
    @Autowired private AuditService audit;
    @Autowired private AccountService accountService;
    @Autowired private EmployeeService employeeService;
    @Autowired private DepartmentService departmentService;
    @Autowired private BaseSalaryService baseSalaryService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private SalaryService salaryService;
    @Autowired private PayrollMonthService payrollMonths;
    @Autowired private PayrollSettingService payrollSettings;
    @Autowired private AccountRepository accountRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private DepartmentRepository departmentRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private PayrollSettingRepository settingRepo;

    private Long an;
    private String anName;
    private Long bossId;
    private Long hrId;

    private record Entry(Long actorId, String actor, String action, String targetId, String target, String description) {}

    @BeforeEach
    void setUp() {
        cleanUp();
        bossId = createAccount("boss", Role.ADMIN, null);
        hrId = createAccount("hr", Role.HR, null);
        an = hire("An", "0900000001");
        anName = "An (NV%03d)".formatted(an);
        clearLog();
        actAs(bossId);
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void cleanUp() {
        TestSecurityContextHolder.clearContext();
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        accountRepo.deleteAll();
        employeeRepo.deleteAll();
        departmentRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        settingRepo.deleteAll(settingRepo.findAll().stream().filter(s -> !s.getEffectiveMonth().equals("2000-01")).toList());
        clearLog();
    }

    private void clearLog() {
        jdbc.update("DELETE FROM audit_logs");
    }

    private Long createAccount(String username, Role role, Long employeeId) {
        return accountService.create(new AccountCreateDTO(username, PASSWORD, role, employeeId)).getId();
    }

    private Long hire(String name, String phone) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(26_000_000)).build()).getId();
    }

    private void actAs(Long accountId) {
        Account account = accountRepo.findById(accountId).orElseThrow();
        AccountPrincipal principal = new AccountPrincipal(account);
        TestSecurityContextHolder.setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    /** Bỏ người dùng của actAs trước, vì MockMvc ưu tiên người đó hơn session */
    private MockHttpSession login(String username) throws Exception {
        TestSecurityContextHolder.clearContext();
        return (MockHttpSession) mockMvc.perform(post("/auth/login").with(csrf())
                        .param("username", username).param("password", PASSWORD)).andExpect(status().isNoContent())
                .andReturn().getRequest().getSession();
    }

    /** Các dòng đã ghi, cũ nhất trước */
    private List<Entry> entries() {
        return jdbc.query("SELECT * FROM audit_logs ORDER BY id", (row, i) -> new Entry(
                row.getObject("actor_id") == null ? null : row.getLong("actor_id"), row.getString("actor_username"),
                row.getString("action"), row.getString("target_id"), row.getString("target"), row.getString("description")));
    }

    /** Thao tác vừa làm để lại đúng một dòng, do tài khoản boss */
    private void assertLogged(AuditAction action, Object targetId, String target, String description) {
        assertEquals(List.of(new Entry(bossId, "boss", action.name(), targetId.toString(), target, description)), entries());
        clearLog();
    }

    private void assertNothingLogged() {
        assertEquals(List.of(), entries());
    }

    private void importAttendance() {
        attendanceService.processAttendance(List.of(
                new DailyRecord(an, LocalDate.of(2026, 11, 2), "WORK", 0.0),
                new DailyRecord(an, LocalDate.of(2026, 11, 3), "WORK", 0.0)), MONTH);
    }

    // 26 triệu / 26 * 2 ngày + 500.000 phụ cấp
    private void closeMonth() {
        importAttendance();
        salaryService.calculateSalaryMonthly(MONTH);
        salaryService.close(MONTH, BigDecimal.valueOf(2_500_000), "boss");
    }

    private static PayrollSettingDTO setting(String month, long overtimeRate, long travelAllowance) {
        return new PayrollSettingDTO(month, BigDecimal.valueOf(26), BigDecimal.valueOf(overtimeRate),
                BigDecimal.valueOf(100_000), BigDecimal.valueOf(travelAllowance));
    }

    @Test
    void recordsBaseSalaryChanges() {
        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", BigDecimal.valueOf(30_000_000)));
        assertLogged(AuditAction.BASE_SALARY_ADDED, an, anName, "Mức từ tháng 12/2026: 30.000.000 ₫");

        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", new BigDecimal("31000000.5")));
        assertLogged(AuditAction.BASE_SALARY_CHANGED, an, anName, "Mức từ tháng 12/2026: 30.000.000 ₫ → 31.000.000,5 ₫");

        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", new BigDecimal("31000000.50")));
        assertNothingLogged();

        baseSalaryService.delete(an, "2026-12");
        assertLogged(AuditAction.BASE_SALARY_DELETED, an, anName, "Mức từ tháng 12/2026: 31.000.000,5 ₫");

        Long binh = hire("Bình", "0900000002");
        assertLogged(AuditAction.BASE_SALARY_ADDED, binh, "Bình (NV%03d)".formatted(binh), "Mức từ tháng 1/2024: 26.000.000 ₫");
    }

    @Test
    void recordsPayrollSettingChanges() {
        payrollSettings.save(setting("2026-12", 60_000, 500_000));
        assertLogged(AuditAction.PAYROLL_SETTING_ADDED, "2026-12", "Mức từ tháng 12/2026",
                "Ngày công chuẩn 26; tăng ca 60.000 ₫/giờ; phạt nghỉ không phép 100.000 ₫/ngày; phụ cấp đi lại 500.000 ₫/tháng");

        payrollSettings.save(setting("2026-12", 80_000, 0));
        assertLogged(AuditAction.PAYROLL_SETTING_CHANGED, "2026-12", "Mức từ tháng 12/2026",
                "Tăng ca 60.000 ₫/giờ → 80.000 ₫/giờ; phụ cấp đi lại 500.000 ₫/tháng → 0 ₫/tháng");

        payrollSettings.save(setting("2026-12", 80_000, 0));
        // Mức ban đầu, lưu lại đúng các số cũ
        payrollSettings.save(setting("2000-01", 50_000, 500_000));
        assertNothingLogged();

        payrollSettings.delete("2026-12");
        assertLogged(AuditAction.PAYROLL_SETTING_DELETED, "2026-12", "Mức từ tháng 12/2026",
                "Ngày công chuẩn 26; tăng ca 80.000 ₫/giờ; phạt nghỉ không phép 100.000 ₫/ngày; phụ cấp đi lại 0 ₫/tháng");
    }

    @Test
    void recordsEachStepOfAPayroll() {
        importAttendance();
        assertLogged(AuditAction.ATTENDANCE_IMPORTED, MONTH, "Chấm công tháng 11/2026", "1 người, 2 dòng");
        importAttendance();
        assertLogged(AuditAction.ATTENDANCE_IMPORTED, MONTH, "Chấm công tháng 11/2026",
                "1 người, 2 dòng, thay dữ liệu cũ của tháng");

        salaryService.calculateSalaryMonthly(MONTH);
        assertLogged(AuditAction.PAYROLL_CALCULATED, MONTH, "Bảng lương tháng 11/2026", "1 người, tổng 2.500.000 ₫");

        baseSalaryService.save(an, new BaseSalaryDTO(MONTH, BigDecimal.valueOf(13_000_000)));
        clearLog();
        salaryService.calculateSalaryMonthly(MONTH);
        assertLogged(AuditAction.PAYROLL_CALCULATED, MONTH, "Bảng lương tháng 11/2026",
                "1 người, tổng 2.500.000 ₫ → 1 người, tổng 1.500.000 ₫");

        salaryService.close(MONTH, BigDecimal.valueOf(1_500_000), "boss");
        assertLogged(AuditAction.PAYROLL_CLOSED, MONTH, "Bảng lương tháng 11/2026", "1 người, tổng 1.500.000 ₫");

        payrollMonths.reopen(MONTH);
        Entry reopened = entries().get(0);
        assertEquals(1, entries().size());
        assertEquals(List.of("PAYROLL_REOPENED", "boss"), List.of(reopened.action(), reopened.actor()));
        assertTrue(reopened.description().startsWith("Trước đó do boss chốt lúc "), reopened::description);
    }

    @Test
    void recordsAccountChanges() {
        Long id = createAccount("Moi", Role.EMPLOYEE, an);
        assertLogged(AuditAction.ACCOUNT_CREATED, id, "moi", "Quyền Nhân viên, gắn với " + anName);

        accountService.update(id, new AccountUpdateDTO(Role.HR, true, an), bossId);
        assertLogged(AuditAction.ACCOUNT_ROLE_CHANGED, id, "moi", "Nhân viên → Nhân sự");
        accountService.update(id, new AccountUpdateDTO(Role.HR, false, an), bossId);
        assertLogged(AuditAction.ACCOUNT_LOCKED, id, "moi", "Không đăng nhập được nữa");
        accountService.update(id, new AccountUpdateDTO(Role.HR, true, an), bossId);
        assertLogged(AuditAction.ACCOUNT_UNLOCKED, id, "moi", "Được đăng nhập lại");
        accountService.update(id, new AccountUpdateDTO(Role.HR, true, null), bossId);
        assertLogged(AuditAction.ACCOUNT_LINK_CHANGED, id, "moi", anName + " → không gắn");
        accountService.update(id, new AccountUpdateDTO(Role.HR, true, null), bossId);
        assertNothingLogged();

        // Một lần lưu đổi nhiều thứ thì mỗi thứ một dòng
        accountService.update(id, new AccountUpdateDTO(Role.EMPLOYEE, false, an), bossId);
        assertEquals(List.of("ACCOUNT_ROLE_CHANGED", "ACCOUNT_LOCKED", "ACCOUNT_LINK_CHANGED"),
                entries().stream().map(Entry::action).toList());
        clearLog();

        accountService.resetPassword(id, NEW_PASSWORD);
        assertLogged(AuditAction.ACCOUNT_PASSWORD_RESET, id, "moi", "Tài khoản bị đăng xuất khỏi mọi thiết bị");
        accountService.delete(id, bossId);
        assertLogged(AuditAction.ACCOUNT_DELETED, id, "moi", "Quyền Nhân viên");

        accountService.changeOwnPassword(bossId, PASSWORD, NEW_PASSWORD);
        assertLogged(AuditAction.ACCOUNT_PASSWORD_CHANGED, bossId, "boss", "Chủ tài khoản tự đổi");
    }

    @Test
    void recordsWhatResigningTakesAway() {
        Long id = createAccount("an", Role.EMPLOYEE, an);
        Long sales = departmentService.create(new DepartmentDTO("Kinh doanh", null)).getId();
        clearLog();
        departmentService.update(sales, new DepartmentDTO("Kinh doanh", an));
        assertLogged(AuditAction.DEPARTMENT_MANAGER_CHANGED, sales, "Kinh doanh", "chưa có → " + anName);
        departmentService.update(sales, new DepartmentDTO("Bán hàng", an));
        assertNothingLogged();

        employeeService.resign(an, LocalDate.of(2026, 11, 30));
        assertEquals(List.of(
                new Entry(bossId, "boss", "DEPARTMENT_MANAGER_CHANGED", sales.toString(), "Bán hàng", anName + " → chưa có, do nghỉ việc"),
                new Entry(bossId, "boss", "ACCOUNT_LOCKED", id.toString(), "an", "Tự khóa vì " + anName + " nghỉ việc")), entries());
        assertFalse(accountRepo.findById(id).orElseThrow().isEnabled());
    }

    @Test
    void resigningSomeoneAlreadyLockedLogsNothing() {
        Long id = createAccount("an", Role.EMPLOYEE, an);
        accountService.update(id, new AccountUpdateDTO(Role.EMPLOYEE, false, an), bossId);
        clearLog();
        employeeService.resign(an, LocalDate.of(2026, 11, 30));
        assertNothingLogged();
    }

    @Test
    void deletingAnEmployeeLogsTheAccountManagerSeatAndSalaries() {
        Long id = createAccount("an", Role.EMPLOYEE, an);
        Long sales = departmentService.create(new DepartmentDTO("Kinh doanh", an)).getId();
        clearLog();
        employeeService.deleteEmployee(an);
        assertEquals(List.of(
                new Entry(bossId, "boss", "ACCOUNT_DELETED", id.toString(), "an", "Xóa theo hồ sơ của " + anName),
                new Entry(bossId, "boss", "DEPARTMENT_MANAGER_CHANGED", sales.toString(), "Kinh doanh", anName + " → chưa có, do xóa hồ sơ"),
                new Entry(bossId, "boss", "BASE_SALARY_DELETED", an.toString(), anName, "Mọi mức lương, do xóa hồ sơ")), entries());
        assertFalse(accountRepo.existsById(id));
        assertNull(departmentRepo.findById(sales).orElseThrow().getManagerId());
        clearLog();

        // Tài khoản HR được giữ lại, chỉ mất liên kết
        Long binh = hire("Bình", "0900000002");
        accountService.update(hrId, new AccountUpdateDTO(Role.HR, true, binh), bossId);
        clearLog();
        employeeService.deleteEmployee(binh);
        assertEquals("ACCOUNT_LINK_CHANGED", entries().get(0).action());
        assertTrue(accountRepo.existsById(hrId));
    }

    @Test
    void deletingADepartmentLogsItsManager() {
        Long sales = departmentService.create(new DepartmentDTO("Kinh doanh", an)).getId();
        assertLogged(AuditAction.DEPARTMENT_MANAGER_CHANGED, sales, "Kinh doanh", "chưa có → " + anName);
        departmentService.delete(sales);
        assertLogged(AuditAction.DEPARTMENT_MANAGER_CHANGED, sales, "Kinh doanh",
                anName + " thôi làm trưởng phòng, do xóa phòng ban");
    }

    @Test
    void aClosedMonthRejectsChangesWithoutLoggingThem() {
        closeMonth();
        clearLog();

        assertThrows(BadRequestException.class, this::importAttendance);
        assertThrows(BadRequestException.class, () -> salaryService.calculateSalaryMonthly(MONTH));
        assertThrows(BadRequestException.class, () -> salaryService.close(MONTH, BigDecimal.valueOf(2_500_000), "boss"));
        assertThrows(BadRequestException.class,
                () -> baseSalaryService.save(an, new BaseSalaryDTO(MONTH, BigDecimal.valueOf(30_000_000))));
        assertThrows(BadRequestException.class, () -> payrollSettings.save(setting(MONTH, 1, 1)));
        assertNothingLogged();
    }

    @Test
    void rejectedAccountChangesAreNotLogged() {
        assertThrows(BadRequestException.class, () -> createAccount("boss", Role.HR, null));
        assertThrows(BadRequestException.class, () -> accountService.update(bossId, new AccountUpdateDTO(Role.HR, true, null), bossId));
        assertThrows(BadRequestException.class, () -> accountService.delete(bossId, bossId));
        assertThrows(BadRequestException.class, () -> accountService.resetPassword(hrId, "ngan"));
        assertThrows(BadRequestException.class, () -> accountService.changeOwnPassword(bossId, "sai", NEW_PASSWORD));
        assertThrows(BadRequestException.class, () -> payrollMonths.reopen(MONTH));
        assertNothingLogged();
    }

    @Test
    void aRollbackRemovesTheEntryToo() {
        transaction.executeWithoutResult(tx -> {
            baseSalaryService.save(an, new BaseSalaryDTO("2026-12", BigDecimal.valueOf(30_000_000)));
            assertEquals(1, entries().size());
            tx.setRollbackOnly();
        });
        assertNothingLogged();
        assertEquals(1, baseSalaryService.getHistory(an).size());
    }

    @Test
    void aChangeThatCannotBeLoggedIsRolledBack() {
        // Tên dài hơn cột actor_username nên không ghi được nhật ký
        TestSecurityContextHolder.setAuthentication(
                new UsernamePasswordAuthenticationToken("x".repeat(51), null, List.of()));
        assertThrows(RuntimeException.class,
                () -> baseSalaryService.save(an, new BaseSalaryDTO("2026-12", BigDecimal.valueOf(30_000_000))));
        assertThrows(RuntimeException.class, () -> accountService.update(hrId, new AccountUpdateDTO(Role.ADMIN, true, null), bossId));

        assertNothingLogged();
        assertEquals(1, baseSalaryService.getHistory(an).size());
        assertEquals(Role.HR, accountRepo.findById(hrId).orElseThrow().getRole());
    }

    @Test
    void entriesNeedTheTransactionOfTheChange() {
        assertThrows(IllegalTransactionStateException.class,
                () -> audit.record(AuditAction.ACCOUNT_LOCKED, 1, "an", "Ngoài transaction"));
    }

    @Test
    void theActorIsTheLoggedInAccountOrTheSystem() throws Exception {
        String body = "{\"effectiveMonth\":\"2026-12\",\"amount\":30000000}";
        mockMvc.perform(put("/employees/" + an + "/base-salaries").session(login("hr")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        Entry byHr = entries().get(0);
        assertEquals(List.of(hrId, "hr"), List.of(byHr.actorId(), byHr.actor()));
        clearLog();

        TestSecurityContextHolder.clearContext();
        createAccount("tu-dong", Role.HR, null);
        assertNull(entries().get(0).actorId());
        assertNull(entries().get(0).actor());
    }

    @Test
    void entriesOutliveTheirAccountAndEmployee() throws Exception {
        actAs(hrId);
        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", BigDecimal.valueOf(30_000_000)));
        actAs(bossId);
        accountService.delete(hrId, bossId);
        employeeService.deleteEmployee(an);
        assertFalse(accountRepo.existsById(hrId));
        assertFalse(employeeRepo.existsById(an));

        mockMvc.perform(get("/audit-logs?group=BASE_SALARY").session(login("boss")))
                .andExpect(jsonPath("$.items[1].actorId").value(hrId))
                .andExpect(jsonPath("$.items[1].actorUsername").value("hr"))
                .andExpect(jsonPath("$.items[1].target").value(anName));
    }

    @Test
    void noPasswordOrHashIsEverLogged() {
        Long id = createAccount("moi", Role.HR, null);
        String oldHash = accountRepo.findById(id).orElseThrow().getPasswordHash();
        accountService.resetPassword(id, NEW_PASSWORD);
        String newHash = accountRepo.findById(id).orElseThrow().getPasswordHash();
        accountService.changeOwnPassword(id, NEW_PASSWORD, PASSWORD);
        accountService.delete(id, bossId);

        assertEquals(4, entries().size());
        String all = entries().toString();
        for (String secret : List.of(PASSWORD, NEW_PASSWORD, oldHash, newHash, "$2a$")) {
            assertFalse(all.contains(secret), all);
        }
    }

    @Test
    void onlyAdminsReadTheLogAndNobodyChangesIt() throws Exception {
        createAccount("an", Role.EMPLOYEE, an);
        TestSecurityContextHolder.clearContext();
        mockMvc.perform(get("/audit-logs")).andExpect(status().isUnauthorized());
        for (String username : List.of("hr", "an")) {
            mockMvc.perform(get("/audit-logs").session(login(username))).andExpect(status().isForbidden());
        }
        MockHttpSession boss = login("boss");
        mockMvc.perform(get("/audit-logs").session(boss)).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.items[0].action").value("ACCOUNT_CREATED"));

        Long id = jdbc.queryForObject("SELECT id FROM audit_logs", Long.class);
        mockMvc.perform(delete("/audit-logs/" + id).session(boss).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put("/audit-logs/" + id).session(boss).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/audit-logs").session(boss).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(post("/audit-logs").session(boss).with(csrf())).andExpect(status().isForbidden());
        assertEquals(1, entries().size());
    }

    private void insertEntry(String time, AuditAction action, String target) {
        jdbc.update("INSERT INTO audit_logs (created_at, action, target_id, target, description) VALUES (?, ?, '1', ?, '')",
                OffsetDateTime.parse(time), action.name(), target);
    }

    private ResultActions search(MockHttpSession session, String query) throws Exception {
        return mockMvc.perform(get("/audit-logs" + query).session(session));
    }

    private void assertFound(MockHttpSession session, String query, int total, String... targets) throws Exception {
        ResultActions result = search(session, query).andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(total)).andExpect(jsonPath("$.items.length()").value(targets.length));
        for (int i = 0; i < targets.length; i++) {
            result.andExpect(jsonPath("$.items[" + i + "].target").value(targets[i]));
        }
    }

    @Test
    void pagesAndFiltersNewestFirst() throws Exception {
        // Ngày tính theo giờ Việt Nam: b là 00:00 ngày 1/12, a là một giây trước đó. b và c cùng lúc, c ghi sau
        insertEntry("2026-11-30T16:59:59Z", AuditAction.BASE_SALARY_ADDED, "a");
        insertEntry("2026-11-30T17:00:00Z", AuditAction.PAYROLL_CLOSED, "b");
        insertEntry("2026-11-30T17:00:00Z", AuditAction.ATTENDANCE_IMPORTED, "c");
        insertEntry("2026-12-31T16:59:59Z", AuditAction.ACCOUNT_LOCKED, "d");
        insertEntry("2026-12-31T17:00:00Z", AuditAction.PAYROLL_SETTING_ADDED, "e");
        // Ghi sau nhưng xảy ra trước thì vẫn xếp theo giờ
        insertEntry("2026-01-01T00:00:00Z", AuditAction.BASE_SALARY_DELETED, "cũ");
        MockHttpSession boss = login("boss");

        assertFound(boss, "", 6, "e", "d", "c", "b", "a", "cũ");
        assertFound(boss, "?size=2", 6, "e", "d");
        assertFound(boss, "?size=2&page=1", 6, "c", "b");
        assertFound(boss, "?size=4&page=1", 6, "a", "cũ");
        assertFound(boss, "?size=2&page=3", 6);

        assertFound(boss, "?group=PAYROLL", 2, "c", "b");
        assertFound(boss, "?group=BASE_SALARY", 2, "a", "cũ");
        assertFound(boss, "?group=PAYROLL_SETTING", 1, "e");
        assertFound(boss, "?group=ACCESS", 1, "d");

        assertFound(boss, "?from=2026-12-01&to=2026-12-31", 3, "d", "c", "b");
        assertFound(boss, "?to=2026-11-30", 2, "a", "cũ");
        assertFound(boss, "?from=2027-01-01", 1, "e");
        assertFound(boss, "?group=PAYROLL&from=2026-12-01&to=2026-12-01&size=1&page=1", 2, "b");
    }

    @ParameterizedTest
    @ValueSource(strings = {"?size=0", "?size=101", "?page=-1", "?from=2026-12-02&to=2026-12-01", "?from=12/2026", "?group=KHAC"})
    void rejectsInvalidQueries(String query) throws Exception {
        search(login("boss"), query).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").exists());
    }
}
