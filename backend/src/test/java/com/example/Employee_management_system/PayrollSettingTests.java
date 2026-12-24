package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.service.BaseSalaryService;
import com.example.Employee_management_system.service.PayrollMonthService;
import com.example.Employee_management_system.service.PayrollSettingService;
import com.example.Employee_management_system.service.SalaryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PayrollSettingTests {

    private static final String FIRST = "2000-01";
    private static final String OLD = "2026-11";
    private static final String NEW = "2026-12";
    private static final String BODY = """
            {"effectiveMonth":"%s","standardWorkDays":%s,"overtimeRate":%s,"travelAllowance":%s}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private PayrollSettingService payrollSettings;
    @Autowired private PayrollSettingRepository settingRepo;
    @Autowired private SalaryService salaryService;
    @Autowired private PayrollMonthService payrollMonths;
    @Autowired private BaseSalaryService baseSalaryService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        cleanUp();
        Long an = employeeRepo.save(Employee.builder().name("An").gender("Nam").phone("0900000001").position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).build()).getId();
        baseSalaryService.save(an, new BaseSalaryDTO("2024-01", BigDecimal.valueOf(26_000_000)));
        for (String month : List.of(OLD, NEW)) {
            attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(month)
                    .workDays(10).leaveDays(2).absentDays(1).overtimeHours(2.5).build());
        }
    }

    // Các lớp test khác dùng chung database và cần cấu hình ban đầu
    @AfterEach
    void cleanUp() {
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        settingRepo.deleteAll(settingRepo.findAll().stream().filter(s -> !s.getEffectiveMonth().equals(FIRST)).toList());
        payrollSettings.save(setting(FIRST, "26", 50_000, 500_000));
        setOldPenalty(FIRST, 0);
    }

    private static PayrollSettingDTO setting(String month, String days, long overtime, long travel) {
        return new PayrollSettingDTO(month, new BigDecimal(days),
                BigDecimal.valueOf(overtime), BigDecimal.valueOf(travel));
    }

    /** Mức phạt còn lại từ trước V16, API không đặt được nữa */
    private void setOldPenalty(String month, long penalty) {
        PayrollSetting level = settingRepo.findByEffectiveMonth(month).orElseThrow();
        level.setAbsentPenalty(BigDecimal.valueOf(penalty));
        settingRepo.save(level);
    }

    private void change(String month) {
        payrollSettings.save(setting(month, "24", 80_000, 700_000));
    }

    private SalaryMonthly calculate(String month) {
        salaryService.calculateSalaryMonthly(month);
        return salaryRepo.findByMonth(month).get(0);
    }

    private void close(String month) {
        salaryService.close(month, salaryRepo.findByMonth(month).get(0).getFinalSalary(), "hr");
    }

    private static void assertPaid(SalaryMonthly salary, String overtime, String penalty, String total) {
        assertEquals(new BigDecimal(overtime), salary.getOvertimeSalary());
        assertEquals(new BigDecimal(penalty), salary.getAbsentPenalty());
        assertEquals(new BigDecimal(total), salary.getFinalSalary());
    }

    @Test
    void theFirstLevelAppliesToEveryPastMonth() {
        for (String month : List.of("0001-01", "1999-12", FIRST, OLD)) {
            PayrollSetting setting = payrollSettings.settingFor(month);
            assertEquals(new BigDecimal("26.00"), setting.getStandardWorkDays());
            assertEquals(new BigDecimal("50000.00"), setting.getOvertimeRate());
            assertEquals(new BigDecimal("0.00"), setting.getAbsentPenalty());
            assertEquals(new BigDecimal("500000.00"), setting.getTravelAllowance());
        }
    }

    @Test
    void recalculatingAnOldMonthIgnoresNewSettings() {
        // 26 triệu / 26 * 12 + 2,5 * 50.000 + 500.000
        assertPaid(calculate(OLD), "125000.00", "0.00", "12625000.00");
        change(NEW);
        assertPaid(calculate(OLD), "125000.00", "0.00", "12625000.00");
        // 26 triệu / 24 * 12 + 2,5 * 80.000 + 700.000
        assertPaid(calculate(NEW), "200000.00", "0.00", "13900000.00");

        payrollSettings.delete(NEW);
        assertPaid(calculate(NEW), "125000.00", "0.00", "12625000.00");
    }

    @Test
    void oldPenaltiesStayInTheirMonthsOnly() {
        setOldPenalty(FIRST, 100_000);
        change(NEW);
        // Sửa con số khác của mức cũ không làm mất tiền phạt đã áp dụng
        payrollSettings.save(setting(FIRST, "26", 60_000, 500_000));
        assertPaid(calculate(OLD), "150000.00", "100000.00", "12550000.00");
        assertPaid(calculate(NEW), "200000.00", "0.00", "13900000.00");

        BadRequestException error = assertThrows(BadRequestException.class, () -> payrollSettings.delete(NEW));
        assertTrue(error.getMessage().contains("không còn phạt"), error.getMessage());
        change("2027-01");
        payrollSettings.delete("2027-01");
        assertEquals(2, payrollSettings.getHistory().size());
    }

    @Test
    void fractionalWorkDaysAreRoundedHalfUp() {
        payrollSettings.save(setting(NEW, "22.5", 33_333, 0));
        // 26 triệu * 12 / 22,5 = 13.866.666,666... và 2,5 * 33.333 = 83.332,5
        assertPaid(calculate(NEW), "83332.50", "0.00", "13949999.17");
    }

    @Test
    void savingTheSameMonthReplacesTheLevel() {
        change(NEW);
        payrollSettings.save(setting(NEW, "25", 60_000, 0));
        assertEquals(2, payrollSettings.getHistory().size());
        assertEquals(new BigDecimal("25.00"), payrollSettings.settingFor("2030-01").getStandardWorkDays());
    }

    @Test
    void theFirstLevelStaysFirst() {
        assertThrows(BadRequestException.class, () -> payrollSettings.delete(FIRST));
        change(NEW);
        assertThrows(BadRequestException.class, () -> payrollSettings.delete(FIRST));
        assertThrows(BadRequestException.class, () -> change("1999-12"));
        assertThrows(NotFoundException.class, () -> payrollSettings.delete("2026-10"));
        assertEquals(2, payrollSettings.getHistory().size());
    }

    @Test
    void settingsOfAClosedMonthCannotChange() {
        change("2026-10");
        calculate(OLD);
        close(OLD);

        for (String month : List.of("2026-10", OLD)) {
            BadRequestException error = assertThrows(BadRequestException.class,
                    () -> payrollSettings.save(setting(month, "26", 1, 1)));
            assertTrue(error.getMessage().contains(OLD));
        }
        assertThrows(BadRequestException.class, () -> payrollSettings.delete("2026-10"));
        assertEquals(2, payrollSettings.getHistory().size());
        assertEquals(new BigDecimal("80000.00"), payrollSettings.settingFor(OLD).getOvertimeRate());

        // Không làm đổi tháng đã chốt thì vẫn được: mức cũ hơn đã bị thay, và mức từ tháng sau
        payrollSettings.save(setting(FIRST, "26", 1, 1));
        payrollSettings.save(setting(NEW, "26", 1, 1));

        payrollMonths.reopen(OLD);
        payrollSettings.delete("2026-10");
    }

    @Test
    void aPayrollOlderThanTheSettingsCannotBeClosed() {
        calculate(NEW);
        change(NEW);
        BadRequestException error = assertThrows(BadRequestException.class, () -> close(NEW));
        assertTrue(error.getMessage().contains("cấu hình lương"));
        calculate(NEW);
        close(NEW);
        assertTrue(payrollMonths.get(NEW).isClosed());
    }

    @Test
    void changingSettingsWaitsForAPayrollBeingClosed() throws Exception {
        calculate(NEW);
        CompletableFuture<Void> changing = transaction.execute(tx -> {
            close(NEW);
            CompletableFuture<Void> other = CompletableFuture.runAsync(() -> change(NEW));
            assertThrows(TimeoutException.class, () -> other.get(500, TimeUnit.MILLISECONDS));
            return other;
        });
        Throwable error = assertThrows(Exception.class, () -> changing.get(10, TimeUnit.SECONDS)).getCause();
        assertEquals(BadRequestException.class, error.getClass(), error::toString);
        assertEquals(1, payrollSettings.getHistory().size());
    }

    private MockHttpServletRequestBuilder save(String month, String days, String overtime, String travel) {
        return put("/payroll-settings").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(BODY.formatted(month, days, overtime, travel));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminsManageSettings() throws Exception {
        mockMvc.perform(save(NEW, "24", "80000", "700000")).andExpect(status().isOk())
                .andExpect(jsonPath("$.effectiveMonth").value(NEW));
        mockMvc.perform(get("/payroll-settings")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].effectiveMonth").value(FIRST));
        mockMvc.perform(get("/payroll-settings/effective?month=" + OLD))
                .andExpect(jsonPath("$.standardWorkDays").value(26.0)).andExpect(jsonPath("$.overtimeRate").value(50_000.0));
        mockMvc.perform(get("/payroll-settings/effective?month=2027-01"))
                .andExpect(jsonPath("$.standardWorkDays").value(24.0)).andExpect(jsonPath("$.absentPenalty").value(0.0));
        mockMvc.perform(delete("/payroll-settings/" + NEW).with(csrf())).andExpect(status().isNoContent());
        mockMvc.perform(delete("/payroll-settings/" + NEW).with(csrf())).andExpect(status().isNotFound());
        mockMvc.perform(delete("/payroll-settings/" + FIRST).with(csrf())).andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "HR")
    void hrOnlyReadsSettings() throws Exception {
        mockMvc.perform(get("/payroll-settings")).andExpect(status().isOk());
        mockMvc.perform(get("/payroll-settings/effective?month=" + OLD)).andExpect(status().isOk());
        mockMvc.perform(save(NEW, "24", "1", "1")).andExpect(status().isForbidden());
        mockMvc.perform(delete("/payroll-settings/" + FIRST).with(csrf())).andExpect(status().isForbidden());
        assertEquals(1, payrollSettings.getHistory().size());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeesSeeNoSettings() throws Exception {
        mockMvc.perform(get("/payroll-settings")).andExpect(status().isForbidden());
        mockMvc.perform(get("/payroll-settings/effective?month=" + OLD)).andExpect(status().isForbidden());
        mockMvc.perform(save(NEW, "24", "1", "1")).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/payroll-settings", "/payroll-settings/effective?month=2026-11"})
    void anonymousUsersSeeNoSettings(String url) throws Exception {
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource({
            "2026-13, 26, 1, 1", "12/2026, 26, 1, 1",
            "2026-12, 0, 1, 1", "2026-12, -1, 1, 1", "2026-12, 32, 1, 1", "2026-12, 0.001, 1, 1", "2026-12, null, 1, 1",
            "2026-12, 26, -1, 1", "2026-12, 26, 1, -0.01", "2026-12, 26, 1, null",
            "2026-12, 26, 10000000000, 1", "2026-12, 26, 0.005, 1", "2026-12, 26, 1, 1e999999999",
    })
    @WithMockUser(roles = "ADMIN")
    void rejectsInvalidSettings(String month, String days, String overtime, String travel) throws Exception {
        mockMvc.perform(save(month, days, overtime, travel)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
        assertEquals(1, payrollSettings.getHistory().size());
    }
}
