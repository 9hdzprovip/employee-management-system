package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.ForbiddenException;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AccountRepository;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Tài khoản nào quản lý nhân viên nào. Quyền đi theo departments.manager_id chứ không phải một Role,
 * và luôn đọc từ database, nên đổi trưởng phòng là có hiệu lực ngay cả với phiên đang mở.
 * Chỉ phụ thuộc repository, để service nào cũng gọi được mà không tạo vòng phụ thuộc.
 */
@Service
@RequiredArgsConstructor
public class TeamAccessService {

    /** Trưởng phòng thuộc chính phòng mình quản lý thì có được thao tác lên bản thân không. */
    public enum SelfAccess {
        /** Được, dùng khi chỉ xem */
        ALLOWED,
        /** Không, dùng khi duyệt đơn */
        DENIED
    }

    private final AccountRepository accountRepo;
    private final DepartmentRepository departmentRepo;
    private final EmployeeRepository employeeRepo;

    public boolean managesAnyDepartment(Long accountId) {
        Long managerId = employeeIdOf(accountId);
        return managerId != null && !departmentRepo.findByManagerId(managerId).isEmpty();
    }

    /** Các phòng tài khoản này đang quản lý, luôn có ít nhất một. Không quản lý phòng nào thì báo lỗi 403. */
    public List<Department> requireManagedDepartments(Long accountId) {
        Long managerId = employeeIdOf(accountId);
        List<Department> departments = managerId == null ? List.of() : departmentRepo.findByManagerId(managerId);
        if (departments.isEmpty()) {
            throw new ForbiddenException("Bạn không quản lý phòng ban nào");
        }
        return departments;
    }

    /**
     * Mọi người trong các phòng tài khoản này quản lý, kể cả người đã nghỉ việc.
     * Không quản lý phòng nào thì báo lỗi 403.
     *
     * @param self DENIED thì bỏ chính trưởng phòng ra khỏi danh sách
     */
    public List<Employee> getManagedEmployees(Long accountId, SelfAccess self) {
        List<Long> departmentIds = requireManagedDepartments(accountId).stream().map(Department::getId).toList();
        Long managerId = employeeIdOf(accountId);
        return employeeRepo.findByDepartmentIdInOrderByIdAsc(departmentIds).stream()
                .filter(e -> self == SelfAccess.ALLOWED || !e.getId().equals(managerId))
                .toList();
    }

    /**
     * Bắt buộc tài khoản này phải đang quản lý phòng của nhân viên. Gọi trước mọi thao tác của trưởng phòng
     * lên một người, ở từng request.
     *
     * <p>Về chính bản thân trưởng phòng: với {@link SelfAccess#DENIED} thì luôn bị từ chối (403), kể cả khi họ
     * thuộc phòng mình quản lý. Duyệt đơn phải dùng giá trị này, để không ai tự duyệt đơn của mình.
     * Với {@link SelfAccess#ALLOWED} thì họ được xử lý như mọi người khác: chỉ được khi thuộc phòng mình quản lý.
     *
     * <p>Không xét trạng thái làm việc: người đã nghỉ việc vẫn thuộc phòng cũ.
     *
     * @return nhân viên đó
     * @throws ForbiddenException tài khoản không quản lý phòng nào, hoặc thao tác lên chính mình khi DENIED
     * @throws NotFoundException  nhân viên ở phòng khác hoặc không tồn tại; hai trường hợp báo giống hệt nhau
     */
    public Employee requireManagedEmployee(Long accountId, Long employeeId, SelfAccess self) {
        List<Long> departmentIds = requireManagedDepartments(accountId).stream().map(Department::getId).toList();
        if (self == SelfAccess.DENIED && employeeId.equals(employeeIdOf(accountId))) {
            throw new ForbiddenException("Bạn không thể tự làm việc này cho chính mình");
        }
        return employeeRepo.findById(employeeId)
                .filter(e -> departmentIds.contains(e.getDepartmentId()))
                .orElseThrow(() -> new NotFoundException("Không có nhân viên này trong phòng bạn quản lý"));
    }

    private Long employeeIdOf(Long accountId) {
        return accountRepo.findById(accountId).map(Account::getEmployeeId).orElse(null);
    }
}
