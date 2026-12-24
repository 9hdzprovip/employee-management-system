package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.LeaveDayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ghép đơn nghỉ phép đã duyệt vào ngày công. Đơn được ưu tiên khi file ghi vắng hoặc không có dữ liệu;
 * file ghi có đi làm thì nhân sự quyết định.
 */
@Component
@RequiredArgsConstructor
public class LeaveAttendance {

    static final String NOTE = "Nghỉ phép theo đơn đã duyệt";

    private final LeaveDayRepository leaveDayRepo;
    private final EmployeeRepository employeeRepo;
    private final HolidayService holidays;

    /** Ngày nghỉ theo đơn đã duyệt của từng người trong tháng. Ngày lễ vốn được nghỉ nên không tính. */
    public Map<Long, Set<LocalDate>> approvedIn(YearMonth month) {
        List<LeaveDay> days = leaveDayRepo.findByLeaveDateBetween(month.atDay(1), month.atEndOfMonth());
        if (days.isEmpty()) return Map.of();
        Set<LocalDate> holidayDates = holidays.datesIn(month);
        Map<Long, Employee> employees = employeeRepo.findAllById(days.stream().map(LeaveDay::getEmployeeId).toList()).stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        return days.stream()
                .filter(d -> !holidayDates.contains(d.getLeaveDate()))
                // Nghỉ việc sau khi đơn được duyệt
                .filter(d -> employees.get(d.getEmployeeId()).isEmployedOn(d.getLeaveDate()))
                .collect(Collectors.groupingBy(LeaveDay::getEmployeeId, Collectors.mapping(LeaveDay::getLeaveDate, Collectors.toSet())));
    }

    static boolean covers(Map<Long, Set<LocalDate>> approved, AttendanceDay day) {
        return approved.getOrDefault(day.getEmployeeId(), Set.of()).contains(day.getWorkDate());
    }

    /** Áp dụng đơn lên một ngày công nằm trong đơn. Ngày đang có lý do kiểm tra khác thì giữ lý do đó. */
    static void apply(AttendanceDay day) {
        if (day.getStatus() == AttendanceStatus.ABSENT) {
            day.setStatus(AttendanceStatus.LEAVE);
            day.setSource(DaySource.REQUEST);
            day.setIssue(null);
            day.setNote(NOTE);
            day.setEditedBy(null);
        } else if (day.getStatus() == AttendanceStatus.WORK && day.getIssue() == null) {
            day.setIssue(DayIssue.LEAVE_CONFLICT);
            // Lần xác nhận trước chưa biết có đơn này
            day.setEditedBy(null);
        } else if (day.getIssue() == DayIssue.LEAVE_NO_REQUEST) {
            day.setIssue(null);
        }
    }

    /** Các ngày nghỉ theo đơn mà chưa có dòng chấm công nào. */
    static List<AttendanceDay> missing(Map<Long, Set<LocalDate>> approved, Collection<AttendanceDay> existing) {
        Set<String> recorded = existing.stream().map(d -> d.getEmployeeId() + "|" + d.getWorkDate()).collect(Collectors.toSet());
        List<AttendanceDay> days = new ArrayList<>();
        approved.forEach((employeeId, dates) -> dates.stream()
                .filter(date -> !recorded.contains(employeeId + "|" + date))
                .forEach(date -> days.add(AttendanceDay.builder().employeeId(employeeId).workDate(date)
                        .status(AttendanceStatus.LEAVE).source(DaySource.REQUEST).note(NOTE).build())));
        return days;
    }
}
