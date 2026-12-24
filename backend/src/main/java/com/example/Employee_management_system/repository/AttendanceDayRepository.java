package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.AttendanceDay;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceDayRepository extends JpaRepository<AttendanceDay, Long> {
    List<AttendanceDay> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(Long employeeId, LocalDate from, LocalDate to);

    // Xóa ngay bằng một câu lệnh, để không vướng ràng buộc mỗi ngày một dòng khi ghi lại
    @Modifying
    @Query("DELETE FROM AttendanceDay d WHERE d.workDate BETWEEN :from AND :to")
    void deleteBetween(LocalDate from, LocalDate to);
}
