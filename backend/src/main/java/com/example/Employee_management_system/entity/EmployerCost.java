package com.example.Employee_management_system.entity;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

import java.math.BigDecimal;

/** Một khoản công ty đóng thêm cho một người, không trừ vào lương của họ. Số tiền luôn dương. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EmployerCost {
    @Enumerated(EnumType.STRING)
    private EmployerCostKind kind;
    private String label;
    private String note;
    private BigDecimal amount;

    public boolean isSameAs(EmployerCost other) {
        return kind == other.kind && label.equals(other.label) && amount.compareTo(other.amount) == 0;
    }
}
