package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.SalaryMonthly;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Một dòng của bảng lương xuất ra Excel hoặc PDF. Đây là chỗ duy nhất đọc số tiền từ entity khi xuất file.
 * Các khoản luôn cộng lại đúng bằng finalSalary: dayPay + overtimePay + allowance − penalty.
 *
 * @param attendance null khi chấm công được nhập lại mà không còn người này
 * @param dayPay     tiền lương theo ngày công; gồm cả phụ cấp khi không có chấm công để tách
 * @param allowance  phần còn lại của lương thực nhận, vì phụ cấp không có cột riêng; null khi không tách được
 */
public record PayrollLine(Employee employee, String department, AttendanceMonthly attendance,
                          BigDecimal standardDays, BigDecimal baseSalary, BigDecimal dayPay, BigDecimal overtimePay,
                          BigDecimal allowance, BigDecimal penalty, BigDecimal finalSalary) {

    /**
     * @param standardDays số ngày công chuẩn trong cấu hình lương của tháng đó
     * @param scale        số chữ số thập phân của các khoản tiền
     */
    public static PayrollLine of(Employee employee, String department, AttendanceMonthly attendance,
                                 SalaryMonthly salary, BigDecimal standardDays, int scale) {
        BigDecimal base = money(salary.getBaseSalary(), scale);
        BigDecimal overtime = money(salary.getOvertimeSalary(), scale);
        BigDecimal penalty = money(salary.getAbsentPenalty(), scale);
        BigDecimal total = money(salary.getFinalSalary(), scale);

        BigDecimal dayPay = total.subtract(overtime).add(penalty);
        BigDecimal allowance = null;
        if (attendance != null) {
            BigDecimal rest = dayPay;
            // Làm tròn đến 2 chữ số trước, giống finalSalary trong database, để phụ cấp không lệch 1 đồng
            dayPay = salary.getBaseSalary()
                    .multiply(BigDecimal.valueOf(attendance.getWorkDays() + attendance.getLeaveDays()))
                    .divide(standardDays, 2, RoundingMode.HALF_UP)
                    .setScale(scale, RoundingMode.HALF_UP);
            allowance = rest.subtract(dayPay);
        }
        return new PayrollLine(employee, department, attendance, standardDays, base, dayPay, overtime, allowance, penalty, total);
    }

    public String employeeCode() {
        return "NV%03d".formatted(employee.getId());
    }

    private static BigDecimal money(BigDecimal value, int scale) {
        return value.setScale(scale, RoundingMode.HALF_UP);
    }
}
