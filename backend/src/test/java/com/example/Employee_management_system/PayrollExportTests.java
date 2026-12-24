package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.entity.SalaryMonthly;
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
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.PayrollSettingService;
import com.example.Employee_management_system.service.SalaryService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Đọc lại chính các file được xuất ra, qua API thật. */
@SpringBootTest
@AutoConfigureMockMvc
class PayrollExportTests {

    private static final String MONTH = "2026-11";
    private static final String FORMULA_NAME = "=HYPERLINK(\"http://example.test\",\"Bấm\")";
    private static final int FIRST_ROW = 4;

    @Autowired private MockMvc mockMvc;
    @Autowired private AccountService accountService;
    @Autowired private EmployeeService employeeService;
    @Autowired private AttendanceService attendanceService;
    @Autowired private SalaryService salaryService;
    @Autowired private PayrollSettingService settingService;
    @Autowired private PayrollSettingRepository settingRepo;
    @Autowired private AccountRepository accountRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private DepartmentRepository departmentRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;

    private Long nguyen;
    private Long formula;
    private RequestPostProcessor hr;

    @BeforeEach
    void setUp() {
        accountRepo.deleteAll();
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        employeeRepo.deleteAll();
        departmentRepo.deleteAll();
        Long department = departmentRepo.save(Department.builder().name("Kỹ thuật phần mềm").build()).getId();
        nguyen = hire("Nguyễn Thị Diễm Quỳnh", "0900000001", 10_000_000, department);
        formula = hire(FORMULA_NAME, "0900000002", 7_800_000, null);
        hr = login("hr", Role.HR, null);
        // Như một tháng đã trả trước khi bỏ tiền phạt
        PayrollRules.useOld(settingRepo);
        setOldPenalty(100_000);
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void restoreRules() {
        PayrollRules.useNew(settingRepo);
    }

    private void setOldPenalty(long amount) {
        PayrollSetting level = settingRepo.findAllByOrderByEffectiveMonthAsc().get(0);
        level.setAbsentPenalty(BigDecimal.valueOf(amount));
        settingRepo.save(level);
    }

    @Test
    void thePenaltyColumnIsHiddenWhenNobodyIsFined() throws Exception {
        calculateSalaries();
        try (XSSFWorkbook workbook = workbook()) {
            assertFalse(workbook.getSheetAt(0).isColumnHidden(13));
        }
        setOldPenalty(0);
        salaryService.calculateSalaryMonthly(MONTH);
        try (XSSFWorkbook workbook = workbook()) {
            assertTrue(workbook.getSheetAt(0).isColumnHidden(13));
        }
        assertFalse(payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr).contains("Phạt"));
    }

    private Long hire(String name, String phone, double baseSalary, Long departmentId) {
        return employeeService.createEmployee(EmployeeCreateDTO.builder().name(name).gender("Nữ").phone(phone)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Kỹ sư")
                .baseSalary(BigDecimal.valueOf(baseSalary)).departmentId(departmentId).build()).getId();
    }

    private RequestPostProcessor login(String username, Role role, Long employeeId) {
        Long id = accountService.create(new AccountCreateDTO(username, "mat-khau-123", role, employeeId)).getId();
        return user(new AccountPrincipal(accountRepo.findById(id).orElseThrow()));
    }

    // Quỳnh: 22 ngày làm, 1 có phép, 1 không phép, 5,5 giờ tăng ca. Người kia: 2 ngày làm.
    private void calculateSalaries() {
        List<DailyRecord> records = new ArrayList<>();
        for (int day = 1; day <= 24; day++) {
            records.add(new DailyRecord(nguyen, LocalDate.of(2026, 11, day),
                    day == 23 ? "LEAVE" : day == 24 ? "ABSENT" : "WORK", day == 1 ? 5.5 : 0));
        }
        records.add(new DailyRecord(formula, LocalDate.of(2026, 11, 2), "WORK", 0.0));
        records.add(new DailyRecord(formula, LocalDate.of(2026, 11, 3), "WORK", 0.0));
        attendanceService.processAttendance(records, MONTH);
        // Tăng ca và nghỉ có phép mà không có đơn thì phải xác nhận mới chốt được lương
        attendanceService.confirmDay(nguyen, LocalDate.of(2026, 11, 1), "ke-toan");
        attendanceService.confirmDay(nguyen, LocalDate.of(2026, 11, 23), "ke-toan");
        salaryService.calculateSalaryMonthly(MONTH);
    }

