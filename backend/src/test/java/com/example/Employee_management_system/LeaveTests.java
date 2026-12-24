package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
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
class LeaveTests {

    private static final String PASSWORD = "mat-khau-123";
    private static final String MONTH = "2026-11";

    @Autowired private MockMvc mockMvc;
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
    @Autowired private LeaveDayRepository leaveDayRepo;
    @Autowired private LeaveRequestRepository requestRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;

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
        Long tech = departmentService.create(new DepartmentDTO("Kỹ thuật", null)).getId();
        lan = hire("Lan", "0900000001", sales);
        an = hire("An", "0900000002", sales);
        binh = hire("Bình", "0900000003", tech);
        hoa = hire("Hoa", "0900000004", null);
        departmentService.update(sales, new DepartmentDTO("Kinh doanh", lan));
        account("lan", Role.EMPLOYEE, lan);
        account("an", Role.EMPLOYEE, an);
        account("hoa", Role.HR, hoa);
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

    private Long submit(Long employeeId, int from, int to) {
        return leave.submit(employeeId, new LeaveRequestCreateDTO(day(from), day(to), "Việc gia đình")).id();
    }

    private void approve(Long requestId) {
        leave.decideAsHr(null, requestId, new LeaveDecisionDTO(true, null), "hoa");
    }

    private Long approved(Long employeeId, int from, int to) {
        Long id = submit(employeeId, from, to);
        approve(id);
        return id;
    }

    private LeaveBalanceDTO balance(Long employeeId) {
        return leave.getOwn(employeeId, 2026).balance();
    }

    private AttendanceDay saved(Long employeeId, int day) {
        return dayRepo.findByEmployeeIdAndWorkDate(employeeId, day(day)).orElse(null);
    }

    private AttendanceMonthly total(Long employeeId) {
        return attendanceRepo.findByEmployeeIdAndMonth(employeeId, MONTH).orElseThrow();
    }

    private List<AuditLog> logs(AuditAction action) {
        return audit.search(null, null, null, 0, 100).items().stream().filter(l -> l.getAction() == action).toList();
    }

    private DailyRecord row(Long employeeId, int day, String status) {
        return new DailyRecord(employeeId, day(day), status, 0.0);
    }

    private static List<Punch> punches(Long employeeId, int... days) {
        List<Punch> list = new ArrayList<>();
        for (int day : days) {
            list.add(new Punch(employeeId.toString(), day(day).atTime(8, 0)));
            list.add(new Punch(employeeId.toString(), day(day).atTime(17, 0)));
        }
        return list;
    }

