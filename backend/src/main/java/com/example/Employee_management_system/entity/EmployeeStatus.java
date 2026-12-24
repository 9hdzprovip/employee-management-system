package com.example.Employee_management_system.entity;

public enum EmployeeStatus {
    /** Thử việc */
    PROBATION,
    /** Chính thức */
    ACTIVE,
    /** Đã nghỉ việc. Chỉ đặt qua EmployeeService.resign, vì còn phải khóa tài khoản */
    RESIGNED
}
