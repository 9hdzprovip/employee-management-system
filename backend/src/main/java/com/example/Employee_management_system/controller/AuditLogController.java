package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.AuditLogPageDTO;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** Chỉ đọc. Nhật ký do các service tự ghi, không có đường dẫn để sửa hay xóa. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/audit-logs")
public class AuditLogController {

    private final AuditService auditService;

    @GetMapping
    public AuditLogPageDTO search(
            @RequestParam(required = false) AuditAction.Group group,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return auditService.search(group, from, to, page, size);
    }
}
