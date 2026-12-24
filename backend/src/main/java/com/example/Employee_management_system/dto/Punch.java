package com.example.Employee_management_system.dto;

import java.time.LocalDateTime;

/** Một lần chấm công đọc từ file của máy. row: số dòng trong file, để báo lỗi. */
public record Punch(String code, LocalDateTime at, int row) {
}
