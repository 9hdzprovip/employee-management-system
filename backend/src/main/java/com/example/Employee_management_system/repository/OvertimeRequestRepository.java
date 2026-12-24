package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.LeaveStatus;
import com.example.Employee_management_system.entity.OvertimeRequest;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OvertimeRequestRepository extends JpaRepository<OvertimeRequest, Long> {

    /** Khóa đơn đến hết transaction, để hai người không cùng xử lý một đơn. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM OvertimeRequest r WHERE r.id = :id")
    Optional<OvertimeRequest> findForUpdate(Long id);

    List<OvertimeRequest> findByWorkDateBetweenOrderByIdDesc(LocalDate from, LocalDate to);
    List<OvertimeRequest> findByEmployeeIdInAndWorkDateBetweenOrderByIdDesc(Collection<Long> employeeIds, LocalDate from, LocalDate to);
    List<OvertimeRequest> findByStatusAndWorkDateBetween(LeaveStatus status, LocalDate from, LocalDate to);
    boolean existsByEmployeeIdAndWorkDateAndStatusIn(Long employeeId, LocalDate workDate, Collection<LeaveStatus> statuses);
}
