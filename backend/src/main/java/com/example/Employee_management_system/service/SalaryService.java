package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final PayrollSettingService payrollSettings;
    private final AuditService audit;

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất bảng lương cũ của tháng
    @Transactional
    public void calculateSalaryMonthly(String month) {
        payrollMonths.lockOpenMonth(month);
        List<SalaryMonthly> salaries = compute(month);
        if (salaries.isEmpty()) {
            throw new RuntimeException("Không có dữ liệu chấm công của tháng " + month);
        }
        List<SalaryMonthly> old = salaryRepo.findByMonth(month);
        salaryRepo.deleteByMonth(month);
        salaryRepo.saveAll(salaries);
        audit.record(AuditAction.PAYROLL_CALCULATED, month, "Bảng lương " + AuditService.month(month),
                old.isEmpty() ? describe(salaries) : AuditService.change(describe(old), describe(salaries)));
    }

    /**
     * Chốt xong thì không tính lại lương hay tải lại chấm công được nữa.
     *
     * @param expectedTotal tổng quỹ lương người dùng nhìn thấy khi bấm chốt
     */
    @Transactional
    public PayrollMonth close(String month, BigDecimal expectedTotal, String username) {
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
        BigDecimal total = saved.stream().map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Trình duyệt cộng bằng số thực nên có thể lệch vài phần của một đồng
        if (expectedTotal.compareTo(total.subtract(BigDecimal.ONE)) <= 0
                || expectedTotal.compareTo(total.add(BigDecimal.ONE)) >= 0) {
            throw new BadRequestException("Bảng lương vừa được người khác tính lại. Hãy xem lại số liệu rồi chốt.");
        }
        payrollSettings.lock();
        if (!sameAmounts(saved, compute(month))) {
            throw new BadRequestException(
                    "Chấm công, lương cơ bản hoặc cấu hình lương đã thay đổi sau lần tính gần nhất. "
                            + "Hãy tính lại lương trước khi chốt.");
        }
        row.setClosedBy(username);
        row.setClosedAt(Instant.now());
        audit.record(AuditAction.PAYROLL_CLOSED, month, "Bảng lương " + AuditService.month(month), describe(saved));
        return row;
    }

    // Mô tả trong nhật ký
    private static String describe(List<SalaryMonthly> salaries) {
        return salaries.size() + " người, tổng " + AuditService.money(
                salaries.stream().map(SalaryMonthly::getFinalSalary).reduce(BigDecimal.ZERO, BigDecimal::add));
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

    // equals coi 1.0 và 1.00 là khác nhau
    private boolean sameMoney(BigDecimal a, BigDecimal b) {
        return a.compareTo(b) == 0;
    }

    // Khớp với các cột NUMERIC(12,2) trong database
    private BigDecimal roundMoney(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private List<SalaryMonthly> compute(String month) {
        // Mức lương và cấu hình của đúng tháng đang tính, để tính lại tháng cũ vẫn ra số cũ
        Map<Long, BigDecimal> baseSalaries = baseSalaryService.amountsFor(month);
        PayrollSetting setting = payrollSettings.settingFor(month);
        return attendanceRepo.findByMonth(month).stream()
                .map(att -> compute(att, baseSalaries.get(att.getEmployeeId()), setting))
                .toList();
    }

    private SalaryMonthly compute(AttendanceMonthly att, BigDecimal baseSalary, PayrollSetting setting) {
        BigDecimal paidDays = BigDecimal.valueOf(att.getWorkDays() + att.getLeaveDays());
        // Nhân trước, chia sau, để chỉ làm tròn một lần
        BigDecimal workSalary = baseSalary.multiply(paidDays)
                .divide(setting.getStandardWorkDays(), 2, RoundingMode.HALF_UP);
        BigDecimal overtimeSalary = roundMoney(setting.getOvertimeRate().multiply(BigDecimal.valueOf(att.getOvertimeHours())));
        BigDecimal absentPenalty = roundMoney(setting.getAbsentPenalty().multiply(BigDecimal.valueOf(att.getAbsentDays())));

        return SalaryMonthly.builder()
                .employeeId(att.getEmployeeId())
                .month(att.getMonth())
                .baseSalary(baseSalary)
                .overtimeSalary(overtimeSalary)
                .absentPenalty(absentPenalty)
                .finalSalary(workSalary.add(overtimeSalary).subtract(absentPenalty).add(setting.getTravelAllowance()))
                .build();
    }

    public List<SalaryMonthly> getSalaryByMonth(String month) {
        return salaryRepo.findByMonth(month);
    }

    public List<SalaryMonthly> getSalaryByEmployee(Long employeeId) {
        return salaryRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }
}
