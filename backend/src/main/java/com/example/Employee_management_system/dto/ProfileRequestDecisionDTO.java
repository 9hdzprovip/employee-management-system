package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.util.TextUtils;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param note bắt buộc khi từ chối */
public record ProfileRequestDecisionDTO(
        @NotNull(message = "Chọn duyệt hoặc từ chối") Boolean approve,
        @Size(max = 300, message = "Ghi chú tối đa 300 ký tự") String note) {

    public ProfileRequestDecisionDTO {
        note = TextUtils.clean(note);
    }
}
