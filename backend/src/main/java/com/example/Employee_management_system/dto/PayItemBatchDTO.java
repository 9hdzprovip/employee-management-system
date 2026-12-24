package com.example.Employee_management_system.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Mỗi người một dòng, vì số tiền của từng người có thể khác nhau. */
public record PayItemBatchDTO(
        @NotEmpty(message = "Chọn ít nhất một người")
        @Size(max = 1000, message = "Mỗi lần thêm cho tối đa 1000 người")
        List<@Valid @NotNull(message = "Dòng không được để trống") EmployeePayItemDTO> items) {
}
