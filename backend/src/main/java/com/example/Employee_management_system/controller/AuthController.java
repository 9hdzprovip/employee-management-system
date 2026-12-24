package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.AccountEmailDTO;
import com.example.Employee_management_system.dto.CurrentUserDTO;
import com.example.Employee_management_system.dto.ForgotPasswordDTO;
import com.example.Employee_management_system.dto.PasswordDTO;
import com.example.Employee_management_system.dto.PasswordResetDTO;
import com.example.Employee_management_system.mail.Mailer;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import com.example.Employee_management_system.service.PasswordResetService;
import com.example.Employee_management_system.service.TeamAccessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

// POST /auth/login và /auth/logout do Spring Security xử lý, xem SecurityConfig
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
public class AuthController {

    private final AccountService accountService;
    private final TeamAccessService teamAccess;
    private final PasswordResetService passwordResets;
    private final Mailer mailer;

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

    @PutMapping("/email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeEmail(@AuthenticationPrincipal AccountPrincipal principal, @RequestBody AccountEmailDTO dto) {
        accountService.changeOwnEmail(principal.getId(), dto.currentPassword(), dto.email());
    }

    // Ba đường dẫn dưới đây gọi được khi chưa đăng nhập

    /** Hệ thống có gửi được thư không, để giao diện biết có nên mời người dùng đặt lại mật khẩu qua email. */
    @GetMapping("/mail")
    public Map<String, Boolean> mail() {
        return Map.of("enabled", mailer.isEnabled());
    }

    /** Luôn trả lời giống nhau, để không lộ tài khoản nào tồn tại. */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordDTO dto) {
        passwordResets.sendLink(dto.username());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody PasswordResetDTO dto) {
        passwordResets.reset(dto.token(), dto.newPassword());
    }
}
