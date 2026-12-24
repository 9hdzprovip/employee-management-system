package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.Role;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccountUpdateDTO {

    @NotNull(message = "Quyền không được để trống")
    private Role role;

    @NotNull(message = "Trạng thái không được để trống")
    private Boolean enabled;

    private Long employeeId;
}
