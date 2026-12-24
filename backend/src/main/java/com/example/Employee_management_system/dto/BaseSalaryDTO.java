package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BaseSalaryDTO {
    @NotNull(message = "Tháng áp dụng không được để trống")
    @Pattern(regexp = "^[0-9]{4}-(0[1-9]|1[0-2])$", message = "Tháng phải có dạng yyyy-MM")
    private String effectiveMonth;

    @NotNull(message = "Lương cơ bản không được để trống")
    @Positive(message = "Lương phải lớn hơn 0")
    private Double amount;
}
