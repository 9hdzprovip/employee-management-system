package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.entity.BaseSalary;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.BaseSalaryRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class BaseSalaryService {

    private final BaseSalaryRepository baseSalaryRepo;
    private final EmployeeRepository employeeRepo;
    private final PayrollMonthRepository payrollMonthRepo;

    /** Lương cơ bản của mọi nhân viên trong một tháng. Tháng trước mức đầu tiên thì dùng mức đầu tiên. */
    public Map<Long, BigDecimal> amountsFor(String month) {
        return amounts(baseSalaryRepo.findAllByOrderByEffectiveMonthAsc(), month);
    }

    public BigDecimal amountFor(Long employeeId, String month) {
        return amounts(baseSalaryRepo.findByEmployeeIdOrderByEffectiveMonthAsc(employeeId), month).get(employeeId);
    }

    private Map<Long, BigDecimal> amounts(List<BaseSalary> oldestFirst, String month) {
        Map<Long, BigDecimal> amounts = new HashMap<>();
        for (BaseSalary level : oldestFirst) {
            // Tháng dạng yyyy-MM nên so sánh chuỗi cũng là so sánh thời gian
            if (level.getEffectiveMonth().compareTo(month) <= 0 || !amounts.containsKey(level.getEmployeeId())) {
                amounts.put(level.getEmployeeId(), level.getAmount());
            }
        }
        return amounts;
    }

    public List<BaseSalary> getHistory(Long employeeId) {
        requireEmployee(employeeId);
        return baseSalaryRepo.findByEmployeeIdOrderByEffectiveMonthAsc(employeeId);
    }

    /** Thêm mức mới, hoặc sửa mức đã có của đúng tháng đó. Bảng lương đã tính không tự đổi theo. */
    @Transactional
    public BaseSalary save(Long employeeId, BaseSalaryDTO dto) {
        lockEmployee(employeeId);
        Map<String, BigDecimal> closedBefore = amountsInClosedMonths(employeeId);
        BaseSalary level = baseSalaryRepo.findByEmployeeIdAndEffectiveMonth(employeeId, dto.getEffectiveMonth())
                .orElseGet(() -> BaseSalary.builder()
                        .employeeId(employeeId).effectiveMonth(dto.getEffectiveMonth()).build());
        level.setAmount(dto.getAmount());
        BaseSalary saved = baseSalaryRepo.saveAndFlush(level);
        requireClosedMonthsUnchanged(employeeId, closedBefore);
        return saved;
    }

    @Transactional
    public void delete(Long employeeId, String effectiveMonth) {
        lockEmployee(employeeId);
        Map<String, BigDecimal> closedBefore = amountsInClosedMonths(employeeId);
        BaseSalary level = baseSalaryRepo.findByEmployeeIdAndEffectiveMonth(employeeId, effectiveMonth)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mức lương này!"));
        if (baseSalaryRepo.countByEmployeeId(employeeId) == 1) {
            throw new BadRequestException("Phải còn ít nhất một mức lương cơ bản");
        }
        baseSalaryRepo.delete(level);
        baseSalaryRepo.flush();
        requireClosedMonthsUnchanged(employeeId, closedBefore);
    }

    private Map<String, BigDecimal> amountsInClosedMonths(Long employeeId) {
        Map<String, BigDecimal> amounts = new TreeMap<>();
        for (String month : payrollMonthRepo.findClosedMonthsOf(employeeId)) {
            amounts.put(month, amountFor(employeeId, month));
        }
        return amounts;
    }

    // Nếu không, mở lại một tháng đã trả lương rồi tính lại sẽ ra số khác
    private void requireClosedMonthsUnchanged(Long employeeId, Map<String, BigDecimal> before) {
        before.forEach((month, amount) -> {
            if (amount.compareTo(amountFor(employeeId, month)) != 0) {
                throw new BadRequestException("Thay đổi này làm khác lương cơ bản của tháng " + month
                        + " đã chốt. Hãy chọn tháng áp dụng muộn hơn, hoặc nhờ quản trị viên mở lại tháng đó.");
            }
        });
    }

    private void lockEmployee(Long employeeId) {
        employeeRepo.findForUpdate(employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    private void requireEmployee(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new NotFoundException("Không tìm thấy nhân viên!");
        }
    }
}
