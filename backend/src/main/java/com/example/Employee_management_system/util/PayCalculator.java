package com.example.Employee_management_system.util;

import com.example.Employee_management_system.dto.PayInput;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Công thức lương. Không đọc database, nên kiểm tra được bằng các hồ sơ mẫu tính tay. */
public final class PayCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    /** Giờ làm việc bình thường của một ngày, để đổi lương tháng ra lương giờ (Điều 105 Bộ luật Lao động) */
    private static final BigDecimal HOURS_PER_DAY = BigDecimal.valueOf(8);

    /** Phần người lao động đóng, % trên lương đóng bảo hiểm (Luật BHXH 41/2024/QH15, Luật Việc làm 74/2025/QH15) */
    private static final BigDecimal SOCIAL_INSURANCE = new BigDecimal("8");
    private static final BigDecimal HEALTH_INSURANCE = new BigDecimal("1.5");
    private static final BigDecimal UNEMPLOYMENT_INSURANCE = new BigDecimal("1");
    /**
     * Phần công ty đóng, cùng mức lương và mức trần với phần người lao động. Bảo hiểm xã hội gồm hưu trí, tử tuất 14%,
     * ốm đau, thai sản 3% và tai nạn lao động, bệnh nghề nghiệp 0,5%.
     */
    private static final BigDecimal EMPLOYER_SOCIAL_INSURANCE = new BigDecimal("17.5");
    private static final BigDecimal EMPLOYER_HEALTH_INSURANCE = new BigDecimal("3");
    private static final BigDecimal EMPLOYER_UNEMPLOYMENT_INSURANCE = new BigDecimal("1");
    /** Trên lương đóng bảo hiểm xã hội, kể cả khi công ty chưa có công đoàn (Luật Công đoàn 50/2024/QH15) */
    private static final BigDecimal UNION_FEE = new BigDecimal("2");
    /** Không làm việc và không hưởng lương từ chừng này ngày làm việc trong tháng thì không đóng bảo hiểm tháng đó */
    private static final int UNPAID_DAYS_WITHOUT_INSURANCE = 14;

    /** Biểu thuế lũy tiến theo tháng (Luật Thuế TNCN 109/2025/QH15). limit null là bậc cuối. */
    private record Bracket(Long limit, int percent) {}
    private static final List<Bracket> BRACKETS = List.of(new Bracket(10_000_000L, 5), new Bracket(30_000_000L, 10),
            new Bracket(60_000_000L, 20), new Bracket(100_000_000L, 30), new Bracket(null, 35));

    /** Hợp đồng thử việc hoặc dưới 3 tháng: khấu trừ 10% khi trả từ 5 triệu đồng (khoản 2 Điều 50 Nghị định 253/2026/NĐ-CP) */
    private static final BigDecimal FLAT_TAX = BigDecimal.TEN;
    private static final BigDecimal FLAT_TAX_FROM = BigDecimal.valueOf(5_000_000);

    private PayCalculator() {
    }

    public static SalaryMonthly compute(PayInput in) {
        AttendanceMonthly att = in.attendance();
        PayrollSetting setting = in.setting();
        List<SalaryLine> lines = new ArrayList<>();
        List<EmployerCost> employerCosts = new ArrayList<>();

        addWork(lines, in);
        addOvertime(lines, in);
        add(lines, PayLineKind.ALLOWANCE, "Phụ cấp đi lại", null, round(setting.getTravelAllowance(), setting));
        addItems(lines, in, PayItemKind.ALLOWANCE, PayLineKind.ALLOWANCE);
        addItems(lines, in, PayItemKind.BONUS, PayLineKind.BONUS);
        BigDecimal absentPenalty = round(setting.getAbsentPenalty().multiply(BigDecimal.valueOf(att.getAbsentDays())), setting);
        add(lines, PayLineKind.PENALTY, "Phạt nghỉ không phép", null, absentPenalty.negate());
        if (setting.isStatutory()) {
            addInsurance(lines, employerCosts, in);
            addTax(lines, in);
        }
        addItems(lines, in, PayItemKind.DEDUCTION, PayLineKind.DEDUCTION);

        BigDecimal total = sum(lines, null);
        if (total.signum() < 0 && sum(lines, PayLineKind.DEDUCTION).signum() < 0) {
            throw new BadRequestException("Lương tháng %s của NV%03d không đủ để trừ hết các khoản khấu trừ. Hãy giảm khoản khấu trừ của người này."
                    .formatted(PayrollText.month(att.getMonth()), att.getEmployeeId()));
        }
        return SalaryMonthly.builder()
                .employeeId(att.getEmployeeId())
                .month(att.getMonth())
                .baseSalary(in.baseSalary())
                .overtimeSalary(sum(lines, PayLineKind.OVERTIME))
                .absentPenalty(absentPenalty)
                .finalSalary(total)
                .lines(lines)
                .employerCosts(employerCosts)
                .build();
    }

    private static void addWork(List<SalaryLine> lines, PayInput in) {
        AttendanceMonthly att = in.attendance();
        int paidDays = att.getWorkDays() + att.getLeaveDays() - in.paidRestDays();
        BigDecimal standardDays = in.setting().getStandardWorkDays();
        // Nhân trước, chia sau, để chỉ làm tròn một lần
        BigDecimal amount = in.baseSalary().multiply(BigDecimal.valueOf(paidDays)).divide(standardDays, scale(in.setting()), RoundingMode.HALF_UP);
        // Luôn có dòng này, kể cả khi bằng 0
        String note = "Lương cơ bản %s ÷ %s × %d ngày".formatted(PayrollText.number(in.baseSalary()), PayrollText.number(standardDays), paidDays);
        if (in.paidRestDays() > 0) note += ", không gồm " + in.paidRestDays() + " ngày nghỉ đã trả theo giờ";
        lines.add(new SalaryLine(PayLineKind.WORK, "Lương theo ngày công", note, amount));
    }

    private static void addOvertime(List<SalaryLine> lines, PayInput in) {
        PayrollSetting setting = in.setting();
        BigDecimal hours = BigDecimal.valueOf(in.attendance().getOvertimeHours());
        if (!setting.isStatutory()) {
            add(lines, PayLineKind.OVERTIME, "Tiền tăng ca", hours(hours) + " × " + PayrollText.number(setting.getOvertimeRate()),
                    round(setting.getOvertimeRate().multiply(hours), setting));
            return;
        }
        // Tháng chỉ có số tổng thì không biết giờ nào vào ngày nghỉ, nên tất cả tính như ngày thường
        addOvertime(lines, in, "Tăng ca ngày thường", hours.subtract(in.restDayHours()).subtract(in.holidayHours()), setting.getWeekdayOvertimePercent());
        addOvertime(lines, in, "Tăng ca ngày nghỉ", in.restDayHours(), setting.getRestDayOvertimePercent());
        addOvertime(lines, in, "Tăng ca ngày lễ", in.holidayHours(), setting.getHolidayOvertimePercent());
    }

    private static void addOvertime(List<SalaryLine> lines, PayInput in, String label, BigDecimal hours, BigDecimal percent) {
        BigDecimal monthlyHours = in.setting().getStandardWorkDays().multiply(HOURS_PER_DAY);
        BigDecimal amount = monthlyWage(in).multiply(hours).multiply(percent).divide(monthlyHours.multiply(HUNDRED), 0, RoundingMode.HALF_UP);
        BigDecimal hourlyWage = monthlyWage(in).divide(monthlyHours, 0, RoundingMode.HALF_UP);
        add(lines, PayLineKind.OVERTIME, label, "%s × %s × %s%%".formatted(hours(hours), PayrollText.number(hourlyWage), PayrollText.number(percent)), amount);
    }

    private static void addInsurance(List<SalaryLine> lines, List<EmployerCost> employerCosts, PayInput in) {
        AttendanceMonthly att = in.attendance();
        int paidDays = Math.min(att.getWorkDays() + att.getLeaveDays() - in.paidRestDays(), in.insurableDays());
        if (in.insurableDays() == 0 || in.workingDays() - paidDays >= UNPAID_DAYS_WITHOUT_INSURANCE) {
            return;
        }
        // Đóng trên lương của cả tháng, không theo số ngày công
        BigDecimal wage = monthlyWage(in);
        BigDecimal insured = wage.min(in.setting().getInsuranceCeiling());
        addInsurance(lines, "Bảo hiểm xã hội", SOCIAL_INSURANCE, insured);
        addInsurance(lines, "Bảo hiểm y tế", HEALTH_INSURANCE, insured);
        BigDecimal unemploymentInsured = wage.min(in.setting().getUnemploymentCeiling());
        addInsurance(lines, "Bảo hiểm thất nghiệp", UNEMPLOYMENT_INSURANCE, unemploymentInsured);

        addEmployerCost(employerCosts, EmployerCostKind.INSURANCE, "Bảo hiểm xã hội", EMPLOYER_SOCIAL_INSURANCE, insured);
        addEmployerCost(employerCosts, EmployerCostKind.INSURANCE, "Bảo hiểm y tế", EMPLOYER_HEALTH_INSURANCE, insured);
        addEmployerCost(employerCosts, EmployerCostKind.INSURANCE, "Bảo hiểm thất nghiệp", EMPLOYER_UNEMPLOYMENT_INSURANCE, unemploymentInsured);
        addEmployerCost(employerCosts, EmployerCostKind.UNION_FEE, "Kinh phí công đoàn", UNION_FEE, insured);
    }

    private static void addEmployerCost(List<EmployerCost> costs, EmployerCostKind kind, String label, BigDecimal percent, BigDecimal wage) {
        costs.add(new EmployerCost(kind, label, percentOf(percent, wage), percentage(percent, wage)));
    }

    private static void addInsurance(List<SalaryLine> lines, String label, BigDecimal percent, BigDecimal wage) {
        add(lines, PayLineKind.INSURANCE, label, percentOf(percent, wage), percentage(percent, wage).negate());
    }

    /** Gọi sau khi đã có các khoản thu nhập và bảo hiểm. */
    private static void addTax(List<SalaryLine> lines, PayInput in) {
        PayrollSetting setting = in.setting();
        // Tiền tăng ca được miễn thuế (khoản 8 Điều 4 Luật Thuế TNCN 109/2025/QH15)
        BigDecimal income = sum(lines, PayLineKind.WORK).add(round(setting.getTravelAllowance(), setting))
                .add(in.items().stream().filter(PayItem::isTaxable).map(PayItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        String label = "Thuế thu nhập cá nhân";
        if (in.flatTax()) {
            if (income.compareTo(FLAT_TAX_FROM) >= 0) {
                add(lines, PayLineKind.TAX, label, percentOf(FLAT_TAX, income) + ", không giảm trừ", percentage(FLAT_TAX, income).negate());
            }
            return;
        }
        BigDecimal taxed = income.add(sum(lines, PayLineKind.INSURANCE)).subtract(setting.getPersonalDeduction())
                .subtract(setting.getDependentDeduction().multiply(BigDecimal.valueOf(in.dependents())));
        String note = "Thu nhập tính thuế " + PayrollText.number(taxed)
                + (in.dependents() == 0 ? "" : ", giảm trừ " + in.dependents() + " người phụ thuộc");
        add(lines, PayLineKind.TAX, label, note, progressiveTax(taxed).negate());
    }

    /** Thuế của một tháng, taxed là thu nhập sau mọi khoản giảm trừ. */
    static BigDecimal progressiveTax(BigDecimal taxed) {
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal from = BigDecimal.ZERO;
        for (Bracket bracket : BRACKETS) {
            if (taxed.compareTo(from) <= 0) break;
            BigDecimal to = bracket.limit() == null ? taxed : taxed.min(BigDecimal.valueOf(bracket.limit()));
            tax = tax.add(to.subtract(from).multiply(BigDecimal.valueOf(bracket.percent())));
            from = to;
        }
        return tax.divide(HUNDRED, 0, RoundingMode.HALF_UP);
    }

    /** Lương tháng để đóng bảo hiểm và tính lương giờ: lương cơ bản và các phụ cấp lương. */
    private static BigDecimal monthlyWage(PayInput in) {
        return in.items().stream().filter(PayItem::isPartOfWage).map(PayItem::getAmount).reduce(in.baseSalary(), BigDecimal::add);
    }

    private static void addItems(List<SalaryLine> lines, PayInput in, PayItemKind itemKind, PayLineKind lineKind) {
        in.items().stream().filter(item -> item.getKind() == itemKind).forEach(item ->
                add(lines, lineKind, item.getName(), null, itemKind == PayItemKind.DEDUCTION ? item.getAmount().negate() : item.getAmount()));
    }

    private static void add(List<SalaryLine> lines, PayLineKind kind, String label, String note, BigDecimal amount) {
        if (amount.signum() != 0) {
            lines.add(new SalaryLine(kind, label, note, amount));
        }
    }

    /** kind null là mọi khoản */
    private static BigDecimal sum(List<SalaryLine> lines, PayLineKind kind) {
        return lines.stream().filter(line -> kind == null || line.getKind() == kind).map(SalaryLine::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private static BigDecimal percentage(BigDecimal percent, BigDecimal amount) {
        return amount.multiply(percent).divide(HUNDRED, 0, RoundingMode.HALF_UP);
    }

    private static String percentOf(BigDecimal percent, BigDecimal amount) {
        return PayrollText.number(percent) + "% của " + PayrollText.number(amount);
    }

    private static String hours(BigDecimal hours) {
        return PayrollText.number(hours) + " giờ";
    }

    private static BigDecimal round(BigDecimal amount, PayrollSetting setting) {
        return amount.setScale(scale(setting), RoundingMode.HALF_UP);
    }

    /** Cách tính mới làm tròn từng khoản đến đồng. Cách cũ giữ 2 chữ số, để tính lại tháng cũ vẫn ra số cũ. */
    private static int scale(PayrollSetting setting) {
        return setting.isStatutory() ? 0 : 2;
    }
}
