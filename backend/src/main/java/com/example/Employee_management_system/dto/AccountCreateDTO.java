package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.Role;
import jakarta.validation.constraints.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AccountCreateDTO {

    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
            message = "Tên đăng nhập gồm 3–50 ký tự: chữ không dấu, số, dấu chấm, gạch dưới hoặc gạch ngang")
    private String username;

    @NotNull(message = "Mật khẩu không được để trống")
    private String password;

    @NotNull(message = "Quyền không được để trống")
    private Role role;

    private Long employeeId;

    private String email;

    public AccountCreateDTO(String username, String password, Role role, Long employeeId) {
        this(username, password, role, employeeId, null);
    }
}
