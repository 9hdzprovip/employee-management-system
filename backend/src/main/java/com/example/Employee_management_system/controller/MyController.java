package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.LeaveRequestCreateDTO;
import com.example.Employee_management_system.dto.LeaveRequestDTO;
import com.example.Employee_management_system.dto.MyAttendanceDayDTO;
import com.example.Employee_management_system.dto.MyLeaveDTO;
import com.example.Employee_management_system.dto.OvertimeRequestCreateDTO;
import com.example.Employee_management_system.dto.OvertimeRequestDTO;
import com.example.Employee_management_system.dto.ProfileRequestCreateDTO;
import com.example.Employee_management_system.dto.ProfileRequestDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Dependent;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AttendanceService;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.DependentService;
import com.example.Employee_management_system.service.EmployeeProfileService;
import com.example.Employee_management_system.service.EmployeeService;
import com.example.Employee_management_system.service.LeaveService;
import com.example.Employee_management_system.service.OvertimeService;
import com.example.Employee_management_system.service.PayrollExportService;
import com.example.Employee_management_system.service.ProfileRequestService;
import com.example.Employee_management_system.service.SalaryService;
import com.example.Employee_management_system.exception.NotFoundException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
    private final LeaveService leaveService;
    private final OvertimeService overtimeService;
    private final ProfileRequestService profileRequests;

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

    /** Giấy tờ và tài khoản ngân hàng, đã che số. Muốn sửa thì gửi yêu cầu qua /me/profile-requests. */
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

    /** Số phép còn lại và các đơn của một năm. */
    @GetMapping("/leave")
    public MyLeaveDTO leave(@AuthenticationPrincipal AccountPrincipal principal, @RequestParam int year) {
        return leaveService.getOwn(employeeId(principal), year);
    }

    @PostMapping("/leave")
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveRequestDTO submitLeave(@AuthenticationPrincipal AccountPrincipal principal,
                                       @Valid @RequestBody LeaveRequestCreateDTO dto) {
        return leaveService.submit(employeeId(principal), dto);
    }

    @PostMapping("/leave/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdrawLeave(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id) {
        leaveService.withdraw(employeeId(principal), id, principal.getUsername());
    }

    @GetMapping("/overtime")
    public List<OvertimeRequestDTO> overtime(@AuthenticationPrincipal AccountPrincipal principal, @RequestParam int year) {
        return overtimeService.getOwn(employeeId(principal), year);
    }

    @PostMapping("/overtime")
    @ResponseStatus(HttpStatus.CREATED)
    public OvertimeRequestDTO submitOvertime(@AuthenticationPrincipal AccountPrincipal principal,
                                             @Valid @RequestBody OvertimeRequestCreateDTO dto) {
        return overtimeService.submit(employeeId(principal), dto);
    }

    @PostMapping("/overtime/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdrawOvertime(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id) {
        overtimeService.withdraw(employeeId(principal), id, principal.getUsername());
    }

    @GetMapping("/profile-requests")
    public List<ProfileRequestDTO> profileRequests(@AuthenticationPrincipal AccountPrincipal principal) {
        return profileRequests.getOwn(employeeId(principal));
    }

    @PostMapping("/profile-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ProfileRequestDTO submitProfileRequest(@AuthenticationPrincipal AccountPrincipal principal,
                                                  @Valid @RequestBody ProfileRequestCreateDTO dto) {
        return profileRequests.submit(employeeId(principal), dto);
    }

    @PostMapping("/profile-requests/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdrawProfileRequest(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id) {
        profileRequests.withdraw(employeeId(principal), id, principal.getUsername());
    }

    private Long employeeId(AccountPrincipal principal) {
        Long employeeId = accountService.getById(principal.getId()).getEmployeeId();
        if (employeeId == null) {
            throw new NotFoundException("Tài khoản này chưa gắn với nhân viên nào");
        }
        return employeeId;
    }
}
