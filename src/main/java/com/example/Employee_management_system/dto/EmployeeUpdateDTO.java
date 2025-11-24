package com.example.Employee_management_system.dto;

import lombok.*;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeUpdateDTO {

    private String name;
    private String gender;
    private LocalDate birthDate;
    private String phone;
    private String position;
    private Double baseSalary;
    private LocalDate hireDate;
}