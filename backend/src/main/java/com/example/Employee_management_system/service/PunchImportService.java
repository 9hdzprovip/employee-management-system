package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.Punch;
import com.example.Employee_management_system.dto.PunchSummary;
import com.example.Employee_management_system.dto.PunchSummary.DayRef;
import com.example.Employee_management_system.dto.PunchSummary.UnknownCode;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Biến các lần chấm trên máy thành ngày công. Chỉ dùng cho ca ngày, không hỗ trợ ca qua đêm. */
@Service
@RequiredArgsConstructor
public class PunchImportService {

    /** Hai lần chấm cách nhau ít hơn số phút này là do bấm lại, chỉ tính một lần. */
    private static final int SAME_PUNCH_MINUTES = 2;
    /** Về muộn từ số phút này mà không có đơn tăng ca thì hỏi nhân sự. */
    private static final int OVERTIME_MINUTES = 30;

    private final AttendanceService attendance;
    private final PayrollMonthService payrollMonths;
    private final AttendanceDayRepository dayRepo;
    private final EmployeeRepository employeeRepo;
    private final HolidayService holidayService;
    private final AuditService audit;
    private final LeaveAttendance leave;
    private final OvertimeAttendance overtime;

    /** Tính như khi nhập nhưng không ghi gì. */
    @Transactional(readOnly = true)
    public PunchSummary preview(List<Punch> punches, String month) {
        YearMonth range = attendance.parseMonth(month);
        payrollMonths.requireOpen(month);
        return plan(punches, range).summary();
    }

    /** Chỉ thay các ngày có trong file và ngày lễ xen giữa hoặc liền kề, của những người có trong file. */
    @Transactional
    public PunchSummary importPunches(List<Punch> punches, String month) {
        YearMonth range = attendance.parseMonth(month);
        payrollMonths.lockOpenMonth(month);
        Plan plan = plan(punches, range);
        if (!plan.employeeIds().isEmpty()) {
            dayRepo.deleteImported(plan.employeeIds(), plan.dates());
            dayRepo.deleteAllByIdInBatch(plan.oldHolidays());
            dayRepo.saveAll(plan.days());
            // Cả người không có trong file và ngày không ai chấm công
            List<AttendanceDay> onLeave = LeaveAttendance.missing(leave.approvedIn(range),
                    dayRepo.findByWorkDateBetween(range.atDay(1), range.atEndOfMonth()));
            dayRepo.saveAll(onLeave);
            Set<Long> changed = new HashSet<>(plan.employeeIds());
            onLeave.forEach(d -> changed.add(d.getEmployeeId()));
            attendance.refreshTotals(range, changed);
            audit.record(AuditAction.ATTENDANCE_IMPORTED, month, "Chấm công " + AuditService.month(month),
                    "Từ máy chấm công: " + plan.employeeIds().size() + " người, " + plan.days().size() + " dòng");
        }
        return plan.summary();
    }

    /**
     * @param dates       các ngày được ghi lại, gồm ngày có ít nhất một người chấm công và ngày lễ rơi vào ngày làm việc
     * @param oldHolidays mã các ngày nghỉ lễ đã ghi mà nay không còn là ngày lễ hoặc ngày làm việc
     */
    private record Plan(PunchSummary summary, List<AttendanceDay> days, Set<Long> employeeIds, Set<LocalDate> dates,
                        List<Long> oldHolidays) {
    }

