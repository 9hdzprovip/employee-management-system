package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.PayInput;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Các hồ sơ mẫu tính tay. Tháng có 26 ngày làm việc, phụ cấp đi lại 500.000. */
class PayCalculatorTests {

    private static final PayrollSetting SETTING = PayrollSetting.builder().effectiveMonth("2026-07")
            .standardWorkDays(money(26)).travelAllowance(money(500_000))
            .weekdayOvertimePercent(money(150)).restDayOvertimePercent(money(200)).holidayOvertimePercent(money(300))
            .insuranceCeiling(money(50_600_000)).unemploymentCeiling(money(106_200_000))
            .personalDeduction(money(15_500_000)).dependentDeduction(money(6_200_000)).build();

    private static BigDecimal money(long amount) {
        return BigDecimal.valueOf(amount);
    }

    private static PayItem item(PayItemKind kind, String name, long amount, boolean taxable, boolean partOfWage) {
        return PayItem.builder().kind(kind).name(name).amount(money(amount)).taxable(taxable).partOfWage(partOfWage).build();
    }

    /** Người làm đủ công, sửa từng phần cho mỗi trường hợp. */
    private static class Person {
        long base;
        int paidDays = 26;
        double hours, restHours, holidayHours;
        int paidRestDays;
        int insurableDays = 26;
        boolean flatTax;
        long dependents;
        List<PayItem> items = List.of();

        Person(long base) {
            this.base = base;
        }

        SalaryMonthly pay() {
            AttendanceMonthly attendance = AttendanceMonthly.builder().employeeId(1L).month("2026-11").workDays(paidDays)
                    .leaveDays(0).absentDays(0).overtimeHours(hours + restHours + holidayHours).build();
            return PayCalculator.compute(new PayInput(attendance, money(base), SETTING, items, paidRestDays,
                    BigDecimal.valueOf(restHours), BigDecimal.valueOf(holidayHours), 26, insurableDays, flatTax, dependents));
        }
    }

    private static void assertLines(SalaryMonthly salary, String... expected) {
        assertEquals(String.join("\n", expected), salary.getLines().stream()
                .map(l -> l.getLabel() + " " + l.getAmount().toPlainString()).collect(Collectors.joining("\n")));
        assertEquals(0, salary.getFinalSalary().compareTo(
                salary.getLines().stream().map(SalaryLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)));
    }

    private static void assertEmployerCosts(SalaryMonthly salary, String... expected) {
        assertEquals(String.join("\n", expected), salary.getEmployerCosts().stream()
                .map(c -> c.getLabel() + " " + c.getAmount().toPlainString()).collect(Collectors.joining("\n")));
    }

    private static void assertNet(long expected, SalaryMonthly salary) {
        assertEquals(0, money(expected).compareTo(salary.getFinalSalary()), () -> "Thực nhận " + salary.getFinalSalary());
    }

    @Test
    void lowPayHasInsuranceButNoTax() {
        SalaryMonthly salary = new Person(7_000_000).pay();
        assertLines(salary, "Lương theo ngày công 7000000", "Phụ cấp đi lại 500000", "Bảo hiểm xã hội -560000",
                "Bảo hiểm y tế -105000", "Bảo hiểm thất nghiệp -70000");
        assertNet(6_765_000, salary);
        // 17,5%, 3%, 1% và 2% của 7 triệu, không làm đổi thực nhận
        assertEmployerCosts(salary, "Bảo hiểm xã hội 1225000", "Bảo hiểm y tế 210000", "Bảo hiểm thất nghiệp 70000", "Kinh phí công đoàn 140000");
        assertEquals("17,5% của 7.000.000", salary.getEmployerCosts().get(0).getNote());
    }

    @Test
    void highPayStopsAtBothInsuranceCeilings() {
        SalaryMonthly salary = new Person(120_000_000).pay();
        // 8% và 1,5% của 50,6 triệu; 1% của 106,2 triệu
        // Tính thuế: 120.500.000 − 5.869.000 − 15.500.000 = 99.131.000; × 30% − 9.500.000
        assertLines(salary, "Lương theo ngày công 120000000", "Phụ cấp đi lại 500000", "Bảo hiểm xã hội -4048000",
                "Bảo hiểm y tế -759000", "Bảo hiểm thất nghiệp -1062000", "Thuế thu nhập cá nhân -20239300");
        assertNet(94_391_700, salary);
        // Kinh phí công đoàn dùng mức trần của bảo hiểm xã hội
        assertEmployerCosts(salary, "Bảo hiểm xã hội 8855000", "Bảo hiểm y tế 1518000", "Bảo hiểm thất nghiệp 1062000", "Kinh phí công đoàn 1012000");
    }

