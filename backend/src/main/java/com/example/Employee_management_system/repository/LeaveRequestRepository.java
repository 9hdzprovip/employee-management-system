package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.LeaveRequest;
import com.example.Employee_management_system.entity.LeaveStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    /** Khóa đơn đến hết transaction, để hai người không cùng xử lý một đơn. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM LeaveRequest r WHERE r.id = :id")
    Optional<LeaveRequest> findForUpdate(Long id);

    // Đơn luôn nằm gọn trong một năm, nên xét ngày bắt đầu là đủ
    List<LeaveRequest> findByFromDateBetweenOrderByIdDesc(LocalDate from, LocalDate to);
    List<LeaveRequest> findByEmployeeIdInAndFromDateBetweenOrderByIdDesc(Collection<Long> employeeIds, LocalDate from, LocalDate to);

    /** Các đơn có ít nhất một ngày nằm trong khoảng này. */
    @Query("SELECT r FROM LeaveRequest r WHERE r.employeeId = :employeeId AND r.status IN :statuses AND r.fromDate <= :to AND r.toDate >= :from")
    List<LeaveRequest> findOverlapping(Long employeeId, LocalDate from, LocalDate to, Collection<LeaveStatus> statuses);
}
