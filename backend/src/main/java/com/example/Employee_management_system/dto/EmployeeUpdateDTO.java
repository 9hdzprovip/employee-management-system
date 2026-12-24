package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;
import lombok.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

/** Lương cơ bản đổi qua /employees/{id}/base-salaries, vì cần biết áp dụng từ tháng nào. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeUpdateDTO {
    private String name;
    private String gender;
    @Past(message = "Ngày sinh phải ở trong quá khứ")
    private LocalDate birthDate;
    @Pattern(regexp = "^[0-9]{9,12}$", message = "Số điện thoại phải từ 9–12 chữ số")
    private String phone;
    private String position;
    private Long departmentId;
    private LocalDate hireDate;
    private EmployeeStatus status;
}