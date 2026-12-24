package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Yêu cầu sửa thông tin cá nhân. Không sửa được sau khi gửi, muốn đổi thì rút lại và gửi yêu cầu khác. */
@Entity
@Table(name = "profile_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String note;
    @Enumerated(EnumType.STRING)
    private ProfileRequestStatus status;
    private Instant createdAt;
    /** Tên đăng nhập của người duyệt, từ chối hoặc rút */
    private String decidedBy;
    private Instant decidedAt;
    private String decisionNote;
}
