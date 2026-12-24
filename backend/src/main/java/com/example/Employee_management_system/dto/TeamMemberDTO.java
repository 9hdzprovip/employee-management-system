package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.EmployeeStatus;

import java.time.LocalDate;

/** Những gì trưởng phòng được biết về người trong phòng. Không thêm lương, giấy tờ, tài khoản ngân hàng hay hợp đồng. */
public record TeamMemberDTO(Long id, String name, String position, Long departmentId, String departmentName,
                            LocalDate hireDate, EmployeeStatus status, LocalDate lastWorkDate) {
}
