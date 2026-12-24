package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;
import lombok.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Lương cơ bản đổi qua /employees/{id}/base-salaries, vì cần biết áp dụng từ tháng nào. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeUpdateDTO {
    /** Gửi departmentId bằng giá trị này để bỏ nhân viên khỏi phòng ban, vì null nghĩa là không đổi */
    public static final long NO_DEPARTMENT = 0;

    private String name;
    private String gender;
    @Past(message = "Ngày sinh phải ở trong quá khứ")
    private LocalDate birthDate;
    @Pattern(regexp = "^[0-9]{9,12}$", message = "Số điện thoại phải từ 9–12 chữ số")
    private String phone;
    private String position;
    private Long departmentId;
    private LocalDate hireDate;
    /** Chỉ để báo lỗi cho client cũ còn gửi trường này, thay vì âm thầm bỏ qua */
    private BigDecimal baseSalary;
    private EmployeeStatus status;
    /** Chuỗi rỗng là bỏ mã, vì null nghĩa là không đổi */
    @Size(max = 20, message = "Mã chấm công tối đa 20 ký tự")
    private String attendanceCode;
}