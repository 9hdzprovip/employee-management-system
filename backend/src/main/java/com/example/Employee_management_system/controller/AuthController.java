package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.CurrentUserDTO;
import com.example.Employee_management_system.dto.PasswordDTO;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.TeamAccessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

// POST /auth/login và /auth/logout do Spring Security xử lý, xem SecurityConfig
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    private final AccountService accountService;
    private final TeamAccessService teamAccess;

    @GetMapping("/me")
    public CurrentUserDTO me(@AuthenticationPrincipal AccountPrincipal principal) {
        return new CurrentUserDTO(accountService.getById(principal.getId()), teamAccess.managesAnyDepartment(principal.getId()));
    }

    // Sau khi đổi, mọi session của tài khoản đều hết hiệu lực, kể cả session này
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal AccountPrincipal principal,
                               @Valid @RequestBody PasswordDTO dto) {
        accountService.changeOwnPassword(principal.getId(), dto.getCurrentPassword(), dto.getNewPassword());
    }
}
