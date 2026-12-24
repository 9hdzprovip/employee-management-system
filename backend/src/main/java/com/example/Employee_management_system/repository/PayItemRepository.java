package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.PayItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PayItemRepository extends JpaRepository<PayItem, Long> {

    List<PayItem> findByEmployeeIdOrderByStartMonthDescIdDesc(Long employeeId);

    List<PayItem> findByEmployeeIdIn(Collection<Long> employeeIds);

    @Query("SELECT DISTINCT p.employeeId FROM PayItem p WHERE p.id IN :ids")
    List<Long> findEmployeeIdsOf(Collection<Long> ids);

    Optional<PayItem> findByIdAndEmployeeId(Long id, Long employeeId);

    // Tháng dạng yyyy-MM nên so sánh chuỗi cũng là so sánh thời gian
    @Query("SELECT p FROM PayItem p WHERE p.startMonth <= :month AND (p.endMonth IS NULL OR p.endMonth >= :month) ORDER BY p.id")
    List<PayItem> findCountedIn(String month);
}
