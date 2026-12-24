package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.DependentDTO;
import com.example.Employee_management_system.entity.Dependent;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.DependentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.util.TextUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DependentService {

    private final DependentRepository dependentRepo;
    private final EmployeeRepository employeeRepo;

    /**
     * Số người phụ thuộc được giảm trừ trong một tháng, theo mã nhân viên. Tính cả tháng bắt đầu và tháng kết thúc.
     * Nhân viên không có người phụ thuộc nào thì không có trong kết quả.
     */
    public Map<Long, Long> countsFor(String month) {
        return dependentRepo.findCountedIn(month).stream()
                .collect(Collectors.groupingBy(Dependent::getEmployeeId, Collectors.counting()));
    }

    public List<Dependent> getAll(Long employeeId) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new NotFoundException("Không tìm thấy nhân viên!");
        }
        return dependentRepo.findByEmployeeIdOrderByStartMonthAscIdAsc(employeeId);
    }

    /** Bản cho nhân viên tự xem, chỉ hiện 4 số cuối của mã số thuế hoặc số định danh. */
    public List<Dependent> getAllMasked(Long employeeId) {
        return getAll(employeeId).stream()
                .map(d -> d.toBuilder().taxCode(TextUtils.mask(d.getTaxCode())).build())
                .toList();
    }

    @Transactional
    public Dependent create(Long employeeId, DependentDTO dto) {
        lockEmployee(employeeId);
        return save(Dependent.builder().employeeId(employeeId).build(), dto);
    }

    @Transactional
    public Dependent update(Long employeeId, Long id, DependentDTO dto) {
        lockEmployee(employeeId);
        return save(find(employeeId, id), dto);
    }

    @Transactional
    public void delete(Long employeeId, Long id) {
        dependentRepo.delete(find(employeeId, id));
    }

    private Dependent save(Dependent dependent, DependentDTO dto) {
        if (dto.getEndMonth() != null && dto.getEndMonth().compareTo(dto.getStartMonth()) < 0) {
            throw new BadRequestException("Tháng kết thúc không được trước tháng bắt đầu");
        }
        if (dto.getStartMonth().compareTo(YearMonth.from(dto.getBirthDate()).toString()) < 0) {
            throw new BadRequestException("Tháng bắt đầu không được trước tháng sinh của người phụ thuộc");
        }
        // Luật thuế chỉ cho giảm trừ một người phụ thuộc ở một người nộp thuế
        if (dto.getTaxCode() != null && dependentRepo.findByTaxCode(dto.getTaxCode()).stream()
                .anyMatch(other -> !other.getId().equals(dependent.getId()) && overlaps(other, dto))) {
            throw new BadRequestException("Người có mã số thuế hoặc số định danh này đã được tính giảm trừ "
                    + "trong khoảng tháng đó. Mỗi người phụ thuộc chỉ được tính một lần, cho một nhân viên.");
        }
        dependent.setName(dto.getName());
        dependent.setRelationship(dto.getRelationship());
        dependent.setBirthDate(dto.getBirthDate());
        dependent.setTaxCode(dto.getTaxCode());
        dependent.setStartMonth(dto.getStartMonth());
        dependent.setEndMonth(dto.getEndMonth());
        return dependentRepo.save(dependent);
    }

    private boolean overlaps(Dependent other, DependentDTO dto) {
        return (dto.getEndMonth() == null || other.getStartMonth().compareTo(dto.getEndMonth()) <= 0)
                && (other.getEndMonth() == null || other.getEndMonth().compareTo(dto.getStartMonth()) >= 0);
    }

    private Dependent find(Long employeeId, Long id) {
        return dependentRepo.findByIdAndEmployeeId(id, employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy người phụ thuộc!"));
    }

    private void lockEmployee(Long employeeId) {
        employeeRepo.findForUpdate(employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }
}
