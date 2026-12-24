package com.example.Employee_management_system.dto;

/**
 * Phép năm của một người trong một năm, tính bằng ngày.
 *
 * @param allowance số phép được hưởng
 * @param custom    số phép do nhân sự đặt riêng, không phải tự tính
 * @param used      đã trừ cho đơn được duyệt, không tính ngày lễ và ngày thực ra vẫn đi làm
 * @param pending   nằm trong các đơn đang chờ duyệt
 */
public record LeaveBalanceDTO(Long employeeId, int year, int allowance, boolean custom, int used, int pending) {

    /** Âm khi nhân sự giảm số phép sau khi đã duyệt đơn. */
    public int getRemaining() {
        return allowance - used;
    }
}
