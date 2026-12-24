package com.example.Employee_management_system.repository;

import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.DaySource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AttendanceDayRepository extends JpaRepository<AttendanceDay, Long> {
    List<AttendanceDay> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(Long employeeId, LocalDate from, LocalDate to);
    List<AttendanceDay> findByEmployeeIdInAndWorkDateBetween(Collection<Long> employeeIds, LocalDate from, LocalDate to);
    List<AttendanceDay> findByWorkDateBetweenAndIssueNotNullOrderByWorkDateAscEmployeeIdAsc(LocalDate from, LocalDate to);
    Optional<AttendanceDay> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate workDate);
    List<AttendanceDay> findByWorkDateBetween(LocalDate from, LocalDate to);
    boolean existsByWorkDateBetween(LocalDate from, LocalDate to);
    long countByWorkDateBetweenAndIssueNotNull(LocalDate from, LocalDate to);
    long countByWorkDateBetweenAndSource(LocalDate from, LocalDate to, DaySource source);

    @Query("SELECT DISTINCT d.employeeId FROM AttendanceDay d WHERE d.workDate BETWEEN :from AND :to AND d.source = :source ORDER BY d.employeeId")
    List<Long> findEmployeeIdsWithDays(LocalDate from, LocalDate to, DaySource source);

    /** Người có ngày được trả lương trước khi vào làm hoặc sau khi nghỉ việc, ví dụ nghỉ việc được ghi nhận sau khi nhập chấm công. */
    @Query("""
            SELECT DISTINCT e.name FROM AttendanceDay d JOIN Employee e ON e.id = d.employeeId
            WHERE d.workDate BETWEEN :from AND :to AND (d.workDate < e.hireDate OR d.workDate > e.lastWorkDate)
                AND d.status <> com.example.Employee_management_system.entity.AttendanceStatus.ABSENT
            ORDER BY e.name
            """)
    List<String> findNamesPaidOutsideEmployment(LocalDate from, LocalDate to);

    // Xóa ngay bằng một câu lệnh, để không vướng ràng buộc mỗi ngày một dòng khi ghi lại
    @Modifying
    @Query("DELETE FROM AttendanceDay d WHERE d.workDate BETWEEN :from AND :to")
    void deleteBetween(LocalDate from, LocalDate to);

    List<AttendanceDay> findByEmployeeIdInAndWorkDateIn(Collection<Long> employeeIds, Collection<LocalDate> dates);
    List<AttendanceDay> findByEmployeeIdInAndWorkDateBetweenAndOvertimeHoursGreaterThan(
            Collection<Long> employeeIds, LocalDate from, LocalDate to, Double hours);

    /** Dọn chỗ để ghi lại từ máy chấm công, giữ các ngày đã sửa tay. */
    @Modifying
    @Query("DELETE FROM AttendanceDay d WHERE d.employeeId IN :employeeIds AND d.workDate IN :dates AND "
            + "d.source <> com.example.Employee_management_system.entity.DaySource.MANUAL")
    void deleteImported(Collection<Long> employeeIds, Collection<LocalDate> dates);
}
