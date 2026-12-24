package com.example.Employee_management_system.security;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.service.AccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

/** Tạo tài khoản quản trị khi hệ thống chưa có ai giữ quyền ADMIN. */
@Slf4j
@Component
@RequiredArgsConstructor
class AdminInitializer implements ApplicationRunner {

    private final AccountRepository accountRepo;
    private final AccountService accountService;

    @Value("${app.admin.username:admin}")
    private String username;
    @Value("${app.admin.password:}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        if (accountRepo.existsByRole(Role.ADMIN)) {
            return;
        }
        boolean generated = password.isBlank();
        String initial = generated ? randomPassword() : password;
        accountService.create(new AccountCreateDTO(username, initial, Role.ADMIN, null));
        if (generated) {
            log.warn("Đã tạo tài khoản quản trị. Tên đăng nhập: {} | Mật khẩu: {} | Hãy đổi mật khẩu sau khi đăng nhập.",
                    username, initial);
        } else {
            log.info("Đã tạo tài khoản quản trị: {}", username);
        }
    }

    private static String randomPassword() {
        byte[] bytes = new byte[12];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
