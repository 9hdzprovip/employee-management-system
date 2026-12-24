package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "salary_monthly")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SalaryMonthly {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String month;
    private Double baseSalary;
    private Double overtimeSalary;
    private Double absentPenalty;
    private Double finalSalary;
}