package com.example.Employee_management_system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PasswordDTO {

    /** Chỉ dùng khi tự đổi mật khẩu, bỏ trống khi quản trị viên đặt lại */
    private String currentPassword;

    @NotNull(message = "Mật khẩu mới không được để trống")
    private String newPassword;
}
