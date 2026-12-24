package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PayrollSettingDTO {
    private static final String MONEY_FORMAT = "Số tiền tối đa 10 chữ số và 2 chữ số thập phân";

    @NotNull(message = "Tháng áp dụng không được để trống")
    @Pattern(regexp = "^[0-9]{4}-(0[1-9]|1[0-2])$", message = "Tháng phải có dạng yyyy-MM")
    private String effectiveMonth;

    @NotNull(message = "Số ngày công không được để trống")
    @Positive(message = "Số ngày công phải lớn hơn 0")
    @Max(value = 31, message = "Số ngày công tối đa là 31")
    @Digits(integer = 2, fraction = 2, message = "Số ngày công có tối đa 2 chữ số thập phân")
    private BigDecimal standardWorkDays;

    @NotNull(message = "Tiền tăng ca không được để trống")
    @PositiveOrZero(message = "Tiền tăng ca không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal overtimeRate;

    @NotNull(message = "Tiền phạt không được để trống")
    @PositiveOrZero(message = "Tiền phạt không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal absentPenalty;

    @NotNull(message = "Phụ cấp đi lại không được để trống")
    @PositiveOrZero(message = "Phụ cấp đi lại không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal travelAllowance;
}
