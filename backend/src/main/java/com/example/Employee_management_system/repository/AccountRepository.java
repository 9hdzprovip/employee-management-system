package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.Account;
import com.example.Employee_management_system.entity.Role;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    List<Account> findAllByOrderByIdAsc();
    Optional<Account> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByRole(Role role);
    Optional<Account> findByEmployeeId(Long employeeId);
    List<Account> findByEmployeeIdInAndEnabledTrueAndEmailNotNull(Collection<Long> employeeIds);

    /**
     * Khóa tài khoản đến hết transaction. Mỗi lần lưu ghi lại mọi cột, nên không khóa thì đổi mật khẩu
     * có thể trả lại quyền cũ mà nhật ký không biết.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id")
    Optional<Account> findForUpdate(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.employeeId = :employeeId")
    Optional<Account> findForUpdateByEmployeeId(Long employeeId);
}
