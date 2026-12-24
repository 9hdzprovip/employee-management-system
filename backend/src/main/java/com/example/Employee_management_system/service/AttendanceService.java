package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.AttendanceDayEditDTO;
import com.example.Employee_management_system.dto.AttendanceReviewDTO;
import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.AttendanceStatus;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.DayIssue;
import com.example.Employee_management_system.entity.DaySource;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.WorkSchedule;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.WorkScheduleRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final AttendanceDayRepository dayRepo;
    private final EmployeeRepository employeeRepo;
    private final WorkScheduleRepository scheduleRepo;
    private final PayrollMonthService payrollMonths;
    private final HolidayService holidays;
    private final LeaveAttendance leave;
    private final OvertimeAttendance overtime;
    private final AuditService audit;

    public List<AttendanceMonthly> getAttendanceByMonth(String month) {
        return attendanceRepo.findByMonth(month);
    }

    public List<AttendanceMonthly> getAttendanceByEmployee(Long employeeId) {
        return attendanceRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }

    /** Từng ngày của một người. Rỗng nếu tháng đó được nhập từ khi hệ thống chỉ lưu số tổng. */
    public List<AttendanceDay> getDays(Long employeeId, String month) {
        YearMonth range = parseMonth(month);
        return withContext(range, dayRepo.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(
                employeeId, range.atDay(1), range.atEndOfMonth()));
    }

    /** Thêm tên ngày lễ, đơn nghỉ phép và đơn tăng ca đã duyệt */
    private List<AttendanceDay> withContext(YearMonth month, List<AttendanceDay> days) {
        Map<LocalDate, String> names = holidays.namesIn(month);
        Map<Long, Set<LocalDate>> approved = leave.approvedIn(month);
        Map<Long, Map<LocalDate, Double>> approvedOvertime = overtime.approvedIn(month);
        days.forEach(day -> {
            day.setHoliday(names.get(day.getWorkDate()));
            day.setApprovedLeave(LeaveAttendance.covers(approved, day));
            day.setApprovedOvertime(OvertimeAttendance.hoursFor(approvedOvertime, day));
        });
        return days;
    }

    public AttendanceReviewDTO getReview(String month) {
        YearMonth range = parseMonth(month);
        LocalDate from = range.atDay(1);
        LocalDate to = range.atEndOfMonth();
        return new AttendanceReviewDTO(
                withContext(range, dayRepo.findByWorkDateBetweenAndIssueNotNullOrderByWorkDateAscEmployeeIdAsc(from, to)),
                dayRepo.countByWorkDateBetweenAndSource(from, to, DaySource.MANUAL), hasOnlyTotals(range));
    }

    public WorkSchedule getSchedule() {
        return scheduleRepo.findById(WorkSchedule.ID).orElseThrow();
    }

    /** Chỉ dùng cho lần nhập và sửa sau này, các ngày đã lưu giữ nguyên. */
    public WorkSchedule saveSchedule(WorkSchedule schedule) {
        if (!schedule.getStartTime().isBefore(schedule.getEndTime())) {
            throw new BadRequestException("Giờ kết thúc phải sau giờ bắt đầu. Hệ thống chưa hỗ trợ ca đêm.");
        }
        schedule.setId(WorkSchedule.ID);
        return scheduleRepo.save(schedule);
    }

    /** Ghi đè hoặc thêm một ngày. Ngày sửa tay không bị ghi đè khi nhập lại từ máy chấm công. */
    @Transactional
    public AttendanceDay saveDay(AttendanceDayEditDTO dto, String username) {
        YearMonth month = lockForEdit(dto.getDate());
        Employee employee = employeeRepo.findById(dto.getEmployeeId())
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        if (!employee.isEmployedOn(dto.getDate())) {
            throw new BadRequestException(employee.getName() + " không làm việc ở công ty vào ngày " + dto.getDate());
        }
        double overtime = dto.getOvertimeHours() == null ? 0 : dto.getOvertimeHours();
        requireValidOvertime(overtime, employee.getId(), dto.getDate());
        if (dto.getStatus() != AttendanceStatus.WORK && (dto.getCheckIn() != null || dto.getCheckOut() != null || overtime > 0)) {
            throw new BadRequestException("Ngày nghỉ không có giờ vào, giờ ra và giờ tăng ca");
        }
        if (dto.getCheckIn() != null && dto.getCheckOut() != null && !dto.getCheckIn().isBefore(dto.getCheckOut())) {
            throw new BadRequestException("Giờ ra phải sau giờ vào. Hệ thống chưa hỗ trợ ca đêm.");
        }

        WorkSchedule schedule = getSchedule();
        AttendanceDay day = dayRepo.findByEmployeeIdAndWorkDate(employee.getId(), dto.getDate())
                .orElseGet(() -> AttendanceDay.builder().employeeId(employee.getId()).workDate(dto.getDate()).build());
        String before = day.getId() == null ? "chưa có" : describe(day);
        day.setStatus(dto.getStatus());
        day.setCheckIn(dto.getCheckIn() == null ? null : dto.getCheckIn().truncatedTo(ChronoUnit.MINUTES));
        day.setCheckOut(dto.getCheckOut() == null ? null : dto.getCheckOut().truncatedTo(ChronoUnit.MINUTES));
        boolean holiday = holidays.datesIn(month).contains(day.getWorkDate());
        day.setLateMinutes(holiday ? 0 : schedule.lateMinutes(day.getWorkDate(), day.getCheckIn()));
        day.setEarlyMinutes(holiday ? 0 : schedule.earlyMinutes(day.getWorkDate(), day.getCheckOut()));
        day.setOvertimeHours(round(overtime));
        day.setSource(DaySource.MANUAL);
        day.setIssue(null);
        day.setNote(dto.getNote().trim());
        day.setEditedBy(username);
        dayRepo.save(day);
        refreshTotals(month, Set.of(employee.getId()));
        audit.record(AuditAction.ATTENDANCE_DAY_CHANGED, employee.getId(), AuditService.nameOf(employee),
                "Ngày " + PayrollText.date(day.getWorkDate()) + ": " + AuditService.change(before, describe(day)));
        return day;
    }

    /** Giữ nguyên ngày công như máy đã tính, chỉ ghi lại là đã có người kiểm tra. */
    @Transactional
    public AttendanceDay confirmDay(Long employeeId, LocalDate date, String username) {
        lockForEdit(date);
        AttendanceDay day = findDay(employeeId, date);
        if (day.getIssue() != null) {
            day.setIssue(null);
            day.setEditedBy(username);
            audit.record(AuditAction.ATTENDANCE_DAY_CONFIRMED, employeeId, nameOf(employeeId),
                    "Ngày " + PayrollText.date(date) + ": giữ nguyên " + describe(day));
        }
        return day;
    }

    @Transactional
    public void deleteDay(Long employeeId, LocalDate date) {
        YearMonth month = lockForEdit(date);
        AttendanceDay day = findDay(employeeId, date);
        dayRepo.delete(day);
        refreshTotals(month, Set.of(employeeId));
        audit.record(AuditAction.ATTENDANCE_DAY_DELETED, employeeId, nameOf(employeeId),
                "Ngày " + PayrollText.date(date) + ": xóa " + describe(day));
    }

    private String nameOf(Long employeeId) {
        return AuditService.nameOf(employeeRepo.findById(employeeId).orElseThrow());
    }

    /** Phần làm đổi lương của một ngày công. Không gồm ghi chú, vì có thể là chuyện riêng của nhân viên. */
    private String describe(AttendanceDay day) {
        return switch (day.getStatus()) {
            case WORK -> "đi làm" + (day.getOvertimeHours() > 0 ? ", tăng ca " + PayrollText.number(BigDecimal.valueOf(day.getOvertimeHours())) + " giờ" : "");
            case LEAVE -> "nghỉ có phép";
            case ABSENT -> "nghỉ không phép";
        };
    }

    private AttendanceDay findDay(Long employeeId, LocalDate date) {
        return dayRepo.findByEmployeeIdAndWorkDate(employeeId, date)
                .orElseThrow(() -> new NotFoundException("Không có chấm công ngày " + date + " của nhân viên này"));
    }

    private YearMonth lockForEdit(LocalDate date) {
        YearMonth month = YearMonth.from(date);
        payrollMonths.lockOpenMonth(month.toString());
        requireDays(month);
        return month;
    }

    /** Số tổng luôn được tính lại từ các ngày, nên tháng chỉ có số tổng mà sửa từng ngày thì mất số tổng cũ. */
    public void requireDays(YearMonth month) {
        if (hasOnlyTotals(month)) {
            throw new BadRequestException("Chấm công tháng " + month + " chỉ có số tổng, chưa có từng ngày nên không sửa được. "
                    + "Hãy nhập lại cả tháng bằng file Excel đã tổng hợp.");
        }
    }

    private boolean hasOnlyTotals(YearMonth month) {
        return attendanceRepo.existsByMonth(month.toString())
                && !hasDays(month);
    }

    public boolean hasDays(YearMonth month) {
        return dayRepo.existsByWorkDateBetween(month.atDay(1), month.atEndOfMonth());
    }

    /** Tính lại số tổng của những người này từ các ngày đã lưu. Người không còn ngày nào thì không có số tổng. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void refreshTotals(YearMonth month, Collection<Long> employeeIds) {
        Map<Long, List<AttendanceDay>> days = dayRepo
                .findByEmployeeIdInAndWorkDateBetween(employeeIds, month.atDay(1), month.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(AttendanceDay::getEmployeeId));
        attendanceRepo.deleteTotals(month.toString(), employeeIds);
        days.forEach((employeeId, own) -> attendanceRepo.save(total(employeeId, month.toString(), own)));
    }

    public YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Tháng phải có dạng yyyy-MM!");
        }
    }

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất dữ liệu cũ của tháng
    @Transactional
    public void processAttendance(List<DailyRecord> records, String month) {

        // 1) Validate tháng
        YearMonth expectedMonth = parseMonth(month);
        // Nếu không, file trống sẽ xóa hết chấm công của tháng
        if (records.isEmpty()) {
            throw new BadRequestException("File không có dòng chấm công nào. Dữ liệu phải nằm ở sheet đầu tiên, từ dòng thứ hai.");
        }

        payrollMonths.lockOpenMonth(month);

        // 2) Validate tất cả record đều thuộc đúng tháng
        for (DailyRecord r : records) {
            YearMonth recordMonth = YearMonth.from(r.getDate());
            if (!recordMonth.equals(expectedMonth)) {
                throw new RuntimeException(
                        "Ngày " + r.getDate() + " không thuộc tháng " + month
                );
            }
        }

        // 3) Validate employee tồn tại và đang làm việc vào ngày đó
        Map<Long, Employee> employees = employeeRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        for (DailyRecord r : records) {
            Employee employee = employees.get(r.getEmployeeId());
            if (employee == null) {
                throw new BadRequestException("Mã nhân viên không tồn tại: " + r.getEmployeeId());
            }
            if (employee.getLastWorkDate() != null && r.getDate().isAfter(employee.getLastWorkDate())) {
                throw new BadRequestException(employee.getName() + " (mã " + employee.getId() + ") đã nghỉ việc từ sau ngày "
                        + employee.getLastWorkDate() + ", nhưng file có dòng ngày " + r.getDate());
            }
            if (!employee.isEmployedOn(r.getDate())) {
                throw new BadRequestException(employee.getName() + " (mã " + employee.getId() + ") vào làm từ ngày "
                        + employee.getHireDate() + ", nhưng file có dòng ngày " + r.getDate());
            }
        }

        // 4) Mỗi người chỉ có một dòng cho mỗi ngày, nếu không ngày công bị cộng hai lần
        Set<String> seen = new HashSet<>();
        for (DailyRecord r : records) {
            if (!seen.add(r.getEmployeeId() + "|" + r.getDate())) {
                throw new BadRequestException("Nhân viên " + r.getEmployeeId()
                        + " có nhiều dòng cho ngày " + r.getDate());
            }
            requireValidOvertime(r.getOvertimeHours(), r.getEmployeeId(), r.getDate());
        }

        // 5) Thay toàn bộ dữ liệu cũ của tháng này (nếu upload lại)
        List<AttendanceDay> days = withRequests(expectedMonth, records.stream().map(this::toDay).toList());
        boolean replacing = !attendanceRepo.findByMonth(month).isEmpty();
        dayRepo.deleteBetween(expectedMonth.atDay(1), expectedMonth.atEndOfMonth());
        attendanceRepo.deleteByMonth(month);
        dayRepo.saveAll(days);

        // 6) Số tổng của tháng luôn tính từ dữ liệu từng ngày
        Map<Long, List<AttendanceDay>> grouped =
                days.stream().collect(Collectors.groupingBy(AttendanceDay::getEmployeeId));
        grouped.forEach((employeeId, own) -> attendanceRepo.save(total(employeeId, month, own)));

        audit.record(AuditAction.ATTENDANCE_IMPORTED, month, "Chấm công " + AuditService.month(month),
                grouped.size() + " người, " + days.size() + " dòng" + (replacing ? ", thay dữ liệu cũ của tháng" : ""));
    }

    /**
     * Đơn nghỉ phép đã duyệt được ưu tiên hơn file, trừ khi file ghi có đi làm. Nghỉ có phép mà không có đơn,
     * hoặc giờ tăng ca nhiều hơn số được duyệt, thì phải kiểm tra.
     */
    private List<AttendanceDay> withRequests(YearMonth month, List<AttendanceDay> days) {
        Map<Long, Set<LocalDate>> approved = leave.approvedIn(month);
        Map<Long, Map<LocalDate, Double>> approvedOvertime = overtime.approvedIn(month);
        Set<LocalDate> holidayDates = holidays.datesIn(month);
        for (AttendanceDay day : days) {
            Double hours = OvertimeAttendance.hoursFor(approvedOvertime, day);
            if (day.getOvertimeHours() > (hours == null ? 0 : hours)) {
                day.setIssue(DayIssue.OVERTIME_NO_REQUEST);
            }
            if (LeaveAttendance.covers(approved, day)) {
                LeaveAttendance.apply(day);
            } else if (day.getStatus() == AttendanceStatus.LEAVE && !holidayDates.contains(day.getWorkDate())) {
                day.setIssue(DayIssue.LEAVE_NO_REQUEST);
            }
        }
        List<AttendanceDay> all = new ArrayList<>(days);
        all.addAll(LeaveAttendance.missing(approved, days));
        return all;
    }

    private void requireValidOvertime(double hours, Long employeeId, LocalDate date) {
        // Viết theo chiều khẳng định để loại được cả NaN
        if (!(hours >= 0 && hours <= 24)) {
            throw new BadRequestException("Giờ tăng ca phải từ 0 đến 24: nhân viên " + employeeId + ", ngày " + date);
        }
    }

    // Làm tròn như trong database, để số tổng khớp với tổng của các ngày
    private double round(double hours) {
        return Math.round(hours * 100) / 100.0;
    }

    private AttendanceDay toDay(DailyRecord r) {
        return AttendanceDay.builder()
                .employeeId(r.getEmployeeId())
                .workDate(r.getDate())
                .status(parseStatus(r.getStatus()))
                .overtimeHours(round(r.getOvertimeHours()))
                .build();
    }

    private AttendanceStatus parseStatus(String status) {
        try {
            return AttendanceStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Trạng thái không hợp lệ: " + status + " (chỉ nhận WORK, LEAVE, ABSENT)");
        }
    }

    private AttendanceMonthly total(Long employeeId, String month, List<AttendanceDay> days) {
        return AttendanceMonthly.builder()
                .employeeId(employeeId)
                .month(month)
                .workDays(count(days, AttendanceStatus.WORK))
                .leaveDays(count(days, AttendanceStatus.LEAVE))
                .absentDays(count(days, AttendanceStatus.ABSENT))
                .overtimeHours(days.stream().mapToDouble(AttendanceDay::getOvertimeHours).sum())
                .build();
    }

    private int count(List<AttendanceDay> days, AttendanceStatus status) {
        return (int) days.stream().filter(d -> d.getStatus() == status).count();
    }
}
