package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SalaryService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final AttendanceDayRepository dayRepo;
    private final SalaryMonthlyRepository salaryRepo;
    private final BaseSalaryService baseSalaryService;
    private final PayrollMonthService payrollMonths;

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất bảng lương cũ của tháng
    @Transactional
    public void calculateSalaryMonthly(String month) {
        payrollMonths.lockOpenMonth(month);
        List<SalaryMonthly> salaries = compute(month);
        if (salaries.isEmpty()) {
            throw new RuntimeException("Không có dữ liệu chấm công của tháng " + month);
        }
        salaryRepo.deleteByMonth(month);
        salaryRepo.saveAll(salaries);
    }

    /**
     * Chốt xong thì không tính lại lương hay tải lại chấm công được nữa.
     *
     * @param expectedTotal tổng quỹ lương người dùng nhìn thấy khi bấm chốt
     */
    @Transactional
    public PayrollMonth close(String month, double expectedTotal, String username) {
        PayrollMonth row = payrollMonths.lockOpenMonth(month);
        YearMonth range = YearMonth.parse(month);
        long unchecked = dayRepo.countByWorkDateBetweenAndIssueNotNull(range.atDay(1), range.atEndOfMonth());
        if (unchecked > 0) {
            throw new BadRequestException("Còn " + unchecked + " ngày công cần kiểm tra ở trang Chấm công trước khi chốt lương");
        }
        List<SalaryMonthly> saved = salaryRepo.findByMonth(month);
        if (saved.isEmpty()) {
            throw new BadRequestException("Chưa tính lương tháng " + month);
        }
        double total = saved.stream().mapToDouble(SalaryMonthly::getFinalSalary).sum();
        if (Math.abs(total - expectedTotal) >= 1) {
            throw new BadRequestException("Bảng lương vừa được người khác tính lại. Hãy xem lại số liệu rồi chốt.");
        }
        if (!sameAmounts(saved, compute(month))) {
            throw new BadRequestException(
                    "Chấm công hoặc lương cơ bản đã thay đổi sau lần tính gần nhất. Hãy tính lại lương trước khi chốt.");
        }
        row.setClosedBy(username);
        row.setClosedAt(Instant.now());
        return row;
    }

    private boolean sameAmounts(List<SalaryMonthly> saved, List<SalaryMonthly> computed) {
        Map<Long, SalaryMonthly> byEmployee = computed.stream()
                .collect(Collectors.toMap(SalaryMonthly::getEmployeeId, Function.identity()));
        return saved.size() == computed.size() && saved.stream().allMatch(old -> {
            SalaryMonthly now = byEmployee.get(old.getEmployeeId());
            return now != null
                    && sameMoney(old.getBaseSalary(), now.getBaseSalary())
                    && sameMoney(old.getOvertimeSalary(), now.getOvertimeSalary())
                    && sameMoney(old.getAbsentPenalty(), now.getAbsentPenalty())
                    && sameMoney(old.getFinalSalary(), now.getFinalSalary());
        });
    }

    // Database làm tròn đến 2 chữ số thập phân
    private boolean sameMoney(double a, double b) {
        return Math.abs(a - b) < 0.01;
    }

    private List<SalaryMonthly> compute(String month) {
        // Mức lương của đúng tháng đang tính, để tính lại tháng cũ vẫn ra số cũ
        Map<Long, Double> baseSalaries = baseSalaryService.amountsFor(month);
        return attendanceRepo.findByMonth(month).stream()
                .map(att -> compute(att, baseSalaries.get(att.getEmployeeId())))
                .toList();
    }

    private SalaryMonthly compute(AttendanceMonthly att, double baseSalary) {
        double paidDays = att.getWorkDays() + att.getLeaveDays();
        double overtimeSalary = att.getOvertimeHours() * 50000;
        double absentPenalty = att.getAbsentDays() * 100000;
        double travelAllowance = 500000; // cố định mỗi tháng

        return SalaryMonthly.builder()
                .employeeId(att.getEmployeeId())
                .month(att.getMonth())
                .baseSalary(baseSalary)
                .overtimeSalary(overtimeSalary)
                .absentPenalty(absentPenalty)
                .finalSalary(paidDays * baseSalary / 26 + overtimeSalary - absentPenalty + travelAllowance)
                .build();
    }

    public List<SalaryMonthly> getSalaryByMonth(String month) {
        return salaryRepo.findByMonth(month);
    }

    public List<SalaryMonthly> getSalaryByEmployee(Long employeeId) {
        return salaryRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }
}
