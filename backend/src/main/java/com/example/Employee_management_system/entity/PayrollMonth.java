package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "payroll_months")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PayrollMonth {
    @Id
    private String month;
    private String closedBy;
    private Instant closedAt;

    public boolean isClosed() {
        return closedAt != null;
    }
}
