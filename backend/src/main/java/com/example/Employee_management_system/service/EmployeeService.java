package com.example.Employee_management_system.service;


import com.example.Employee_management_system.dto.BaseSalaryDTO;
import com.example.Employee_management_system.dto.EmployeeCreateDTO;
import com.example.Employee_management_system.dto.EmployeeResponseDTO;
import com.example.Employee_management_system.dto.EmployeeUpdateDTO;
import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.EmployeeStatus;
import com.example.Employee_management_system.entity.Role;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.ContractRepository;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final AccountRepository accountRepository;
    private final AttendanceMonthlyRepository attendanceRepository;
    private final SalaryMonthlyRepository salaryRepository;
    private final DepartmentRepository departmentRepository;
    private final ContractRepository contractRepository;
    private final BaseSalaryService baseSalaryService;
    private final AuditService audit;

    // Mapping method
    private EmployeeResponseDTO mapToResponse(Employee e) {
        return mapToResponse(e, baseSalaryService.amountFor(e.getId(), currentMonth()));
    }

    private List<EmployeeResponseDTO> mapToResponse(List<Employee> employees) {
        Map<Long, BigDecimal> baseSalaries = baseSalaryService.amountsFor(currentMonth());
        return employees.stream().map(e -> mapToResponse(e, baseSalaries.get(e.getId()))).toList();
    }

    private String currentMonth() {
        return YearMonth.now().toString();
    }

    private EmployeeResponseDTO mapToResponse(Employee e, BigDecimal baseSalary) {
        return EmployeeResponseDTO.builder()
                .id(e.getId())
                .name(e.getName())
                .gender(e.getGender())
                .birthDate(e.getBirthDate())
                .phone(e.getPhone())
                .position(e.getPosition())
                .departmentId(e.getDepartmentId())
                .baseSalary(baseSalary)
                .hireDate(e.getHireDate())
                .status(e.getStatus())
                .lastWorkDate(e.getLastWorkDate())
                .attendanceCode(e.getAttendanceCode())
                .build();
    }
    // CREATE
    @Transactional
    public EmployeeResponseDTO createEmployee(EmployeeCreateDTO dto) {
        // Không cho trùng số điện thoại
        if (employeeRepository.existsByPhone(dto.getPhone())) {
            throw new RuntimeException("Số điện thoại đã tồn tại: " + dto.getPhone());
        }
        requireDepartment(dto.getDepartmentId());
        EmployeeStatus status = dto.getStatus() == null ? EmployeeStatus.ACTIVE : dto.getStatus();
        if (status == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Không thể thêm nhân viên đã nghỉ việc");
        }
        Employee employee = Employee.builder()
                .name(dto.getName())
                .gender(dto.getGender())
                .birthDate(dto.getBirthDate())
                .phone(dto.getPhone())
                .position(dto.getPosition())
                .departmentId(dto.getDepartmentId())
                .hireDate(dto.getHireDate())
                .status(status)
                .attendanceCode(freeAttendanceCode(dto.getAttendanceCode(), null))
                .build();

        Employee saved = saveNow(employee);
        baseSalaryService.save(saved.getId(),
                new BaseSalaryDTO(YearMonth.from(dto.getHireDate()).toString(), dto.getBaseSalary()));
        return mapToResponse(saved);
    }

    // UPDATE
    @Transactional
    public EmployeeResponseDTO updateEmployee(Long id, EmployeeUpdateDTO dto) {
        Employee emp = findForUpdate(id);
        boolean changed = false;
        if (dto.getName() != null && !dto.getName().equals(emp.getName())) {
            emp.setName(dto.getName());
            changed = true;
        }
        if (dto.getGender() != null && !dto.getGender().equals(emp.getGender())) {
            emp.setGender(dto.getGender());
            changed = true;
        }
        if (dto.getBirthDate() != null && !dto.getBirthDate().equals(emp.getBirthDate())) {
            emp.setBirthDate(dto.getBirthDate());
            changed = true;
        }
        if (dto.getPhone() != null && !dto.getPhone().equals(emp.getPhone())) {
            if (employeeRepository.existsByPhoneAndIdNot(dto.getPhone(), id)) {
                throw new BadRequestException("Số điện thoại đã tồn tại: " + dto.getPhone());
            }
            emp.setPhone(dto.getPhone());
            changed = true;
        }
        if (dto.getPosition() != null && !dto.getPosition().equals(emp.getPosition())) {
            emp.setPosition(dto.getPosition());
            changed = true;
        }
        if (dto.getDepartmentId() != null) {
            Long departmentId = dto.getDepartmentId() == EmployeeUpdateDTO.NO_DEPARTMENT ? null : dto.getDepartmentId();
            if (!Objects.equals(departmentId, emp.getDepartmentId())) {
                requireDepartment(departmentId);
                emp.setDepartmentId(departmentId);
                changed = true;
            }
        }
        if (dto.getBaseSalary() != null && dto.getBaseSalary().compareTo(baseSalaryService.amountFor(id, currentMonth())) != 0) {
            throw new BadRequestException(
                    "Lương cơ bản giờ được đổi theo tháng áp dụng. Hãy tải lại trang rồi đổi trong mục Lương cơ bản.");
        }
        if (dto.getStatus() != null && dto.getStatus() != emp.getStatus()) {
            if (dto.getStatus() == EmployeeStatus.RESIGNED || emp.getStatus() == EmployeeStatus.RESIGNED) {
                throw new BadRequestException("Dùng chức năng cho nghỉ việc hoặc nhận lại làm việc");
            }
            emp.setStatus(dto.getStatus());
            changed = true;
        }
        if (dto.getHireDate() != null && !dto.getHireDate().equals(emp.getHireDate())) {
            if (emp.getLastWorkDate() != null && dto.getHireDate().isAfter(emp.getLastWorkDate())) {
                throw new BadRequestException("Ngày vào làm không được sau ngày làm việc cuối cùng");
            }
            emp.setHireDate(dto.getHireDate());
            changed = true;
        }
        if (dto.getAttendanceCode() != null) {
            String code = freeAttendanceCode(dto.getAttendanceCode(), id);
            if (!Objects.equals(code, emp.getAttendanceCode())) {
                emp.setAttendanceCode(code);
                changed = true;
            }
        }
        if (!changed) {
            throw new BadRequestException("Không có thay đổi nào để cập nhật!");
        }
        Employee saved = saveNow(emp);
        return mapToResponse(saved);
    }

    /** Hồ sơ, chấm công và lương được giữ lại. Tài khoản nhân viên bị khóa, chức trưởng phòng bị bỏ trống. */
    @Transactional
    public EmployeeResponseDTO resign(Long id, LocalDate lastWorkDate) {
        Employee emp = findForUpdate(id);
        if (emp.getStatus() == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Nhân viên này đã nghỉ việc");
        }
        if (lastWorkDate.isBefore(emp.getHireDate())) {
            throw new BadRequestException("Ngày làm việc cuối cùng không được trước ngày vào làm");
        }
        emp.setStatus(EmployeeStatus.RESIGNED);
        emp.setLastWorkDate(lastWorkDate);
        departmentRepository.findByManagerId(id).forEach(department -> {
            department.setManagerId(null);
            recordManagerLeft(department, emp, "nghỉ việc");
        });
        // Tài khoản ADMIN/HR do quản trị viên tự khóa, để hệ thống luôn còn người quản trị
        accountRepository.findForUpdateByEmployeeId(id)
                .filter(account -> account.getRole() == Role.EMPLOYEE && account.isEnabled())
                .ifPresent(account -> {
                    account.setEnabled(false);
                    audit.record(AuditAction.ACCOUNT_LOCKED, account.getId(), account.getUsername(),
                            "Tự khóa vì " + AuditService.nameOf(emp) + " nghỉ việc");
                });
        return mapToResponse(emp);
    }

    private void recordManagerLeft(Department department, Employee manager, String reason) {
        audit.record(AuditAction.DEPARTMENT_MANAGER_CHANGED, department.getId(), department.getName(),
                AuditService.change(AuditService.nameOf(manager), "chưa có") + ", do " + reason);
    }

    /** Tài khoản không tự mở lại, quản trị viên mở ở trang Tài khoản. */
    @Transactional
    public EmployeeResponseDTO reinstate(Long id, EmployeeStatus status) {
        if (status == EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Chọn thử việc hoặc chính thức");
        }
        Employee emp = findForUpdate(id);
        if (emp.getStatus() != EmployeeStatus.RESIGNED) {
            throw new BadRequestException("Nhân viên này đang làm việc");
        }
        emp.setStatus(status);
        emp.setLastWorkDate(null);
        return mapToResponse(emp);
    }

    /** Mã đã chuẩn hóa, null nếu để trống. Báo lỗi khi người khác đang dùng. */
    private String freeAttendanceCode(String input, Long ownerId) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String code = Employee.normalizeCode(input);
        employeeRepository.findByAttendanceCode(code)
                .filter(other -> !other.getId().equals(ownerId))
                .ifPresent(other -> {
                    throw new BadRequestException("Mã chấm công " + code + " đang dùng cho " + other.getName()
                            + " (mã nhân viên " + other.getId() + ")");
                });
        return code;
    }

    private Employee saveNow(Employee employee) {
        try {
            return employeeRepository.saveAndFlush(employee);
        } catch (DataIntegrityViolationException e) {
            // Hai người lưu cùng một mã cùng lúc nên cả hai đều qua được freeAttendanceCode
            if (String.valueOf(e.getMessage()).contains("uq_employees_attendance_code")) {
                throw new BadRequestException("Mã chấm công " + employee.getAttendanceCode() + " vừa được ghi cho nhân viên khác");
            }
            throw e;
        }
    }

    private void requireDepartment(Long departmentId) {
        if (departmentId != null && !departmentRepository.existsById(departmentId)) {
            throw new BadRequestException("Phòng ban không tồn tại: " + departmentId);
        }
    }

    private Employee findForUpdate(Long id) {
        return employeeRepository.findForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    private Employee find(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
    }

    /** Chỉ dùng cho hồ sơ nhập nhầm. Người đã có chấm công hoặc lương thì phải cho nghỉ việc. */
    @Transactional
    public void deleteEmployee(Long id) {
        Employee emp = find(id);
        if (attendanceRepository.existsByEmployeeId(id) || salaryRepository.existsByEmployeeId(id)) {
            throw new BadRequestException("Nhân viên đã có chấm công hoặc lương nên không xóa được. Hãy cho nghỉ việc.");
        }
        if (contractRepository.existsByEmployeeId(id)) {
            throw new BadRequestException("Nhân viên còn hợp đồng nên không xóa được. Hãy cho nghỉ việc, hoặc xóa hợp đồng trước nếu nhập nhầm.");
        }
        // Tài khoản ADMIN/HR vẫn giữ lại, database tự gỡ liên kết với nhân viên
        accountRepository.findByEmployeeId(id).ifPresent(account -> {
            if (account.getRole() == Role.EMPLOYEE) {
                accountRepository.delete(account);
            }
            recordEmployeeDeleted(account, emp);
        });
        departmentRepository.findByManagerId(id)
                .forEach(department -> recordManagerLeft(department, emp, "xóa hồ sơ"));
        // Các mức lương mất theo hồ sơ
        audit.record(AuditAction.BASE_SALARY_DELETED, id, AuditService.nameOf(emp), "Mọi mức lương, do xóa hồ sơ");
        employeeRepository.deleteById(id);
    }

    private void recordEmployeeDeleted(Account account, Employee emp) {
        boolean deleted = account.getRole() == Role.EMPLOYEE;
        audit.record(deleted ? AuditAction.ACCOUNT_DELETED : AuditAction.ACCOUNT_LINK_CHANGED,
                account.getId(), account.getUsername(), deleted
                        ? "Xóa theo hồ sơ của " + AuditService.nameOf(emp)
                        : AuditService.change(AuditService.nameOf(emp), "không gắn") + ", do xóa hồ sơ");
    }

    // GET ALL
    public List<EmployeeResponseDTO> getAllEmployees() {
        return mapToResponse(employeeRepository.findAllByOrderByIdAsc());
    }

    // GET BY ID
    public EmployeeResponseDTO getEmployeeById(Long id) {
        return mapToResponse(find(id));
    }

    public List<EmployeeResponseDTO> searchByName(String name) {
        return mapToResponse(employeeRepository.findByNameContainingIgnoreCase(name));
    }
}
