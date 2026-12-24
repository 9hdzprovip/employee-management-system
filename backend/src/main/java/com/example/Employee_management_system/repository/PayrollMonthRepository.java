package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.PayrollMonth;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PayrollMonthRepository extends JpaRepository<PayrollMonth, String> {
    /** Các tháng đã chốt mà nhân viên này có trong bảng lương */
    @Query("SELECT p.month FROM PayrollMonth p WHERE p.closedAt IS NOT NULL AND EXISTS "
            + "(SELECT 1 FROM SalaryMonthly s WHERE s.month = p.month AND s.employeeId = :employeeId) ORDER BY p.month")
    List<String> findClosedMonthsOf(Long employeeId);

    @Query("SELECT p.month FROM PayrollMonth p WHERE p.closedAt IS NOT NULL ORDER BY p.month")
    List<String> findClosedMonths();

    @Modifying
    @Query(value = "INSERT INTO payroll_months (month) VALUES (:month) ON CONFLICT DO NOTHING", nativeQuery = true)
    void createIfMissing(String month);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PayrollMonth p WHERE p.month = :month")
    PayrollMonth findForUpdate(String month);
}
