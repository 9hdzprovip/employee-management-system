package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Các con số trong công thức lương, áp dụng từ effectiveMonth đến khi có mức mới hơn. */
@Entity
@Table(name = "payroll_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class PayrollSetting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String effectiveMonth;
    private BigDecimal standardWorkDays;
    /** Tiền một giờ tăng ca */
    private BigDecimal overtimeRate;
    /** Tiền phạt một ngày nghỉ không phép. Đã bỏ, chỉ khác 0 ở các mức cũ để tính lại tháng đã trả vẫn ra số cũ */
    @Builder.Default
    private BigDecimal absentPenalty = BigDecimal.ZERO;
    private BigDecimal travelAllowance;

    public boolean hasSameValues(PayrollSetting other) {
        return standardWorkDays.compareTo(other.standardWorkDays) == 0
                && overtimeRate.compareTo(other.overtimeRate) == 0
                && absentPenalty.compareTo(other.absentPenalty) == 0
                && travelAllowance.compareTo(other.travelAllowance) == 0;
    }
}
