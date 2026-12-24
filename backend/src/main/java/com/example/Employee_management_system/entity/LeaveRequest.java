package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** Đơn nghỉ phép năm, nghỉ cả ngày. Ngày của đơn không sửa được, muốn đổi thì rút đơn và gửi đơn khác. */
@Entity
@Table(name = "leave_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LeaveRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private LocalDate fromDate;
    private LocalDate toDate;
    private String reason;
    @Enumerated(EnumType.STRING)
    private LeaveStatus status;
    private Instant createdAt;
    /** Tên đăng nhập của người duyệt, từ chối hoặc hủy */
    private String decidedBy;
    private Instant decidedAt;
    private String decisionNote;
}
