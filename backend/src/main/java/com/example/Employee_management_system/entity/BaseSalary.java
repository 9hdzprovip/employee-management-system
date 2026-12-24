package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

/** Một mức lương cơ bản, áp dụng từ effectiveMonth đến khi có mức mới hơn. */
@Entity
@Table(name = "base_salaries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BaseSalary {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String effectiveMonth;
    private Double amount;
}
