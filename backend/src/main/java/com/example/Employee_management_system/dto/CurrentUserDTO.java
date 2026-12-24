package com.example.Employee_management_system.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * Tài khoản đang đăng nhập, các trường của account nằm cùng cấp với managesTeam trong JSON.
 *
 * @param managesTeam đang là trưởng của ít nhất một phòng ban. Chỉ để giao diện hiện hay ẩn trang.
 */
public record CurrentUserDTO(@JsonUnwrapped AccountResponseDTO account, boolean managesTeam) {
}
