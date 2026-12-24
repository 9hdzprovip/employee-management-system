package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReinstateDTO {
    @NotNull(message = "Trạng thái không được để trống")
    private EmployeeStatus status;
}
