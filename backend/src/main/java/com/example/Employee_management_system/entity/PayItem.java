package com.example.Employee_management_system.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Phụ cấp, thưởng hoặc khấu trừ của một người, tính mỗi tháng từ startMonth đến hết endMonth (null là chưa kết thúc). */
@Entity
@Table(name = "pay_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class PayItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long employeeId;
    @Enumerated(EnumType.STRING)
    private PayItemKind kind;
    private String name;
    private BigDecimal amount;
    private String startMonth;
    private String endMonth;
    /** Có tính vào thu nhập chịu thuế */
    private boolean taxable;
    /** Phụ cấp lương trả đều theo công việc: tính vào lương đóng bảo hiểm và lương giờ tăng ca */
    private boolean partOfWage;
}
