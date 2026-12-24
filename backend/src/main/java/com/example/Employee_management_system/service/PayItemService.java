package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.EmployeePayItemDTO;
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

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** Phụ cấp, thưởng và khấu trừ của từng người. Bảng lương đã tính không tự đổi theo. */
@Service
@RequiredArgsConstructor
public class PayItemService {

    private static final Map<PayItemKind, String> KIND_NAMES = Map.of(
            PayItemKind.ALLOWANCE, "Phụ cấp", PayItemKind.BONUS, "Thưởng", PayItemKind.DEDUCTION, "Khấu trừ");

    /** Thứ bị đổi, dùng trong lỗi của ClosedMonthGuard */
    private static final String WHAT = "phụ cấp, thưởng hoặc khấu trừ";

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

    public List<PayItem> getByMonth(String month) {
        if (!month.matches(PayItemDTO.MONTH)) {
            throw new BadRequestException("Tháng phải có dạng yyyy-MM");
        }
        return itemRepo.findCountedIn(month);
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

    // Nhiều người cùng lúc

    /** Thêm cho mọi người hoặc không thêm cho ai. Ai đã có khoản cùng tên thì từ chối, để gửi hai lần không thành trả hai lần. */
    @Transactional
    public List<PayItem> createAll(List<EmployeePayItemDTO> dtos) {
        Set<Long> ids = dtos.stream().map(EmployeePayItemDTO::getEmployeeId).collect(Collectors.toCollection(TreeSet::new));
        if (ids.size() < dtos.size()) {
            throw new BadRequestException("Mỗi người chỉ được có một dòng trong danh sách");
        }
        dtos.forEach(PayItemService::requireValidPeriod);
        Map<Long, Employee> employees = lockEmployees(ids);
        rejectRepeated(dtos, employees);
        List<PayItem> saved = changeItems(employees, () -> itemRepo.saveAllAndFlush(dtos.stream()
                .map(dto -> fill(PayItem.builder().employeeId(dto.getEmployeeId()).build(), dto)).toList()));
        saved.forEach(item -> record(AuditAction.PAY_ITEM_ADDED, employees.get(item.getEmployeeId()), describe(item)));
        return saved;
    }

    /** Xóa mọi khoản hoặc không xóa khoản nào. */
    @Transactional
    public void deleteAll(Set<Long> ids) {
        // Khóa nhân viên rồi mới đọc các khoản, để không xóa theo dữ liệu cũ
        Map<Long, Employee> employees = lockEmployees(new TreeSet<>(itemRepo.findEmployeeIdsOf(ids)));
        List<PayItem> items = itemRepo.findAllById(ids);
        if (items.size() < ids.size()) {
            throw new BadRequestException("Có khoản vừa bị người khác xóa. Hãy tải lại trang rồi thử lại.");
        }
        changeItems(employees, () -> {
            itemRepo.deleteAll(items);
            itemRepo.flush();
            return items;
        });
        items.forEach(item -> record(AuditAction.PAY_ITEM_DELETED, employees.get(item.getEmployeeId()), describe(item)));
    }

    private void rejectRepeated(List<EmployeePayItemDTO> dtos, Map<Long, Employee> employees) {
        Map<Long, List<PayItem>> existing = itemRepo.findByEmployeeIdIn(employees.keySet()).stream()
                .collect(Collectors.groupingBy(PayItem::getEmployeeId));
        List<String> names = dtos.stream()
                .filter(dto -> existing.getOrDefault(dto.getEmployeeId(), List.of()).stream().anyMatch(item -> isRepeated(item, dto)))
                .map(dto -> employees.get(dto.getEmployeeId()).getName()).toList();
        if (!names.isEmpty()) {
            throw new BadRequestException("Đã có khoản cùng tên trong thời gian này: " + PayrollText.names(names)
                    + ". Hãy bỏ chọn những người này hoặc đặt tên khác.");
        }
    }

    private static boolean isRepeated(PayItem item, PayItemDTO dto) {
        return item.getKind() == dto.getKind() && item.getName().equalsIgnoreCase(dto.getName())
                && (dto.getEndMonth() == null || item.getStartMonth().compareTo(dto.getEndMonth()) <= 0)
                && (item.getEndMonth() == null || item.getEndMonth().compareTo(dto.getStartMonth()) >= 0);
    }

    /** Phải khóa hết mọi người, theo thứ tự mã, trước khi ClosedMonthGuard khóa cấu hình lương; ngược lại thì có thể kẹt chéo. */
    private Map<Long, Employee> lockEmployees(Set<Long> sortedIds) {
        Map<Long, Employee> employees = new TreeMap<>();
        sortedIds.forEach(id -> employees.put(id, lockEmployee(id)));
        return employees;
    }

    private List<PayItem> changeItems(Map<Long, Employee> employees, Supplier<List<PayItem>> change) {
        return closedMonths.changeAll(employees.values(), WHAT, month -> valuesOf(itemsFor(month)), change);
    }

    private static Map<Long, Object> valuesOf(Map<Long, List<PayItem>> items) {
        return items.entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, e -> valuesOf(e.getValue())));
    }

    // Dùng chung

    private PayItem save(PayItem item, PayItemDTO dto) {
        requireValidPeriod(dto);
        return changeItems(item.getEmployeeId(), () -> itemRepo.saveAndFlush(fill(item, dto)));
    }

    private static void requireValidPeriod(PayItemDTO dto) {
        if (dto.getEndMonth() != null && dto.getEndMonth().compareTo(dto.getStartMonth()) < 0) {
            throw new BadRequestException("Tháng kết thúc không được trước tháng bắt đầu");
        }
    }

    private static PayItem fill(PayItem item, PayItemDTO dto) {
        item.setKind(dto.getKind());
        item.setName(dto.getName());
        item.setAmount(dto.getAmount());
        item.setStartMonth(dto.getStartMonth());
        item.setEndMonth(dto.getEndMonth());
        // Khấu trừ là trừ sau thuế; tiền thưởng không nằm trong lương đóng bảo hiểm
        item.setTaxable(dto.getKind() != PayItemKind.DEDUCTION && dto.isTaxable());
        item.setPartOfWage(dto.getKind() == PayItemKind.ALLOWANCE && dto.isPartOfWage());
        return item;
    }

    private PayItem changeItems(Long employeeId, Supplier<PayItem> change) {
        return closedMonths.change(employeeId, WHAT, month -> valuesOf(itemsFor(month).getOrDefault(employeeId, List.of())), change);
    }

    private static List<String> valuesOf(Collection<PayItem> items) {
        return items.stream().map(PayItemService::valueOf).toList();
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
