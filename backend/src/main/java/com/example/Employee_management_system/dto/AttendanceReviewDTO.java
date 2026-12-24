package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AttendanceDay;

import java.util.List;

/**
 * @param issues      các ngày cần kiểm tra trong tháng
 * @param manualDays  số ngày đã sửa tay
 * @param totalsOnly  tháng chỉ có số tổng nên không sửa được từng ngày
 */
public record AttendanceReviewDTO(List<AttendanceDay> issues, long manualDays, boolean totalsOnly) {
}
