package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

@Entity
@Immutable
@Table(name = "audit_logs")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Instant createdAt;
    /** Trống nếu hệ thống tự làm. Tài khoản này có thể đã bị xóa. */
    private Long actorId;
    private String actorUsername;
    @Enumerated(EnumType.STRING)
    private AuditAction action;
    private String targetId;
    private String target;
    private String description;
}
