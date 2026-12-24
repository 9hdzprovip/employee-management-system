package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.LeaveRequest;
import com.example.Employee_management_system.entity.LeaveStatus;

import java.time.Instant;
import java.time.LocalDate;

/** @param days số ngày phép của đơn, không tính ngày nghỉ trong tuần và ngày lễ */
public record LeaveRequestDTO(Long id, Long employeeId, String employeeName, LocalDate fromDate, LocalDate toDate, int days,
                              String reason, LeaveStatus status, Instant createdAt, String decidedBy, Instant decidedAt,
                              String decisionNote) {

    public static LeaveRequestDTO from(LeaveRequest r, String employeeName, int days) {
        return new LeaveRequestDTO(r.getId(), r.getEmployeeId(), employeeName, r.getFromDate(), r.getToDate(), days,
                r.getReason(), r.getStatus(), r.getCreatedAt(), r.getDecidedBy(), r.getDecidedAt(), r.getDecisionNote());
    }
}
