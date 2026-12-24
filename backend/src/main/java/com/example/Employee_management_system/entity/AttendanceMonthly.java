package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "attendance_monthly")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceMonthly {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String month;
    private Integer workDays;
    private Integer leaveDays;
    private Integer absentDays;
    private Double overtimeHours;
}