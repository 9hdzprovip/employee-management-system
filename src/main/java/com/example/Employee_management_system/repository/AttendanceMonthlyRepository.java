package com.example.Employee_management_system.repository;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AttendanceMonthlyRepository extends JpaRepository<AttendanceMonthly, Long> {
    List<AttendanceMonthly> findByMonth(String month);
    AttendanceMonthly findByEmployeeIdAndMonth(Long employeeId, String month);
}