package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "contracts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Contract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    private String contractNumber;
    @Enumerated(EnumType.STRING)
    private ContractType type;
    private LocalDate startDate;
    /** Ngày cuối cùng còn hiệu lực, null với hợp đồng không xác định thời hạn */
    private LocalDate endDate;
    /** Ngày chấm dứt thực tế, vẫn còn hiệu lực trong ngày này. Null nếu chưa chấm dứt. */
    private LocalDate terminatedOn;
    private String note;
}
