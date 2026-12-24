package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Dependent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface DependentRepository extends JpaRepository<Dependent, Long> {
    List<Dependent> findByEmployeeIdOrderByStartMonthAscIdAsc(Long employeeId);
    Optional<Dependent> findByIdAndEmployeeId(Long id, Long employeeId);
    List<Dependent> findByTaxCode(String taxCode);

    // Tháng dạng yyyy-MM nên so sánh chuỗi cũng là so sánh thời gian
    @Query("SELECT d FROM Dependent d WHERE d.startMonth <= :month AND (d.endMonth IS NULL OR d.endMonth >= :month)")
    List<Dependent> findCountedIn(String month);
}
