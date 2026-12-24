package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.Role;
import lombok.*;

@Getter
@AllArgsConstructor
public class AccountResponseDTO {
    private Long id;
    private String username;
    private Role role;
    private boolean enabled;
    private Long employeeId;
    private String employeeName;
    private String email;
}
