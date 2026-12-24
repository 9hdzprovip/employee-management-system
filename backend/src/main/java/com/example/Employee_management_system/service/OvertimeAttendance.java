package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.repository.OvertimeRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Ghép đơn tăng ca đã duyệt vào ngày công: chỉ trả giờ vừa được duyệt vừa thực sự có làm.
 *
 * <p>Đi làm vào ngày nghỉ trong tuần thì luôn để nhân sự quyết định, vì ngày đó đang được tính là một ngày công,
 * cộng thêm giờ tăng ca sẽ thành trả hai lần.
 */
@Component
@RequiredArgsConstructor
public class OvertimeAttendance {

    private final OvertimeRequestRepository requestRepo;

    /** Số giờ đã duyệt của từng người theo ngày. */
    public Map<Long, Map<LocalDate, Double>> approvedIn(YearMonth month) {
        return requestRepo.findByStatusAndWorkDateBetween(LeaveStatus.APPROVED, month.atDay(1), month.atEndOfMonth()).stream()
                .collect(Collectors.groupingBy(OvertimeRequest::getEmployeeId,
                        Collectors.toMap(OvertimeRequest::getWorkDate, OvertimeRequest::getHours)));
    }

    /** null nếu không có đơn */
    static Double hoursFor(Map<Long, Map<LocalDate, Double>> approved, AttendanceDay day) {
        return approved.getOrDefault(day.getEmployeeId(), Map.of()).get(day.getWorkDate());
    }

    /** Áp dụng số giờ được duyệt lên một ngày công. Ngày nhân sự đã sửa tay thì giữ nguyên. */
    static void apply(AttendanceDay day, double approved, WorkSchedule schedule, boolean holiday) {
        if (day.getSource() == DaySource.MACHINE) {
            double hours = Math.min(approved, stayedHours(day, schedule, holiday));
            if (hours <= 0) return;
            day.setOvertimeHours(hours);
            if (day.getIssue() == (holiday ? DayIssue.REST_DAY : DayIssue.OVERTIME)) day.setIssue(null);
        } else if (day.getIssue() == DayIssue.OVERTIME_NO_REQUEST && day.getOvertimeHours() <= approved) {
            day.setIssue(null);
        }
    }

    /** Đơn đã duyệt bị thu hồi: giờ đã tính theo đơn phải được kiểm tra lại. */
    static void remove(AttendanceDay day, boolean holiday) {
        if (day.getOvertimeHours() <= 0) return;
        if (day.getSource() == DaySource.MACHINE) {
            day.setOvertimeHours(0.0);
            day.setEditedBy(null);
            if (day.getIssue() == null) day.setIssue(holiday ? DayIssue.REST_DAY : DayIssue.OVERTIME);
        } else if (day.getSource() == DaySource.EXCEL && day.getIssue() == null) {
            day.setEditedBy(null);
            day.setIssue(DayIssue.OVERTIME_NO_REQUEST);
        }
    }

    /** Số giờ ở lại sau giờ làm, hoặc cả thời gian có mặt nếu là ngày lễ. Làm tròn xuống nửa giờ. */
    private static double stayedHours(AttendanceDay day, WorkSchedule schedule, boolean holiday) {
        LocalTime in = day.getCheckIn();
        LocalTime out = day.getCheckOut();
        if (day.getStatus() != AttendanceStatus.WORK || !schedule.isWorkingDay(day.getWorkDate()) || out == null
                || (holiday && in == null)) {
            return 0;
        }
        LocalTime from = holiday || (in != null && in.isAfter(schedule.getEndTime())) ? in : schedule.getEndTime();
        return Math.max(0, ChronoUnit.MINUTES.between(from, out) / 30) / 2.0;
    }
}
