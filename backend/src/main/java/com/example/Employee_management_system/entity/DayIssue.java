package com.example.Employee_management_system.entity;

/** Lý do một ngày công cần nhân sự kiểm tra. Mỗi ngày chỉ có một lý do, xếp theo thứ tự ưu tiên. */
public enum DayIssue {
    /** Chỉ chấm một lần */
    MISSING_PUNCH,
    /** Ngày làm việc mà không chấm lần nào */
    NO_PUNCH,
    /** Đi làm vào ngày nghỉ trong tuần */
    REST_DAY,
    /** Về muộn, có thể là tăng ca */
    OVERTIME
}
