package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** Người phụ thuộc, được giảm trừ từ startMonth đến hết endMonth (rỗng nghĩa là chưa kết thúc). */
@Entity
@Table(name = "dependents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class Dependent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String name;
    @Enumerated(EnumType.STRING)
    private Relationship relationship;
    private LocalDate birthDate;
    /** Mã số thuế 10 chữ số hoặc số định danh 12 chữ số */
    private String taxCode;
    private String startMonth;
    private String endMonth;
}