    private static List<Punch> concat(List<Punch> a, List<Punch> b) {
        List<Punch> all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    private void assertRejected(String part, org.junit.jupiter.api.function.Executable action) {
        String message = assertThrows(BadRequestException.class, action).getMessage();
        assertTrue(message.contains(part), message);
    }

    // Gửi đơn và số phép

    @Test
    void onlyWorkingDaysAreCounted() {
        holidayService.create(new HolidayDTO(day(6), "Lễ"));
        // Thứ năm 5/11 đến thứ hai 9/11, có ngày lễ thứ sáu và chủ nhật
        LeaveRequestDTO request = leave.submit(an, new LeaveRequestCreateDTO(day(5), day(9), " Về quê "));
        assertEquals(3, request.days());
        assertEquals("Về quê", request.reason());
        assertEquals(new LeaveBalanceDTO(an, 2026, 12, false, 0, 3), balance(an));

        approve(request.id());
        assertEquals(new LeaveBalanceDTO(an, 2026, 12, false, 3, 0), balance(an));
        // Ngày nghỉ sau đó thành ngày lễ thì được trả lại phép
        holidayService.create(new HolidayDTO(day(9), "Lễ thêm"));
        assertEquals(2, balance(an).used());
        assertEquals(2, leave.getOwn(an, 2026).requests().get(0).days());
    }

    @Test
    void badRequestsAreRefused() {
        submit(an, 2, 4);
        assertRejected("đã có đơn", () -> submit(an, 4, 5));
        assertRejected("không cần xin phép", () -> submit(an, 8, 8));
        assertRejected("chỉ còn 9 ngày sau khi trừ", () -> submit(an, 5, 30));
        assertRejected("không được trước", () -> submit(an, 6, 5));
        assertRejected("tách thành hai đơn", () -> leave.submit(an,
                new LeaveRequestCreateDTO(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 2), "x")));
        assertRejected("ngoài thời gian làm việc", () -> leave.submit(an,
                new LeaveRequestCreateDTO(LocalDate.of(2023, 12, 1), LocalDate.of(2023, 12, 1), "x")));
        assertEquals(1, requestRepo.count());
        submit(binh, 2, 4);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            // vào làm, nghỉ việc, năm, số phép
            "2024-01-01, -, 2026, 12", "2026-07-01, -, 2026, 6", "2026-07-16, -, 2026, 6", "2026-07-20, -, 2026, 5",
            "2022-01-01, -, 2025, 12", "2022-01-01, -, 2026, 13", "2016-06-01, -, 2026, 14", "2024-01-01, 2026-06-30, 2026, 6",
            "2027-01-01, -, 2026, 0", "2024-01-01, 2025-12-31, 2026, 0"})
    void theAllowanceFollowsMonthsAndSeniority(LocalDate hired, LocalDate left, int year, int days) {
        employeeRepo.save(employeeRepo.findById(an).map(e -> {
            e.setHireDate(hired);
            e.setLastWorkDate(left);
            return e;
        }).orElseThrow());
        assertEquals(days, leave.getOwn(an, year).balance().allowance());
    }

    @Test
    void hrCanSetTheAllowance() {
        LeaveBalanceDTO custom = leave.setAllowance(new LeaveAllowanceDTO(an, 2026, 2));
        assertEquals(new LeaveBalanceDTO(an, 2026, 2, true, 0, 0), custom);
        assertRejected("chỉ còn 2 ngày", () -> submit(an, 2, 4));
        assertEquals(12, leave.getOwn(an, 2027).balance().allowance());
        assertEquals(12, leave.setAllowance(new LeaveAllowanceDTO(an, 2026, null)).allowance());
        assertEquals(2, logs(AuditAction.LEAVE_ALLOWANCE_CHANGED).size());
    }

    @Test
    void approvalChecksTheBalanceAgain() {
        Long id = submit(an, 2, 4);
        leave.setAllowance(new LeaveAllowanceDTO(an, 2026, 2));
        assertRejected("chỉ còn 2 ngày", () -> approve(id));
        assertEquals(LeaveStatus.PENDING, requestRepo.findById(id).orElseThrow().getStatus());
        assertEquals(0, leaveDayRepo.count());
    }

    @Test
    void requestsSentAtTheSameTimeCannotOverlap() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Callable<Boolean> send = () -> {
                try {
                    submit(an, 2, 4);
                    return true;
                } catch (BadRequestException e) {
                    return false;
                }
            };
            int sent = 0;
            for (var result : pool.invokeAll(List.of(send, send, send, send))) if (result.get()) sent++;
            assertEquals(1, sent);
        } finally {
            pool.shutdown();
        }
        assertEquals(1, requestRepo.count());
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
        Long ofAn = submit(an, 2, 2);
        Long ofLan = submit(lan, 2, 2);
        Long ofBinh = submit(binh, 2, 2);
        Long ofHoa = submit(hoa, 2, 2);

        mockMvc.perform(get("/team/leave?year=2026").session(login("lan"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].employeeName", contains("An")));
        decide("an", "/team/leave", ofAn, YES).andExpect(status().isForbidden());
        decide("an", "/leave", ofAn, YES).andExpect(status().isForbidden());
        decide("lan", "/leave", ofAn, YES).andExpect(status().isForbidden());
        decide("lan", "/team/leave", ofLan, YES).andExpect(status().isForbidden());
        for (Long id : new Long[]{ofBinh, 999_999L}) {
            decide("lan", "/team/leave", id, YES).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Không tìm thấy đơn nghỉ phép này"));
        }
        decide("hoa", "/leave", ofHoa, YES).andExpect(status().isForbidden());
        assertEquals(0, leaveDayRepo.count());

        decide("lan", "/team/leave", ofAn, YES).andExpect(status().isNoContent());
        decide("lan", "/team/leave", ofAn, YES).andExpect(status().isBadRequest());
        decide("hoa", "/leave", ofLan, "{\"approve\":false,\"note\":\" \"}").andExpect(status().isBadRequest());
        decide("hoa", "/leave", ofLan, "{\"approve\":false,\"note\":\"Đang bận\"}").andExpect(status().isNoContent());
        mockMvc.perform(get("/me/leave?year=2026").session(login("lan")))
                .andExpect(jsonPath("$.requests[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.requests[0].decisionNote").value("Đang bận"))
                .andExpect(jsonPath("$.balance.remaining").value(12));
        AuditLog log = logs(AuditAction.LEAVE_APPROVED).get(0);
        assertEquals("lan", log.getActorUsername());
        assertFalse(log.getDescription().contains("gia đình"), "Lý do nghỉ là chuyện riêng");
    }

    @Test
    void employeesSendAndWithdrawOnlyTheirOwn() throws Exception {
        send("an", "/me/leave", "{\"fromDate\":\"2026-11-02\",\"toDate\":\"2026-11-03\",\"reason\":\"Khám bệnh\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.days").value(2));
        send("an", "/me/leave", "{\"fromDate\":\"2026-11-05\",\"toDate\":\"2026-11-05\",\"reason\":\"\"}").andExpect(status().isBadRequest());
        Long id = requestRepo.findAll().get(0).getId();
        send("lan", "/me/leave/" + id + "/cancel", "").andExpect(status().isNotFound());
        send("an", "/me/leave/" + id + "/cancel", "").andExpect(status().isNoContent());
        assertEquals(0, balance(an).pending());
        send("an", "/me/leave/" + id + "/cancel", "").andExpect(status().isBadRequest());

        // Đã duyệt: rút được khi chưa đến ngày
        assertRejected("báo bộ phận nhân sự", () -> leave.withdraw(an, approved(an, 2, 3), "an"));
        LocalDate monday = LocalDate.of(LocalDate.now().getYear() + 1, 6, 1).with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY));
        Long future = leave.submit(an, new LeaveRequestCreateDTO(monday, monday, "x")).id();
        approve(future);
        leave.withdraw(an, future, "an");
        assertEquals(0, leave.getOwn(an, monday.getYear()).balance().used());
    }

    // Ghép với chấm công

    @Test
    void anUploadedFileFollowsApprovedLeave() {
        approved(an, 2, 5);
        attendance.processAttendance(List.of(row(an, 2, "ABSENT"), row(an, 3, "WORK"), row(an, 4, "LEAVE"),
                row(an, 6, "LEAVE"), row(an, 7, "ABSENT"), row(binh, 2, "WORK")), MONTH);

        assertEquals(List.of(AttendanceStatus.LEAVE, DaySource.REQUEST), List.of(saved(an, 2).getStatus(), saved(an, 2).getSource()));
        assertEquals(List.of(AttendanceStatus.WORK, DayIssue.LEAVE_CONFLICT), List.of(saved(an, 3).getStatus(), saved(an, 3).getIssue()));
        assertNull(saved(an, 4).getIssue());
        assertEquals(AttendanceStatus.LEAVE, saved(an, 5).getStatus(), "File không có dòng nào cho ngày này");
        assertEquals(DayIssue.LEAVE_NO_REQUEST, saved(an, 6).getIssue());
        assertEquals(AttendanceStatus.ABSENT, saved(an, 7).getStatus());
        assertEquals(List.of(1, 4, 1), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));
        assertTrue(attendance.getDays(an, MONTH).get(1).isApprovedLeave());

        salaryService.calculateSalaryMonthly(MONTH);
        double sum = salaryRepo.findByMonth(MONTH).stream().mapToDouble(s -> s.getFinalSalary().doubleValue()).sum();
        assertRejected("", () -> salaryService.close(MONTH, BigDecimal.valueOf(sum), "hoa"));

        // Nhân sự xác nhận có đi làm: trả lại một ngày phép
        assertEquals(4, balance(an).used());
        attendance.confirmDay(an, day(3), "hoa");
        assertEquals(3, balance(an).used());
        attendance.confirmDay(an, day(6), "hoa");
        assertEquals(3, balance(an).used(), "Nghỉ có phép không theo đơn thì không trừ phép năm");
    }

    @Test
    void approvingAndCancellingUpdateImportedMonths() {
        attendance.processAttendance(List.of(row(an, 2, "ABSENT"), row(an, 3, "WORK"), row(an, 4, "LEAVE")), MONTH);
        Long id = approved(an, 2, 5);
        assertEquals(List.of(1, 3, 0), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));
        assertEquals(DayIssue.LEAVE_CONFLICT, saved(an, 3).getIssue());
        assertNull(saved(an, 4).getIssue(), "Đã có đơn thì không cần kiểm tra nữa");

        leave.cancelAsHr(id, "Nhầm", "hoa");
        assertEquals(DayIssue.NO_PUNCH, saved(an, 2).getIssue());
        assertNull(saved(an, 3).getIssue());
        assertEquals(DayIssue.LEAVE_NO_REQUEST, saved(an, 4).getIssue());
        assertEquals(List.of(1, 1, 2), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));
        assertEquals(0, balance(an).used());
        assertRejected("đã hủy", () -> leave.cancelAsHr(id, "Nhầm", "hoa"));
        approved(an, 2, 2);
    }

    @Test
    void machineImportsFollowApprovedLeave() {
        approved(an, 3, 4);
        approved(hoa, 3, 3);
        // An nghỉ 3/11 nhưng chấm công ngày 4/11
        List<Punch> file = concat(punches(an, 2, 4), punches(binh, 2, 3, 4));
        PunchSummary summary = punchImport.importPunches(file, MONTH);
        assertEquals(List.of(DayIssue.LEAVE_CONFLICT), summary.review().stream().map(AttendanceDay::getIssue).toList());
        assertEquals(List.of(AttendanceStatus.LEAVE, DaySource.REQUEST), List.of(saved(an, 3).getStatus(), saved(an, 3).getSource()));
        assertEquals(AttendanceStatus.LEAVE, saved(hoa, 3).getStatus(), "Không có trong file vẫn được tính nghỉ phép");
        assertEquals(1, total(hoa).getLeaveDays());

        attendance.confirmDay(an, day(4), "hoa");
        punchImport.importPunches(file, MONTH);
        assertNull(saved(an, 4).getIssue(), "Đã xác nhận thì nhập lại không hỏi nữa");
        assertEquals(1, balance(an).used());
        assertEquals(AttendanceStatus.LEAVE, saved(an, 3).getStatus());
    }

    @Test
    void approvalAsksAgainAboutDaysConfirmedBefore() {
        List<Punch> file = punches(an, 2);
        file.set(1, new Punch(an.toString(), day(2).atTime(19, 0)));
        punchImport.importPunches(file, MONTH);
        attendance.confirmDay(an, day(2), "hoa");
        approved(an, 2, 2);
        assertEquals(DayIssue.LEAVE_CONFLICT, saved(an, 2).getIssue());
        punchImport.importPunches(file, MONTH);
        assertNotNull(saved(an, 2).getIssue());
        assertEquals(1, balance(an).used(), "Chưa xác nhận thì vẫn trừ phép");
    }

    @Test
    void closedMonthsAndMonthsWithOnlyTotalsAreProtected() {
        Long approvedId = approved(an, 2, 2);
        Long pending = submit(an, 3, 3);
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(MONTH).workDays(20).leaveDays(0).absentDays(0).overtimeHours(0.0).build());
        assertRejected("chỉ có số tổng", () -> approve(pending));
        attendanceRepo.deleteAll();

        attendance.processAttendance(List.of(row(an, 4, "WORK")), MONTH);
        salaryService.calculateSalaryMonthly(MONTH);
        salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).get(0).getFinalSalary(), "hoa");
        assertRejected("đã chốt", () -> approve(pending));
        assertRejected("đã chốt", () -> leave.cancelAsHr(approvedId, "x", "hoa"));
        assertRejected("đã chốt", () -> submit(an, 5, 5));
        // Từ chối hoặc rút đơn không làm đổi lương nên vẫn được
        leave.withdraw(an, pending, "an");
        assertEquals(1, leaveDayRepo.count());
    }

    @Test
    void leaveAfterTheLastWorkDateIsIgnored() {
        approved(an, 2, 5);
        employeeService.resign(an, day(3));
        attendance.processAttendance(List.of(row(an, 2, "WORK")), MONTH);
        assertNotNull(saved(an, 3));
        assertNull(saved(an, 4));
        assertEquals(2, balance(an).used());
    }
}
