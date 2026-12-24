package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.Relationship;
import com.example.Employee_management_system.util.TextUtils;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;
import java.time.LocalDate;

/** Khi sửa, cả bản ghi được thay bằng nội dung này. taxCode và endMonth để trống thì bị xóa trắng. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DependentDTO {
    private static final String MONTH = "^[0-9]{4}-(0[1-9]|1[0-2])$";

    @NotBlank(message = "Họ tên người phụ thuộc không được để trống")
    @Size(max = 100, message = "Họ tên dài tối đa 100 ký tự")
    private String name;

    @NotNull(message = "Quan hệ không được để trống")
    private Relationship relationship;

    @NotNull(message = "Ngày sinh không được để trống")
    @PastOrPresent(message = "Ngày sinh không được ở tương lai")
    private LocalDate birthDate;

    @Pattern(regexp = EmployeeProfileDTO.TAX_CODE, message = "Mã số thuế phải có 10 chữ số, số định danh phải có 12 chữ số")
    private String taxCode;

    @NotNull(message = "Tháng bắt đầu giảm trừ không được để trống")
    @Pattern(regexp = MONTH, message = "Tháng phải có dạng yyyy-MM")
    private String startMonth;

    // Bỏ trống nghĩa là chưa kết thúc
    @Pattern(regexp = MONTH, message = "Tháng phải có dạng yyyy-MM")
    private String endMonth;

    public void setName(String value) { name = TextUtils.clean(value); }
    public void setTaxCode(String value) { taxCode = TextUtils.cleanCode(value); }
    public void setStartMonth(String value) { startMonth = TextUtils.clean(value); }
    public void setEndMonth(String value) { endMonth = TextUtils.clean(value); }
}
