package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.PayrollExportService;
import com.example.Employee_management_system.service.SalaryService;
import com.example.Employee_management_system.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dữ liệu của chính người đang đăng nhập. Mã nhân viên lấy từ tài khoản, không nhận từ request. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/me")
public class MyController {

    private final AccountService accountService;
    private final EmployeeService employeeService;
    private final AttendanceService attendanceService;
    private final SalaryService salaryService;
    private final PayrollExportService payrollExport;

    @GetMapping("/profile")
    public EmployeeResponseDTO profile(@AuthenticationPrincipal AccountPrincipal principal) {
        return employeeService.getEmployeeById(employeeId(principal));
    }

    @GetMapping("/attendance")
    public List<AttendanceMonthly> attendance(@AuthenticationPrincipal AccountPrincipal principal) {
        return attendanceService.getAttendanceByEmployee(employeeId(principal));
    }

    @GetMapping("/salary")
    public List<SalaryMonthly> salary(@AuthenticationPrincipal AccountPrincipal principal) {
        return salaryService.getSalaryByEmployee(employeeId(principal));
    }

    @GetMapping("/payslip")
    public ResponseEntity<byte[]> payslip(@AuthenticationPrincipal AccountPrincipal principal, @RequestParam String month) {
        return payrollExport.payslip(employeeId(principal), month).toResponse();
    }

    private Long employeeId(AccountPrincipal principal) {
        Long employeeId = accountService.getById(principal.getId()).getEmployeeId();
        if (employeeId == null) {
            throw new NotFoundException("Tài khoản này chưa gắn với nhân viên nào");
        }
        return employeeId;
    }
}
