package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.DependentDTO;
import com.example.Employee_management_system.dto.EmployeeProfileDTO;
import com.example.Employee_management_system.entity.Dependent;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.GlobalExceptionHandler;
import com.example.Employee_management_system.service.DependentService;
import com.example.Employee_management_system.service.EmployeeProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dữ liệu cá nhân nhạy cảm, lấy riêng từng người và không gộp vào /employees. */
@RestController
@RequestMapping("/employees/{employeeId}")
@RequiredArgsConstructor
public class EmployeeProfileController {

    private final EmployeeProfileService profileService;
    private final DependentService dependentService;
    private final GlobalExceptionHandler exceptionHandler;

    @GetMapping("/profile")
    public EmployeeProfileDTO getProfile(@PathVariable Long employeeId) {
        return profileService.get(employeeId);
    }

    @PutMapping("/profile")
    public EmployeeProfileDTO replaceProfile(@PathVariable Long employeeId, @Valid @RequestBody EmployeeProfileDTO dto) {
        return profileService.replace(employeeId, dto);
    }

    @GetMapping("/dependents")
    public List<Dependent> getDependents(@PathVariable Long employeeId) {
        return dependentService.getAll(employeeId);
    }

    @PostMapping("/dependents")
    public Dependent createDependent(@PathVariable Long employeeId, @Valid @RequestBody DependentDTO dto) {
        return dependentService.create(employeeId, dto);
    }

    @PutMapping("/dependents/{id}")
    public Dependent updateDependent(@PathVariable Long employeeId, @PathVariable Long id, @Valid @RequestBody DependentDTO dto) {
        return dependentService.update(employeeId, id, dto);
    }

    @DeleteMapping("/dependents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDependent(@PathVariable Long employeeId, @PathVariable Long id) {
        dependentService.delete(employeeId, id);
    }

    /** Thông báo gốc chép lại một phần nội dung gửi lên, có thể là số giấy tờ. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> handleUnreadable() {
        return exceptionHandler.handleBadRequest(new BadRequestException("Dữ liệu gửi lên không đúng định dạng"));
    }
}
