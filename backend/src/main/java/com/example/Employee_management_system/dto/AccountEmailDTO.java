package com.example.Employee_management_system.dto;

/**
 * Chủ tài khoản tự đổi email nhận thư.
 *
 * @param email để trống là không nhận thư nữa
 */
public record AccountEmailDTO(String currentPassword, String email) {
}
