package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** @param days null là bỏ số đặt riêng, quay về số hệ thống tự tính */
public record LeaveAllowanceDTO(
        @NotNull(message = "Chưa chọn nhân viên") Long employeeId,
        @NotNull(message = "Chưa chọn năm") Integer year,
        @Min(value = 0, message = "Số phép phải từ 0 đến 60") @Max(value = 60, message = "Số phép phải từ 0 đến 60") Integer days) {
}
