package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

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
    private BigDecimal baseSalary;
    private BigDecimal overtimeSalary;
    private BigDecimal absentPenalty;
    private BigDecimal finalSalary;
}