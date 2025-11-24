package com.example.Employee_management_system.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class DailyRecord {
    private Long employeeId;
    private LocalDate date;
    private String status;
    private Double overtimeHours;
}