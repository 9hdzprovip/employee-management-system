package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    List<Account> findAllByOrderByIdAsc();
    Optional<Account> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByRole(Role role);
    Optional<Account> findByEmployeeId(Long employeeId);
}
