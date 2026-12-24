package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.PayrollMonth;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PayrollMonthRepository extends JpaRepository<PayrollMonth, String> {
    @Modifying
    @Query(value = "INSERT INTO payroll_months (month) VALUES (:month) ON CONFLICT DO NOTHING", nativeQuery = true)
    void createIfMissing(String month);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PayrollMonth p WHERE p.month = :month")
    PayrollMonth findForUpdate(String month);
}
