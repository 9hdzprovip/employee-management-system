package com.example.Employee_management_system.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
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
    /** Các thứ làm việc đã dùng khi chốt, giữ lại cả khi mở lại. Null nếu chưa chốt lần nào, xem WorkSchedule.workingDays */
    @JsonIgnore
    private String workingDays;

    public boolean isClosed() {
        return closedAt != null;
    }
}
