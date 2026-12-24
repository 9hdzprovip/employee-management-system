package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Một link đặt lại mật khẩu còn dùng được. Chỉ lưu mã băm của token. */
@Entity
@Table(name = "password_resets")
@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PasswordReset {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long accountId;
    private String tokenHash;
    private Instant createdAt;
    private Instant expiresAt;
}
