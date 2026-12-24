package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.LeaveStatus;
import com.example.Employee_management_system.entity.OvertimeRequest;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * @param countedHours số giờ đã tính vào chấm công, null khi đơn chưa duyệt, chưa có chấm công hoặc ngày đó còn phải kiểm tra
 * @param warnings     các mức giờ làm thêm tối đa sẽ bị vượt nếu duyệt đơn này, chỉ có ở đơn chờ duyệt
 */
public record OvertimeRequestDTO(Long id, Long employeeId, String employeeName, LocalDate workDate, double hours, String reason,
                                 LeaveStatus status, Instant createdAt, String decidedBy, Instant decidedAt, String decisionNote,
                                 Double countedHours, List<String> warnings) {

    public static OvertimeRequestDTO from(OvertimeRequest r, String employeeName, Double countedHours, List<String> warnings) {
        return new OvertimeRequestDTO(r.getId(), r.getEmployeeId(), employeeName, r.getWorkDate(), r.getHours(), r.getReason(),
                r.getStatus(), r.getCreatedAt(), r.getDecidedBy(), r.getDecidedAt(), r.getDecisionNote(), countedHours, warnings);
    }
}
