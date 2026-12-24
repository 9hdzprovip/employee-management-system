package com.example.Employee_management_system.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

import java.math.BigDecimal;

/** Một khoản trên bảng lương của một người. Khoản trừ có số tiền âm. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalaryLine {
    @Enumerated(EnumType.STRING)
    private PayLineKind kind;
    private String label;
    /** Cách tính, null nếu không có gì để giải thích hoặc bảng lương tính từ trước khi có từng khoản */
    private String note;
    private BigDecimal amount;

    /** Không so cách tính, vì chỉ số tiền và tên khoản mới làm bảng lương khác đi. */
    public boolean isSameAs(SalaryLine other) {
        return kind == other.kind && label.equals(other.label) && amount.compareTo(other.amount) == 0;
    }
}
