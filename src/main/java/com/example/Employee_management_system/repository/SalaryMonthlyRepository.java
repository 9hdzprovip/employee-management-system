package com.example.Employee_management_system.repository;
import com.example.Employee_management_system.entity.SalaryMonthly;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

import java.util.List;

public interface SalaryMonthlyRepository extends JpaRepository<SalaryMonthly, Long> {
    List<SalaryMonthly> findByMonth(String month);
    SalaryMonthly findByEmployeeIdAndMonth(Long employeeId, String month);
    @Modifying
    @Transactional
    void deleteByMonth(String month);
}