    @Test
    void dependentsReduceTheTax() {
        Person person = new Person(40_000_000);
        person.dependents = 2;
        person.items = List.of(item(PayItemKind.BONUS, "Thưởng quý", 5_000_000, true, false),
                item(PayItemKind.DEDUCTION, "Tạm ứng", 3_000_000, false, false));
        SalaryMonthly salary = person.pay();
        // Tính thuế: 45.500.000 − 4.200.000 − 15.500.000 − 12.400.000 = 13.400.000; 5% của 10 triệu + 10% của 3,4 triệu
        assertLines(salary, "Lương theo ngày công 40000000", "Phụ cấp đi lại 500000", "Thưởng quý 5000000", "Bảo hiểm xã hội -3200000",
                "Bảo hiểm y tế -600000", "Bảo hiểm thất nghiệp -400000", "Thuế thu nhập cá nhân -840000", "Tạm ứng -3000000");
        assertNet(37_460_000, salary);
        assertEquals("Thu nhập tính thuế 13.400.000, giảm trừ 2 người phụ thuộc", salary.getLines().get(6).getNote());
    }

    @Test
    void overtimeUsesTheRateOfItsDayAndIsNotTaxed() {
        Person person = new Person(20_800_000);   // 100.000 một giờ
        person.hours = 2.5;
        person.restHours = 8;
        person.holidayHours = 4;
        // Ngày công thứ 27 rơi vào chủ nhật, chỉ được trả theo giờ
        person.paidDays = 27;
        person.paidRestDays = 1;
        SalaryMonthly salary = person.pay();
        // Tính thuế: 21.300.000 − 2.184.000 − 15.500.000 = 3.616.000; × 5%
        assertLines(salary, "Lương theo ngày công 20800000", "Tăng ca ngày thường 375000", "Tăng ca ngày nghỉ 1600000", "Tăng ca ngày lễ 1200000",
                "Phụ cấp đi lại 500000", "Bảo hiểm xã hội -1664000", "Bảo hiểm y tế -312000", "Bảo hiểm thất nghiệp -208000", "Thuế thu nhập cá nhân -180800");
        assertNet(22_110_200, salary);
        assertEquals("4 giờ × 100.000 × 300%", salary.getLines().get(3).getNote());
        assertEquals(0, money(3_175_000).compareTo(salary.getOvertimeSalary()));
    }

    @Test
    void wageAllowancesCountForInsuranceAndOvertime() {
        Person person = new Person(20_800_000);
        person.hours = 10;
        person.items = List.of(item(PayItemKind.ALLOWANCE, "Phụ cấp trách nhiệm", 2_080_000, true, true),
                item(PayItemKind.ALLOWANCE, "Ăn trưa", 700_000, false, false));
        // Lương giờ 110.000; đóng bảo hiểm trên 22.880.000
        // Tính thuế: 20.800.000 + 500.000 + 2.080.000 − 2.402.400 − 15.500.000 = 5.477.600, không gồm tiền ăn
        assertLines(person.pay(), "Lương theo ngày công 20800000", "Tăng ca ngày thường 1650000", "Phụ cấp đi lại 500000", "Phụ cấp trách nhiệm 2080000",
                "Ăn trưa 700000", "Bảo hiểm xã hội -1830400", "Bảo hiểm y tế -343200", "Bảo hiểm thất nghiệp -228800", "Thuế thu nhập cá nhân -273880");
    }

    @Test
    void probationPaysTenPercentAndNoInsurance() {
        Person person = new Person(10_000_000);
        person.insurableDays = 0;
        person.flatTax = true;
        person.dependents = 3;
        assertLines(person.pay(), "Lương theo ngày công 10000000", "Phụ cấp đi lại 500000", "Thuế thu nhập cá nhân -1050000");
        assertEmployerCosts(person.pay());
        // Trả từ 5 triệu mới khấu trừ
        person.base = 4_499_999;
        assertNet(4_999_999, person.pay());
        person.base = 4_500_000;
        assertNet(4_500_000, person.pay());
    }

    @ParameterizedTest
    @CsvSource({"13, 26, true", "12, 26, false",   // nghỉ không lương 13 và 14 ngày
            "26, 13, true", "26, 12, false"})      // vào hợp đồng chính thức giữa tháng
    void fourteenUnpaidDaysMeanNoInsurance(int paidDays, int insurableDays, boolean insured) {
        Person person = new Person(26_000_000);
        person.paidDays = paidDays;
        person.insurableDays = insurableDays;
        assertEquals(insured, person.pay().getLines().stream().anyMatch(l -> l.getKind() == PayLineKind.INSURANCE
                && l.getAmount().compareTo(money(-2_080_000)) == 0));
        assertEquals(insured, !person.pay().getEmployerCosts().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"-1, 0", "0, 0", "10000000, 500000", "30000000, 2500000", "60000000, 8500000", "100000000, 20500000", "120000000, 27500000", "1234567, 61728"})
    void taxBracketsAreProgressive(BigDecimal taxed, BigDecimal tax) {
        assertEquals(tax, PayCalculator.progressiveTax(taxed));
    }

    @Test
    void deductionsCannotExceedThePay() {
        Person person = new Person(7_000_000);
        person.items = List.of(item(PayItemKind.DEDUCTION, "Tạm ứng", 6_765_000, false, false));
        assertNet(0, person.pay());
        person.items = List.of(item(PayItemKind.DEDUCTION, "Tạm ứng", 6_765_001, false, false));
        assertTrue(assertThrows(BadRequestException.class, person::pay).getMessage().contains("NV001"));
    }
}
