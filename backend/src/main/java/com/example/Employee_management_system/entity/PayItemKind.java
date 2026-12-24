package com.example.Employee_management_system.entity;

/** Khoản cộng hoặc trừ riêng của một người. Tên được lưu trong database. */
public enum PayItemKind {
    ALLOWANCE,
    BONUS,
    /** Trừ sau thuế, ví dụ tiền tạm ứng */
    DEDUCTION
}
