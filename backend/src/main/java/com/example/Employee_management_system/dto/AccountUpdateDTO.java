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

    /** null là giữ nguyên, chuỗi rỗng là xóa */
    private String email;

    public AccountUpdateDTO(Role role, Boolean enabled, Long employeeId) {
        this(role, enabled, employeeId, null);
    }
}
