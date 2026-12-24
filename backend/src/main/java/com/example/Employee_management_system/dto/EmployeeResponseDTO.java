package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeResponseDTO {

    private Long id;
    private String name;
    private String gender;
    private LocalDate birthDate;
    private String phone;
    private String position;
    private Long departmentId;
    /** Mức áp dụng cho tháng hiện tại */
    private BigDecimal baseSalary;
    private LocalDate hireDate;
    private EmployeeStatus status;
    private LocalDate lastWorkDate;
    private String attendanceCode;
}