    private BigDecimal total() {
        return salaryRepo.findByMonth(MONTH).stream().map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private ResultActions perform(String url, RequestPostProcessor who) throws Exception {
        return mockMvc.perform(get(url).with(who));
    }

    private byte[] download(String url, RequestPostProcessor who) throws Exception {
        return perform(url, who).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
    }

    private XSSFWorkbook workbook() throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(download("/salary/export?month=" + MONTH, hr)));
    }

    private String payslipText(String url, RequestPostProcessor who) throws Exception {
        try (PDDocument document = Loader.loadPDF(download(url, who))) {
            assertEquals(1, document.getNumberOfPages());
            for (var name : document.getPage(0).getResources().getFontNames()) {
                PDFont font = document.getPage(0).getResources().getFont(name);
                assertTrue(font.isEmbedded(), font.getName());
            }
            return new PDFTextStripper().getText(document);
        }
    }

    private static void assertNumbers(Row row, double... expected) {
        for (int i = 0; i < expected.length; i++) {
            Cell cell = row.getCell(4 + i);
            assertEquals(CellType.NUMERIC, cell.getCellType());
            assertEquals(expected[i], cell.getNumericCellValue(), 0.001, "Cột " + (4 + i));
        }
    }

    @Test
    void workbookHasNumbersAndTotals() throws Exception {
        calculateSalaries();
        try (XSSFWorkbook workbook = workbook()) {
            XSSFSheet sheet = workbook.getSheetAt(0);
            assertEquals("Bảng lương tháng 11/2026", sheet.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Trạng thái: Bản nháp, chưa chốt lương", sheet.getRow(1).getCell(0).getStringCellValue());

            Row first = sheet.getRow(FIRST_ROW);
            assertEquals("NV%03d".formatted(nguyen), first.getCell(0).getStringCellValue());
            assertEquals("Nguyễn Thị Diễm Quỳnh", first.getCell(1).getStringCellValue());
            assertEquals("Kỹ thuật phần mềm", first.getCell(2).getStringCellValue());
            assertNumbers(first, 22, 1, 1, 5.5, 10_000_000, 8_846_153.85, 275_000, 500_000, 0, -100_000, 0, 0, 0, 9_521_153.85);
            assertNumbers(sheet.getRow(FIRST_ROW + 1), 2, 0, 0, 0, 7_800_000, 600_000, 0, 500_000, 0, 0, 0, 0, 0, 1_100_000);
            assertEquals("#,##0", first.getCell(17).getCellStyle().getDataFormatString());

            Row totals = sheet.getRow(FIRST_ROW + 2);
            assertEquals("Tổng cộng", totals.getCell(1).getStringCellValue());
            assertEquals("SUM(R5:R6)", totals.getCell(17).getCellFormula());
            // Kết quả đã tính sẵn trong file, không cần Excel tính lại
            assertEquals(24, totals.getCell(4).getNumericCellValue());
            assertEquals(5.5, totals.getCell(7).getNumericCellValue());
            assertEquals(-100_000, totals.getCell(13).getNumericCellValue());
            assertEquals(total().doubleValue(), totals.getCell(17).getNumericCellValue(), 0.001);
            assertNull(sheet.getRow(FIRST_ROW + 3));
            // Cách tính cũ không có phần công ty đóng
            for (int column = 18; column <= 20; column++) assertTrue(sheet.isColumnHidden(column));
        }
    }

    @Test
    void workbookShowsWhatTheCompanyPaysButThePayslipDoesNot() throws Exception {
        PayrollRules.useNew(settingRepo);
        calculateSalaries();
        try (XSSFWorkbook workbook = workbook()) {
            XSSFSheet sheet = workbook.getSheetAt(0);
            Row first = sheet.getRow(FIRST_ROW);
            assertFalse(sheet.isColumnHidden(18));
            assertEquals("Tổng chi phí công ty", sheet.getRow(FIRST_ROW - 1).getCell(20).getStringCellValue());
            // 21,5% và 2% của 10 triệu
            assertEquals(2_150_000, first.getCell(18).getNumericCellValue());
            assertEquals(200_000, first.getCell(19).getNumericCellValue());
            // Các khoản thu nhập ở cột 9 đến 12, không trừ bảo hiểm và thuế
            double gross = 0;
            for (int column = 9; column <= 12; column++) gross += first.getCell(column).getNumericCellValue();
            assertEquals(gross + 2_350_000, first.getCell(20).getNumericCellValue());
            // Người kia chỉ làm 2 ngày nên tháng này không đóng bảo hiểm
            assertEquals(0, sheet.getRow(FIRST_ROW + 1).getCell(18).getNumericCellValue());
            assertEquals("SUM(U5:U6)", sheet.getRow(FIRST_ROW + 2).getCell(20).getCellFormula());
        }
        String payslip = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
        assertTrue(payslip.contains("Bảo hiểm xã hội"));
        assertFalse(payslip.contains("công đoàn"));
    }

    @Test
    void namesNeverBecomeFormulas() throws Exception {
        calculateSalaries();
        for (String name : new String[]{FORMULA_NAME, "+1+1", "-1+1", "@SUM(1;1)"}) {
            employeeRepo.findById(formula).ifPresent(e -> {
                e.setName(name);
                employeeRepo.save(e);
            });
            try (XSSFWorkbook workbook = workbook()) {
                Cell cell = workbook.getSheetAt(0).getRow(FIRST_ROW + 1).getCell(1);
                assertEquals(CellType.STRING, cell.getCellType());
                assertEquals(name, cell.getStringCellValue());
                assertTrue(cell.getCellStyle().getQuotePrefixed());
            }
        }
    }

    @Test
    void payslipShowsVietnameseAndEveryAmount() throws Exception {
        calculateSalaries();
        String text = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
        for (String expected : new String[]{"Phiếu lương tháng 11/2026", "Bản nháp, chưa chốt lương",
                "Nguyễn Thị Diễm Quỳnh", "Kỹ thuật phần mềm", "Kỹ sư", "22 ngày", "5,5 giờ",
                "Lương cơ bản 10.000.000 ÷ 26 × 23 ngày", "8.846.154", "275.000", "500.000", "−100.000", "9.521.154 ₫"}) {
            assertTrue(text.contains(expected), () -> "Thiếu \"" + expected + "\" trong:\n" + text);
        }
    }

    @Test
    void payslipUsesTheSettingsOfItsMonth() throws Exception {
        settingService.save(PayrollSettingDTO.builder().effectiveMonth(MONTH).standardWorkDays(new BigDecimal("22.5"))
                .overtimeRate(new BigDecimal(60_000)).travelAllowance(new BigDecimal(700_000)).build());
        try {
            calculateSalaries();
            String text = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
            // 10.000.000 × 23 ÷ 22,5 + 330.000 + 700.000
            for (String expected : new String[]{"÷ 22,5 × 23 ngày", "10.222.222", "330.000", "700.000", "11.252.222 ₫"}) {
                assertTrue(text.contains(expected), () -> "Thiếu \"" + expected + "\" trong:\n" + text);
            }
        } finally {
            settingRepo.findByEffectiveMonth(MONTH).ifPresent(settingRepo::delete);
        }
    }

    @Test
    void closedPayrollIsNoLongerADraft() throws Exception {
        calculateSalaries();
        salaryService.close(MONTH, total(), "ke-toan");
        String text = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
        assertTrue(text.contains("Đã chốt lương ngày"), text);
        assertFalse(text.contains("Bản nháp"), text);
        try (XSSFWorkbook workbook = workbook()) {
            String status = workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue();
            assertTrue(status.startsWith("Trạng thái: Đã chốt bởi ke-toan lúc "), status);
        }
    }

    @Test
    void oddNamesStillGetAPayslip() throws Exception {
        calculateSalaries();
        // Dấu tách rời (NFD), ký tự font không có, và một từ dài hơn cả dòng
        employeeRepo.findById(nguyen).ifPresent(e -> {
            e.setName("Quy\u0300nh \uD83D\uDE00\t" + "W".repeat(80));
            employeeRepo.save(e);
        });
        String text = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
        assertTrue(text.contains("Quỳnh ?"), text);
        assertEquals(80, text.chars().filter(c -> c == 'W').count());
    }

    @Test
    void amountsStaySplitWithoutAttendance() throws Exception {
        calculateSalaries();
        attendanceRepo.deleteAll();
        String text = payslipText("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr);
        assertTrue(text.contains("÷ 26 × 23 ngày"), text);
        assertTrue(text.contains("8.846.154"), text);
        try (XSSFWorkbook workbook = workbook()) {
            Row row = workbook.getSheetAt(0).getRow(FIRST_ROW);
            assertEquals(8_846_153.85, row.getCell(9).getNumericCellValue(), 0.001);
            assertEquals(500_000, row.getCell(11).getNumericCellValue());
            assertNull(row.getCell(4));
        }
    }

    @Test
    void employeesDownloadOnlyTheirOwnPayslip() throws Exception {
        calculateSalaries();
        RequestPostProcessor employee = login("quynh", Role.EMPLOYEE, nguyen);
        // employeeId trong request bị bỏ qua
        String text = payslipText("/me/payslip?month=" + MONTH + "&employeeId=" + formula, employee);
        assertTrue(text.contains("Nguyễn Thị Diễm Quỳnh"), text);
        assertFalse(text.contains("HYPERLINK"), text);

        perform("/salary/payslip?month=" + MONTH + "&employeeId=" + formula, employee).andExpect(status().isForbidden());
        perform("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, employee).andExpect(status().isForbidden());
        perform("/salary/export?month=" + MONTH, employee).andExpect(status().isForbidden());
        for (String url : new String[]{"/me/payslip", "/salary/payslip", "/salary/export"}) {
            mockMvc.perform(get(url).param("month", MONTH)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void monthsWithoutSalaryAre404() throws Exception {
        calculateSalaries();
        RequestPostProcessor employee = login("quynh", Role.EMPLOYEE, nguyen);
        perform("/me/payslip?month=2026-10", employee).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Chưa có lương tháng 2026-10"));
        perform("/salary/payslip?month=2026-10&employeeId=" + nguyen, hr).andExpect(status().isNotFound());
        perform("/salary/payslip?month=" + MONTH + "&employeeId=999999", hr).andExpect(status().isNotFound());
        perform("/salary/export?month=2026-10", hr).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Chưa tính lương tháng 2026-10"));
        // Tài khoản không gắn với nhân viên nào
        perform("/me/payslip?month=" + MONTH, hr).andExpect(status().isNotFound());
    }

    @Test
    void filesAreDownloadedAndNotCached() throws Exception {
        calculateSalaries();
        perform("/salary/export?month=" + MONTH, login("sep", Role.ADMIN, null))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bang-luong-2026-11.xlsx\""))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")));
        perform("/salary/payslip?month=" + MONTH + "&employeeId=" + nguyen, hr)
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"phieu-luong-2026-11-NV%03d.pdf\"".formatted(nguyen)));
    }
}
