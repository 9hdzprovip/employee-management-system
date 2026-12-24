package com.example.Employee_management_system.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;

/**
 * Các con số trong công thức lương, áp dụng từ effectiveMonth đến khi có mức mới hơn.
 * Mức cũ có overtimeRate: tăng ca theo đơn giá, không trừ bảo hiểm và thuế. Chỉ giữ để tính lại tháng cũ vẫn ra số cũ.
 * Mức mới có overtimeRate null và đủ các hệ số, mức trần, mức giảm trừ.
 */
@Entity
@Table(name = "payroll_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class PayrollSetting {
    private static final List<Function<PayrollSetting, BigDecimal>> VALUES = List.of(
            PayrollSetting::getStandardWorkDays, PayrollSetting::getOvertimeRate, PayrollSetting::getAbsentPenalty,
            PayrollSetting::getTravelAllowance, PayrollSetting::getWeekdayOvertimePercent,
            PayrollSetting::getRestDayOvertimePercent, PayrollSetting::getHolidayOvertimePercent,
            PayrollSetting::getInsuranceCeiling, PayrollSetting::getUnemploymentCeiling,
            PayrollSetting::getPersonalDeduction, PayrollSetting::getDependentDeduction);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String effectiveMonth;
    private BigDecimal standardWorkDays;
    /** Tiền một giờ tăng ca theo cách tính cũ, null ở mức mới */
    private BigDecimal overtimeRate;
    /** Tiền phạt một ngày nghỉ không phép. Đã bỏ, chỉ khác 0 ở các mức cũ để tính lại tháng đã trả vẫn ra số cũ */
    @Builder.Default
    private BigDecimal absentPenalty = BigDecimal.ZERO;
    private BigDecimal travelAllowance;

    /** Phần trăm của lương giờ khi tăng ca ngày thường, ngày nghỉ trong tuần và ngày lễ */
    private BigDecimal weekdayOvertimePercent;
    private BigDecimal restDayOvertimePercent;
    private BigDecimal holidayOvertimePercent;
    /** Lương tối đa để đóng bảo hiểm xã hội và bảo hiểm y tế: 20 lần mức tham chiếu */
    private BigDecimal insuranceCeiling;
    /** Lương tối đa để đóng bảo hiểm thất nghiệp: 20 lần lương tối thiểu vùng */
    private BigDecimal unemploymentCeiling;
    /** Giảm trừ mỗi tháng khi tính thuế thu nhập cá nhân, cho bản thân và cho mỗi người phụ thuộc */
    private BigDecimal personalDeduction;
    private BigDecimal dependentDeduction;

    /** Cách tính mới: tăng ca theo hệ số, có bảo hiểm và thuế */
    @JsonProperty("statutory")
    public boolean isStatutory() {
        return overtimeRate == null;
    }

    public boolean hasSameValues(PayrollSetting other) {
        return VALUES.stream().allMatch(value -> same(value.apply(this), value.apply(other)));
    }

    private static boolean same(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? a == b : a.compareTo(b) == 0;
    }
}
