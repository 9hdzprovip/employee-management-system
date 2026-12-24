package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Lan là trưởng phòng Kinh doanh, có An và chính Lan. Bình ở phòng khác, tài khoản HR của Hoa gắn với nhân viên Hoa.
 * Ngày 2/11/2026 là thứ hai, 8/11 là chủ nhật. Không @Transactional để thấy rollback thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OvertimeTests {

    private static final String PASSWORD = "mat-khau-123";
    private static final String MONTH = "2026-11";

    @Autowired private MockMvc mockMvc;
    @Autowired private OvertimeService overtime;
    @Autowired private LeaveService leave;
    @Autowired private AccountService accountService;
    @Autowired private AttendanceService attendance;
    @Autowired private PunchImportService punchImport;
    @Autowired private DepartmentService departmentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private HolidayService holidayService;
    @Autowired private SalaryService salaryService;
    @Autowired private AccountRepository accountRepo;
    @Autowired private AttendanceDayRepository dayRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private AuditService audit;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ContractRepository contractRepo;
    @Autowired private DepartmentRepository departmentRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private HolidayRepository holidayRepo;
    @Autowired private OvertimeRequestRepository requestRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollSettingRepository settingRepo;

    private Long lan;
    private Long an;
    private Long binh;
    private Long hoa;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        contractRepo.deleteAll();
        salaryRepo.deleteAll();
        dayRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        departmentRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        holidayRepo.deleteAll();
        jdbc.update("DELETE FROM audit_logs");
        attendance.saveSchedule(new WorkSchedule(1, LocalTime.of(8, 0), LocalTime.of(17, 0), 5, "123456"));
        Long sales = departmentService.create(new DepartmentDTO("Kinh doanh", null)).getId();
        lan = hire("Lan", "0900000001", sales);
        an = hire("An", "0900000002", sales);
        binh = hire("Bình", "0900000003", null);
        hoa = hire("Hoa", "0900000004", null);
        departmentService.update(sales, new DepartmentDTO("Kinh doanh", lan));
        account("lan", Role.EMPLOYEE, lan);
        account("an", Role.EMPLOYEE, an);
        account("hoa", Role.HR, hoa);
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void restoreRules() {
        PayrollRules.useNew(settingRepo);
    }

    private Long hire(String name, String phone, Long departmentId) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nam").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(26_000_000)).departmentId(departmentId).build()).getId();
    }

    private void account(String username, Role role, Long employeeId) {
        accountService.create(new AccountCreateDTO(username, PASSWORD, role, employeeId));
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 11, day);
    }

    private OvertimeRequestDTO submit(Long employeeId, LocalDate date, double hours) {
        return overtime.submit(employeeId, new OvertimeRequestCreateDTO(date, hours, " Giao hàng gấp "));
    }

    private void approve(Long requestId) {
        overtime.decideAsHr(null, requestId, new LeaveDecisionDTO(true, null), "hoa");
    }

    private Long approved(Long employeeId, int day, double hours) {
        Long id = submit(employeeId, day(day), hours).id();
        approve(id);
        return id;
    }

    private AttendanceDay saved(Long employeeId, int day) {
        return dayRepo.findByEmployeeIdAndWorkDate(employeeId, day(day)).orElse(null);
    }

    private void assertDay(int day, double hours, DayIssue issue) {
        assertEquals(java.util.Arrays.asList(hours, issue),
                java.util.Arrays.asList(saved(an, day).getOvertimeHours(), saved(an, day).getIssue()));
        double sum = dayRepo.findByWorkDateBetween(day(1), day(30)).stream()
                .filter(d -> d.getEmployeeId().equals(an)).mapToDouble(AttendanceDay::getOvertimeHours).sum();
        assertEquals(sum, attendanceRepo.findByEmployeeIdAndMonth(an, MONTH).orElseThrow().getOvertimeHours());
    }

    private List<AuditLog> logs(AuditAction action) {
        return audit.search(null, null, null, 0, 100).items().stream().filter(l -> l.getAction() == action).toList();
    }

    /** Mỗi phần tử dạng "ngày vào ra", ví dụ "2 08:00 19:00" */
    private void importPunches(String... rows) {
        List<Punch> list = new ArrayList<>();
        for (String row : rows) {
            String[] parts = row.split(" ");
            for (int i = 1; i < parts.length; i++) {
                list.add(new Punch(an.toString(), day(Integer.parseInt(parts[0])).atTime(LocalTime.parse(parts[i]))));
            }
        }
        punchImport.importPunches(list, MONTH);
    }

    private void upload(int day, String status, double hours) {
        attendance.processAttendance(List.of(new DailyRecord(an, day(day), status, hours)), MONTH);
    }

    private void assertRejected(String part, org.junit.jupiter.api.function.Executable action) {
        String message = assertThrows(BadRequestException.class, action).getMessage();
        assertTrue(message.contains(part), message);
    }

    // Gửi đơn

    @Test
    void badRequestsAreRefused() {
        assertEquals("Giao hàng gấp", submit(an, day(2), 2).reason());
        assertRejected("đã có đơn tăng ca", () -> submit(an, day(2), 1));
        assertRejected("nửa giờ", () -> submit(an, day(3), 1.2));
        assertRejected("hết tháng sau", () -> submit(an, LocalDate.now().plusMonths(3), 1));
        assertRejected("ngoài thời gian làm việc", () -> submit(an, LocalDate.of(2023, 12, 1), 1));
        leave.submit(an, new LeaveRequestCreateDTO(day(6), day(9), "x"));
        assertRejected("đã xin nghỉ phép", () -> submit(an, day(6), 1));
        submit(an, day(8), 4);
        submit(binh, day(2), 2);
        // Đơn bị từ chối không chặn đơn mới
        overtime.decideAsHr(null, submit(an, day(4), 2).id(), new LeaveDecisionDTO(false, "Không cần"), "hoa");
        submit(an, day(4), 1);
    }

    @Test
    void requestsSentAtTheSameTimeCreateOnlyOne() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Callable<Boolean> send = () -> {
                try {
                    submit(an, day(2), 2);
                    return true;
                } catch (BadRequestException e) {
                    return false;
                }
            };
            for (var result : pool.invokeAll(List.of(send, send, send, send))) result.get();
        } finally {
            pool.shutdown();
        }
        assertEquals(1, requestRepo.count());
    }

    @Test
    void legalLimitsAreOnlyWarnings() {
        assertEquals(List.of(), submit(an, day(2), 4).warnings());
        List<String> day = submit(an, day(3), 4.5).warnings();
        assertEquals(List.of("4,5 giờ trong một ngày làm việc, luật cho tối đa 4 giờ"), day);
        holidayService.create(new HolidayDTO(day(24), "Lễ"));
        assertEquals(List.of(), submit(an, day(8), 12).warnings(), "Chủ nhật");
        assertEquals(List.of(), submit(an, day(24), 12).warnings(), "Ngày lễ");

        // Giờ đã ghi trong chấm công cũng được cộng, đơn khác đang chờ thì không
        for (int d = 10; d <= 14; d++) approved(binh, d, 4);
        attendance.processAttendance(List.of(new DailyRecord(binh, day(10), "WORK", 3.0),
                new DailyRecord(binh, day(16), "WORK", 18.0)), MONTH);
        submit(binh, day(17), 2);
        OvertimeRequestDTO over = submit(binh, day(18), 2.5);
        assertEquals(List.of("Tháng 11/2026 sẽ có 40,5 giờ tăng ca, luật cho tối đa 40 giờ"), over.warnings());
        approve(over.id());

        for (int m = 1; m <= 8; m++) {
            jdbc.update("INSERT INTO overtime_requests (employee_id, work_date, hours, reason, status, created_at) VALUES (?, ?, 11, 'x', 'APPROVED', CURRENT_TIMESTAMP)",
                    an, LocalDate.of(2026, m, 5));
            jdbc.update("INSERT INTO overtime_requests (employee_id, work_date, hours, reason, status, created_at) VALUES (?, ?, 12, 'x', 'APPROVED', CURRENT_TIMESTAMP)",
                    an, LocalDate.of(2026, m, 6));
        }
        approved(an, 11, 4);
        approved(an, 12, 4);
        approved(an, 13, 4);
        assertEquals(List.of(), submit(an, day(16), 4).warnings(), "Vừa đúng 200 giờ");
        assertTrue(submit(an, day(17), 4.0).warnings().isEmpty(), "Đơn khác đang chờ thì chưa tính");
        approved(an, 18, 1);
        assertTrue(submit(an, day(19), 4).warnings().get(0).startsWith("Năm 2026 sẽ có 201 giờ"));
    }

    // Quyền

    private MockHttpSession login(String username) throws Exception {
        return (MockHttpSession) mockMvc.perform(post("/auth/login").with(csrf())
                        .param("username", username).param("password", PASSWORD))
                .andExpect(status().isNoContent()).andReturn().getRequest().getSession();
    }

    private ResultActions send(String username, String url, String json) throws Exception {
        return mockMvc.perform(post(url).session(login(username)).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions decide(String username, String base, Long id, String json) throws Exception {
        return send(username, base + "/" + id + "/decision", json);
    }

    private static final String YES = "{\"approve\":true}";

    @Test
    void managersDecideOnlyForTheirTeamAndNobodyForThemselves() throws Exception {
        Long ofAn = submit(an, day(2), 2).id();
        Long ofLan = submit(lan, day(2), 2).id();
        Long ofBinh = submit(binh, day(2), 2).id();
        Long ofHoa = submit(hoa, day(2), 2).id();

        mockMvc.perform(get("/team/overtime?year=2026").session(login("lan"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeName", contains("An")));
        mockMvc.perform(get("/overtime?year=2026").session(login("lan"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/team/overtime?year=2026").session(login("an"))).andExpect(status().isForbidden());
        decide("an", "/team/overtime", ofAn, YES).andExpect(status().isForbidden());
        decide("lan", "/overtime", ofAn, YES).andExpect(status().isForbidden());
        decide("lan", "/team/overtime", ofLan, YES).andExpect(status().isForbidden());
        for (Long id : new Long[]{ofBinh, 999_999L}) {
            decide("lan", "/team/overtime", id, YES).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Không tìm thấy đơn tăng ca này"));
        }
        decide("hoa", "/overtime", ofHoa, YES).andExpect(status().isForbidden());

        decide("lan", "/team/overtime", ofAn, YES).andExpect(status().isNoContent());
        decide("lan", "/team/overtime", ofAn, YES).andExpect(status().isBadRequest());
        decide("hoa", "/overtime", ofLan, "{\"approve\":false}").andExpect(status().isBadRequest());
        decide("hoa", "/overtime", ofLan, "{\"approve\":false,\"note\":\"Để tuần sau\"}").andExpect(status().isNoContent());
        AuditLog log = logs(AuditAction.OVERTIME_APPROVED).get(0);
        assertEquals("lan", log.getActorUsername());
        assertEquals("Tăng ca ngày 02/11/2026, tối đa 2 giờ", log.getDescription());
    }

    @Test
    void employeesSendAndWithdrawOnlyTheirOwn() throws Exception {
        send("an", "/me/overtime", "{\"workDate\":\"2026-11-02\",\"hours\":1.5,\"reason\":\"Kiểm kê\"}").andExpect(status().isCreated());
        send("an", "/me/overtime", "{\"workDate\":\"2026-11-03\",\"hours\":13,\"reason\":\"Kiểm kê\"}").andExpect(status().isBadRequest());
        send("an", "/me/overtime", "{\"workDate\":\"2026-11-03\",\"hours\":1,\"reason\":\" \"}").andExpect(status().isBadRequest());
        Long id = requestRepo.findAll().get(0).getId();
        send("lan", "/me/overtime/" + id + "/cancel", "").andExpect(status().isNotFound());
        send("an", "/me/overtime/" + id + "/cancel", "").andExpect(status().isNoContent());
        send("an", "/me/overtime/" + id + "/cancel", "").andExpect(status().isBadRequest());

        assertRejected("báo bộ phận nhân sự", () -> overtime.withdraw(an, approved(an, 2, 1), "an"));
        Long future = submit(an, LocalDate.now().plusDays(2), 1).id();
        approve(future);
        overtime.withdraw(an, future, "an");
        assertEquals(LeaveStatus.CANCELLED, requestRepo.findById(future).orElseThrow().getStatus());
    }

    // Ghép với chấm công

    @Test
    void onlyHoursBothApprovedAndWorkedArePaid() {
        approved(an, 2, 2);
        approved(an, 3, 3);
        approved(an, 4, 2);
        approved(an, 6, 2);
        approved(an, 7, 2);
        importPunches("2 08:00 19:40", "3 08:00 18:59", "4 08:00 17:10", "5 08:00 19:00", "6 08:00", "9 08:00 17:00");
        assertDay(2, 2, null);
        assertDay(3, 1.5, null);
        assertDay(4, 0, null);
        assertDay(5, 0, DayIssue.OVERTIME);
        assertDay(6, 0, DayIssue.MISSING_PUNCH);
        assertNull(saved(an, 7), "Không ai chấm công ngày này");
        assertEquals(2.0, attendance.getDays(an, MONTH).get(0).getApprovedOvertime());

        var counted = overtime.getOwn(an, 2026).stream().filter(r -> r.countedHours() != null)
                .collect(java.util.stream.Collectors.toMap(OvertimeRequestDTO::workDate, OvertimeRequestDTO::countedHours));
        assertEquals(java.util.Map.of(day(2), 2.0, day(3), 1.5, day(4), 0.0), counted);

        salaryService.calculateSalaryMonthly(MONTH);
        assertEquals(new BigDecimal("656250.00"), salaryRepo.findByMonth(MONTH).get(0).getOvertimeSalary());
    }

    @Test
    void approvingAndCancellingUpdateImportedDays() {
        importPunches("2 08:00 19:00", "3 08:00 19:00");
        attendance.confirmDay(an, day(3), "hoa");
        Long first = approved(an, 2, 1.5);
        Long second = approved(an, 3, 2);
        assertDay(2, 1.5, null);
        assertDay(3, 2, null);
        importPunches("2 08:00 19:00", "3 08:00 19:00");
        assertDay(3, 2, null);

        overtime.cancelAsHr(first, "Nhầm", "hoa");
        overtime.cancelAsHr(second, "Nhầm", "hoa");
        assertDay(2, 0, DayIssue.OVERTIME);
        assertDay(3, 0, DayIssue.OVERTIME);
        assertEquals(2, logs(AuditAction.OVERTIME_CANCELLED).size());
        importPunches("2 08:00 19:00", "3 08:00 19:00");
        assertDay(3, 0, DayIssue.OVERTIME);
    }

    @Test
    void daysEditedByHrStayAsTheyAre() {
        importPunches("2 08:00 19:00");
        attendance.saveDay(AttendanceDayEditDTO.builder().employeeId(an).date(day(2)).status(AttendanceStatus.WORK)
                .overtimeHours(1.0).note("Đã hỏi").build(), "hoa");
        Long id = approved(an, 2, 2);
        assertDay(2, 1, null);
        overtime.cancelAsHr(id, "x", "hoa");
        assertDay(2, 1, null);
    }

    @Test
    void holidaysAndWeeklyRestDaysArePaidByTheHour() {
        holidayService.create(new HolidayDTO(day(3), "Lễ"));
        Long holiday = approved(an, 3, 4);
        Long sundayRequest = approved(an, 8, 4);
        importPunches("2 08:00 17:00", "3 09:00 12:10", "8 08:00 12:00");
        assertDay(3, 3, null);
        assertDay(8, 4, null);
        overtime.cancelAsHr(sundayRequest, "x", "hoa");
        assertDay(8, 0, DayIssue.REST_DAY);
        approved(an, 8, 4);
        assertDay(8, 4, null);

        // Tháng theo cách tính lương cũ trả cả ngày công, nên không tự cộng giờ
        PayrollRules.useOld(settingRepo);
        importPunches("2 08:00 17:00", "3 09:00 12:10", "8 08:00 12:00");
        assertDay(8, 0, DayIssue.REST_DAY);
        attendance.confirmDay(an, day(8), "hoa");
        OvertimeRequestDTO sunday = overtime.getOwn(an, 2026).stream().filter(r -> r.workDate().equals(day(8)) && r.status() == LeaveStatus.APPROVED).findFirst().orElseThrow();
        assertNull(sunday.countedHours(), "Đã trả bằng một ngày công, không phải 0 giờ");
        overtime.cancelAsHr(holiday, "x", "hoa");
        assertDay(3, 0, DayIssue.REST_DAY);
    }

    @Test
    void uploadedHoursAboveTheApprovedOnesMustBeChecked() {
        upload(2, "WORK", 3.0);
        assertDay(2, 3, DayIssue.OVERTIME_NO_REQUEST);
        salaryService.calculateSalaryMonthly(MONTH);
        assertThrows(BadRequestException.class,
                () -> salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).get(0).getFinalSalary(), "hoa"));

        Long low = approved(an, 2, 2);
        assertDay(2, 3, DayIssue.OVERTIME_NO_REQUEST);
        overtime.cancelAsHr(low, "x", "hoa");
        Long enough = approved(an, 2, 3);
        assertDay(2, 3, null);
        upload(2, "WORK", 2.5);
        assertDay(2, 2.5, null);
        overtime.cancelAsHr(enough, "x", "hoa");
        assertDay(2, 2.5, DayIssue.OVERTIME_NO_REQUEST);
        attendance.confirmDay(an, day(2), "hoa");
        salaryService.calculateSalaryMonthly(MONTH);
        salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).get(0).getFinalSalary(), "hoa");
    }

    @Test
    void theLeaveConflictStaysVisibleAfterTheOvertimeIsApproved() {
        Long request = submit(an, day(2), 2).id();
        // Đơn nghỉ gửi sau đơn tăng ca
        Long off = leave.submit(an, new LeaveRequestCreateDTO(day(2), day(2), "x")).id();
        leave.decideAsHr(null, off, new LeaveDecisionDTO(true, null), "hoa");
        importPunches("2 08:00 19:00");
        assertDay(2, 0, DayIssue.OVERTIME);
        approve(request);
        assertDay(2, 2, DayIssue.LEAVE_CONFLICT);
        importPunches("2 08:00 19:00");
        assertDay(2, 2, DayIssue.LEAVE_CONFLICT);
        upload(2, "WORK", 2.0);
        assertDay(2, 2, DayIssue.LEAVE_CONFLICT);
    }

    @Test
    void closedMonthsAndMonthsWithOnlyTotalsAreProtected() {
        Long approvedId = approved(an, 2, 2);
        Long pending = submit(an, day(3), 2).id();
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(MONTH).workDays(20).leaveDays(0).absentDays(0).overtimeHours(0.0).build());
        assertRejected("chỉ có số tổng", () -> approve(pending));
        attendanceRepo.deleteAll();

        upload(4, "WORK", 0);
        salaryService.calculateSalaryMonthly(MONTH);
        salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).get(0).getFinalSalary(), "hoa");
        assertRejected("đã chốt", () -> approve(pending));
        assertRejected("đã chốt", () -> overtime.cancelAsHr(approvedId, "x", "hoa"));
        assertRejected("đã chốt", () -> submit(an, day(5), 1));
        overtime.withdraw(an, pending, "an");
    }
}
