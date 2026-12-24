package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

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

    /** Từng khoản theo thứ tự trên phiếu lương, cộng lại đúng bằng finalSalary */
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "salary_lines", joinColumns = @JoinColumn(name = "salary_id"))
    @OrderColumn(name = "line_order")
    @Builder.Default
    private List<SalaryLine> lines = new ArrayList<>();
}