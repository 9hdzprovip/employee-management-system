package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.PayItem;
import com.example.Employee_management_system.entity.PayrollSetting;

import java.math.BigDecimal;
import java.util.List;

/**
 * Mọi thứ cần để tính lương một người trong một tháng.
 *
 * @param paidRestDays    số ngày công rơi vào ngày nghỉ trong tuần và đã được trả theo giờ tăng ca
 * @param restDayHours    số giờ tăng ca vào ngày nghỉ trong tuần hoặc ngày nghỉ bù, đã nằm trong tổng của attendance
 * @param holidayHours    số giờ tăng ca vào ngày lễ, đã nằm trong tổng của attendance
 * @param workingDays     số ngày làm việc của tháng theo lịch
 * @param insurableDays   số ngày làm việc của tháng kể từ khi thuộc diện đóng bảo hiểm, 0 nếu không thuộc diện
 * @param flatTax         xem ContractTerms
 * @param dependents      số người phụ thuộc được giảm trừ
 */
public record PayInput(AttendanceMonthly attendance, BigDecimal baseSalary, PayrollSetting setting, List<PayItem> items,
                       int paidRestDays, BigDecimal restDayHours, BigDecimal holidayHours,
                       int workingDays, int insurableDays, boolean flatTax, long dependents) {
}
