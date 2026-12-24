package com.example.Employee_management_system.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.List;

/** Các thao tác được ghi nhật ký. Tên được lưu trong database, nên không đổi tên hay bỏ đi khi đã phát hành. */
@Getter
@RequiredArgsConstructor
public enum AuditAction {
    BASE_SALARY_ADDED(Group.BASE_SALARY),
    BASE_SALARY_CHANGED(Group.BASE_SALARY),
    BASE_SALARY_DELETED(Group.BASE_SALARY),

    PAYROLL_SETTING_ADDED(Group.PAYROLL_SETTING),
    PAYROLL_SETTING_CHANGED(Group.PAYROLL_SETTING),
    PAYROLL_SETTING_DELETED(Group.PAYROLL_SETTING),

    ATTENDANCE_IMPORTED(Group.PAYROLL),
    ATTENDANCE_DAY_CHANGED(Group.PAYROLL),
    ATTENDANCE_DAY_CONFIRMED(Group.PAYROLL),
    ATTENDANCE_DAY_DELETED(Group.PAYROLL),
    LEAVE_APPROVED(Group.PAYROLL),
    /** Hủy đơn đã duyệt. Rút đơn đang chờ không làm đổi gì nên không ghi */
    LEAVE_CANCELLED(Group.PAYROLL),
    LEAVE_ALLOWANCE_CHANGED(Group.PAYROLL),
    /** Phụ cấp, thưởng, khấu trừ của một người */
    PAY_ITEM_ADDED(Group.PAYROLL),
    PAY_ITEM_CHANGED(Group.PAYROLL),
    PAY_ITEM_DELETED(Group.PAYROLL),
    HOLIDAY_ADDED(Group.PAYROLL),
    HOLIDAY_CHANGED(Group.PAYROLL),
    HOLIDAY_DELETED(Group.PAYROLL),
    DEPENDENT_ADDED(Group.PAYROLL),
    DEPENDENT_CHANGED(Group.PAYROLL),
    DEPENDENT_DELETED(Group.PAYROLL),
    OVERTIME_APPROVED(Group.PAYROLL),
    /** Chỉ ghi khi hủy đơn đã duyệt, như đơn nghỉ phép */
    OVERTIME_CANCELLED(Group.PAYROLL),
    PAYROLL_CALCULATED(Group.PAYROLL),
    PAYROLL_CLOSED(Group.PAYROLL),
    PAYROLL_REOPENED(Group.PAYROLL),

    /** Nhân viên xin sửa, nhân sự duyệt. Chỉ ghi tên các thông tin được sửa */
    PROFILE_REQUEST_APPROVED(Group.PROFILE),

    ACCOUNT_CREATED(Group.ACCESS),
    ACCOUNT_ROLE_CHANGED(Group.ACCESS),
    ACCOUNT_LOCKED(Group.ACCESS),
    ACCOUNT_UNLOCKED(Group.ACCESS),
    ACCOUNT_LINK_CHANGED(Group.ACCESS),
    ACCOUNT_PASSWORD_RESET(Group.ACCESS),
    /** Chủ tài khoản tự đổi */
    ACCOUNT_PASSWORD_CHANGED(Group.ACCESS),
    /** Chủ tài khoản đặt lại bằng link gửi qua email */
    ACCOUNT_PASSWORD_RECOVERED(Group.ACCESS),
    ACCOUNT_EMAIL_CHANGED(Group.ACCESS),
    ACCOUNT_DELETED(Group.ACCESS),
    DEPARTMENT_MANAGER_CHANGED(Group.ACCESS);

    /** Nhóm để lọc trên giao diện */
    public enum Group {
        BASE_SALARY,
        PAYROLL_SETTING,
        /** Chấm công và bảng lương của từng tháng */
        PAYROLL,
        /** Thông tin cá nhân của nhân viên */
        PROFILE,
        /** Tài khoản và quyền */
        ACCESS;

        public List<AuditAction> actions() {
            return Arrays.stream(AuditAction.values()).filter(action -> action.group == this).toList();
        }
    }

    private final Group group;
}
