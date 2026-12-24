package com.example.Employee_management_system.mail;

/**
 * Báo cho chủ tài khoản biết mật khẩu hoặc email vừa đổi, để họ phát hiện nếu không phải mình làm.
 *
 * @param to null là tài khoản chưa có email
 */
public record SecurityNotice(String to, String username, String what) {
}
