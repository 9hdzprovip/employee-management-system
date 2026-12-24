package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record PayItemIdsDTO(
        @NotEmpty(message = "Chọn ít nhất một khoản")
        @Size(max = 1000, message = "Mỗi lần xóa tối đa 1000 khoản")
        Set<@NotNull(message = "Mã khoản không được để trống") Long> ids) {
}
