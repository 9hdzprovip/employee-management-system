package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param note bắt buộc khi từ chối */
public record LeaveDecisionDTO(
        @NotNull(message = "Chọn duyệt hoặc từ chối") Boolean approve,
        @Size(max = 300, message = "Ghi chú tối đa 300 ký tự") String note) {
}
