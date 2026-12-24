package com.example.Employee_management_system.entity;

/** Lý do một ngày công cần nhân sự kiểm tra. Mỗi ngày chỉ có một lý do, xếp theo thứ tự ưu tiên. */
public enum DayIssue {
    /** Chỉ chấm một lần */
    MISSING_PUNCH,
    /** Ngày làm việc mà không chấm lần nào */
    NO_PUNCH,
    /** Đi làm vào ngày nghỉ trong tuần */
    REST_DAY,
    /** Về muộn mà không có đơn tăng ca được duyệt */
    OVERTIME,
    /** Đi làm vào ngày có đơn nghỉ phép đã duyệt */
    LEAVE_CONFLICT,
    /** File ghi nghỉ có phép nhưng không có đơn */
    LEAVE_NO_REQUEST,
    /** File ghi giờ tăng ca nhiều hơn số giờ được duyệt */
    OVERTIME_NO_REQUEST
}
