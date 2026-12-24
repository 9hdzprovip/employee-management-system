package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.Collection;

/** Không kế thừa JpaRepository, để không ai gọi được các hàm xóa. */
public interface AuditLogRepository extends Repository<AuditLog, Long> {
    AuditLog save(AuditLog log);

    Page<AuditLog> findByActionInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            Collection<AuditAction> actions, Instant from, Instant before, Pageable pageable);
}
