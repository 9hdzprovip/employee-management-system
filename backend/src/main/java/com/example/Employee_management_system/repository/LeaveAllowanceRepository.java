package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.LeaveAllowance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveAllowanceRepository extends JpaRepository<LeaveAllowance, Long> {
    List<LeaveAllowance> findByYear(Integer year);
    Optional<LeaveAllowance> findByEmployeeIdAndYear(Long employeeId, Integer year);
}
