package com.example.Employee_management_system.repository;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceMonthlyRepository extends JpaRepository<AttendanceMonthly, Long> {
    List<AttendanceMonthly> findByMonth(String month);
    List<AttendanceMonthly> findByMonthAndEmployeeIdIn(String month, Collection<Long> employeeIds);
    Optional<AttendanceMonthly> findByEmployeeIdAndMonth(Long employeeId, String month);
    boolean existsByEmployeeId(Long employeeId);
    List<AttendanceMonthly> findByEmployeeIdOrderByMonthDesc(Long employeeId);
    @Modifying
    @Transactional
    void deleteByMonth(String month);
    List<AttendanceMonthly> findTop5ByMonthOrderByOvertimeHoursDesc(String month);

}