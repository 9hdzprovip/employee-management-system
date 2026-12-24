package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.AccountCreateDTO;
import com.example.Employee_management_system.dto.AccountResponseDTO;
import com.example.Employee_management_system.dto.AccountUpdateDTO;
import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.mail.SecurityNotice;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import com.example.Employee_management_system.repository.PasswordResetRepository;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final int MIN_PASSWORD_LENGTH = 8;
    // Giới hạn của BCrypt, tính theo byte
    private static final int MAX_PASSWORD_BYTES = 72;

    private static final int MAX_EMAIL_LENGTH = 100;
    // Giống EmployeeProfileDTO
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final AccountRepository accountRepo;
    private final EmployeeRepository employeeRepo;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final PasswordResetRepository resetRepo;
    private final ApplicationEventPublisher events;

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
        Account account = accountRepo.save(Account.builder()
                .username(username)
                .passwordHash(hash(dto.getPassword()))
                .role(dto.getRole())
                .enabled(true)
                .employeeId(dto.getEmployeeId())
                .email(normalizeEmail(dto.getEmail()))
                .build());
        record(AuditAction.ACCOUNT_CREATED, account, "Quyền " + label(account.getRole())
                + (account.getEmployeeId() == null ? "" : ", gắn với " + employeeName(account.getEmployeeId())));
        return toResponse(account);
    }

    /** @param currentId tài khoản đang thao tác; không được tự khóa hay tự bỏ quyền, nên luôn còn ít nhất một ADMIN */
    @Transactional
    public AccountResponseDTO update(Long id, AccountUpdateDTO dto, Long currentId) {
        Account account = findForUpdate(id);
        if (id.equals(currentId) && (dto.getRole() != Role.ADMIN || !dto.getEnabled())) {
            throw new BadRequestException("Không thể tự khóa hoặc tự bỏ quyền quản trị của mình");
        }
        checkEmployee(dto.getRole(), dto.getEmployeeId(), dto.getEnabled(), id);
        recordChanges(account, dto);
        account.setRole(dto.getRole());
        account.setEnabled(dto.getEnabled());
        account.setEmployeeId(dto.getEmployeeId());
        if (dto.getEmail() != null) {
            changeEmail(account, dto.getEmail());
        }
        return toResponse(accountRepo.save(account));
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        Account account = findForUpdate(id);
        changePassword(account, newPassword, "Quản trị viên vừa đặt lại mật khẩu của bạn.");
        record(AuditAction.ACCOUNT_PASSWORD_RESET, account, "Tài khoản bị đăng xuất khỏi mọi thiết bị");
    }

    @Transactional
    public void changeOwnPassword(Long id, String currentPassword, String newPassword) {
        Account account = findForUpdate(id);
        requirePassword(account, currentPassword);
        changePassword(account, newPassword, "Mật khẩu của bạn vừa được đổi.");
        record(AuditAction.ACCOUNT_PASSWORD_CHANGED, account, "Chủ tài khoản tự đổi");
    }

    /** Chỉ PasswordResetService gọi, sau khi đã khóa tài khoản và kiểm tra link. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recoverPassword(Account account, String newPassword) {
        changePassword(account, newPassword, "Mật khẩu của bạn vừa được đặt lại bằng link gửi qua email.");
        record(AuditAction.ACCOUNT_PASSWORD_RECOVERED, account, "Bằng link gửi tới email của tài khoản");
    }

    /** Phải nhập mật khẩu, để người dùng nhờ máy đang mở không chiếm được tài khoản qua email của họ. */
    @Transactional
    public void changeOwnEmail(Long id, String currentPassword, String email) {
        Account account = findForUpdate(id);
        requirePassword(account, currentPassword);
        changeEmail(account, email == null ? "" : email);
        accountRepo.save(account);
    }

    private void requirePassword(Account account, String password) {
        if (password == null || !passwordEncoder.matches(password, account.getPasswordHash())) {
            throw new BadRequestException("Mật khẩu hiện tại không đúng");
        }
    }

    private void changePassword(Account account, String newPassword, String notice) {
        account.setPasswordHash(hash(newPassword));
        accountRepo.saveAndFlush(account);
        resetRepo.deleteByAccount(account.getId());
        events.publishEvent(new SecurityNotice(account.getEmail(), account.getUsername(), notice));
    }

    private void changeEmail(Account account, String newEmail) {
        String before = account.getEmail();
        String after = normalizeEmail(newEmail);
        if (Objects.equals(before, after)) return;
        account.setEmail(after);
        // Link đã gửi tới hộp thư cũ không được dùng nữa
        resetRepo.deleteByAccount(account.getId());
        record(AuditAction.ACCOUNT_EMAIL_CHANGED, account, before == null ? "Thêm email nhận thư"
                : after == null ? "Xóa email nhận thư" : "Đổi sang email khác");
        events.publishEvent(new SecurityNotice(before, account.getUsername(),
                "Tài khoản của bạn không còn dùng địa chỉ email này để nhận thư."));
        events.publishEvent(new SecurityNotice(after, account.getUsername(),
                "Địa chỉ email này vừa được dùng để nhận thư của tài khoản dưới đây."));
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) return null;
        String value = email.trim().toLowerCase(Locale.ROOT);
        try {
            // Kiểm tra bằng chính lớp dùng để gửi, vì một địa chỉ sai làm hỏng cả lượt gửi cho nhiều người
            new InternetAddress(value, true);
        } catch (AddressException e) {
            throw new BadRequestException("Email không đúng định dạng");
        }
        if (value.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(value).matches()) {
            throw new BadRequestException("Email không đúng định dạng");
        }
        return value;
    }

    @Transactional
    public void delete(Long id, Long currentId) {
        if (id.equals(currentId)) {
            throw new BadRequestException("Không thể xóa tài khoản đang đăng nhập");
        }
        Account account = findForUpdate(id);
        accountRepo.delete(account);
        record(AuditAction.ACCOUNT_DELETED, account, "Quyền " + label(account.getRole()));
    }

    /** Gọi trước khi gán giá trị mới. Mỗi thứ thay đổi là một dòng nhật ký, không đổi gì thì không ghi. */
    private void recordChanges(Account account, AccountUpdateDTO dto) {
        if (dto.getRole() != account.getRole()) {
            record(AuditAction.ACCOUNT_ROLE_CHANGED, account,
                    AuditService.change(label(account.getRole()), label(dto.getRole())));
        }
        if (dto.getEnabled() != account.isEnabled()) {
            record(dto.getEnabled() ? AuditAction.ACCOUNT_UNLOCKED : AuditAction.ACCOUNT_LOCKED, account,
                    dto.getEnabled() ? "Được đăng nhập lại" : "Không đăng nhập được nữa");
        }
        if (!Objects.equals(dto.getEmployeeId(), account.getEmployeeId())) {
            record(AuditAction.ACCOUNT_LINK_CHANGED, account,
                    AuditService.change(employeeName(account.getEmployeeId()), employeeName(dto.getEmployeeId())));
        }
    }

    private void record(AuditAction action, Account account, String description) {
        audit.record(action, account.getId(), account.getUsername(), description);
    }

    private String employeeName(Long employeeId) {
        return employeeId == null ? "không gắn"
                : employeeRepo.findById(employeeId).map(AuditService::nameOf).orElse("không rõ");
    }

    // Giống ROLE_LABELS trên giao diện
    private static String label(Role role) {
        return switch (role) {
            case ADMIN -> "Quản trị viên";
            case HR -> "Nhân sự";
            case EMPLOYEE -> "Nhân viên";
        };
    }

    private Account find(Long id) {
        return accountRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy tài khoản!"));
    }

    private Account findForUpdate(Long id) {
        return accountRepo.findForUpdate(id)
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
                a.getEmployeeId(), employeeName, a.getEmail());
    }
}
