package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.*;

import java.time.LocalDate;

public record OvertimeRequestCreateDTO(
        @NotNull(message = "Chọn ngày tăng ca") LocalDate workDate,
        @NotNull(message = "Nhập số giờ tăng ca")
        @DecimalMin(value = "0.5", message = "Số giờ tăng ca phải từ 0,5 đến 12")
        @DecimalMax(value = "12", message = "Số giờ tăng ca phải từ 0,5 đến 12") Double hours,
        @NotBlank(message = "Cần ghi lý do tăng ca") @Size(max = 300, message = "Lý do tối đa 300 ký tự") String reason) {
}
