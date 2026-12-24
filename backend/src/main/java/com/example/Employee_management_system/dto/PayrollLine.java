package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.PayLineKind;
import com.example.Employee_management_system.entity.SalaryLine;
import com.example.Employee_management_system.entity.SalaryMonthly;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Một dòng của bảng lương xuất ra Excel hoặc PDF. Các khoản luôn cộng lại đúng bằng finalSalary.
 *
 * @param attendance null khi chấm công được nhập lại mà không còn người này
 * @param lines      từng khoản theo thứ tự trên phiếu lương, khoản trừ là số âm
 */
public record PayrollLine(Employee employee, String department, AttendanceMonthly attendance,
                          BigDecimal baseSalary, List<SalaryLine> lines, BigDecimal finalSalary) {

    /** @param scale số chữ số thập phân của các khoản tiền */
    public static PayrollLine of(Employee employee, String department, AttendanceMonthly attendance,
                                 SalaryMonthly salary, int scale) {
        BigDecimal total = money(salary.getFinalSalary(), scale);
        List<SalaryLine> lines = new ArrayList<>();
        BigDecimal rest = total;
        for (SalaryLine line : salary.getLines()) {
            lines.add(new SalaryLine(line.getKind(), line.getLabel(), line.getNote(), money(line.getAmount(), scale)));
            rest = rest.subtract(money(line.getAmount(), scale));
        }
        // Các tháng tính theo cách cũ có số lẻ dưới một đồng, nên làm tròn từng khoản có thể lệch tổng.
        // Khoản lớn nhất nhận phần lệch đó.
        BigDecimal difference = rest;
        if (difference.signum() != 0) {
            lines.stream().max(Comparator.comparing(SalaryLine::getAmount))
                    .ifPresent(line -> line.setAmount(line.getAmount().add(difference)));
        }
        return new PayrollLine(employee, department, attendance, money(salary.getBaseSalary(), scale), lines, total);
    }

    public BigDecimal sum(PayLineKind kind) {
        return lines.stream().filter(line -> line.getKind() == kind).map(SalaryLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String employeeCode() {
        return "NV%03d".formatted(employee.getId());
    }

    private static BigDecimal money(BigDecimal value, int scale) {
        return value.setScale(scale, RoundingMode.HALF_UP);
    }
}
