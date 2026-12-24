package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.PayrollSetting;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface PayrollSettingRepository extends JpaRepository<PayrollSetting, Long> {
    List<PayrollSetting> findAllByOrderByEffectiveMonthAsc();
    Optional<PayrollSetting> findByEffectiveMonth(String effectiveMonth);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PayrollSetting s ORDER BY s.effectiveMonth")
    List<PayrollSetting> findAllForUpdate();
}
