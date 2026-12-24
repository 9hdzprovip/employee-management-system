package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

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
    @Digits(integer = 10, fraction = 2, message = "Lương tối đa 10 chữ số và 2 chữ số thập phân")
    private BigDecimal amount;
}
