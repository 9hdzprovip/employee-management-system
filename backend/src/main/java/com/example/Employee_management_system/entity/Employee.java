package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Table(name = "employees")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String gender;
    private LocalDate birthDate;
    private String phone;
    private String position;
    private Long departmentId;
    private LocalDate hireDate;
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private EmployeeStatus status = EmployeeStatus.ACTIVE;
    private LocalDate lastWorkDate;
    /** Số trên máy chấm công, đã chuẩn hóa. Để trống thì máy dùng mã nhân viên. */
    private String attendanceCode;

    /** Máy chấm công thường thêm số 0 ở đầu: "00005" và "5" là một người. */
    public static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT).replaceFirst("^0+(?=.)", "");
    }

    /** Từ ngày vào làm đến hết ngày làm việc cuối cùng */
    public boolean isEmployedOn(LocalDate date) {
        return !date.isBefore(hireDate) && (lastWorkDate == null || !date.isAfter(lastWorkDate));
    }
}
