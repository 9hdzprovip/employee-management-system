package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.PayrollSettingDTO;
import com.example.Employee_management_system.entity.PayrollSetting;
import com.example.Employee_management_system.service.PayrollSettingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** HR chỉ xem được, quyền sửa của ADMIN được kiểm tra trong SecurityConfig. */
@RestController
@RequestMapping("/payroll-settings")
@RequiredArgsConstructor
public class PayrollSettingController {

    private final PayrollSettingService payrollSettings;

    @GetMapping
    public List<PayrollSetting> getHistory() {
        return payrollSettings.getHistory();
    }

    @GetMapping("/effective")
    public PayrollSetting getEffective(@RequestParam String month) {
        return payrollSettings.settingFor(month);
    }

    @PutMapping
    public PayrollSetting save(@Valid @RequestBody PayrollSettingDTO dto) {
        return payrollSettings.save(dto);
    }

    @DeleteMapping("/{effectiveMonth}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String effectiveMonth) {
        payrollSettings.delete(effectiveMonth);
    }
}
