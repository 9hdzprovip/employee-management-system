package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.*;
import com.example.Employee_management_system.service.*;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Từ chấm công, ngày lễ, hợp đồng, người phụ thuộc và phụ cấp đến bảng lương. Công thức nằm trong PayCalculatorTests. */
@SpringBootTest
@AutoConfigureMockMvc
class StatutoryPayTests {

    private static final String MONTH = "2026-11";   // 25 ngày làm việc từ thứ hai đến thứ bảy

    @Autowired private MockMvc mockMvc;
    @Autowired private SalaryService salaryService;
    @Autowired private AttendanceService attendance;
    @Autowired private HolidayService holidayService;
    @Autowired private ContractService contractService;
    @Autowired private DependentService dependentService;
    @Autowired private PayItemService payItems;
    @Autowired private PayrollSettingService settingService;
    @Autowired private PayrollMonthService payrollMonths;
    @Autowired private EmployeeService employeeService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private ContractRepository contractRepo;
    @Autowired private AttendanceDayRepository dayRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;
    @Autowired private PayrollSettingRepository settingRepo;
    @Autowired private HolidayRepository holidayRepo;
    @Autowired private JdbcTemplate jdbc;

    private Long an;

    @BeforeEach
    void setUp() {
        cleanUp();
        an = employeeService.createEmployee(EmployeeCreateDTO.builder().name("An").gender("Nam").phone("0900000001")
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).position("Nhân viên")
                .baseSalary(BigDecimal.valueOf(20_800_000)).build()).getId();
        jdbc.update("DELETE FROM audit_logs");
    }

    // Các lớp test khác dùng chung database
    @AfterEach
    void cleanUp() {
        salaryRepo.deleteAll();
        dayRepo.deleteAll();
        attendanceRepo.deleteAll();
        contractRepo.deleteAll();
        employeeRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        holidayRepo.deleteAll();
        schedule("123456");
        PayrollRules.useNew(settingRepo);
    }

    private void schedule(String workingDays) {
        attendance.saveSchedule(new WorkSchedule(1, LocalTime.of(8, 0), LocalTime.of(17, 0), 5, workingDays));
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 11, day);
    }

    /** Đi làm mọi ngày từ thứ hai đến thứ bảy, tăng ca vào các ngày ghi trong overtime: {ngày, số giờ}. */
    private void work(int[]... overtime) {
        List<AttendanceDay> days = day(1).datesUntil(day(30).plusDays(1)).map(date -> {
            double hours = java.util.Arrays.stream(overtime).filter(o -> o[0] == date.getDayOfMonth()).mapToInt(o -> o[1]).sum();
            return date.getDayOfWeek().getValue() == 7 && hours == 0 ? null : AttendanceDay.builder().employeeId(an).workDate(date)
                    .status(AttendanceStatus.WORK).overtimeHours(hours).source(DaySource.MANUAL).build();
        }).filter(java.util.Objects::nonNull).toList();
        dayRepo.saveAll(days);
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(MONTH).workDays(days.size()).leaveDays(0).absentDays(0)
                .overtimeHours(days.stream().mapToDouble(AttendanceDay::getOvertimeHours).sum()).build());
    }

    private String lines(PayLineKind... kinds) {
        salaryService.calculateSalaryMonthly(MONTH);
        return salaryRepo.findByMonth(MONTH).get(0).getLines().stream().filter(l -> List.of(kinds).contains(l.getKind()))
                .map(l -> l.getLabel() + " " + l.getAmount().toBigInteger()).collect(Collectors.joining(", "));
    }

    private void close() {
        salaryService.close(MONTH, salaryRepo.findByMonth(MONTH).get(0).getFinalSalary(), "hr");
    }

    private void contract(ContractType type, String from, String to) {
        contractService.create(new ContractDTO(an, "HD-" + from, type, LocalDate.parse(from), to == null ? null : LocalDate.parse(to), null, null));
    }

    private static PayItemDTO bonus(long amount, String month) {
        return PayItemDTO.builder().kind(PayItemKind.BONUS).name("Thưởng").amount(BigDecimal.valueOf(amount))
                .startMonth(month).endMonth(month).taxable(true).partOfWage(true).build();
    }

    private String lastAudit() {
        return jdbc.queryForObject("SELECT action || ': ' || description FROM audit_logs ORDER BY id DESC LIMIT 1", String.class);
    }

    @Test
    void overtimeFollowsTheKindOfDay() {
        holidayService.create(new HolidayDTO(day(24), "Ngày Văn hóa"));
        holidayService.create(new HolidayDTO(day(25), "Nghỉ bù", true));
        holidayService.create(new HolidayDTO(day(29), "Lễ trùng chủ nhật"));
        // Thứ hai 2/11, chủ nhật 8/11, lễ 24/11, nghỉ bù 25/11, lễ trùng chủ nhật 29/11
        work(new int[]{2, 2}, new int[]{8, 8}, new int[]{24, 4}, new int[]{25, 3}, new int[]{29, 1});
        assertEquals("Lương theo ngày công 20000000, Tăng ca ngày thường 300000, Tăng ca ngày nghỉ 2200000, Tăng ca ngày lễ 1500000",
                lines(PayLineKind.WORK, PayLineKind.OVERTIME));
    }

    @Test
    void aRestDayWithoutHoursIsAnOrdinaryWorkday() {
        work(new int[]{8, 8});
        AttendanceDay sunday = dayRepo.findByEmployeeIdAndWorkDate(an, day(8)).orElseThrow();
        sunday.setOvertimeHours(0.0);
        dayRepo.save(sunday);
        AttendanceMonthly total = attendanceRepo.findByMonth(MONTH).get(0);
        total.setOvertimeHours(0.0);
        attendanceRepo.save(total);
        assertEquals("Lương theo ngày công 20800000", lines(PayLineKind.WORK, PayLineKind.OVERTIME));
    }

    @Test
    void aMonthWithTotalsOnlyUsesTheWeekdayRate() {
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(MONTH).workDays(25).leaveDays(0).absentDays(0).overtimeHours(2.5).build());
        assertEquals("Tăng ca ngày thường 375000", lines(PayLineKind.OVERTIME));
    }

    @Test
    void changingTheScheduleKeepsAPaidMonth() {
        work(new int[]{7, 2});
        assertEquals("Tăng ca ngày thường 300000", lines(PayLineKind.OVERTIME));
        close();
        schedule("12345");
        payrollMonths.reopen(MONTH);
        assertEquals("Tăng ca ngày thường 300000", lines(PayLineKind.OVERTIME));
        close();
    }

    @Test
    void changingTheScheduleOfAnOpenMonthNeedsARecalculation() {
        work(new int[]{7, 2});
        lines();
        schedule("12345");
        assertThrows(BadRequestException.class, this::close);
        assertEquals("Tăng ca ngày nghỉ 400000", lines(PayLineKind.OVERTIME));
        close();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            // Bảo hiểm 10,5% của 20,8 triệu; thuế lũy tiến 5% của 20.500.000 − 2.184.000 − 15.500.000
            "INDEFINITE, 2024-01-01, -, 2184000, 140800",
            "FIXED_TERM, 2026-09-01, 2026-11-30, 2184000, 140800",
            // Dưới 3 tháng: vẫn đóng bảo hiểm, khấu trừ 10%
            "FIXED_TERM, 2026-10-01, 2026-12-30, 2184000, 2050000",
            // Thử việc riêng và hợp đồng dưới 1 tháng: không đóng bảo hiểm
            "PROBATION, 2026-11-01, 2026-12-30, 0, 2050000",
            "FIXED_TERM, 2026-11-01, 2026-11-29, 0, 2050000"})
    void contractsDecideInsuranceAndTax(ContractType type, String from, String to, long insurance, long tax) {
        contract(type, from, to);
        work();
        lines();
        List<SalaryLine> lines = salaryRepo.findByMonth(MONTH).get(0).getLines();
        assertEquals(-insurance, sum(lines, PayLineKind.INSURANCE));
        assertEquals(-tax, sum(lines, PayLineKind.TAX));
    }

    private static long sum(List<SalaryLine> lines, PayLineKind kind) {
        return lines.stream().filter(l -> l.getKind() == kind).mapToLong(l -> l.getAmount().longValueExact()).sum();
    }

    @ParameterizedTest
    // Thứ hai 16/11 còn 13 ngày làm việc đến cuối tháng, thứ ba 17/11 còn 12
    @CsvSource({"2026-11-14, 2026-11-15, true", "2026-11-15, 2026-11-16, true", "2026-11-17, 2026-11-18, false"})
    void aNewContractInTheMiddleOfTheMonth(String probationEnd, String start, boolean insured) {
        contract(ContractType.PROBATION, "2026-10-01", probationEnd);
        contract(ContractType.INDEFINITE, start, null);
        work();
        assertEquals(insured, !lines(PayLineKind.INSURANCE).isEmpty());
        // Có hợp đồng dài hạn trong tháng thì tính thuế theo biểu lũy tiến
        assertNotEquals("Thuế thu nhập cá nhân -2050000", lines(PayLineKind.TAX));
    }

    @Test
    void dependentsAndItemsChangeThePayOfTheirMonthsOnly() {
        work();
        dependentService.create(an, DependentDTO.builder().name("Bé").relationship(Relationship.CHILD).birthDate(LocalDate.of(2020, 1, 1))
                .startMonth("2026-12").build());
        payItems.create(an, bonus(1_000_000, "2026-12"));
        assertEquals("Thuế thu nhập cá nhân -140800", lines(PayLineKind.BONUS, PayLineKind.TAX));
        payItems.create(an, bonus(2_000_000, MONTH));
        assertEquals("Thưởng 2000000, Thuế thu nhập cá nhân -240800", lines(PayLineKind.BONUS, PayLineKind.TAX));
        assertFalse(payItems.getAll(an).get(0).isPartOfWage(), "Thưởng không tính vào lương đóng bảo hiểm");
    }

    @Test
    void nothingChangesAClosedMonth() {
        Dependent child = dependentService.create(an, DependentDTO.builder().name("Bé").relationship(Relationship.CHILD)
                .birthDate(LocalDate.of(2020, 1, 1)).startMonth("2026-10").build());
        PayItem item = payItems.create(an, bonus(1_000_000, MONTH));
        contract(ContractType.INDEFINITE, "2024-01-01", null);
        Contract contract = contractService.getAll().get(0);
        work();
        lines();
        close();

        DependentDTO.DependentDTOBuilder dto = DependentDTO.builder().name("Bé").relationship(Relationship.CHILD).birthDate(LocalDate.of(2020, 1, 1));
        for (org.junit.jupiter.api.function.Executable change : List.<org.junit.jupiter.api.function.Executable>of(
                () -> dependentService.delete(an, child.getId()),
                () -> dependentService.update(an, child.getId(), dto.startMonth("2026-12").build()),
                () -> dependentService.create(an, dto.startMonth(MONTH).build()),
                () -> payItems.delete(an, item.getId()),
                () -> payItems.update(an, item.getId(), bonus(1_000_001, MONTH)),
                () -> payItems.create(an, bonus(1, MONTH)),
                () -> contractService.update(contract.getId(), new ContractDTO(an, "HD", ContractType.PROBATION, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 12, 1), null, null)))) {
            assertTrue(assertThrows(BadRequestException.class, change).getMessage().contains(MONTH));
        }
        // Các thay đổi chỉ ảnh hưởng tháng sau thì vẫn được
        dependentService.update(an, child.getId(), dto.startMonth("2026-10").endMonth(MONTH).build());
        payItems.create(an, bonus(1, "2026-12"));
        contractService.update(contract.getId(), new ContractDTO(an, "HD", ContractType.INDEFINITE, LocalDate.of(2024, 1, 1), null, LocalDate.of(2026, 12, 5), "x"));
        // Bổ sung hoặc bỏ hồ sơ của một hợp đồng thông thường không làm đổi bảo hiểm và thuế
        contractService.delete(contract.getId());
        assertThrows(BadRequestException.class, () -> contract(ContractType.PROBATION, "2026-10-15", "2026-11-30"));
        contract(ContractType.INDEFINITE, "2024-01-01", null);
        payrollMonths.reopen(MONTH);
        payItems.delete(an, item.getId());
    }

    @Test
    void anItemAddedAfterTheCalculationBlocksClosing() {
        work();
        lines();
        payItems.create(an, bonus(1, MONTH));
        assertTrue(assertThrows(BadRequestException.class, this::close).getMessage().contains("tính lại lương"));
        lines();
        close();
    }

    @Test
    void changesAreLogged() {
        PayItem item = payItems.create(an, bonus(1_000_000, MONTH));
        assertEquals("PAY_ITEM_ADDED: Thưởng “Thưởng”: 1.000.000 ₫ trong tháng 11/2026, chịu thuế", lastAudit());
        payItems.update(an, item.getId(), bonus(1_000_000, MONTH));
        assertTrue(lastAudit().startsWith("PAY_ITEM_ADDED"), "Không đổi gì thì không ghi");
        payItems.delete(an, item.getId());
        assertTrue(lastAudit().startsWith("PAY_ITEM_DELETED"));

        dependentService.create(an, DependentDTO.builder().name("Bé").relationship(Relationship.CHILD).birthDate(LocalDate.of(2020, 1, 1))
                .taxCode("001220000001").startMonth("2026-12").build());
        assertEquals("DEPENDENT_ADDED: Người phụ thuộc “Bé”: giảm trừ từ tháng 12/2026", lastAudit());

        Holiday holiday = holidayService.create(new HolidayDTO(day(25), "Lễ"));
        holidayService.update(holiday.getId(), new HolidayDTO(day(25), "Lễ", true));
        assertEquals("HOLIDAY_CHANGED: Lễ, ngày 25/11/2026 → Lễ, ngày 25/11/2026 (nghỉ bù)", lastAudit());
        holidayService.delete(holiday.getId());
        assertTrue(lastAudit().startsWith("HOLIDAY_DELETED"));
    }

    @Test
    void theNewRulesCannotBeUndone() {
        PayrollSettingDTO old = PayrollSettingDTO.builder().effectiveMonth("2026-07").standardWorkDays(BigDecimal.valueOf(26))
                .overtimeRate(BigDecimal.ONE).travelAllowance(BigDecimal.ZERO).build();
        assertThrows(BadRequestException.class, () -> settingService.save(old));
        assertThrows(BadRequestException.class, () -> settingService.delete("2026-07"));
        old.setEffectiveMonth("2027-01");
        assertThrows(BadRequestException.class, () -> settingService.save(old));
        assertEquals(List.of("2000-01", "2026-07"), settingService.getHistory().stream().map(PayrollSetting::getEffectiveMonth).toList());
        // Mức cũ vẫn sửa được theo cách cũ
        old.setEffectiveMonth("2000-01");
        settingService.save(old);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"weekdayOvertimePercent\":149", "\"restDayOvertimePercent\":199", "\"holidayOvertimePercent\":299.99",
            "\"insuranceCeiling\":0", "\"personalDeduction\":-1", "\"dependentDeduction\":null", "\"overtimeRate\":50000"})
    @WithMockUser(roles = "ADMIN")
    void rejectsRulesBelowTheLaw(String override) throws Exception {
        String valid = """
                {"effectiveMonth":"2027-01","standardWorkDays":26,"travelAllowance":0,"weekdayOvertimePercent":150,"restDayOvertimePercent":200,
                "holidayOvertimePercent":300,"insuranceCeiling":50600000,"unemploymentCeiling":114000000,"personalDeduction":15500000,"dependentDeduction":6200000""";
        // Khóa lặp lại thì giá trị sau được dùng
        mockMvc.perform(put("/payroll-settings").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(valid + "," + override + "}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/payroll-settings").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(valid + "}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.statutory").value(true)).andExpect(jsonPath("$.overtimeRate").doesNotExist());
    }

    @Test
    void payItemsApi() throws Exception {
        String url = "/employees/" + an + "/pay-items";
        String body = "{\"kind\":\"ALLOWANCE\",\"name\":\" Trách nhiệm \",\"amount\":1000000,\"startMonth\":\"2026-11\",\"endMonth\":\"\",\"taxable\":true,\"partOfWage\":true}";
        mockMvc.perform(post(url).with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Trách nhiệm")).andExpect(jsonPath("$.partOfWage").value(true));
        Long id = payItems.getAll(an).get(0).getId();
        mockMvc.perform(get(url).with(user("hr").roles("HR"))).andExpect(jsonPath("$.length()").value(1));
        for (String bad : List.of(body.replace("1000000", "0"), body.replace("1000000", "0.5"), body.replace("ALLOWANCE", "X"),
                body.replace("\"endMonth\":\"\"", "\"endMonth\":\"2026-10\""), body.replace(" Trách nhiệm ", " "))) {
            mockMvc.perform(put(url + "/" + id).with(user("hr").roles("HR")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
        for (var request : List.of(get(url), post(url), put(url + "/" + id), delete(url + "/" + id))) {
            mockMvc.perform(request.with(user("an").roles("EMPLOYEE")).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(delete("/employees/" + (an + 1) + "/pay-items/" + id).with(user("hr").roles("HR")).with(csrf())).andExpect(status().isNotFound());
        mockMvc.perform(delete(url + "/" + id).with(user("hr").roles("HR")).with(csrf())).andExpect(status().isNoContent());
        assertEquals(List.of(), payItems.getAll(an));
    }

    @Test
    void onlyHrSeesWhatTheCompanyPays() throws Exception {
        work();
        salaryService.calculateSalaryMonthly(MONTH);
        String url = "/salary/employer-costs?month=" + MONTH;
        mockMvc.perform(get(url).with(user("hr").roles("HR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$['" + an + "'].length()").value(4))
                .andExpect(jsonPath("$['" + an + "'][0].amount").value(3_640_000))
                .andExpect(jsonPath("$['" + an + "'][3].kind").value("UNION_FEE"));
        mockMvc.perform(get(url).with(user("an").roles("EMPLOYEE"))).andExpect(status().isForbidden());
        // /me/salary trả về cùng kiểu dữ liệu với /salary
        mockMvc.perform(get("/salary?month=" + MONTH).with(user("hr").roles("HR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lines").exists()).andExpect(jsonPath("$[0].employerCosts").doesNotExist());
    }

    @Test
    void aPayrollWithoutEmployerCostsMustBeRecalculated() {
        work();
        salaryService.calculateSalaryMonthly(MONTH);
        // Như bảng lương tính trước V22
        jdbc.update("DELETE FROM employer_costs");
        assertThrows(BadRequestException.class, this::close);
        salaryService.calculateSalaryMonthly(MONTH);
        close();
        assertEquals(4, salaryRepo.findByMonth(MONTH).get(0).getEmployerCosts().size());
    }
}
