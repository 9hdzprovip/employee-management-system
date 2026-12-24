package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;
import lombok.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeCreateDTO {

    @NotBlank(message = "Tên nhân viên không được để trống")
    private String name;

    @NotBlank(message = "Giới tính không được để trống")
    private String gender;

    @NotNull(message = "Ngày sinh không được để trống")
    @Past(message = "Ngày sinh phải ở trong quá khứ")
    private LocalDate birthDate;

    @NotBlank(message = "Số điện thoại không được để trống")
    @Pattern(regexp = "^[0-9]{9,12}$",message = "Số điện thoại phải từ 9–12 chữ số")
    private String phone;

    @NotBlank(message = "Chức vụ không được để trống")
    private String position;

    private Long departmentId;

    @NotNull(message = "Lương cơ bản không được để trống")
    @Positive(message = "Lương phải lớn hơn 0")
    @Digits(integer = 10, fraction = 2, message = "Lương tối đa 10 chữ số và 2 chữ số thập phân")
    private BigDecimal baseSalary;

    @NotNull(message = "Ngày vào làm không được để trống")
    private LocalDate hireDate;

    // Bỏ trống thì là chính thức
    private EmployeeStatus status;

    @Size(max = 20, message = "Mã chấm công tối đa 20 ký tự")
    private String attendanceCode;
}