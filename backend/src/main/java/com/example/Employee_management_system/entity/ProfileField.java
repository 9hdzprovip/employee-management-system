package com.example.Employee_management_system.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Thông tin nhân viên được xin sửa. Tên được lưu trong database, nên không đổi tên khi đã phát hành. */
@Getter
@RequiredArgsConstructor
public enum ProfileField {
    NAME("họ tên", false),
    BIRTH_DATE("ngày sinh", false),
    PHONE("số điện thoại", false),
    EMAIL("email", false),
    CITIZEN_ID("số CCCD", true),
    CITIZEN_ID_ISSUE_DATE("ngày cấp CCCD", false),
    CITIZEN_ID_ISSUE_PLACE("nơi cấp CCCD", false),
    TAX_CODE("mã số thuế", true),
    BANK_NAME("ngân hàng", false),
    BANK_ACCOUNT_NUMBER("số tài khoản", true),
    BANK_ACCOUNT_HOLDER("chủ tài khoản", false);

    /** Dùng trong nhật ký */
    private final String label;
    /** Nhân viên chỉ thấy 4 số cuối, và yêu cầu đã xử lý chỉ giữ 4 số cuối */
    private final boolean sensitive;
}
