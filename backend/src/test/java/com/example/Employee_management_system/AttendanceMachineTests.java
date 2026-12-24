package com.example.Employee_management_system;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.dto.PunchSummary.DayRef;
import com.example.Employee_management_system.dto.PunchSummary.UnknownCode;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Từ các lần chấm trên máy thành ngày công, và việc sửa từng ngày. Không @Transactional để thấy rollback thật. */
@SpringBootTest
@AutoConfigureMockMvc
class AttendanceMachineTests {

    private static final String MONTH = "2026-11";

    @Autowired private MockMvc mockMvc;
    @Autowired private PunchImportService punchImport;
    @Autowired private AttendanceService attendance;
    @Autowired private EmployeeService employeeService;
    @Autowired private SalaryService salaryService;
    @Autowired private BaseSalaryService baseSalaryService;
    @Autowired private PayrollMonthService payrollMonths;
    @Autowired private HolidayService holidayService;
    @Autowired private HolidayRepository holidayRepo;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private AttendanceMonthlyRepository attendanceRepo;
    @Autowired private AttendanceDayRepository dayRepo;
    @Autowired private SalaryMonthlyRepository salaryRepo;
    @Autowired private PayrollMonthRepository payrollMonthRepo;

    private Long an;
    private Long binh;

    @BeforeEach
    void setUp() {
        salaryRepo.deleteAll();
        attendanceRepo.deleteAll();
        employeeRepo.deleteAll();
        payrollMonthRepo.deleteAll();
        holidayRepo.deleteAll();
        attendance.saveSchedule(new WorkSchedule(1, LocalTime.of(8, 0), LocalTime.of(17, 0), 5, "123456"));
        an = saveEmployee("An", "0900000001", "5");
        binh = saveEmployee("Bình", "0900000002", null);
    }

    private Long saveEmployee(String name, String phone, String code) {
        Long id = employeeRepo.save(Employee.builder()
                .name(name).gender("Nam").phone(phone).position("Nhân viên").attendanceCode(code)
                .birthDate(LocalDate.of(2000, 1, 1)).hireDate(LocalDate.of(2024, 1, 1)).build()).getId();
        baseSalaryService.save(id, new BaseSalaryDTO("2024-01", BigDecimal.valueOf(26_000_000)));
        return id;
    }

    /** Ngày 2/11/2026 là thứ hai, 8/11 là chủ nhật. */
    private static LocalDate day(int day) {
        return LocalDate.of(2026, 11, day);
    }

    private static List<Punch> punches(String code, int day, String... times) {
        List<Punch> list = new ArrayList<>();
        for (String time : times) list.add(new Punch(code, day(day).atTime(LocalTime.parse(time))));
        return list;
    }

    @SafeVarargs
    private static List<Punch> all(List<Punch>... parts) {
        return java.util.stream.Stream.of(parts).flatMap(List::stream).toList();
    }

    private AttendanceDay saved(Long employeeId, int day) {
        return dayRepo.findByEmployeeIdAndWorkDate(employeeId, day(day)).orElse(null);
    }

    private AttendanceMonthly total(Long employeeId) {
        return attendanceRepo.findByMonth(MONTH).stream().filter(t -> t.getEmployeeId().equals(employeeId)).findFirst().orElse(null);
    }

    private AttendanceDayEditDTO.AttendanceDayEditDTOBuilder edit(Long employeeId, int day, AttendanceStatus status) {
        return AttendanceDayEditDTO.builder().employeeId(employeeId).date(day(day)).status(status).note("Trưởng phòng xác nhận");
    }

    // Ghép người

    @Test
    void matchesTheAttendanceCodeBeforeTheEmployeeId() {
        // Cho An mã chấm công trùng với mã nhân viên của Bình (Bình không có mã riêng)
        employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().attendanceCode(" 000" + binh + " ").build());
        PunchSummary summary = punchImport.preview(all(punches(binh.toString(), 2, "08:00", "17:00"),
                punches(an.toString(), 2, "08:00", "17:00"), punches("999", 2, "08:00")), MONTH);
        // Mã đó thuộc về An. Mã nhân viên của An không dùng được nữa, vì An đã có mã riêng
        assertEquals(1, summary.people());
        assertEquals(List.of(binh), summary.notInFile());
        assertEquals(List.of(new UnknownCode(an.toString(), 2), new UnknownCode("999", 1)).stream()
                .sorted(java.util.Comparator.comparing(UnknownCode::code)).toList(), summary.unknownCodes());

