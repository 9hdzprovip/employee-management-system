package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.EmployeeProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EmployeeProfileRepository extends JpaRepository<EmployeeProfile, Long> {
    /** Hồ sơ của người khác đang dùng số này. Số định danh có thể nằm ở ô CCCD hoặc ô mã số thuế. */
    @Query("SELECT p FROM EmployeeProfile p WHERE p.employeeId <> :employeeId AND (p.citizenId = :number OR p.taxCode = :number)")
    List<EmployeeProfile> findOthersUsing(String number, Long employeeId);
}
