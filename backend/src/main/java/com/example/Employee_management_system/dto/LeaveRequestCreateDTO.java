package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record LeaveRequestCreateDTO(
        @NotNull(message = "Chọn ngày bắt đầu nghỉ") LocalDate fromDate,
        @NotNull(message = "Chọn ngày nghỉ cuối cùng") LocalDate toDate,
        @NotBlank(message = "Cần ghi lý do nghỉ") @Size(max = 300, message = "Lý do tối đa 300 ký tự") String reason) {
}
