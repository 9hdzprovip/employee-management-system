package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

/** Đơn tăng ca của một ngày. Không sửa được, muốn đổi thì rút đơn và gửi đơn khác. Tình trạng dùng chung với đơn nghỉ phép. */
@Entity
@Table(name = "overtime_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OvertimeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private LocalDate workDate;
    /** Số giờ tối đa được trả, theo nửa giờ. Giờ thực trả còn tùy chấm công */
    private Double hours;
    private String reason;
    @Enumerated(EnumType.STRING)
    private LeaveStatus status;
    private Instant createdAt;
    /** Tên đăng nhập của người duyệt, từ chối hoặc hủy */
    private String decidedBy;
    private Instant decidedAt;
    private String decisionNote;
}
