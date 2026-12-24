package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "attendance_days")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceDay {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private LocalDate workDate;
    @Enumerated(EnumType.STRING)
    private AttendanceStatus status;
    @Builder.Default
    private Double overtimeHours = 0.0;
    private LocalTime checkIn;
    private LocalTime checkOut;
    /** Số phút đi muộn, về sớm khi vượt mức cho phép. Chỉ để xem, không trừ lương. */
    @Builder.Default
    private Integer lateMinutes = 0;
    @Builder.Default
    private Integer earlyMinutes = 0;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private DaySource source = DaySource.EXCEL;
    @Enumerated(EnumType.STRING)
    private DayIssue issue;
    private String note;
    /** Người sửa tay hoặc xác nhận ngày này */
    private String editedBy;
}
