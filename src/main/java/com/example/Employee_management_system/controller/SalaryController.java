package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.service.SalaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/salary")
public class SalaryController {

    private final SalaryService salaryService;

    @PostMapping("/calculate")
    public ResponseEntity<?> calculateSalary(@RequestParam String month) {
        salaryService.calculateSalaryMonthly(month);
        return ResponseEntity.ok("Tính lương tháng " + month + " thành công!");
    }

    @GetMapping
    public ResponseEntity<List<SalaryMonthly>> getSalary(@RequestParam String month) {
        return ResponseEntity.ok(salaryService.getSalaryByMonth(month));
    }
}