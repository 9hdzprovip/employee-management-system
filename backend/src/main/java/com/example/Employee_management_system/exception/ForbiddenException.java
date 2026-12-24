package com.example.Employee_management_system.exception;

/** Đã đăng nhập nhưng không có quyền, khi quyền phụ thuộc dữ liệu nên SecurityConfig không kiểm tra được. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String msg) {
        super(msg);
    }
}
