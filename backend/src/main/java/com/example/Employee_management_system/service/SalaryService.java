package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SalaryService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final SalaryMonthlyRepository salaryRepo;
    private final BaseSalaryService baseSalaryService;

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất bảng lương cũ của tháng
    @Transactional
    public void calculateSalaryMonthly(String month) {

        YearMonth.parse(month); // báo lỗi nếu sai định dạng

        List<AttendanceMonthly> attendanceList = attendanceRepo.findByMonth(month);

        if (attendanceList.isEmpty()) {
            throw new RuntimeException("Không có dữ liệu chấm công của tháng " + month);
        }

        // Mức lương của đúng tháng đang tính, để tính lại tháng cũ vẫn ra số cũ
        Map<Long, Double> baseSalaries = baseSalaryService.amountsFor(month);

        salaryRepo.deleteByMonth(month);

        for (AttendanceMonthly att : attendanceList) {

            double baseSalary = baseSalaries.get(att.getEmployeeId());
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

    public List<SalaryMonthly> getSalaryByEmployee(Long employeeId) {
        return salaryRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }
}
