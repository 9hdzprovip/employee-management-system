package com.example.Employee_management_system.repository;
import com.example.Employee_management_system.entity.SalaryMonthly;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SalaryMonthlyRepository extends JpaRepository<SalaryMonthly, Long> {
    List<SalaryMonthly> findByMonth(String month);
    Optional<SalaryMonthly> findByEmployeeIdAndMonth(Long employeeId, String month);
    boolean existsByEmployeeId(Long employeeId);
    List<SalaryMonthly> findByEmployeeIdOrderByMonthDesc(Long employeeId);
    @Modifying
    @Transactional
    void deleteByMonth(String month);
    @Query("SELECT SUM(s.finalSalary) FROM SalaryMonthly s WHERE s.month = :month")
    BigDecimal getTotalSalaryByMonth(String month);

}