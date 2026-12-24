package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.entity.BaseSalary;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.BaseSalaryRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BaseSalaryService {

    private final BaseSalaryRepository baseSalaryRepo;
    private final EmployeeRepository employeeRepo;

    /** Lương cơ bản của mọi nhân viên trong một tháng. Tháng trước mức đầu tiên thì dùng mức đầu tiên. */
    public Map<Long, Double> amountsFor(String month) {
        return amounts(baseSalaryRepo.findAllByOrderByEffectiveMonthAsc(), month);
    }

    public Double amountFor(Long employeeId, String month) {
        return amounts(baseSalaryRepo.findByEmployeeIdOrderByEffectiveMonthAsc(employeeId), month).get(employeeId);
    }

    private Map<Long, Double> amounts(List<BaseSalary> oldestFirst, String month) {
        Map<Long, Double> amounts = new HashMap<>();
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
        requireEmployee(employeeId);
        BaseSalary level = baseSalaryRepo.findByEmployeeIdAndEffectiveMonth(employeeId, dto.getEffectiveMonth())
                .orElseGet(() -> BaseSalary.builder()
                        .employeeId(employeeId).effectiveMonth(dto.getEffectiveMonth()).build());
        level.setAmount(dto.getAmount());
        return baseSalaryRepo.save(level);
    }

    @Transactional
    public void delete(Long employeeId, String effectiveMonth) {
        BaseSalary level = baseSalaryRepo.findByEmployeeIdAndEffectiveMonth(employeeId, effectiveMonth)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy mức lương này!"));
        if (baseSalaryRepo.countByEmployeeId(employeeId) == 1) {
            throw new BadRequestException("Phải còn ít nhất một mức lương cơ bản");
        }
        baseSalaryRepo.delete(level);
    }

    private void requireEmployee(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new NotFoundException("Không tìm thấy nhân viên!");
        }
    }
}
