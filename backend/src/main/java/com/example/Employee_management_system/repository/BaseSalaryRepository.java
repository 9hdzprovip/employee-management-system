package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.BaseSalary;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BaseSalaryRepository extends JpaRepository<BaseSalary, Long> {
    List<BaseSalary> findAllByOrderByEffectiveMonthAsc();
    List<BaseSalary> findByEmployeeIdOrderByEffectiveMonthAsc(Long employeeId);
    Optional<BaseSalary> findByEmployeeIdAndEffectiveMonth(Long employeeId, String effectiveMonth);
    long countByEmployeeId(Long employeeId);
}
