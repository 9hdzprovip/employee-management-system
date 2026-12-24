package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    List<Employee> findAllByOrderByIdAsc();
    boolean existsByPhone(String phone);
    long count();
    List<Employee> findByNameContainingIgnoreCase(String name);
}