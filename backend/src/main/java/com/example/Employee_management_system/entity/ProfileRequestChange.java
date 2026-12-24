package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "profile_request_changes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileRequestChange {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long requestId;
    @Enumerated(EnumType.STRING)
    private ProfileField field;
    /** Ngày ghi dạng yyyy-MM-dd. Đã xử lý xong thì các số nhạy cảm chỉ còn 4 số cuối */
    private String newValue;
}
