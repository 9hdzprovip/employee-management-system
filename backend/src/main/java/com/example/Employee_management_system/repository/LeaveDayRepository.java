package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.LeaveDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface LeaveDayRepository extends JpaRepository<LeaveDay, Long> {
    List<LeaveDay> findByLeaveDateBetween(LocalDate from, LocalDate to);
    List<LeaveDay> findByEmployeeIdInAndLeaveDateBetween(Collection<Long> employeeIds, LocalDate from, LocalDate to);
    List<LeaveDay> findByRequestIdIn(Collection<Long> requestIds);

    // Xóa ngay bằng một câu lệnh, để số phép tính sau đó không còn các ngày này
    @Modifying
    @Query("DELETE FROM LeaveDay d WHERE d.requestId = :requestId")
    void deleteByRequest(Long requestId);
}
