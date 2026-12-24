package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.ContractType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractDTO {
    @NotNull(message = "Nhân viên không được để trống")
    private Long employeeId;

    @NotBlank(message = "Số hợp đồng không được để trống")
    @Size(max = 50, message = "Số hợp đồng dài tối đa 50 ký tự")
    private String contractNumber;

    @NotNull(message = "Loại hợp đồng không được để trống")
    private ContractType type;

    @NotNull(message = "Ngày bắt đầu không được để trống")
    private LocalDate startDate;

    // Bắt buộc hay phải trống tùy theo loại, ContractService kiểm tra
    private LocalDate endDate;

    // Bỏ trống nghĩa là chưa chấm dứt
    private LocalDate terminatedOn;

    @Size(max = 500, message = "Ghi chú dài tối đa 500 ký tự")
    private String note;
}
