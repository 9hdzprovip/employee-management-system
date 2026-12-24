package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.repository.PayrollSettingRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.service.BaseSalaryService;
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

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tiền dùng BigDecimal, làm tròn HALF_UP đến 2 chữ số như NUMERIC(12,2) */
@SpringBootTest
@AutoConfigureMockMvc
class MoneyTests {

    private static final String MONTH = "2026-11";

    @Autowired private MockMvc mockMvc;
    @Autowired private SalaryService salaryService;
    @Autowired private BaseSalaryService baseSalaryService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private PayrollSettingRepository settingRepo;

    @BeforeEach
    void setUp() {
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        PayrollRules.useOld(settingRepo);
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void restoreRules() {
        PayrollRules.useNew(settingRepo);
    }

    private Long hire(String phone, String baseSalary, int workDays, double overtimeHours) {
        Long id = employeeRepo.save(Employee.builder().name("An").gender("Nam").phone(phone).position("Nhân viên")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).build()).getId();
        baseSalaryService.save(id, new BaseSalaryDTO("2024-01", new BigDecimal(baseSalary)));
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(id).month(MONTH)
                .workDays(workDays).leaveDays(0).absentDays(0).overtimeHours(overtimeHours).build());
        return id;
    }

    private SalaryMonthly calculate() {
        salaryService.calculateSalaryMonthly(MONTH);
        return salaryRepo.findByMonth(MONTH).get(0);
    }

    @ParameterizedTest
    @CsvSource({
            "10000000, 1, 884615.38",      // 384615,3846...
            "20000000, 1, 1269230.77",     // 769230,7692...
            "0.13, 1, 500000.01",          // đúng 0,005 thì làm tròn lên
            "10000000, 26, 10500000.00",   // đủ công thì nhận đúng lương cơ bản, không mất lẻ vì chia
            "9999999.99, 26, 10499999.99",
    })
    void workSalaryIsRoundedHalfUpOnce(String baseSalary, int workDays, BigDecimal finalSalary) {
        hire("0900000001", baseSalary, workDays, 0);
        assertEquals(finalSalary, calculate().getFinalSalary());
    }

    @Test
    void fractionalOvertimeHoursStayExact() {
        hire("0900000001", "26000000", 1, 0.07);   // 0.07 * 50000 bằng double ra 3500.0000000000005
        SalaryMonthly salary = calculate();
        assertEquals(new BigDecimal("3500.00"), salary.getOvertimeSalary());
        assertEquals(new BigDecimal("1503500.00"), salary.getFinalSalary());
    }

    @Test
    void anUnchangedPayrollWithOddAmountsCanBeClosed() {
        hire("0900000001", "10000000", 1, 1.33);
        hire("0900000002", "20000000", 1, 0);
        calculate();
        // 884.615,38 + 66.500 + 1.269.230,77
        BigDecimal total = new BigDecimal("2220346.15");
        assertThrows(BadRequestException.class, () -> salaryService.close(MONTH, total.add(BigDecimal.ONE), "hr"));
        assertThrows(BadRequestException.class, () -> salaryService.close(MONTH, total.subtract(BigDecimal.ONE), "hr"));
        // Tổng do trình duyệt cộng bằng số thực
        assertTrue(salaryService.close(MONTH, new BigDecimal("2220346.1500000004"), "hr").isClosed());
    }

    @Test
    @WithMockUser(roles = "HR")
    void moneyIsStillANumberInJson() throws Exception {
        Long id = hire("0900000001", "10000000", 1, 1);
        calculate();
        mockMvc.perform(get("/salary?month=" + MONTH))
                .andExpect(jsonPath("$[0].baseSalary").value(10_000_000.0))
                .andExpect(jsonPath("$[0].overtimeSalary").value(50_000.0))
                .andExpect(jsonPath("$[0].absentPenalty").value(0.0))
                .andExpect(jsonPath("$[0].finalSalary").value(934_615.38));
        mockMvc.perform(get("/stats/salary/total?month=" + MONTH)).andExpect(jsonPath("$.totalSalary").value(934_615.38));
        mockMvc.perform(get("/stats/salary/total?month=2020-01")).andExpect(jsonPath("$.totalSalary").value(0));
        mockMvc.perform(get("/employees/" + id)).andExpect(jsonPath("$.baseSalary").value(10_000_000.0));
        mockMvc.perform(get("/employees/" + id + "/base-salaries")).andExpect(jsonPath("$[0].amount").value(10_000_000.0));
    }

    // Số mũ khổng lồ phải bị chặn trước khi BigDecimal kịp khai triển ra
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "1000.005", "10000000000", "1e999999999", "1e-999999999"})
    @WithMockUser(roles = "HR")
    void rejectsAmountsTheDatabaseCannotHold(String amount) throws Exception {
        Long id = hire("0900000001", "1000", 1, 0);
        mockMvc.perform(put("/employees/" + id + "/base-salaries").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"effectiveMonth\":\"2025-01\",\"amount\":" + amount + "}")).andExpect(status().isBadRequest());
        assertEquals(1, baseSalaryService.getHistory(id).size());
    }
}
