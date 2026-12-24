package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

/** Giấy tờ và tài khoản ngân hàng của nhân viên. Dữ liệu nhạy cảm, không trả về cùng danh sách nhân viên. */
@Entity
@Table(name = "employee_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployeeProfile {
    @Id
    private Long employeeId;
    private String email;
    private String citizenId;
    private LocalDate citizenIdIssueDate;
    private String citizenIdIssuePlace;
    private String bankName;
    private String bankAccountNumber;
    private String bankAccountHolder;
    private String taxCode;
}
