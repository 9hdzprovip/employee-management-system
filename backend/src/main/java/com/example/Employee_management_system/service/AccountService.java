package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountResponseDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    // Giới hạn của BCrypt, tính theo byte
    private static final int MAX_PASSWORD_BYTES = 72;

    private final AccountRepository accountRepo;
    private final EmployeeRepository employeeRepo;
    private final PasswordEncoder passwordEncoder;

    public List<AccountResponseDTO> getAll() {
        List<Account> accounts = accountRepo.findAllByOrderByIdAsc();
        List<Long> employeeIds = accounts.stream().map(Account::getEmployeeId).filter(Objects::nonNull).toList();
        Map<Long, String> names = employeeRepo.findAllById(employeeIds).stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getName));
        return accounts.stream()
                .map(a -> toResponse(a, a.getEmployeeId() == null ? null : names.get(a.getEmployeeId())))
                .toList();
    }

    public AccountResponseDTO getById(Long id) {
        return toResponse(find(id));
    }

    @Transactional
    public AccountResponseDTO create(AccountCreateDTO dto) {
        String username = dto.getUsername().toLowerCase(Locale.ROOT);
        if (accountRepo.existsByUsername(username)) {
            throw new BadRequestException("Tên đăng nhập đã tồn tại: " + username);
        }
        checkEmployee(dto.getRole(), dto.getEmployeeId(), true, null);
        return toResponse(accountRepo.save(Account.builder()
                .username(username)
                .passwordHash(hash(dto.getPassword()))
                .role(dto.getRole())
                .enabled(true)
                .employeeId(dto.getEmployeeId())
                .build()));
    }

    /** @param currentId tài khoản đang thao tác; không được tự khóa hay tự bỏ quyền, nên luôn còn ít nhất một ADMIN */
    @Transactional
    public AccountResponseDTO update(Long id, AccountUpdateDTO dto, Long currentId) {
        Account account = find(id);
        if (id.equals(currentId) && (dto.getRole() != Role.ADMIN || !dto.getEnabled())) {
            throw new BadRequestException("Không thể tự khóa hoặc tự bỏ quyền quản trị của mình");
        }
        checkEmployee(dto.getRole(), dto.getEmployeeId(), dto.getEnabled(), id);
        account.setRole(dto.getRole());
        account.setEnabled(dto.getEnabled());
        account.setEmployeeId(dto.getEmployeeId());
        return toResponse(accountRepo.save(account));
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        Account account = find(id);
        account.setPasswordHash(hash(newPassword));
        accountRepo.save(account);
    }

    @Transactional
    public void changeOwnPassword(Long id, String currentPassword, String newPassword) {
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, find(id).getPasswordHash())) {
            throw new BadRequestException("Mật khẩu hiện tại không đúng");
        }
        resetPassword(id, newPassword);
    }

    @Transactional
    public void delete(Long id, Long currentId) {
        if (id.equals(currentId)) {
            throw new BadRequestException("Không thể xóa tài khoản đang đăng nhập");
        }
        accountRepo.delete(find(id));
    }

    private Account find(Long id) {
        return accountRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản!"));
    }

    private void checkEmployee(Role role, Long employeeId, boolean enabled, Long accountId) {
        if (employeeId == null) {
            if (role == Role.EMPLOYEE) {
                throw new BadRequestException("Tài khoản nhân viên phải gắn với một nhân viên");
            }
            return;
        }
        Employee employee = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new BadRequestException("Nhân viên không tồn tại: " + employeeId));
        if (role == Role.EMPLOYEE && enabled && employee.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException(employee.getName() + " đã nghỉ việc nên không mở tài khoản nhân viên được");
        }
        accountRepo.findByEmployeeId(employeeId)
                .filter(other -> !other.getId().equals(accountId))
                .ifPresent(other -> {
                    throw new BadRequestException("Nhân viên này đã có tài khoản: " + other.getUsername());
                });
    }

    private String hash(String password) {
        if (password.length() < MIN_PASSWORD_LENGTH) {
            throw new BadRequestException("Mật khẩu phải có ít nhất " + MIN_PASSWORD_LENGTH + " ký tự");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Mật khẩu quá dài");
        }
        return passwordEncoder.encode(password);
    }

    private AccountResponseDTO toResponse(Account account) {
        String employeeName = account.getEmployeeId() == null ? null
                : employeeRepo.findById(account.getEmployeeId()).map(Employee::getName).orElse(null);
        return toResponse(account, employeeName);
    }

    private AccountResponseDTO toResponse(Account a, String employeeName) {
        return new AccountResponseDTO(a.getId(), a.getUsername(), a.getRole(), a.isEnabled(),
                a.getEmployeeId(), employeeName);
    }
}