        employeeService.updateEmployee(an, EmployeeUpdateDTO.builder().attendanceCode("").build());
        assertNull(employeeRepo.findById(an).orElseThrow().getAttendanceCode());
        assertEquals(2, punchImport.preview(all(punches(binh.toString(), 2, "08:00", "17:00"),
                punches(an.toString(), 2, "08:00", "17:00")), MONTH).people());
    }

    @Test
    void attendanceCodesAreUnique() {
        BadRequestException error = assertThrows(BadRequestException.class, () -> employeeService.updateEmployee(binh,
                EmployeeUpdateDTO.builder().attendanceCode("005").build()));
        assertTrue(error.getMessage().contains("An"));
        assertThrows(BadRequestException.class, () -> employeeService.updateEmployee(an,
                EmployeeUpdateDTO.builder().attendanceCode("05").build()), "Không có gì thay đổi");
    }

    // Quy tắc từng ngày

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {
            // ngày, các lần chấm, giờ vào, giờ ra, muộn, sớm, cần kiểm tra
            "2, 07:58 12:00 17:02, 07:58, 17:02, 0, 0, -",
            "2, 08:05 16:55, 08:05, 16:55, 0, 0, -",
            "2, 08:06 16:54, 08:06, 16:54, 6, 6, -",
            "2, 07:58 07:59:30, 07:58, -, 0, 0, MISSING_PUNCH",
            "2, 08:20, 08:20, -, 20, 0, MISSING_PUNCH",
            "2, 17:02, -, 17:02, 0, 0, MISSING_PUNCH",
            "2, 08:00 17:29, 08:00, 17:29, 0, 0, -",
            "2, 09:00 17:30, 09:00, 17:30, 60, 0, OVERTIME",
            "8, 09:00 18:00, 09:00, 18:00, 0, 0, REST_DAY",
            "8, 09:00, 09:00, -, 0, 0, MISSING_PUNCH"})
    void turnsPunchesIntoADay(int date, String times, LocalTime in, LocalTime out, int late, int early, DayIssue issue) {
        PunchSummary summary = punchImport.importPunches(punches("5", date, times.split(" ")), MONTH);

        AttendanceDay day = saved(an, date);
        assertEquals(AttendanceStatus.WORK, day.getStatus());
        assertEquals(in, day.getCheckIn());
        assertEquals(out, day.getCheckOut());
        assertEquals(List.of(late, early), List.of(day.getLateMinutes(), day.getEarlyMinutes()));
        assertEquals(issue, day.getIssue());
        assertEquals(DaySource.MACHINE, day.getSource());
        assertEquals(0.0, day.getOvertimeHours());
        assertEquals(issue == null ? Map.of() : Map.of(issue, 1L), summary.issues());
        assertEquals(1, total(an).getWorkDays());
    }

    @Test
    void missingWorkdaysAreAbsentOnlyWhenTheCompanyWasOpen() {
        // Thứ hai 2/11 cả hai đi làm; thứ ba 3/11 chỉ có Bình; thứ tư 4/11 không ai; chủ nhật 8/11 chỉ có Bình
        PunchSummary summary = punchImport.importPunches(all(punches("5", 2, "08:00", "17:00"),
                punches(binh.toString(), 2, "08:00", "17:00"), punches(binh.toString(), 3, "08:00", "17:00"),
                punches(binh.toString(), 8, "08:00", "17:00")), MONTH);

        assertEquals(day(2), summary.from());
        assertEquals(day(8), summary.to());
        assertEquals(List.of(day(4), day(5), day(6), day(7)), summary.closedDates());
        assertEquals(List.of(), punchImport.preview(all(punches("5", 7, "08:00"), punches("5", 9, "08:00")), MONTH).closedDates(),
                "Chủ nhật vốn không làm việc nên không liệt kê");
        assertEquals(DayIssue.NO_PUNCH, saved(an, 3).getIssue());
        assertEquals(AttendanceStatus.ABSENT, saved(an, 3).getStatus());
        assertNull(saved(an, 4));
        assertNull(saved(an, 8), "Chủ nhật không đi làm thì không phải là vắng");
        assertEquals(List.of(1, 1), List.of(total(an).getWorkDays(), total(an).getAbsentDays()));
        assertEquals(5, summary.days());
    }

    @Test
    void onlyDatesOfEmploymentCount() {
        Long chi = employeeRepo.save(Employee.builder().name("Chi").position("Nhân viên").attendanceCode("7")
                .hireDate(day(4)).build()).getId();
        employeeService.resign(binh, day(3));
        PunchSummary summary = punchImport.importPunches(all(punches("5", 2, "08:00", "17:00"), punches("5", 3, "08:00", "17:00"),
                punches("5", 4, "08:00", "17:00"), punches("7", 3, "08:00"), punches("7", 4, "08:00", "17:00"),
                punches(binh.toString(), 2, "08:00", "17:00"), punches(binh.toString(), 4, "08:00", "17:00")), MONTH);

        assertEquals(List.of(new DayRef(binh, day(4)), new DayRef(chi, day(3))), summary.outsideEmployment());
        assertNull(saved(chi, 2));
        assertNull(saved(chi, 3));
        assertNotNull(saved(chi, 4));
        assertEquals(DayIssue.NO_PUNCH, saved(binh, 3).getIssue());
        assertNull(saved(binh, 4));
    }

    @Test
    void peopleNotInTheFileAreListedButNotAbsent() {
        PunchSummary summary = punchImport.importPunches(punches("5", 2, "08:00", "17:00"), MONTH);
        assertEquals(List.of(binh), summary.notInFile());
        assertNull(total(binh));
    }

    // Nhập nhiều lần

    @Test
    void aWeeklyFileLeavesOtherDaysAlone() {
        attendance.processAttendance(List.of(new DailyRecord(an, day(2), "LEAVE", 0.0),
                new DailyRecord(an, day(10), "ABSENT", 0.0), new DailyRecord(an, day(20), "WORK", 3.0),
                new DailyRecord(binh, day(10), "WORK", 1.0)), MONTH);
        PunchSummary summary = punchImport.importPunches(all(punches("5", 9, "08:00", "17:00"),
                punches("5", 10, "08:00", "17:00")), MONTH);

        assertEquals(1, summary.replacedExcelDays());
        assertEquals(AttendanceStatus.LEAVE, saved(an, 2).getStatus());
        assertEquals(DaySource.MACHINE, saved(an, 10).getSource());
        assertEquals(DaySource.EXCEL, saved(binh, 10).getSource());
        assertEquals(List.of(3, 1, 0), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));
        assertEquals(3.0, total(an).getOvertimeHours());
        assertEquals(1, total(binh).getWorkDays());
    }

    @Test
    void importingAgainKeepsManualAndConfirmedDays() {
        List<Punch> file = all(punches("5", 2, "08:00"), punches("5", 3, "08:00", "18:00"), punches("5", 4, "08:00", "19:00"),
                punches(binh.toString(), 5, "08:00", "17:00"));
        punchImport.importPunches(file, MONTH);
        attendance.saveDay(edit(an, 5, AttendanceStatus.LEAVE).build(), "hr");
        attendance.saveDay(edit(an, 4, AttendanceStatus.WORK).checkIn(LocalTime.of(8, 0)).checkOut(LocalTime.of(19, 0))
                .overtimeHours(2.0).build(), "hr");
        attendance.confirmDay(an, day(3), "hr");

        PunchSummary summary = punchImport.importPunches(file, MONTH);
        assertEquals(List.of(new DayRef(an, day(4)), new DayRef(an, day(5))), summary.keptManualDays());
        assertEquals(AttendanceStatus.LEAVE, saved(an, 5).getStatus());
        assertEquals(2.0, saved(an, 4).getOvertimeHours());
        assertNull(saved(an, 3).getIssue(), "Đã xác nhận với cùng giờ chấm thì không hỏi lại");
        assertEquals(DayIssue.MISSING_PUNCH, saved(an, 2).getIssue());
        assertEquals(List.of(3, 1, 0), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));

        // Giờ chấm khác đi thì phải xem lại
        punchImport.importPunches(punches("5", 3, "08:00", "20:00"), MONTH);
        assertEquals(DayIssue.OVERTIME, saved(an, 3).getIssue());

        // File Excel đã tổng hợp vẫn thay cả tháng
        assertEquals(2, attendance.getReview(MONTH).manualDays());
        attendance.processAttendance(List.of(new DailyRecord(an, day(2), "WORK", 0.0)), MONTH);
        assertEquals(1, dayRepo.count());
        assertEquals(0, attendance.getReview(MONTH).manualDays());
    }

    @Test
    void previewSavesNothingAndMatchesTheImport() {
        List<Punch> file = all(punches("5", 2, "08:00"), punches("5", 3, "08:00", "17:00"), punches("99", 3, "08:00"));
        PunchSummary preview = punchImport.preview(file, MONTH);
        assertEquals(0, dayRepo.count());
        assertEquals(0, attendanceRepo.count());
        assertEquals(0, payrollMonthRepo.count());

        PunchSummary result = punchImport.importPunches(file, MONTH);
        assertEquals(preview.issues(), result.issues());
        assertEquals(preview.unknownCodes(), result.unknownCodes());
        assertEquals(preview.days(), result.days());
        assertEquals(List.of(day(2)), preview.review().stream().map(AttendanceDay::getWorkDate).toList());
    }

    @Test
    void errorsKeepOldData() {
        punchImport.importPunches(punches("5", 2, "08:00", "17:00"), MONTH);
        List<Punch> wrongMonth = List.of(new Punch("5", LocalDateTime.of(2026, 10, 31, 8, 0)),
                new Punch("5", LocalDateTime.of(2026, 12, 1, 8, 0)));
        BadRequestException error = assertThrows(BadRequestException.class, () -> punchImport.importPunches(wrongMonth, MONTH));
        assertTrue(error.getMessage().contains("không có lần chấm nào trong tháng 2026-11")
                && error.getMessage().contains("2026-10-31") && error.getMessage().contains("2026-12-01"), error.getMessage());
        assertEquals(LocalTime.of(8, 0), saved(an, 2).getCheckIn());
        assertThrows(BadRequestException.class, () -> punchImport.preview(wrongMonth, "2026/11"));
    }

    @Test
    void punchesOfOtherMonthsAreSkipped() {
        List<Punch> history = new ArrayList<>(all(punches("5", 3, "08:00", "17:00"), punches("5", 4, "08:00", "17:00")));
        history.add(0, new Punch("999", LocalDateTime.of(2025, 3, 3, 8, 0)));
        history.add(new Punch("5", LocalDateTime.of(2026, 10, 31, 23, 59)));
        history.add(new Punch("5", LocalDateTime.of(2026, 12, 1, 0, 0)));
        PunchSummary summary = punchImport.importPunches(history, MONTH);

        assertEquals(3, summary.skippedPunches());
        assertEquals(List.of(day(3), day(4)), List.of(summary.from(), summary.to()));
        assertEquals(List.of(), summary.unknownCodes(), "Mã lạ ở tháng khác không cần báo");
        assertEquals(2, dayRepo.count());
    }

    // Ngày lễ

    /** Thứ hai 2/11 đi làm; thứ ba 3/11 nghỉ lễ, không ai chấm; thứ tư 4/11 cả hai đi làm. */
    private List<Punch> aroundTheHoliday() {
        return all(punches("5", 2, "08:00", "17:00"), punches("5", 4, "08:00", "17:00"),
                punches(binh.toString(), 2, "08:00", "17:00"), punches(binh.toString(), 4, "08:00", "17:00"));
    }

    @Test
    void holidaysArePaidLeaveAndWorkingOnThemIsReviewed() {
        holidayService.create(new HolidayDTO(day(3), "Lễ hội"));
        holidayService.create(new HolidayDTO(day(8), "Lễ chủ nhật"));
        holidayService.create(new HolidayDTO(day(30), "Lễ cuối tháng"));
        PunchSummary summary = punchImport.importPunches(all(aroundTheHoliday(), punches(binh.toString(), 3, "09:30", "20:00"),
                punches("5", 9, "08:00", "17:00")), MONTH);

        AttendanceDay off = saved(an, 3);
        assertEquals(List.of(AttendanceStatus.LEAVE, DaySource.MACHINE, "Nghỉ lễ: Lễ hội"), List.of(off.getStatus(), off.getSource(), off.getNote()));
        assertNull(off.getIssue());
        AttendanceDay worked = saved(binh, 3);
        assertEquals(List.of(AttendanceStatus.WORK, DayIssue.REST_DAY, 0, 0),
                List.of(worked.getStatus(), worked.getIssue(), worked.getLateMinutes(), worked.getEarlyMinutes()));
        assertNull(saved(an, 8), "Lễ trùng chủ nhật không thêm ngày công");
        assertEquals(Map.of(day(3), "Lễ hội", day(8), "Lễ chủ nhật"), summary.holidays());
        assertEquals(Map.of(day(30), "Lễ cuối tháng"), summary.uncoveredHolidays());
        assertEquals(List.of(day(5), day(6), day(7)), summary.closedDates());
        assertEquals(List.of(3, 1, 0), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));

        assertEquals("Lễ hội", attendance.getDays(an, MONTH).get(1).getHoliday());
        // Sửa tay ngày lễ cũng không tính đi muộn
        assertEquals(0, attendance.saveDay(edit(an, 3, AttendanceStatus.WORK).checkIn(LocalTime.of(10, 0)).build(), "hr").getLateMinutes());
        for (Long id : List.of(an, binh)) attendance.saveDay(edit(id, 30, AttendanceStatus.LEAVE).build(), "hr");
        assertEquals(Map.of(), punchImport.preview(aroundTheHoliday(), MONTH).uncoveredHolidays(), "Đã có ngày công thì không nhắc nữa");
    }

    @Test
    void holidaysNextToTheFileArePaidWithoutTouchingOtherDays() {
        // 2/11 là lễ liền trước file. Sau file: 7/11 lễ, 8/11 chủ nhật, 9/11 lễ, 10/11 ngày thường, 11/11 lễ
        List<Long> added = java.util.stream.Stream.of(2, 7, 9, 11).map(d -> holidayService.create(new HolidayDTO(day(d), "Lễ")).getId()).toList();
        punchImport.importPunches(punches(binh.toString(), 9, "08:00", "17:00"), MONTH);
        List<Punch> file = all(punches("5", 3, "08:00", "17:00"), punches("5", 6, "08:00", "17:00"),
                punches(binh.toString(), 3, "08:00", "17:00"), punches(binh.toString(), 6, "08:00", "17:00"));
        for (int i = 0; i < 2; i++) {
            PunchSummary summary = punchImport.importPunches(file, MONTH);
            assertEquals(List.of(day(2), day(7), day(9)), List.copyOf(summary.holidays().keySet()));
            assertEquals(Map.of(day(11), "Lễ"), summary.uncoveredHolidays());
            assertEquals(List.of(2, 3), List.of(total(an).getWorkDays(), total(an).getLeaveDays()));
            assertEquals(DayIssue.REST_DAY, saved(binh, 9).getIssue(), "Ngày đã có từ file khác thì giữ nguyên");
            assertNull(saved(an, 11));
        }

        added.forEach(holidayService::delete);
        punchImport.importPunches(file, MONTH);
        assertEquals(List.of(2, 0), List.of(total(an).getWorkDays(), total(an).getLeaveDays()));
        assertEquals(AttendanceStatus.WORK, saved(binh, 9).getStatus());
    }

    @Test
    void importingAgainFollowsHolidayChanges() {
        List<Punch> file = all(aroundTheHoliday(), punches("999", 5, "08:00"), punches("5", 6, "08:00", "18:00"));
        punchImport.importPunches(file, MONTH);
        assertNull(saved(an, 3), "Không ai chấm công thì chưa ghi gì");
        assertEquals(DayIssue.NO_PUNCH, saved(an, 5).getIssue());
        attendance.confirmDay(an, day(5), "hr");
        attendance.confirmDay(an, day(6), "hr");

        List<Long> added = java.util.stream.Stream.of(3, 5, 6).map(d -> holidayService.create(new HolidayDTO(day(d), "Lễ")).getId()).toList();
        punchImport.importPunches(file, MONTH);
        assertEquals(List.of(AttendanceStatus.LEAVE, AttendanceStatus.LEAVE), List.of(saved(an, 3).getStatus(), saved(an, 5).getStatus()));
        assertEquals(DayIssue.REST_DAY, saved(an, 6).getIssue(), "Xác nhận không tăng ca của ngày thường không dùng cho ngày lễ");
        attendance.saveDay(edit(binh, 3, AttendanceStatus.ABSENT).build(), "hr");

        added.forEach(holidayService::delete);
        punchImport.importPunches(file, MONTH);
        assertNull(saved(an, 3), "Ngày lễ bị gỡ thì ngày nghỉ lễ cũng mất");
        assertEquals(DayIssue.NO_PUNCH, saved(an, 5).getIssue());
        assertEquals(DayIssue.OVERTIME, saved(an, 6).getIssue());
        assertEquals(DaySource.MANUAL, saved(binh, 3).getSource());
        assertEquals(List.of(3, 0, 1), List.of(total(an).getWorkDays(), total(an).getLeaveDays(), total(an).getAbsentDays()));
    }

    @Test
    void namesPeopleWithMachineDaysWhoAreNotInTheFile() {
        punchImport.importPunches(aroundTheHoliday(), MONTH);
        PunchSummary summary = punchImport.importPunches(all(punches("5", 2, "08:00", "17:00"), punches("5", 4, "08:00", "17:00")), MONTH);
        assertEquals(List.of(binh), summary.machinePeopleNotInFile());
        assertEquals(2, total(binh).getWorkDays(), "Không tự xóa dữ liệu của ai");
        assertEquals(List.of(), punchImport.preview(punches("5", 9, "08:00"), MONTH).machinePeopleNotInFile());
    }

    @Test
    void savingTheSameCodeAtOnceGivesAClearError() throws Exception {
        for (int round = 1; round <= 5; round++) {
            String code = "7" + round;
            List<String> errors = java.util.Collections.synchronizedList(new ArrayList<>());
            java.util.concurrent.CyclicBarrier start = new java.util.concurrent.CyclicBarrier(2);
            List<Thread> threads = java.util.stream.Stream.of(an, binh).map(id -> new Thread(() -> {
                try {
                    start.await();
                    employeeService.updateEmployee(id, EmployeeUpdateDTO.builder().attendanceCode(code).build());
                } catch (Exception e) {
                    errors.add(e.getMessage());
                }
            })).toList();
            threads.forEach(Thread::start);
            for (Thread thread : threads) thread.join();
            assertEquals(1, errors.size());
            assertTrue(errors.get(0).startsWith("Mã chấm công " + code), errors.get(0));
        }
    }

    @Test
    void importsAtTheSameTimeDoNotMixUp() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        for (int i = 0; i < 4; i++) {
            int start = 2 + i;
            pool.submit(() -> punchImport.importPunches(all(punches("5", start, "08:00", "17:00"),
                    punches("5", start + 1, "08:00", "17:00")), MONTH));
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
        assertEquals(5, dayRepo.count());
        assertEquals(1, attendanceRepo.count());
        assertEquals(5, total(an).getWorkDays());
    }

    // Sửa từng ngày

    @Test
    void editingConfirmingAndDeletingUpdateTheTotals() {
        punchImport.importPunches(all(punches("5", 2, "08:00"), punches("5", 3, "08:00", "17:00"),
                punches(binh.toString(), 4, "08:00", "17:00")), MONTH);
        assertEquals(1, total(an).getAbsentDays());

        AttendanceDay edited = attendance.saveDay(edit(an, 4, AttendanceStatus.WORK).checkIn(LocalTime.of(8, 30))
                .checkOut(LocalTime.of(19, 0)).overtimeHours(1.5).build(), "hr");
        assertEquals(List.of(DaySource.MANUAL, "hr", 30), List.of(edited.getSource(), edited.getEditedBy(), edited.getLateMinutes()));
        assertNull(edited.getIssue());
        assertEquals(List.of(3, 0), List.of(total(an).getWorkDays(), total(an).getAbsentDays()));
        assertEquals(1.5, total(an).getOvertimeHours());

        AttendanceDay confirmed = attendance.confirmDay(an, day(2), "hr");
        assertNull(confirmed.getIssue());
        assertEquals(List.of(AttendanceStatus.WORK, DaySource.MACHINE), List.of(confirmed.getStatus(), confirmed.getSource()));
        assertTrue(attendance.getReview(MONTH).issues().stream().noneMatch(d -> d.getEmployeeId().equals(an)));

        for (int date : new int[]{2, 3, 4}) attendance.deleteDay(an, day(date));
        assertNull(total(an), "Không còn ngày nào thì không có số tổng");
        assertNotNull(total(binh));
        assertThrows(NotFoundException.class, () -> attendance.deleteDay(an, day(2)));
        assertThrows(NotFoundException.class, () -> attendance.confirmDay(an, day(2), "hr"));

        // Thêm được ngày cho người không dùng máy
        attendance.saveDay(edit(an, 10, AttendanceStatus.WORK).build(), "hr");
        assertEquals(1, total(an).getWorkDays());
    }

    @Test
    void editsAreValidated() {
        attendance.saveDay(edit(an, 2, AttendanceStatus.LEAVE).build(), "hr");
        employeeService.resign(binh, day(3));
        LocalTime eight = LocalTime.of(8, 0);
        for (AttendanceDayEditDTO bad : List.of(
                edit(an, 2, AttendanceStatus.WORK).overtimeHours(25.0).build(),
                edit(an, 2, AttendanceStatus.WORK).overtimeHours(-1.0).build(),
                edit(an, 2, AttendanceStatus.WORK).checkIn(eight).checkOut(eight).build(),
                edit(an, 2, AttendanceStatus.ABSENT).checkIn(eight).build(),
                edit(binh, 4, AttendanceStatus.WORK).build(),
                edit(an, 2, AttendanceStatus.WORK).date(LocalDate.of(2023, 12, 31)).build())) {
            assertThrows(BadRequestException.class, () -> attendance.saveDay(bad, "hr"));
        }
        assertEquals(AttendanceStatus.LEAVE, saved(an, 2).getStatus());
        assertEquals(1, total(an).getLeaveDays());
    }

    @Test
    void monthsWithOnlyTotalsCannotBeEdited() {
        attendanceRepo.save(AttendanceMonthly.builder().employeeId(an).month(MONTH).workDays(26).leaveDays(0)
                .absentDays(0).overtimeHours(0.0).build());
        assertTrue(attendance.getReview(MONTH).totalsOnly());
        List<Punch> file = punches("5", 2, "08:00", "17:00");
        for (Runnable change : List.<Runnable>of(() -> attendance.saveDay(edit(an, 2, AttendanceStatus.WORK).build(), "hr"),
                () -> attendance.deleteDay(an, day(2)), () -> attendance.confirmDay(an, day(2), "hr"),
                () -> punchImport.preview(file, MONTH), () -> punchImport.importPunches(file, MONTH))) {
            assertTrue(assertThrows(BadRequestException.class, change::run).getMessage().contains("chỉ có số tổng"));
        }
        assertEquals(26, total(an).getWorkDays());
    }

    @Test
    @WithMockUser(username = "hr", roles = "HR")
    void theSummarisedExcelKeepsRowsBelowABlankOneAndNamesBadRows() throws Exception {
        Object[] header = {"Mã", "Ngày", "Trạng thái", "Tăng ca"};
        byte[] file = PunchReaderTests.excel(new org.apache.poi.xssf.usermodel.XSSFWorkbook(), header,
                new Object[]{an, day(2), "WORK", 1.5}, new Object[]{}, new Object[]{" "}, new Object[]{an, day(3).toString(), "LEAVE"});
        // Dòng trống không có trong file, khác với dòng có ô trống
        org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(file));
        workbook.getSheetAt(0).removeRow(workbook.getSheetAt(0).getRow(2));
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        workbook.write(out);
        mockMvc.perform(uploadExcel(out.toByteArray())).andExpect(status().isOk());
        assertEquals(List.of(1, 1), List.of(total(an).getWorkDays(), total(an).getLeaveDays()));

        mockMvc.perform(uploadExcel(PunchReaderTests.excel(new org.apache.poi.xssf.usermodel.XSSFWorkbook(), header,
                        new Object[]{an, "02/11/2026", "WORK"}))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.startsWith("Dòng 2 không đọc được")));
        mockMvc.perform(uploadExcel("PK hỏng".getBytes())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.startsWith("Không mở được file Excel")));
        mockMvc.perform(uploadExcel(new byte[5 * 1024 * 1024 + 1])).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("File Excel quá lớn, tối đa 5 MB"));
        assertEquals(2, dayRepo.count());
    }

    @Test
    @WithMockUser(roles = "HR")
    void overtimeMayBeAFormula() throws Exception {
        mockMvc.perform(uploadExcel(overtimeCell(cell -> {
            cell.setCellFormula("5-2");
            cell.getSheet().getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
        }))).andExpect(status().isOk());
        assertEquals(3.0, saved(an, 2).getOvertimeHours());

        // Không đọc được thì báo lỗi, không lặng lẽ tính là 0 giờ
        for (java.util.function.Consumer<org.apache.poi.ss.usermodel.Cell> bad : List.<java.util.function.Consumer<org.apache.poi.ss.usermodel.Cell>>of(
                cell -> cell.setCellFormula("5-2"),
                cell -> {
                    cell.setCellFormula("1/0");
                    cell.getSheet().getWorkbook().getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(cell);
                },
                cell -> cell.setCellValue(true))) {
            mockMvc.perform(uploadExcel(overtimeCell(bad))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.startsWith("Dòng 2 không đọc được")));
        }
        assertEquals(3.0, saved(an, 2).getOvertimeHours());
    }

    /** File một dòng: An đi làm ngày 2, ô giờ tăng ca do test điền. */
    private byte[] overtimeCell(java.util.function.Consumer<org.apache.poi.ss.usermodel.Cell> fill) throws Exception {
        try (var book = new org.apache.poi.xssf.usermodel.XSSFWorkbook(); var out = new java.io.ByteArrayOutputStream()) {
            var sheet = book.createSheet();
            sheet.createRow(0).createCell(0).setCellValue("Mã nhân viên");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue(an);
            row.createCell(1).setCellValue("2026-11-02");
            row.createCell(2).setCellValue("WORK");
            fill.accept(row.createCell(3));
            book.write(out);
            return out.toByteArray();
        }
    }

    private MockHttpServletRequestBuilder uploadExcel(byte[] content) {
        return multipart("/attendance/upload").file(new MockMultipartFile("file", "a.xlsx", null, content))
                .param("month", MONTH).with(csrf());
    }

    // Chốt lương

    @Test
    void openIssuesBlockClosingAndAClosedMonthBlocksEverything() {
        List<Punch> file = all(punches("5", 2, "08:00"), punches("5", 3, "08:00", "17:00"));
        punchImport.importPunches(file, MONTH);
        salaryService.calculateSalaryMonthly(MONTH);
        BigDecimal total = salaryRepo.findByMonth(MONTH).get(0).getFinalSalary();
        assertTrue(assertThrows(BadRequestException.class, () -> salaryService.close(MONTH, total, "hr"))
                .getMessage().contains("1 ngày công cần kiểm tra"));

        attendance.confirmDay(an, day(2), "hr");
        assertTrue(salaryService.close(MONTH, total, "hr").isClosed());

        String message = assertThrows(BadRequestException.class, () -> punchImport.importPunches(file, MONTH)).getMessage();
        assertEquals(message, assertThrows(BadRequestException.class, () -> punchImport.preview(file, MONTH)).getMessage());
        for (Runnable change : List.<Runnable>of(() -> attendance.saveDay(edit(an, 2, AttendanceStatus.WORK).build(), "hr"),
                () -> attendance.deleteDay(an, day(2)), () -> attendance.confirmDay(an, day(2), "hr"))) {
            assertEquals(message, assertThrows(BadRequestException.class, change::run).getMessage());
        }
        payrollMonths.reopen(MONTH);
        attendance.deleteDay(an, day(2));
    }

    // Qua API

    private MockHttpServletRequestBuilder upload(String url, String text) {
        return multipart(url).file(new MockMultipartFile("file", "1_attlog.dat", "text/plain", text.getBytes()))
                .param("month", MONTH).with(csrf());
    }

    @Test
    @WithMockUser(username = "hr", roles = "HR")
    void hrImportsAndFixesDaysThroughTheApi() throws Exception {
        String file = "00005\t2026-11-02 07:58:11\t1\t0\n5\t2026-11-03 08:10:00\t1\t0\n5\t2026-11-03 17:01:00\t1\t1\n77\t2026-11-03 08:00:00\n";
        mockMvc.perform(upload("/attendance/punches/preview", file)).andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-11-02")).andExpect(jsonPath("$.people").value(1))
                .andExpect(jsonPath("$.issues.MISSING_PUNCH").value(1)).andExpect(jsonPath("$.unknownCodes[0].code").value("77"));
        mockMvc.perform(upload("/attendance/punches", file)).andExpect(status().isOk()).andExpect(jsonPath("$.days").value(2));
        mockMvc.perform(upload("/attendance/punches", "5 2026")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(org.hamcrest.Matchers.containsString("Dòng 1")));

        mockMvc.perform(get("/attendance/review?month=" + MONTH)).andExpect(jsonPath("$.issues.length()").value(1))
                .andExpect(jsonPath("$.issues[0].checkIn").value("07:58:00"));
        String body = """
                {"employeeId":%d,"date":"2026-11-02","status":"WORK","checkIn":"07:58","checkOut":"17:00","overtimeHours":0,"note":"%s"}""";
        mockMvc.perform(put("/attendance/days").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body.formatted(an, " ")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/attendance/days").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body.formatted(an, "Quên chấm ra")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.editedBy").value("hr")).andExpect(jsonPath("$.source").value("MANUAL"));
        mockMvc.perform(post("/attendance/days/confirm?date=2026-11-03&employeeId=" + an).with(csrf())).andExpect(status().isOk());
        mockMvc.perform(delete("/attendance/days?date=2026-11-03&employeeId=" + an).with(csrf())).andExpect(status().isNoContent());
        assertEquals(1, total(an).getWorkDays());
    }

    @Test
    @WithMockUser(username = "hr", roles = "HR")
    void theScheduleIsEditable() throws Exception {
        String body = "{\"startTime\":\"%s\",\"endTime\":\"17:30\",\"lateTolerance\":%d,\"workingDays\":\"%s\"}";
        for (String bad : List.of(body.formatted("18:00", 0, "12345"), body.formatted("08:30", -1, "12345"),
                body.formatted("08:30", 0, ""), body.formatted("08:30", 0, "1238"), body.formatted("08:30", 0, "21"))) {
            mockMvc.perform(put("/attendance/schedule").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(bad))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(put("/attendance/schedule").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("08:30", 0, "12345"))).andExpect(status().isOk());
        mockMvc.perform(get("/attendance/schedule")).andExpect(jsonPath("$.startTime").value("08:30:00"))
                .andExpect(jsonPath("$.workingDays").value("12345")).andExpect(jsonPath("$.id").doesNotExist());

        mockMvc.perform(put("/attendance/schedule").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("25:00", 0, "12345"))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Dữ liệu gửi lên không đúng định dạng"));
        punchImport.importPunches(all(punches("5", 2, "08:31", "17:30"), punches("5", 7, "08:31", "17:30")), MONTH);
        assertEquals(1, saved(an, 2).getLateMinutes());
        assertEquals(DayIssue.REST_DAY, saved(an, 7).getIssue());
    }

    @Test
    @WithMockUser(username = "an", roles = "EMPLOYEE")
    void employeesCannotUseTheAttendanceApi() throws Exception {
        String day = "?date=2026-11-02&employeeId=" + an;
        for (MockHttpServletRequestBuilder request : List.of(
                upload("/attendance/punches/preview", "x"), upload("/attendance/punches", "x"), upload("/attendance/upload", "x"),
                get("/attendance/review?month=" + MONTH), get("/attendance/days?month=" + MONTH + "&employeeId=" + an),
                get("/attendance?month=" + MONTH), get("/attendance/schedule"),
                put("/attendance/schedule").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"),
                put("/attendance/days").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete("/attendance/days" + day).with(csrf()), post("/attendance/days/confirm" + day).with(csrf()))) {
            mockMvc.perform(request).andExpect(status().isForbidden());
        }
    }
}
