package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.util.TextUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Chỉ gửi những gì cần sửa; trường null hoặc để trống nghĩa là giữ nguyên. */
public record ProfileRequestCreateDTO(
        @Size(max = 100, message = "Họ tên dài tối đa 100 ký tự") String name,
        @Past(message = "Ngày sinh phải ở trong quá khứ") LocalDate birthDate,
        @Pattern(regexp = "^[0-9]{9,12}$", message = "Số điện thoại phải từ 9–12 chữ số") String phone,
        @Valid EmployeeProfileDTO profile,
        @Size(max = 300, message = "Lời nhắn tối đa 300 ký tự") String note) {

    public ProfileRequestCreateDTO {
        name = TextUtils.clean(name);
        phone = TextUtils.cleanCode(phone);
        note = TextUtils.clean(note);
        profile = profile == null ? new EmployeeProfileDTO() : profile;
    }
}
