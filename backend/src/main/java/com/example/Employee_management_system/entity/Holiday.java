package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "holidays")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Holiday {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "holiday_date")
    private LocalDate date;
    private String name;
    /** Ngày nghỉ bù cho ngày lễ trùng ngày nghỉ trong tuần. Vẫn được nghỉ có lương, nhưng tăng ca tính như ngày nghỉ */
    private boolean compensatory;
}
