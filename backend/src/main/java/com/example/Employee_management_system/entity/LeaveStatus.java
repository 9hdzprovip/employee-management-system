package com.example.Employee_management_system.entity;

public enum LeaveStatus {
    PENDING,
    APPROVED,
    REJECTED,
    /** Người gửi rút lại, hoặc nhân sự hủy đơn đã duyệt */
    CANCELLED
}
