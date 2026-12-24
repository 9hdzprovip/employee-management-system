package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.stream.Stream;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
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

    /** Chỉ gửi khi sửa một mức theo cách tính cũ, và khi đó không gửi các trường từ weekdayOvertimePercent trở đi. */
    @PositiveOrZero(message = "Tiền tăng ca không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal overtimeRate;

    @NotNull(message = "Phụ cấp đi lại không được để trống")
    @PositiveOrZero(message = "Phụ cấp đi lại không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal travelAllowance;

    @DecimalMin(value = "150", message = "Tăng ca ngày thường ít nhất 150% (Điều 98 Bộ luật Lao động)")
    @DecimalMax(value = "1000", message = "Tăng ca ngày thường tối đa 1000%")
    @Digits(integer = 4, fraction = 2, message = "Hệ số tăng ca có tối đa 2 chữ số thập phân")
    private BigDecimal weekdayOvertimePercent;

    @DecimalMin(value = "200", message = "Tăng ca ngày nghỉ ít nhất 200% (Điều 98 Bộ luật Lao động)")
    @DecimalMax(value = "1000", message = "Tăng ca ngày nghỉ tối đa 1000%")
    @Digits(integer = 4, fraction = 2, message = "Hệ số tăng ca có tối đa 2 chữ số thập phân")
    private BigDecimal restDayOvertimePercent;

    @DecimalMin(value = "300", message = "Tăng ca ngày lễ ít nhất 300% (Điều 98 Bộ luật Lao động)")
    @DecimalMax(value = "1000", message = "Tăng ca ngày lễ tối đa 1000%")
    @Digits(integer = 4, fraction = 2, message = "Hệ số tăng ca có tối đa 2 chữ số thập phân")
    private BigDecimal holidayOvertimePercent;

    @Positive(message = "Mức trần bảo hiểm xã hội phải lớn hơn 0")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal insuranceCeiling;

    @Positive(message = "Mức trần bảo hiểm thất nghiệp phải lớn hơn 0")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal unemploymentCeiling;

    @PositiveOrZero(message = "Giảm trừ bản thân không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal personalDeduction;

    @PositiveOrZero(message = "Giảm trừ người phụ thuộc không được âm")
    @Digits(integer = 10, fraction = 2, message = MONEY_FORMAT)
    private BigDecimal dependentDeduction;

    @AssertTrue(message = "Cần nhập đủ ba hệ số tăng ca, hai mức trần bảo hiểm và hai mức giảm trừ thuế")
    public boolean isComplete() {
        long missing = Stream.of(weekdayOvertimePercent, restDayOvertimePercent, holidayOvertimePercent, insuranceCeiling,
                unemploymentCeiling, personalDeduction, dependentDeduction).filter(Objects::isNull).count();
        return missing == (overtimeRate == null ? 0 : 7);
    }
}
