package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** @param token lấy từ link trong email */
public record PasswordResetDTO(
        @NotBlank(message = "Thiếu mã đặt lại mật khẩu") String token,
        @NotNull(message = "Mật khẩu mới không được để trống") String newPassword) {
}
