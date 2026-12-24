package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LeaveCancelDTO(
        @NotBlank(message = "Cần ghi lý do hủy đơn") @Size(max = 300, message = "Lý do tối đa 300 ký tự") String note) {
}
