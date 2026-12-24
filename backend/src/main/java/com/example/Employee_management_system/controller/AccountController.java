package com.example.Employee_management_system.controller;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountResponseDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.dto.PasswordDTO;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public List<AccountResponseDTO> getAll() {
        return accountService.getAll();
    }

    @PostMapping
    public AccountResponseDTO create(@Valid @RequestBody AccountCreateDTO dto) {
        return accountService.create(dto);
    }

    @PutMapping("/{id}")
    public AccountResponseDTO update(@PathVariable Long id, @Valid @RequestBody AccountUpdateDTO dto,
                                     @AuthenticationPrincipal AccountPrincipal principal) {
        return accountService.update(id, dto, principal.getId());
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordDTO dto) {
        accountService.resetPassword(id, dto.getNewPassword());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal AccountPrincipal principal) {
        accountService.delete(id, principal.getId());
    }
}
