package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.AttendanceStatus;
import com.example.Employee_management_system.entity.DayIssue;

import java.time.LocalDate;
import java.time.LocalTime;

/** Ngày công nhân viên tự xem, hoặc trưởng phòng xem của người trong phòng: không có ghi chú và tên người sửa của bộ phận nhân sự. */
public record MyAttendanceDayDTO(LocalDate workDate, AttendanceStatus status, Double overtimeHours, LocalTime checkIn,
                                 LocalTime checkOut, Integer lateMinutes, Integer earlyMinutes, DayIssue issue, String holiday) {

    public static MyAttendanceDayDTO from(AttendanceDay d) {
        return new MyAttendanceDayDTO(d.getWorkDate(), d.getStatus(), d.getOvertimeHours(), d.getCheckIn(),
                d.getCheckOut(), d.getLateMinutes(), d.getEarlyMinutes(), d.getIssue(), d.getHoliday());
    }
}
