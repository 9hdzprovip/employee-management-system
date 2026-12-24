package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.PayItemDTO;
import com.example.Employee_management_system.entity.*;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayItemRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Phụ cấp, thưởng và khấu trừ của từng người. Bảng lương đã tính không tự đổi theo. */
@Service
@RequiredArgsConstructor
public class PayItemService {

    private static final Map<PayItemKind, String> KIND_NAMES = Map.of(
            PayItemKind.ALLOWANCE, "Phụ cấp", PayItemKind.BONUS, "Thưởng", PayItemKind.DEDUCTION, "Khấu trừ");

    private final PayItemRepository itemRepo;
    private final EmployeeRepository employeeRepo;
    private final ClosedMonthGuard closedMonths;
    private final AuditService audit;

    /** Các khoản được tính trong một tháng, theo mã nhân viên. Người không có khoản nào thì không có trong kết quả. */
    public Map<Long, List<PayItem>> itemsFor(String month) {
        return itemRepo.findCountedIn(month).stream().collect(Collectors.groupingBy(PayItem::getEmployeeId));
    }

    public List<PayItem> getAll(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new NotFoundException("Không tìm thấy nhân viên!");
        }
        return itemRepo.findByEmployeeIdOrderByStartMonthDescIdDesc(employeeId);
    }

    @Transactional
    public PayItem create(Long employeeId, PayItemDTO dto) {
        Employee employee = lockEmployee(employeeId);
        PayItem saved = save(PayItem.builder().employeeId(employeeId).build(), dto);
        record(AuditAction.PAY_ITEM_ADDED, employee, describe(saved));
        return saved;
    }

    @Transactional
    public PayItem update(Long employeeId, Long id, PayItemDTO dto) {
        Employee employee = lockEmployee(employeeId);
        PayItem item = find(employeeId, id);
        String before = describe(item);
        PayItem saved = save(item, dto);
        if (!before.equals(describe(saved))) {
            record(AuditAction.PAY_ITEM_CHANGED, employee, AuditService.change(before, describe(saved)));
        }
        return saved;
    }

    @Transactional
    public void delete(Long employeeId, Long id) {
        Employee employee = lockEmployee(employeeId);
        PayItem item = find(employeeId, id);
        changeItems(employeeId, () -> {
            itemRepo.delete(item);
            itemRepo.flush();
            return item;
        });
        record(AuditAction.PAY_ITEM_DELETED, employee, describe(item));
    }

    private PayItem save(PayItem item, PayItemDTO dto) {
        if (dto.getEndMonth() != null && dto.getEndMonth().compareTo(dto.getStartMonth()) < 0) {
            throw new BadRequestException("Tháng kết thúc không được trước tháng bắt đầu");
        }
        return changeItems(item.getEmployeeId(), () -> {
            item.setKind(dto.getKind());
            item.setName(dto.getName());
            item.setAmount(dto.getAmount());
            item.setStartMonth(dto.getStartMonth());
            item.setEndMonth(dto.getEndMonth());
            // Khấu trừ là trừ sau thuế; tiền thưởng không nằm trong lương đóng bảo hiểm
            item.setTaxable(dto.getKind() != PayItemKind.DEDUCTION && dto.isTaxable());
            item.setPartOfWage(dto.getKind() == PayItemKind.ALLOWANCE && dto.isPartOfWage());
            return itemRepo.saveAndFlush(item);
        });
    }

    private PayItem changeItems(Long employeeId, Supplier<PayItem> change) {
        return closedMonths.change(employeeId, "phụ cấp, thưởng hoặc khấu trừ",
                month -> itemsFor(month).getOrDefault(employeeId, List.of()).stream().map(PayItemService::valueOf).toList(), change);
    }

    // Những gì làm đổi bảng lương, không gồm tháng bắt đầu và kết thúc
    private static String valueOf(PayItem item) {
        return "%s %s %s %s %s".formatted(item.getKind(), item.getName(), item.getAmount().stripTrailingZeros().toPlainString(),
                item.isTaxable(), item.isPartOfWage());
    }

    private void record(AuditAction action, Employee employee, String description) {
        audit.record(action, employee.getId(), AuditService.nameOf(employee), description);
    }

    /** "Phụ cấp trách nhiệm: 1.000.000 ₫/tháng từ tháng 11/2026, chịu thuế" */
    private static String describe(PayItem item) {
        String text = KIND_NAMES.get(item.getKind()) + " “" + item.getName() + "”: " + AuditService.money(item.getAmount());
        if (item.getStartMonth().equals(item.getEndMonth())) {
            text += " trong " + AuditService.month(item.getStartMonth());
        } else {
            text += "/tháng từ " + AuditService.month(item.getStartMonth())
                    + (item.getEndMonth() == null ? "" : " đến hết " + PayrollText.month(item.getEndMonth()));
        }
        if (item.getKind() != PayItemKind.DEDUCTION) text += item.isTaxable() ? ", chịu thuế" : ", không chịu thuế";
        return item.isPartOfWage() ? text + ", tính đóng bảo hiểm" : text;
    }

    private PayItem find(Long employeeId, Long id) {
        return itemRepo.findByIdAndEmployeeId(id, employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy khoản này!"));
    }

    private Employee lockEmployee(Long employeeId) {
        return employeeRepo.findForUpdate(employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }
}
