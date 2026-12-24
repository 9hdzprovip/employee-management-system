package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.ProfileField;
import com.example.Employee_management_system.entity.ProfileRequest;
import com.example.Employee_management_system.entity.ProfileRequestStatus;

import java.time.Instant;
import java.util.List;

public record ProfileRequestDTO(Long id, Long employeeId, String employeeName, List<Change> changes, String note,
                                ProfileRequestStatus status, Instant createdAt, String decidedBy, Instant decidedAt,
                                String decisionNote) {

    /** @param current giá trị đang có trong hồ sơ, null nếu chưa có hoặc yêu cầu đã được xử lý */
    public record Change(ProfileField field, String current, String requested) {
    }

    public static ProfileRequestDTO from(ProfileRequest r, String employeeName, List<Change> changes) {
        return new ProfileRequestDTO(r.getId(), r.getEmployeeId(), employeeName, changes, r.getNote(), r.getStatus(),
                r.getCreatedAt(), r.getDecidedBy(), r.getDecidedAt(), r.getDecisionNote());
    }
}
