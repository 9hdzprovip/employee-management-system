package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.LeaveCancelDTO;
import com.example.Employee_management_system.dto.LeaveDecisionDTO;
import com.example.Employee_management_system.dto.OvertimeRequestDTO;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.OvertimeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dành cho nhân sự. Nhân viên dùng /me/overtime, trưởng phòng dùng /team/overtime. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/overtime")
public class OvertimeController {

    private final OvertimeService overtimeService;
    private final AccountService accountService;

    @GetMapping
    public List<OvertimeRequestDTO> getAll(@RequestParam int year) {
        return overtimeService.getAll(year);
    }

    @PostMapping("/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                       @Valid @RequestBody LeaveDecisionDTO dto) {
        Long ownEmployeeId = accountService.getById(principal.getId()).getEmployeeId();
        overtimeService.decideAsHr(ownEmployeeId, id, dto, principal.getUsername());
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                       @Valid @RequestBody LeaveCancelDTO dto) {
        overtimeService.cancelAsHr(id, dto.note(), principal.getUsername());
    }
}
