package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.EmployeeStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    List<Employee> findAllByOrderByIdAsc();
    long countByStatusNot(EmployeeStatus status);
    boolean existsByDepartmentIdAndStatusNot(Long departmentId, EmployeeStatus status);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    List<Employee> findByNameContainingIgnoreCase(String name);
}