package com.example.Employee_management_system.entity;

public enum Role {
    /** Toàn quyền, gồm quản lý tài khoản */
    ADMIN,
    /** Quản lý nhân viên, chấm công, lương, thống kê */
    HR,
    /** Chỉ xem dữ liệu của chính mình */
    EMPLOYEE
}
