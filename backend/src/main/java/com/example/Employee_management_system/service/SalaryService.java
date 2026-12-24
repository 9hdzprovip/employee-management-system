package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SalaryService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final SalaryMonthlyRepository salaryRepo;
    private final EmployeeRepository employeeRepo;
    public long getTotalSalary(String month) {
        Long total = salaryRepo.getTotalSalaryByMonth(month);
        return total != null ? total : 0;
    }


    public void calculateSalaryMonthly(String month) {

        YearMonth parsedMonth = YearMonth.parse(month);

        List<AttendanceMonthly> attendanceList = attendanceRepo.findByMonth(month);

        if (attendanceList.isEmpty()) {
            throw new RuntimeException("Không có dữ liệu chấm công của tháng " + month);
        }

        salaryRepo.deleteByMonth(month);

        for (AttendanceMonthly att : attendanceList) {

            Employee emp = employeeRepo.findById(att.getEmployeeId())
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy nhân viên " + att.getEmployeeId()));

            double baseSalary = emp.getBaseSalary();
            double leaveDay = att.getLeaveDays();
            double workDay = att.getWorkDays();
            double overtimeSalary = att.getOvertimeHours() * 50000;

            double absentPenalty = att.getAbsentDays() * 100000;

            double travelAllowance = 500000; // cố định mỗi tháng

            double finalSalary = (leaveDay+workDay)*baseSalary/26 + overtimeSalary - absentPenalty + travelAllowance;

            SalaryMonthly salary = SalaryMonthly.builder()
                    .employeeId(att.getEmployeeId())
                    .month(month)
                    .baseSalary(baseSalary)
                    .overtimeSalary(overtimeSalary)
                    .absentPenalty(absentPenalty)
                    .finalSalary(finalSalary)
                    .build();

            salaryRepo.save(salary);
        }
    }

    public List<SalaryMonthly> getSalaryByMonth(String month) {
        return salaryRepo.findByMonth(month);
    }
}
