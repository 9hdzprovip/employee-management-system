package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.entity.AttendanceDay;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.AttendanceStatus;
import com.example.Employee_management_system.entity.AuditAction;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceDayRepository;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final AttendanceDayRepository dayRepo;
    private final EmployeeRepository employeeRepo;
    private final PayrollMonthService payrollMonths;
    private final AuditService audit;

    public List<AttendanceMonthly> getAttendanceByMonth(String month) {
        return attendanceRepo.findByMonth(month);
    }

    public List<AttendanceMonthly> getAttendanceByEmployee(Long employeeId) {
        return attendanceRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }

    /** Từng ngày của một người. Rỗng nếu tháng đó được nhập từ khi hệ thống chỉ lưu số tổng. */
    public List<AttendanceDay> getDays(Long employeeId, String month) {
        YearMonth range = parseMonth(month);
        return dayRepo.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateAsc(
                employeeId, range.atDay(1), range.atEndOfMonth());
    }

    private YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("Tháng phải có dạng yyyy-MM!");
        }
    }

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất dữ liệu cũ của tháng
    @Transactional
    public void processAttendance(List<DailyRecord> records, String month) {

        // 1) Validate tháng
        YearMonth expectedMonth = parseMonth(month);

        payrollMonths.lockOpenMonth(month);

        // 2) Validate tất cả record đều thuộc đúng tháng
        for (DailyRecord r : records) {
            YearMonth recordMonth = YearMonth.from(r.getDate());
            if (!recordMonth.equals(expectedMonth)) {
                throw new RuntimeException(
                        "Ngày " + r.getDate() + " không thuộc tháng " + month
                );
            }
        }

        // 3) Validate employee tồn tại và chưa nghỉ việc vào ngày đó
        Map<Long, Employee> employees = employeeRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        for (DailyRecord r : records) {
            Employee employee = employees.get(r.getEmployeeId());
            if (employee == null) {
                throw new BadRequestException("Mã nhân viên không tồn tại: " + r.getEmployeeId());
            }
            if (employee.getLastWorkDate() != null && r.getDate().isAfter(employee.getLastWorkDate())) {
                throw new BadRequestException(employee.getName() + " (mã " + employee.getId() + ") đã nghỉ việc từ sau ngày "
                        + employee.getLastWorkDate() + ", nhưng file có dòng ngày " + r.getDate());
            }
        }

        // 4) Mỗi người chỉ có một dòng cho mỗi ngày, nếu không ngày công bị cộng hai lần
        Set<String> seen = new HashSet<>();
        for (DailyRecord r : records) {
            if (!seen.add(r.getEmployeeId() + "|" + r.getDate())) {
                throw new BadRequestException("Nhân viên " + r.getEmployeeId()
                        + " có nhiều dòng cho ngày " + r.getDate());
            }
            // Viết theo chiều khẳng định để loại được cả NaN
            if (!(r.getOvertimeHours() >= 0 && r.getOvertimeHours() <= 24)) {
                throw new BadRequestException("Giờ tăng ca phải từ 0 đến 24: nhân viên " + r.getEmployeeId()
                        + ", ngày " + r.getDate());
            }
        }

        // 5) Thay toàn bộ dữ liệu cũ của tháng này (nếu upload lại)
        List<AttendanceDay> days = records.stream().map(this::toDay).toList();
        boolean replacing = !attendanceRepo.findByMonth(month).isEmpty();
        dayRepo.deleteBetween(expectedMonth.atDay(1), expectedMonth.atEndOfMonth());
        attendanceRepo.deleteByMonth(month);
        dayRepo.saveAll(days);

        // 6) Số tổng của tháng luôn tính từ dữ liệu từng ngày
        Map<Long, List<AttendanceDay>> grouped =
                days.stream().collect(Collectors.groupingBy(AttendanceDay::getEmployeeId));
        grouped.forEach((employeeId, own) -> attendanceRepo.save(total(employeeId, month, own)));

        audit.record(AuditAction.ATTENDANCE_IMPORTED, month, "Chấm công " + AuditService.month(month),
                grouped.size() + " người, " + days.size() + " dòng" + (replacing ? ", thay dữ liệu cũ của tháng" : ""));
    }

    private AttendanceDay toDay(DailyRecord r) {
        return AttendanceDay.builder()
                .employeeId(r.getEmployeeId())
                .workDate(r.getDate())
                .status(parseStatus(r.getStatus()))
                // Làm tròn như trong database, để số tổng khớp với tổng của các ngày
                .overtimeHours(Math.round(r.getOvertimeHours() * 100) / 100.0)
                .build();
    }

    private AttendanceStatus parseStatus(String status) {
        try {
            return AttendanceStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Trạng thái không hợp lệ: " + status + " (chỉ nhận WORK, LEAVE, ABSENT)");
        }
    }

    private AttendanceMonthly total(Long employeeId, String month, List<AttendanceDay> days) {
        return AttendanceMonthly.builder()
                .employeeId(employeeId)
                .month(month)
                .workDays(count(days, AttendanceStatus.WORK))
                .leaveDays(count(days, AttendanceStatus.LEAVE))
                .absentDays(count(days, AttendanceStatus.ABSENT))
                .overtimeHours(days.stream().mapToDouble(AttendanceDay::getOvertimeHours).sum())
                .build();
    }

    private int count(List<AttendanceDay> days, AttendanceStatus status) {
        return (int) days.stream().filter(d -> d.getStatus() == status).count();
    }
}
