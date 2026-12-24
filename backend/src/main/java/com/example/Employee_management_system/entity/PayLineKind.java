package com.example.Employee_management_system.entity;

/** Loại khoản trên bảng lương. Tên được lưu trong database, nên không đổi tên khi đã phát hành. */
public enum PayLineKind {
    /** Lương theo ngày công */
    WORK,
    OVERTIME,
    ALLOWANCE,
    BONUS,
    /** Tiền phạt nghỉ không phép, chỉ còn ở các tháng cũ */
    PENALTY,
    INSURANCE,
    TAX,
    DEDUCTION
}
