package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    List<Employee> findAllByOrderByIdAsc();

    /** Khóa hồ sơ đến hết transaction, để hai người sửa cùng lúc không ghi đè nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Employee e WHERE e.id = :id")
    Optional<Employee> findForUpdate(Long id);

    List<Employee> findByDepartmentIdInOrderByIdAsc(Collection<Long> departmentIds);
    long countByStatusNot(EmployeeStatus status);
    boolean existsByDepartmentIdAndStatusNot(Long departmentId, EmployeeStatus status);
    Optional<Employee> findByAttendanceCode(String attendanceCode);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    List<Employee> findByNameContainingIgnoreCase(String name);
}