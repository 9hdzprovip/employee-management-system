package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.ProfileRequest;
import com.example.Employee_management_system.entity.ProfileRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProfileRequestRepository extends JpaRepository<ProfileRequest, Long> {

    /** Khóa yêu cầu đến hết transaction, để hai người không cùng xử lý một yêu cầu. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ProfileRequest r WHERE r.id = :id")
    Optional<ProfileRequest> findForUpdate(Long id);

    boolean existsByEmployeeIdAndStatus(Long employeeId, ProfileRequestStatus status);
    List<ProfileRequest> findByEmployeeIdOrderByIdDesc(Long employeeId, Limit limit);
    /** Chờ lâu nhất đứng trước. */
    List<ProfileRequest> findByStatusOrderByIdAsc(ProfileRequestStatus status);
    List<ProfileRequest> findByStatusNotOrderByDecidedAtDesc(ProfileRequestStatus status, Limit limit);
}
