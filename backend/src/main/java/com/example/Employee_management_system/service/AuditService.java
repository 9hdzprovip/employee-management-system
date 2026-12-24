package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.AuditLogPageDTO;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.AuditLog;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AuditLogRepository;
import com.example.Employee_management_system.security.AccountPrincipal;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Nhật ký thao tác. Hàm nào làm đổi lương hoặc quyền thì phải gọi record sau khi đổi.
 * Không ghi mật khẩu, giấy tờ hay số tài khoản ngân hàng vào mô tả.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Instant END_OF_TIME = Instant.parse("9999-12-31T00:00:00Z");

    private final AuditLogRepository auditLogRepo;

    /**
     * Ghi trong chính transaction của thao tác: thao tác bị hoàn tác thì không có dòng nhật ký,
     * và không ghi được nhật ký thì thao tác cũng bị hoàn tác.
     *
     * @param targetId mã của đối tượng, hoặc tháng dạng yyyy-MM
     * @param target   tên của đối tượng, chép lại vì đối tượng có thể bị xóa về sau
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditAction action, Object targetId, String target, String description) {
        AuditLog.AuditLogBuilder log = AuditLog.builder()
                .createdAt(Instant.now())
                .action(action)
                .targetId(targetId.toString())
                .target(target)
                .description(description);
        // Không có người đăng nhập khi hệ thống tự làm, ví dụ tạo tài khoản quản trị lúc khởi động,
        // hoặc khi đặt lại mật khẩu bằng link trong email
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && !(auth instanceof AnonymousAuthenticationToken)) {
            log.actorUsername(auth.getName());
            if (auth.getPrincipal() instanceof AccountPrincipal principal) {
                log.actorId(principal.getId());
            }
        }
        auditLogRepo.save(log.build());
    }

    /**
     * Mới nhất trước.
     *
     * @param group null là mọi nhóm
     * @param from  tính cả ngày này, null là không giới hạn
     * @param to    tính cả ngày này, null là không giới hạn
     */
    public AuditLogPageDTO search(AuditAction.Group group, LocalDate from, LocalDate to, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Trang phải từ 0, mỗi trang từ 1 đến " + MAX_PAGE_SIZE + " dòng");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new BadRequestException("Ngày bắt đầu không được sau ngày kết thúc");
        }
        Page<AuditLog> found = auditLogRepo.findByActionInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                group == null ? List.of(AuditAction.values()) : group.actions(),
                from == null ? Instant.EPOCH : startOf(from),
                to == null ? END_OF_TIME : startOf(to.plusDays(1)),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return new AuditLogPageDTO(found.getContent(), found.getTotalElements(), page, size);
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(PayrollText.ZONE).toInstant();
    }

    // Cách viết dùng chung trong nhật ký

    /** "An (NV001)" */
    static String nameOf(Employee employee) {
        return "%s (NV%03d)".formatted(employee.getName(), employee.getId());
    }

    static String money(BigDecimal amount) {
        return PayrollText.number(amount) + " ₫";
    }

    /** "tháng 11/2026" */
    static String month(String month) {
        return "tháng " + PayrollText.month(month);
    }

    static String change(Object before, Object after) {
        return before + " → " + after;
    }
}
