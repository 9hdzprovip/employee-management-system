package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.DailyRecord;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceMonthlyRepository attendanceRepo;
    private final EmployeeRepository employeeRepo;
    private final PayrollMonthService payrollMonths;

    public List<AttendanceMonthly> getAttendanceByMonth(String month) {
        return attendanceRepo.findByMonth(month);
    }

    public List<AttendanceMonthly> getAttendanceByEmployee(Long employeeId) {
        return attendanceRepo.findByEmployeeIdOrderByMonthDesc(employeeId);
    }

    // Lỗi giữa chừng thì hoàn tác toàn bộ, không làm mất dữ liệu cũ của tháng
    @Transactional
    public void processAttendance(List<DailyRecord> records, String month) {

        // 1) Validate tháng
        YearMonth expectedMonth;
        try {
            expectedMonth = YearMonth.parse(month);
        } catch (Exception e) {
            throw new RuntimeException("Tháng phải có dạng yyyy-MM!");
        }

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

        // 5) Group theo employeeId
        Map<Long, List<DailyRecord>> grouped =
                records.stream().collect(Collectors.groupingBy(DailyRecord::getEmployeeId));

        // 6) Xóa dữ liệu cũ của tháng này (nếu upload lại)
        attendanceRepo.deleteByMonth(month);

        // 7) Tổng hợp từng nhân viên
        for (Map.Entry<Long, List<DailyRecord>> entry : grouped.entrySet()) {
            Long empId = entry.getKey();
            List<DailyRecord> list = entry.getValue();

            int workDays = 0;
            int leaveDays = 0;
            int absentDays = 0;
            double totalOvertime = 0;

            for (DailyRecord r : list) {
                switch (r.getStatus().toUpperCase()) {
                    case "WORK" -> workDays++;
                    case "LEAVE" -> leaveDays++;
                    case "ABSENT" -> absentDays++;
                    default -> throw new RuntimeException("Trạng thái không hợp lệ: " + r.getStatus() + " (chỉ nhận WORK, LEAVE, ABSENT)");
                }

                totalOvertime += r.getOvertimeHours();
            }

            AttendanceMonthly am = AttendanceMonthly.builder()
                    .employeeId(empId)
                    .month(month)
                    .workDays(workDays)
                    .leaveDays(leaveDays)
                    .absentDays(absentDays)
                    .overtimeHours(totalOvertime)
                    .build();
            attendanceRepo.save(am);

        }
    }
}
