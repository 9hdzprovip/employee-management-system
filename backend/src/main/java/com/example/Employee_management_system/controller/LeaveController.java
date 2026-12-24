package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.*;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.LeaveService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dành cho nhân sự. Nhân viên dùng /me/leave, trưởng phòng dùng /team/leave. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/leave")
public class LeaveController {

    private final LeaveService leaveService;
    private final AccountService accountService;

    @GetMapping
    public List<LeaveRequestDTO> getAll(@RequestParam int year) {
        return leaveService.getAll(year);
    }

    @PostMapping("/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                       @Valid @RequestBody LeaveDecisionDTO dto) {
        Long ownEmployeeId = accountService.getById(principal.getId()).getEmployeeId();
        leaveService.decideAsHr(ownEmployeeId, id, dto, principal.getUsername());
    }

    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                       @Valid @RequestBody LeaveCancelDTO dto) {
        leaveService.cancelAsHr(id, dto.note(), principal.getUsername());
    }

    @GetMapping("/balances")
    public List<LeaveBalanceDTO> getBalances(@RequestParam int year) {
        return leaveService.getBalances(year);
    }

    @PutMapping("/allowances")
    public LeaveBalanceDTO setAllowance(@Valid @RequestBody LeaveAllowanceDTO dto) {
        return leaveService.setAllowance(dto);
    }
}
