package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.MyAttendanceDayDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Dependent;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.DependentService;
import com.example.Employee_management_system.service.EmployeeProfileService;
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
    private final EmployeeProfileService profileService;
    private final DependentService dependentService;
    private final PayrollExportService payrollExport;

    @GetMapping("/profile")
    public EmployeeResponseDTO profile(@AuthenticationPrincipal AccountPrincipal principal) {
        return employeeService.getEmployeeById(employeeId(principal));
    }

    @GetMapping("/attendance")
    public List<AttendanceMonthly> attendance(@AuthenticationPrincipal AccountPrincipal principal) {
        return attendanceService.getAttendanceByEmployee(employeeId(principal));
    }

    @GetMapping("/attendance/days")
    public List<MyAttendanceDayDTO> attendanceDays(@AuthenticationPrincipal AccountPrincipal principal,
                                                   @RequestParam String month) {
        return attendanceService.getDays(employeeId(principal), month).stream().map(MyAttendanceDayDTO::from).toList();
    }

    @GetMapping("/salary")
    public List<SalaryMonthly> salary(@AuthenticationPrincipal AccountPrincipal principal) {
        return salaryService.getSalaryByEmployee(employeeId(principal));
    }

    /** Giấy tờ và tài khoản ngân hàng, đã che số. Muốn sửa thì báo bộ phận nhân sự. */
    @GetMapping("/personal-info")
    public EmployeeProfileDTO personalInfo(@AuthenticationPrincipal AccountPrincipal principal) {
        return profileService.getMasked(employeeId(principal));
    }

    @GetMapping("/dependents")
    public List<Dependent> dependents(@AuthenticationPrincipal AccountPrincipal principal) {
        return dependentService.getAllMasked(employeeId(principal));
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
