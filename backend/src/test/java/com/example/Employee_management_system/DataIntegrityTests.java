package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.AttendanceStatus;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.BaseSalaryService;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.PayrollMonthService;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Không đặt @Transactional ở đây: test cần thấy việc rollback thật của service
@SpringBootTest
@AutoConfigureMockMvc
class DataIntegrityTests {

    private static final String MONTH = "2026-11";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 2);

    @Autowired private MockMvc mockMvc;
    @Autowired private EmployeeService employeeService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private SalaryService salaryService;
    @Autowired private BaseSalaryService baseSalaryService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private PayrollSettingRepository settingRepo;
    @Autowired private PayrollMonthService payrollMonths;

    private Long an;
    private Long binh;

    @BeforeEach
    void setUp() {
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        PayrollRules.useOld(settingRepo);
        an = saveEmployee("An", "0900000001");
        binh = saveEmployee("Bình", "0900000002");
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void restoreRules() {
        PayrollRules.useNew(settingRepo);
    }

    // Cùng số chữ số thập phân với database, để so sánh được bằng assertEquals
    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount).setScale(2);
    }

    private Long saveEmployee(String name, String phone) {
        Long id = employeeRepo.save(Employee.builder()
                .name(name).gender("Nam").phone(phone).position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1))
                .build()).getId();
        baseSalaryService.save(id, new BaseSalaryDTO("2024-01", money(26_000_000)));
        return id;
    }

    @Test
    void failedUploadKeepsPreviousAttendance() {
        attendanceService.processAttendance(List.of(
                new DailyRecord(an, DAY, "WORK", 1.0),
                new DailyRecord(binh, DAY, "WORK", 3.0)), MONTH);

        assertThrows(RuntimeException.class, () -> attendanceService.processAttendance(List.of(
                new DailyRecord(an, DAY, "LEAVE", 0.0),
                new DailyRecord(binh, DAY, "SICK", 0.0)), MONTH));

        List<AttendanceMonthly> rows = attendanceRepo.findByMonth(MONTH);
        assertEquals(2, rows.size());
        assertEquals(2, rows.stream().mapToInt(AttendanceMonthly::getWorkDays).sum());
        assertEquals(AttendanceStatus.WORK, attendanceService.getDays(an, MONTH).get(0).getStatus());
    }

    @Test
    void monthlyTotalsComeFromTheSavedDays() {
        attendanceService.processAttendance(List.of(
                new DailyRecord(an, DAY.plusDays(2), "work", 0.333),
                new DailyRecord(an, DAY, "WORK", 0.333),
                new DailyRecord(an, DAY.plusDays(1), "LEAVE", 0.0)), MONTH);

        List<AttendanceDay> days = attendanceService.getDays(an, MONTH);
        assertEquals(List.of(DAY, DAY.plusDays(1), DAY.plusDays(2)), days.stream().map(AttendanceDay::getWorkDate).toList());
        assertEquals(0.33, days.get(0).getOvertimeHours());
        AttendanceMonthly total = attendanceRepo.findByMonth(MONTH).get(0);
        assertEquals(List.of(2, 1, 0), List.of(total.getWorkDays(), total.getLeaveDays(), total.getAbsentDays()));
        assertEquals(0.66, total.getOvertimeHours());
    }

    @Test
    void uploadingAMonthLeavesTheDaysOfOtherMonths() {
        for (String month : List.of("2026-10", "2026-11", "2026-12")) {
            attendanceService.processAttendance(
                    List.of(new DailyRecord(an, LocalDate.parse(month + "-01"), "WORK", 0.0)), month);
        }
        attendanceService.processAttendance(List.of(new DailyRecord(binh, DAY, "WORK", 0.0)), MONTH);

        assertEquals(1, attendanceService.getDays(an, "2026-10").size());
        assertEquals(0, attendanceService.getDays(an, MONTH).size());
        assertEquals(1, attendanceService.getDays(an, "2026-12").size());
        assertThrows(BadRequestException.class, () -> attendanceService.getDays(an, "2026"));
    }

    @Test
    void rejectsTwoRowsForTheSameDayAndKeepsOldData() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "LEAVE", 0.0)), MONTH);

        BadRequestException error = assertThrows(BadRequestException.class,
                () -> attendanceService.processAttendance(List.of(
                        new DailyRecord(an, DAY, "WORK", 1.0),
                        new DailyRecord(binh, DAY, "WORK", 0.0),
                        new DailyRecord(an, DAY, "WORK", 1.0)), MONTH));

        assertTrue(error.getMessage().contains(an.toString()) && error.getMessage().contains(DAY.toString()));
        List<AttendanceMonthly> rows = attendanceRepo.findByMonth(MONTH);
        assertEquals(1, rows.size());
        assertEquals(1, rows.get(0).getLeaveDays());
    }

    @ParameterizedTest
    @ValueSource(doubles = {-1, 24.5, Double.NaN})
    void rejectsImpossibleOvertime(double hours) {
        assertThrows(BadRequestException.class, () -> attendanceService.processAttendance(
                List.of(new DailyRecord(an, DAY, "WORK", hours)), MONTH));
        assertEquals(0, attendanceRepo.count());
    }

    @Test
    void uploadingAgainReplacesTheMonth() {
        attendanceService.processAttendance(List.of(
                new DailyRecord(an, DAY, "WORK", 1.0),
                new DailyRecord(binh, DAY, "WORK", 3.0)), MONTH);
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "ABSENT", 0.0)), MONTH);

        List<AttendanceMonthly> rows = attendanceRepo.findByMonth(MONTH);
        assertEquals(1, rows.size());
        assertEquals(1, rows.get(0).getAbsentDays());
    }

    @Test
    void fractionalOvertimeIsPaidInFull() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 2.5)), MONTH);
        salaryService.calculateSalaryMonthly(MONTH);

        assertEquals(2.5, attendanceRepo.findByMonth(MONTH).get(0).getOvertimeHours());
        SalaryMonthly salary = salaryRepo.findByMonth(MONTH).get(0);
        assertEquals(money(125_000), salary.getOvertimeSalary());
        assertEquals(money(1_000_000 + 125_000 + 500_000), salary.getFinalSalary());
    }

    @Test
    void aRaiseDoesNotChangeEarlierMonths() {
        for (String month : List.of("2026-11", "2026-12")) {
            attendanceService.processAttendance(
                    List.of(new DailyRecord(an, LocalDate.parse(month + "-02"), "WORK", 0.0)), month);
        }
        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", money(52_000_000)));
        salaryService.calculateSalaryMonthly("2026-11");
        salaryService.calculateSalaryMonthly("2026-12");

        assertEquals(money(1_500_000), salaryRepo.findByMonth("2026-11").get(0).getFinalSalary());
        assertEquals(money(2_500_000), salaryRepo.findByMonth("2026-12").get(0).getFinalSalary());
        assertEquals(money(26_000_000), baseSalaryService.amountFor(an, "2020-01"));
    }

    @Test
    void savingTheSameMonthReplacesTheLevelAndTheLastOneStays() {
        baseSalaryService.save(an, new BaseSalaryDTO("2024-01", money(30_000_000)));
        assertEquals(1, baseSalaryService.getHistory(an).size());
        assertEquals(money(30_000_000), baseSalaryService.amountFor(an, MONTH));
        assertThrows(BadRequestException.class, () -> baseSalaryService.delete(an, "2024-01"));

        baseSalaryService.save(an, new BaseSalaryDTO("2025-01", money(40_000_000)));
        baseSalaryService.delete(an, "2025-01");
        assertEquals(money(30_000_000), baseSalaryService.amountFor(an, MONTH));
    }

    private PayrollMonth close() {
        return salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).stream()
                .map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add), "hr");
    }

    @Test
    void closingNeedsTheTotalTheUserSaw() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        salaryService.calculateSalaryMonthly(MONTH);
        assertThrows(BadRequestException.class, () -> salaryService.close(MONTH, money(1_400_000), "hr"));
        assertTrue(salaryService.close(MONTH, money(1_500_000), "hr").isClosed());
    }

    @Test
    void baseSalaryOfAClosedMonthCannotChange() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        salaryService.calculateSalaryMonthly(MONTH);
        close();

        assertThrows(BadRequestException.class, () -> baseSalaryService.save(an, new BaseSalaryDTO("2024-01", money(1))));
        assertThrows(BadRequestException.class, () -> baseSalaryService.save(an, new BaseSalaryDTO(MONTH, money(1))));
        assertEquals(money(26_000_000), baseSalaryService.amountFor(an, MONTH));
        // Tháng sau, và người không có trong bảng lương đã chốt, thì vẫn đổi được
        baseSalaryService.save(an, new BaseSalaryDTO("2026-12", money(30_000_000)));
        baseSalaryService.save(binh, new BaseSalaryDTO("2024-01", money(30_000_000)));
    }

    @Test
    void deletingLevelsAtTheSameTimeKeepsOne() throws Exception {
        baseSalaryService.save(an, new BaseSalaryDTO("2025-01", money(30_000_000)));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        for (String month : List.of("2024-01", "2025-01")) {
            pool.submit(() -> baseSalaryService.delete(an, month));
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));
        assertEquals(1, baseSalaryService.getHistory(an).size());
    }

    @Test
    void noAttendanceAfterTheLastWorkDate() {
        employeeService.resign(an, DAY);
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        BadRequestException error = assertThrows(BadRequestException.class, () -> attendanceService.processAttendance(
                List.of(new DailyRecord(an, DAY.plusDays(1), "WORK", 0.0)), MONTH));
        assertTrue(error.getMessage().contains("An"));
    }

    @Test
    void noAttendanceBeforeTheHireDate() {
        Employee employee = employeeRepo.findById(an).orElseThrow();
        employee.setHireDate(DAY);
        employeeRepo.save(employee);
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        BadRequestException error = assertThrows(BadRequestException.class, () -> attendanceService.processAttendance(
                List.of(new DailyRecord(an, DAY.minusDays(1), "WORK", 0.0)), MONTH));
        assertTrue(error.getMessage().contains("vào làm từ ngày " + DAY));
    }

    @Test
    void anEmptyFileKeepsPreviousAttendance() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 1.0)), MONTH);
        assertThrows(BadRequestException.class, () -> attendanceService.processAttendance(List.of(), MONTH));
        assertEquals(1, attendanceRepo.findByMonth(MONTH).size());
        assertEquals(1, attendanceService.getDays(an, MONTH).size());
    }

    @Test
    void paidDaysAfterALateResignationBlockClosing() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0),
                new DailyRecord(an, DAY.plusDays(1), "WORK", 0.0), new DailyRecord(an, DAY.plusDays(2), "ABSENT", 0.0)), MONTH);
        salaryService.calculateSalaryMonthly(MONTH);
        employeeService.resign(an, DAY);
        BadRequestException error = assertThrows(BadRequestException.class, () -> close());
        assertTrue(error.getMessage().contains("sau ngày nghỉ việc của An"));

        // Ngày vắng không được trả lương nên không chặn
        attendanceService.deleteDay(an, DAY.plusDays(1));
        salaryService.calculateSalaryMonthly(MONTH);
        assertEquals("hr", close().getClosedBy());
    }

    @Test
    void updatingRejectsAChangedBaseSalaryInsteadOfIgnoringIt() {
        assertThrows(BadRequestException.class, () -> employeeService.updateEmployee(an,
                EmployeeUpdateDTO.builder().position("Quản lý").baseSalary(money(1)).build()));
        assertEquals("Nhân viên", employeeRepo.findById(an).orElseThrow().getPosition());
        employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().position("Quản lý").baseSalary(money(26_000_000)).build());
    }

    @Test
    void aClosedMonthCannotChangeUntilReopened() {
        List<DailyRecord> records = List.of(new DailyRecord(an, DAY, "WORK", 0.0));
        attendanceService.processAttendance(records, MONTH);
        assertThrows(BadRequestException.class, () -> close());
        salaryService.calculateSalaryMonthly(MONTH);
        assertEquals("hr", close().getClosedBy());

        assertThrows(BadRequestException.class, () -> salaryService.calculateSalaryMonthly(MONTH));
        assertThrows(BadRequestException.class, () -> attendanceService.processAttendance(records, MONTH));
        assertThrows(BadRequestException.class, () -> close());
        assertEquals(1, salaryRepo.findByMonth(MONTH).size());

        payrollMonths.reopen(MONTH);
        assertFalse(payrollMonths.get(MONTH).isClosed());
        salaryService.calculateSalaryMonthly(MONTH);
    }

    @Test
    void anOutdatedPayrollCannotBeClosed() {
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        // Số lẻ, để chắc chắn việc làm tròn trong database không bị coi là thay đổi
        baseSalaryService.save(an, new BaseSalaryDTO("2024-01", money(10_000_000)));
        salaryService.calculateSalaryMonthly(MONTH);

        baseSalaryService.save(an, new BaseSalaryDTO(MONTH, money(11_000_000)));
        assertThrows(BadRequestException.class, () -> close());
        baseSalaryService.delete(an, MONTH);

        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "ABSENT", 0.0)), MONTH);
        assertThrows(BadRequestException.class, () -> close());
        attendanceService.processAttendance(List.of(new DailyRecord(an, DAY, "WORK", 0.0)), MONTH);
        assertTrue(close().isClosed());
    }

    @Test
    void updateRejectsPhoneOfAnotherEmployee() {
        EmployeeUpdateDTO dto = EmployeeUpdateDTO.builder().phone("0900000001").build();

        assertThrows(BadRequestException.class, () -> employeeService.updateEmployee(binh, dto));
        assertEquals("0900000002", employeeRepo.findById(binh).orElseThrow().getPhone());
    }

    @Test
    @WithMockUser(roles = "HR")
    void createRejectsBirthDateThatIsNotInThePast() throws Exception {
        String body = """
                {"name":"Chi","gender":"Nữ","birthDate":"%s","phone":"0900000003",
                 "position":"Nhân viên","baseSalary":1000,"hireDate":"2024-01-01"}""";

        mockMvc.perform(post("/employees").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted(LocalDate.now()))).andExpect(status().isBadRequest());
        mockMvc.perform(post("/employees").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("2001-05-06"))).andExpect(status().isOk());
    }
}
