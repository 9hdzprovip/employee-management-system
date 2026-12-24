package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.PayItemKind;
import com.example.Employee_management_system.util.TextUtils;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

/** Khi sửa, cả bản ghi được thay bằng nội dung này. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayItemDTO {
    private static final String MONTH = "^[0-9]{4}-(0[1-9]|1[0-2])$";

    @NotNull(message = "Loại khoản không được để trống")
    private PayItemKind kind;

    @NotBlank(message = "Tên khoản không được để trống")
    @Size(max = 100, message = "Tên khoản dài tối đa 100 ký tự")
    private String name;

    @NotNull(message = "Số tiền không được để trống")
    @Positive(message = "Số tiền phải lớn hơn 0")
    @Digits(integer = 9, fraction = 0, message = "Số tiền phải là số nguyên, dưới 1 tỷ đồng")
    private BigDecimal amount;

    @NotNull(message = "Tháng bắt đầu không được để trống")
    @Pattern(regexp = MONTH, message = "Tháng phải có dạng yyyy-MM")
    private String startMonth;

    // Bỏ trống nghĩa là chưa kết thúc
    @Pattern(regexp = MONTH, message = "Tháng phải có dạng yyyy-MM")
    private String endMonth;

    private boolean taxable;
    private boolean partOfWage;

    public void setName(String value) { name = TextUtils.clean(value); }
    public void setStartMonth(String value) { startMonth = TextUtils.clean(value); }
    public void setEndMonth(String value) { endMonth = TextUtils.clean(value); }
}
