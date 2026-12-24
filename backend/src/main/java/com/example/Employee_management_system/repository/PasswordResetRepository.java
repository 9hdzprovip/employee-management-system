package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.PasswordReset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {
    Optional<PasswordReset> findByTokenHash(String tokenHash);

    /** Đọc thẳng database, nên gọi sau khi khóa tài khoản sẽ thấy link vừa bị dùng ở request khác. */
    boolean existsByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);

    long countByAccountIdAndCreatedAtAfter(Long accountId, Instant since);

    @Modifying
    @Query("DELETE FROM PasswordReset r WHERE r.accountId = :accountId")
    void deleteByAccount(Long accountId);

    @Modifying
    @Query("DELETE FROM PasswordReset r WHERE r.createdAt < :before")
    void deleteCreatedBefore(Instant before);
}
