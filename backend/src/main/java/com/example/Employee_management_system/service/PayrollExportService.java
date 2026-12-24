package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.FileDownload;
import com.example.Employee_management_system.dto.PayrollLine;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.entity.PayrollMonth;
import com.example.Employee_management_system.entity.SalaryMonthly;
import com.example.Employee_management_system.exception.NotFoundException;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.repository.DepartmentRepository;
import com.example.Employee_management_system.repository.EmployeeRepository;
import com.example.Employee_management_system.repository.SalaryMonthlyRepository;
import com.example.Employee_management_system.util.PayrollWorkbook;
import com.example.Employee_management_system.util.PayslipPdf;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Xuất bảng lương ra Excel và phiếu lương ra PDF, từ số liệu đã tính và lưu. */
@Service
@RequiredArgsConstructor
public class PayrollExportService {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final SalaryMonthlyRepository salaryRepo;
    private final AttendanceMonthlyRepository attendanceRepo;
    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository departmentRepo;
    private final PayrollMonthService payrollMonths;
    private final PayrollSettingService payrollSettings;

    public FileDownload workbook(String month) {
        // Đọc trạng thái trước: nếu có người chốt ngay lúc này thì file chỉ ghi là nháp, không ghi nhầm là đã chốt
        PayrollMonth status = payrollMonths.get(month);
        List<SalaryMonthly> salaries = salaryRepo.findByMonth(month);
        if (salaries.isEmpty()) {
            throw new NotFoundException("Chưa tính lương tháng " + month);
        }
        Map<Long, Employee> employees = employeeRepo.findAll().stream()
                .collect(Collectors.toMap(Employee::getId, Function.identity()));
        Map<Long, String> departments = departmentRepo.findAll().stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        Map<Long, AttendanceMonthly> attendance = attendanceRepo.findByMonth(month).stream()
                .collect(Collectors.toMap(AttendanceMonthly::getEmployeeId, Function.identity()));

        BigDecimal standardDays = payrollSettings.settingFor(month).getStandardWorkDays();
        List<PayrollLine> lines = salaries.stream()
                .sorted(Comparator.comparing(SalaryMonthly::getEmployeeId))
                .map(salary -> {
                    Employee employee = employees.get(salary.getEmployeeId());
                    return PayrollLine.of(employee, departments.get(employee.getDepartmentId()),
                            attendance.get(employee.getId()), salary, standardDays, 2);
                })
                .toList();
        return new FileDownload("bang-luong-" + month + ".xlsx", XLSX, PayrollWorkbook.create(lines, status));
    }

    public FileDownload payslip(Long employeeId, String month) {
        PayrollMonth status = payrollMonths.get(month);
        SalaryMonthly salary = salaryRepo.findByEmployeeIdAndMonth(employeeId, month)
                .orElseThrow(() -> new NotFoundException("Chưa có lương tháng " + month));
        Employee employee = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên!"));
        String department = employee.getDepartmentId() == null ? null
                : departmentRepo.findById(employee.getDepartmentId()).map(Department::getName).orElse(null);
        // Phiếu lương làm tròn đến đồng, các khoản vẫn cộng đúng bằng số thực nhận
        PayrollLine line = PayrollLine.of(employee, department,
                attendanceRepo.findByEmployeeIdAndMonth(employeeId, month).orElse(null), salary,
                payrollSettings.settingFor(month).getStandardWorkDays(), 0);
        return new FileDownload("phieu-luong-" + month + "-" + line.employeeCode() + ".pdf",
                MediaType.APPLICATION_PDF, PayslipPdf.create(line, status));
    }
}
