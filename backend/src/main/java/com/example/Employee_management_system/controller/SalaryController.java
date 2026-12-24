package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.entity.EmployerCost;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.service.PayrollExportService;
import com.example.Employee_management_system.service.PayrollMonthService;
import com.example.Employee_management_system.service.SalaryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/salary")
public class SalaryController {

    private final SalaryService salaryService;
    private final PayrollMonthService payrollMonths;
    private final PayrollExportService payrollExport;

    @PostMapping("/calculate")
    public ResponseEntity<?> calculateSalary(@RequestParam String month) {
        salaryService.calculateSalaryMonthly(month);
        return ResponseEntity.ok("Tính lương tháng " + month + " thành công!");
    }

    @GetMapping("/status")
    public PayrollMonth getStatus(@RequestParam String month) {
        return payrollMonths.get(month);
    }

    @PostMapping("/close")
    public PayrollMonth close(@RequestParam String month, @RequestParam BigDecimal total, Principal principal) {
        return salaryService.close(month, total, principal.getName());
    }

    @PostMapping("/reopen")
    public PayrollMonth reopen(@RequestParam String month) {
        return payrollMonths.reopen(month);
    }

    @GetMapping
    public ResponseEntity<List<SalaryMonthly>> getSalary(@RequestParam String month) {
        return ResponseEntity.ok(salaryService.getSalaryByMonth(month));
    }

    /** Bảo hiểm và kinh phí công đoàn công ty đóng, theo mã nhân viên */
    @GetMapping("/employer-costs")
    public Map<Long, List<EmployerCost>> getEmployerCosts(@RequestParam String month) {
        return salaryService.getEmployerCosts(month);
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam String month) {
        return payrollExport.workbook(month).toResponse();
    }

    @GetMapping("/payslip")
    public ResponseEntity<byte[]> payslip(@RequestParam String month, @RequestParam Long employeeId) {
        return payrollExport.payslip(employeeId, month).toResponse();
    }
}