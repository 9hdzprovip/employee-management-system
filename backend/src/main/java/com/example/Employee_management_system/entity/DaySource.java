package com.example.Employee_management_system.entity;

public enum DaySource {
    /** File Excel đã tổng hợp */
    EXCEL,
    /** Tính từ các lần chấm trên máy */
    MACHINE,
    /** Nhân sự sửa tay. Nhập lại từ máy không ghi đè */
    MANUAL,
    /** Nghỉ phép theo đơn đã duyệt */
    REQUEST
}
