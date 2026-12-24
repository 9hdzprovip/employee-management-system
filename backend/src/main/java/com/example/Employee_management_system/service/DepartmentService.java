package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.DepartmentDTO;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class DepartmentService {

    private final DepartmentRepository departmentRepo;
    private final EmployeeRepository employeeRepo;
    private final AuditService audit;

    public List<Department> getAll() {
        return departmentRepo.findAllByOrderByNameAsc();
    }

    @Transactional
    public Department create(DepartmentDTO dto) {
        return save(new Department(), dto);
    }

    @Transactional
    public Department update(Long id, DepartmentDTO dto) {
        return save(find(id), dto);
    }

    private Department save(Department department, DepartmentDTO dto) {
        String name = dto.getName().trim();
        departmentRepo.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(department.getId()))
                .ifPresent(other -> {
                    throw new BadRequestException("Phòng ban đã tồn tại: " + other.getName());
                });
        if (dto.getManagerId() != null) {
            // Trưởng phòng có thể thuộc phòng khác, vì một người có thể kiêm nhiều phòng
            Employee manager = employeeRepo.findById(dto.getManagerId())
                    .orElseThrow(() -> new BadRequestException("Nhân viên không tồn tại: " + dto.getManagerId()));
            if (manager.getStatus() == EmployeeStatus.RESIGNED) {
                throw new BadRequestException("Trưởng phòng phải là người đang làm việc");
            }
        }
        Long oldManagerId = department.getManagerId();
        department.setName(name);
        department.setManagerId(dto.getManagerId());
        Department saved = departmentRepo.save(department);
        if (!Objects.equals(oldManagerId, dto.getManagerId())) {
            audit.record(AuditAction.DEPARTMENT_MANAGER_CHANGED, saved.getId(), name,
                    AuditService.change(managerName(oldManagerId), managerName(dto.getManagerId())));
        }
        return saved;
    }

    private String managerName(Long employeeId) {
        return employeeId == null ? "chưa có"
                : employeeRepo.findById(employeeId).map(AuditService::nameOf).orElse("không rõ");
    }

    /** Người đã nghỉ việc không cản việc xóa, hồ sơ của họ chỉ mất tên phòng ban. */
    @Transactional
    public void delete(Long id) {
        Department department = find(id);
        if (employeeRepo.existsByDepartmentIdAndStatusNot(id, EmployeeStatus.RESIGNED)) {
            throw new BadRequestException("Phòng ban còn nhân viên. Hãy chuyển họ sang phòng khác trước.");
        }
        departmentRepo.delete(department);
        if (department.getManagerId() != null) {
            audit.record(AuditAction.DEPARTMENT_MANAGER_CHANGED, id, department.getName(),
                    managerName(department.getManagerId()) + " thôi làm trưởng phòng, do xóa phòng ban");
        }
    }

    private Department find(Long id) {
        return departmentRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy phòng ban!"));
    }
}
