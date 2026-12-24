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
 * <p>Ngày nghỉ trong tuần có giờ tăng ca thì chỉ được trả theo giờ (xem SalaryService). Riêng các tháng theo cách tính
 * lương cũ vẫn trả cả ngày công, cộng thêm giờ sẽ thành trả hai lần, nên để nhân sự quyết định.
 */
@Component
@RequiredArgsConstructor
public class OvertimeAttendance {

    private final OvertimeRequestRepository requestRepo;
    private final PayrollSettingService payrollSettings;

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
    void apply(AttendanceDay day, double approved, WorkSchedule schedule, boolean holiday) {
        if (day.getSource() == DaySource.MACHINE) {
            double hours = Math.min(approved, stayedHours(day, schedule, holiday));
            if (hours <= 0) return;
            day.setOvertimeHours(hours);
            if (day.getIssue() == (isDayOff(day, schedule, holiday) ? DayIssue.REST_DAY : DayIssue.OVERTIME)) day.setIssue(null);
        } else if (day.getIssue() == DayIssue.OVERTIME_NO_REQUEST && day.getOvertimeHours() <= approved) {
            day.setIssue(null);
        }
    }

    /** Đơn đã duyệt bị thu hồi: giờ đã tính theo đơn phải được kiểm tra lại. */
    void remove(AttendanceDay day, WorkSchedule schedule, boolean holiday) {
        if (day.getOvertimeHours() <= 0) return;
        if (day.getSource() == DaySource.MACHINE) {
            day.setOvertimeHours(0.0);
            day.setEditedBy(null);
            if (day.getIssue() == null) day.setIssue(isDayOff(day, schedule, holiday) ? DayIssue.REST_DAY : DayIssue.OVERTIME);
        } else if (day.getSource() == DaySource.EXCEL && day.getIssue() == null) {
            day.setEditedBy(null);
            day.setIssue(DayIssue.OVERTIME_NO_REQUEST);
        }
    }

    /** Số giờ ở lại sau giờ làm, hoặc cả thời gian có mặt nếu là ngày nghỉ hay ngày lễ. Làm tròn xuống nửa giờ. */
    private double stayedHours(AttendanceDay day, WorkSchedule schedule, boolean holiday) {
        LocalTime in = day.getCheckIn();
        LocalTime out = day.getCheckOut();
        boolean dayOff = isDayOff(day, schedule, holiday);
        if (day.getStatus() != AttendanceStatus.WORK || out == null || (dayOff && in == null)
                || (!schedule.isWorkingDay(day.getWorkDate())
                    && !payrollSettings.settingFor(YearMonth.from(day.getWorkDate()).toString()).isStatutory())) {
            return 0;
        }
        LocalTime from = dayOff || (in != null && in.isAfter(schedule.getEndTime())) ? in : schedule.getEndTime();
        return Math.max(0, ChronoUnit.MINUTES.between(from, out) / 30) / 2.0;
    }

    private static boolean isDayOff(AttendanceDay day, WorkSchedule schedule, boolean holiday) {
        return holiday || !schedule.isWorkingDay(day.getWorkDate());
    }
}
