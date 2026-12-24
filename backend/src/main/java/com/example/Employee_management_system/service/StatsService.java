package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final EmployeeRepository employeeRepository;
    private final AttendanceMonthlyRepository attendanceRepository;
    private final SalaryMonthlyRepository salaryRepository;

    // 1) Tổng số nhân viên đang làm việc
    public long getTotalEmployees() {
        return employeeRepository.countByStatusNot(EmployeeStatus.RESIGNED);
    }

    // 2) Top tăng ca
    public List<AttendanceMonthly> getTopOvertime(String month) {
        return attendanceRepository.findTop5ByMonthOrderByOvertimeHoursDesc(month);
    }

    // 3) Tổng quỹ lương
    public BigDecimal getTotalSalary(String month) {
        BigDecimal total = salaryRepository.getTotalSalaryByMonth(month);
        return total != null ? total : BigDecimal.ZERO;
    }
}