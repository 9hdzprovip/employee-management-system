package com.example.Employee_management_system.dto;

import com.example.Employee_management_system.entity.AuditLog;

import java.util.List;

/** Một trang nhật ký. total: số dòng khớp bộ lọc trên mọi trang; page đếm từ 0. */
public record AuditLogPageDTO(List<AuditLog> items, long total, int page, int size) {
}