    private Plan plan(List<Punch> all, YearMonth month) {
        attendance.requireDays(month);
        // Máy thường xuất mọi lần chấm từ khi lắp đặt
        List<Punch> punches = all.stream().filter(p -> YearMonth.from(p.at()).equals(month)).toList();
        if (punches.isEmpty()) {
            LocalDate first = all.stream().map(p -> p.at().toLocalDate()).min(Comparator.naturalOrder()).orElseThrow();
            LocalDate last = all.stream().map(p -> p.at().toLocalDate()).max(Comparator.naturalOrder()).orElseThrow();
            throw new BadRequestException("File không có lần chấm nào trong tháng " + month + ", chỉ có từ ngày " + first
                    + " đến ngày " + last);
        }

        // 1) Ghép mã trong file với nhân viên: mã chấm công được ưu tiên hơn mã nhân viên
        List<Employee> employees = employeeRepo.findAllByOrderByIdAsc();
        Map<String, Employee> byCode = new HashMap<>();
        employees.stream().filter(e -> e.getAttendanceCode() == null).forEach(e -> byCode.put(e.getId().toString(), e));
        employees.stream().filter(e -> e.getAttendanceCode() != null).forEach(e -> byCode.put(e.getAttendanceCode(), e));

        NavigableSet<LocalDate> punched = new TreeSet<>();
        Map<String, Integer> unknown = new TreeMap<>();
        Map<Long, Map<LocalDate, List<LocalTime>>> times = new HashMap<>();
        for (Punch p : punches) {
            LocalDate date = p.at().toLocalDate();
            punched.add(date);
            Employee employee = byCode.get(p.code());
            if (employee == null) {
                unknown.merge(p.code(), 1, Integer::sum);
            } else {
                times.computeIfAbsent(employee.getId(), id -> new HashMap<>())
                        .computeIfAbsent(date, d -> new ArrayList<>()).add(p.at().toLocalTime());
            }
        }
        LocalDate from = punched.first();
        LocalDate to = punched.last();

        // 2) Tính từng ngày của từng người có trong file
        WorkSchedule schedule = attendance.getSchedule();
        NavigableMap<LocalDate, String> monthHolidays = holidayService.namesIn(month);
        NavigableMap<LocalDate, String> holidays = new TreeMap<>(monthHolidays.subMap(from, true, to, true));
        Set<LocalDate> adjacent = adjacentHolidays(month, from, to, monthHolidays.keySet(), schedule);
        Set<LocalDate> dates = new TreeSet<>(punched);
        holidays.keySet().stream().filter(schedule::isWorkingDay).forEach(dates::add);
        Map<DayRef, AttendanceDay> saved = times.isEmpty() ? Map.of()
                : dayRepo.findByEmployeeIdInAndWorkDateBetween(times.keySet(), month.atDay(1), month.atEndOfMonth()).stream()
                        .collect(Collectors.toMap(d -> new DayRef(d.getEmployeeId(), d.getWorkDate()), Function.identity()));
        Map<Long, Set<LocalDate>> approvedLeave = leave.approvedIn(month);
        Map<Long, Map<LocalDate, Double>> approvedOvertime = overtime.approvedIn(month);
        List<AttendanceDay> days = new ArrayList<>();
        List<DayRef> keptManual = new ArrayList<>();
        List<DayRef> outside = new ArrayList<>();
        for (Employee employee : employees) {
            if (!times.containsKey(employee.getId())) continue;
            for (LocalDate date : dates) {
                DayRef ref = new DayRef(employee.getId(), date);
                List<LocalTime> own = times.get(employee.getId()).getOrDefault(date, List.of());
                AttendanceDay old = saved.get(ref);
                if (!employee.isEmployedOn(date)) {
                    if (!own.isEmpty()) outside.add(ref);
                } else if (old != null && old.getSource() == DaySource.MANUAL) {
                    keptManual.add(ref);
                } else if (!own.isEmpty() || schedule.isWorkingDay(date)) {
                    AttendanceDay day = keepConfirmation(toDay(ref, own, schedule, holidays.get(date)), old);
                    Double hours = OvertimeAttendance.hoursFor(approvedOvertime, day);
                    if (hours != null) OvertimeAttendance.apply(day, hours, schedule, holidays.containsKey(date));
                    // Nhân sự đã xác nhận có đi làm thì không hỏi lại. Đơn duyệt sau lần xác nhận đó đã xóa tên người xác nhận
                    if (LeaveAttendance.covers(approvedLeave, day) && !(day.getStatus() == AttendanceStatus.WORK && day.getEditedBy() != null)) {
                        LeaveAttendance.apply(day);
                    }
                    days.add(day);
                }
            }
            for (LocalDate date : adjacent) {
                DayRef ref = new DayRef(employee.getId(), date);
                // Đã có ngày công từ file khác thì giữ nguyên
                if (employee.isEmployedOn(date) && !saved.containsKey(ref)) {
                    days.add(toDay(ref, List.of(), schedule, monthHolidays.get(date)));
                }
            }
        }
        List<Long> oldHolidays = saved.values().stream()
                .filter(d -> d.getSource() == DaySource.MACHINE && d.getStatus() == AttendanceStatus.LEAVE)
                .filter(d -> !dates.contains(d.getWorkDate())
                        && (holidays.containsKey(d.getWorkDate()) || !monthHolidays.containsKey(d.getWorkDate())))
                .map(AttendanceDay::getId).toList();
        adjacent.forEach(date -> holidays.put(date, monthHolidays.get(date)));

        List<AttendanceDay> review = days.stream().filter(d -> d.getIssue() != null).toList();
        PunchSummary summary = new PunchSummary(from, to, all.size() - punches.size(), times.size(), days.size(),
                review.stream().collect(Collectors.groupingBy(AttendanceDay::getIssue,
                        () -> new EnumMap<>(DayIssue.class), Collectors.counting())),
                unknown.entrySet().stream().map(e -> new UnknownCode(e.getKey(), e.getValue())).toList(),
                employees.stream().filter(e -> !times.containsKey(e.getId()) && worksDuring(e, from, to)).map(Employee::getId).toList(),
                dayRepo.findEmployeeIdsWithDays(from, to, DaySource.MACHINE).stream().filter(id -> !times.containsKey(id)).toList(),
                from.datesUntil(to).filter(d -> schedule.isWorkingDay(d) && !dates.contains(d)).toList(),
                holidays,
                monthHolidays.entrySet().stream()
                        .filter(h -> !holidays.containsKey(h.getKey()) && schedule.isWorkingDay(h.getKey()))
                        .filter(h -> employees.stream().anyMatch(e -> times.containsKey(e.getId()) && e.isEmployedOn(h.getKey())
                                && !saved.containsKey(new DayRef(e.getId(), h.getKey()))))
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new)),
                keptManual, outside,
                saved.values().stream().filter(d -> d.getSource() == DaySource.EXCEL && dates.contains(d.getWorkDate())).count(),
                review);
        return new Plan(summary, days, times.keySet(), dates, oldHolidays);
    }

    /** Ngày lễ ngay trước lần chấm đầu hoặc ngay sau lần chấm cuối, như 1/1 và 30/4. Ngày nghỉ trong tuần nằm giữa thì bỏ qua. */
    private Set<LocalDate> adjacentHolidays(YearMonth month, LocalDate from, LocalDate to, Set<LocalDate> holidays, WorkSchedule schedule) {
        Set<LocalDate> found = new TreeSet<>();
        for (int step : new int[]{-1, 1}) {
            LocalDate date = (step < 0 ? from : to).plusDays(step);
            while (YearMonth.from(date).equals(month) && (holidays.contains(date) || !schedule.isWorkingDay(date))) {
                if (schedule.isWorkingDay(date)) found.add(date);
                date = date.plusDays(step);
            }
        }
        return found;
    }

    private boolean worksDuring(Employee e, LocalDate from, LocalDate to) {
        return !e.getHireDate().isAfter(to) && (e.getLastWorkDate() == null || !e.getLastWorkDate().isBefore(from));
    }

    /** holiday: tên ngày lễ, null nếu là ngày thường */
    private AttendanceDay toDay(DayRef ref, List<LocalTime> punches, WorkSchedule schedule, String holiday) {
        AttendanceDay day = AttendanceDay.builder().employeeId(ref.employeeId()).workDate(ref.workDate())
                .source(DaySource.MACHINE).build();
        if (punches.isEmpty() && holiday != null) {
            // Nghỉ lễ được hưởng lương như nghỉ có phép
            day.setStatus(AttendanceStatus.LEAVE);
            day.setNote("Nghỉ lễ: " + holiday);
            return day;
        }
        if (punches.isEmpty()) {
            day.setStatus(AttendanceStatus.ABSENT);
            day.setIssue(DayIssue.NO_PUNCH);
            return day;
        }
        List<LocalTime> sorted = punches.stream().sorted().toList();
        LocalTime first = sorted.get(0).truncatedTo(ChronoUnit.MINUTES);
        LocalTime last = sorted.get(sorted.size() - 1).truncatedTo(ChronoUnit.MINUTES);
        boolean single = isSinglePunch(sorted);
        boolean onlyOut = single && schedule.isCloserToEnd(first);
        day.setStatus(AttendanceStatus.WORK);
        day.setCheckIn(onlyOut ? null : first);
        day.setCheckOut(single && !onlyOut ? null : last);
        if (holiday != null) {
            day.setIssue(DayIssue.REST_DAY);
            day.setNote("Ngày lễ: " + holiday);
            return day;
        }
        day.setLateMinutes(schedule.lateMinutes(ref.workDate(), day.getCheckIn()));
        day.setEarlyMinutes(schedule.earlyMinutes(ref.workDate(), day.getCheckOut()));
        if (single) {
            day.setIssue(DayIssue.MISSING_PUNCH);
        } else if (!schedule.isWorkingDay(ref.workDate())) {
            day.setIssue(DayIssue.REST_DAY);
        } else if (ChronoUnit.MINUTES.between(schedule.getEndTime(), last) >= OVERTIME_MINUTES) {
            day.setIssue(DayIssue.OVERTIME);
        }
        return day;
    }

    private boolean isSinglePunch(List<LocalTime> sorted) {
        for (int i = 1; i < sorted.size(); i++) {
            if (ChronoUnit.SECONDS.between(sorted.get(i - 1), sorted.get(i)) >= SAME_PUNCH_MINUTES * 60) return false;
        }
        return true;
    }

    /** Nhập lại cùng dữ liệu thì không bắt nhân sự xác nhận lần nữa. */
    private AttendanceDay keepConfirmation(AttendanceDay day, AttendanceDay old) {
        if (old != null && old.getEditedBy() != null && old.getStatus() == day.getStatus()
                && Objects.equals(old.getCheckIn(), day.getCheckIn()) && Objects.equals(old.getCheckOut(), day.getCheckOut())
                // Ngày vừa thành ngày lễ, hoặc không còn là ngày lễ, thì điều đã xác nhận không còn đúng
                && (old.getNote() == null) == (day.getNote() == null)) {
            day.setIssue(null);
            day.setEditedBy(old.getEditedBy());
        }
        return day;
    }
}
