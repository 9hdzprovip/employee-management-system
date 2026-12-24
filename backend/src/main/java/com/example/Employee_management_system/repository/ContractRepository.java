package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, Long> {
    List<Contract> findAllByOrderByStartDateDescIdDesc();
    List<Contract> findByEmployeeIdOrderByStartDateAsc(Long employeeId);
    /** Hợp đồng còn hiệu lực ít nhất một ngày trong khoảng này. */
    @Query("""
            SELECT c FROM Contract c WHERE c.startDate <= :to
              AND (COALESCE(c.terminatedOn, c.endDate) IS NULL OR COALESCE(c.terminatedOn, c.endDate) >= :from)
            ORDER BY c.startDate""")
    List<Contract> findInForce(LocalDate from, LocalDate to);

    Optional<Contract> findByContractNumberIgnoreCase(String contractNumber);
    boolean existsByEmployeeId(Long employeeId);

    /** Hợp đồng chưa chấm dứt, hết hạn đến hết ngày until (kể cả đã quá hạn) của người đang làm việc và chưa ký hợp đồng kế tiếp. */
    @Query("""
            SELECT c FROM Contract c JOIN Employee e ON e.id = c.employeeId
            WHERE e.status <> com.example.Employee_management_system.entity.EmployeeStatus.RESIGNED
              AND c.terminatedOn IS NULL AND c.endDate <= :until
              AND NOT EXISTS (SELECT 1 FROM Contract n WHERE n.employeeId = c.employeeId AND n.startDate > c.endDate)
            ORDER BY c.endDate, c.id""")
    List<Contract> findExpiring(LocalDate until);

    /** Hợp đồng chấm dứt đến hết ngày until nhưng người đó vẫn đang làm việc và chưa ký hợp đồng kế tiếp. */
    @Query("""
            SELECT c FROM Contract c JOIN Employee e ON e.id = c.employeeId
            WHERE e.status <> com.example.Employee_management_system.entity.EmployeeStatus.RESIGNED
              AND c.terminatedOn <= :until
              AND NOT EXISTS (SELECT 1 FROM Contract n WHERE n.employeeId = c.employeeId AND n.startDate > c.terminatedOn)
            ORDER BY c.terminatedOn, c.id""")
    List<Contract> findTerminatedWithoutSuccessor(LocalDate until);
}
