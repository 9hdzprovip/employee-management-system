package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PayrollMonthService {

    private final PayrollMonthRepository payrollMonthRepo;
    private final AuditService audit;

    public PayrollMonth get(String month) {
        return payrollMonthRepo.findById(month).orElseGet(() -> PayrollMonth.builder().month(month).build());
    }

    /**
     * Gọi trước khi sửa chấm công hoặc lương của một tháng. Khóa dòng của tháng đến hết transaction,
     * nên hai người không thể cùng lúc tính lương và chốt.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PayrollMonth lockOpenMonth(String month) {
        PayrollMonth row = lock(month);
        requireOpen(row);
        return row;
    }

    /** Chỉ kiểm tra, không khóa và không ghi gì. Dùng cho bước xem trước. */
    public void requireOpen(String month) {
        requireOpen(get(month));
    }

    private void requireOpen(PayrollMonth row) {
        if (row.isClosed()) {
            throw new BadRequestException("Bảng lương tháng " + row.getMonth() + " đã chốt nên không thay đổi được");
        }
    }

    /** Quyền ADMIN được kiểm tra trong SecurityConfig. */
    @Transactional
    public PayrollMonth reopen(String month) {
        PayrollMonth row = lock(month);
        if (!row.isClosed()) {
            throw new BadRequestException("Bảng lương tháng " + month + " chưa chốt");
        }
        // Mở lại sẽ xóa người chốt và giờ chốt, nên ghi lại ở đây
        audit.record(AuditAction.PAYROLL_REOPENED, month, "Bảng lương " + AuditService.month(month),
                "Trước đó do " + row.getClosedBy() + " chốt lúc " + PayrollText.dateTime(row.getClosedAt()));
        row.setClosedBy(null);
        row.setClosedAt(null);
        return row;
    }

    private PayrollMonth lock(String month) {
        if (!month.matches("[0-9]{4}-(0[1-9]|1[0-2])")) {
            throw new BadRequestException("Tháng phải có dạng yyyy-MM!");
        }
        payrollMonthRepo.createIfMissing(month);
        return payrollMonthRepo.findForUpdate(month);
    }
}
