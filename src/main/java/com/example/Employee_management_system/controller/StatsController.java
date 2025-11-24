package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/stats")
public class StatsController {

    private final StatsService statsService;

    // 1) Tổng số nhân viên
    @GetMapping("/employees/total")
    public ResponseEntity<?> getTotalEmployees() {
        return ResponseEntity.ok(
                Map.of("totalEmployees", statsService.getTotalEmployees())
        );
    }

    // 2) Top tăng ca nhiều nhất
    @GetMapping("/attendance/top-overtime")
    public ResponseEntity<?> getTopOvertime(@RequestParam String month) {
        List<AttendanceMonthly> top = statsService.getTopOvertime(month);
        return ResponseEntity.ok(top);
    }

    // 3) Tổng quỹ lương
    @GetMapping("/salary/total")
    public ResponseEntity<?> getTotalSalary(@RequestParam String month) {
        return ResponseEntity.ok(
                Map.of("totalSalary", statsService.getTotalSalary(month))
        );
    }
}