package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

/** Một khoản kèm người nhận, dùng khi thêm cho nhiều người cùng lúc. */
@Getter
@Setter
@NoArgsConstructor
public class EmployeePayItemDTO extends PayItemDTO {

    @NotNull(message = "Nhân viên không được để trống")
    private Long employeeId;
}
