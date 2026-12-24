package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.ProfileRequestDTO;
import com.example.Employee_management_system.dto.ProfileRequestDecisionDTO;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.ProfileRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Dành cho nhân sự, trả về đủ số giấy tờ của yêu cầu đang chờ. Nhân viên dùng /me/profile-requests. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/profile-requests")
public class ProfileRequestController {

    private final ProfileRequestService profileRequests;
    private final AccountService accountService;

    @GetMapping
    public List<ProfileRequestDTO> getAll() {
        return profileRequests.getAll();
    }

    @GetMapping("/waiting")
    public List<String> getWaitingNames() {
        return profileRequests.getWaitingNames();
    }

    @PostMapping("/{id}/decision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable Long id,
                       @Valid @RequestBody ProfileRequestDecisionDTO dto) {
        Long ownEmployeeId = accountService.getById(principal.getId()).getEmployeeId();
        profileRequests.decide(ownEmployeeId, id, dto, principal.getUsername());
    }
}
