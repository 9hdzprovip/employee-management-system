package com.example.Employee_management_system.service;

import com.example.Employee_management_system.dto.MyAttendanceDayDTO;
import com.example.Employee_management_system.dto.TeamMemberDTO;
import com.example.Employee_management_system.entity.AttendanceMonthly;
import com.example.Employee_management_system.entity.Department;
import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.repository.AttendanceMonthlyRepository;
import com.example.Employee_management_system.service.TeamAccessService.SelfAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Dữ liệu trưởng phòng được xem. Trưởng phòng thuộc phòng mình thì cũng thấy ngày công của mình. */
@Service
@RequiredArgsConstructor
public class TeamService {

    private final TeamAccessService teamAccess;
    private final AttendanceMonthlyRepository attendanceRepo;
    private final AttendanceService attendanceService;

    /** Gồm cả người đã nghỉ việc, để xem lại các tháng cũ. */
    public List<TeamMemberDTO> getMembers(Long accountId) {
        Map<Long, String> departments = teamAccess.requireManagedDepartments(accountId).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
        return teamAccess.getManagedEmployees(accountId, SelfAccess.ALLOWED).stream()
                .map(e -> new TeamMemberDTO(e.getId(), e.getName(), e.getPosition(), e.getDepartmentId(),
                        departments.get(e.getDepartmentId()), e.getHireDate(), e.getStatus(), e.getLastWorkDate()))
                .toList();
    }

    public List<AttendanceMonthly> getAttendance(Long accountId, String month) {
        List<Long> ids = teamAccess.getManagedEmployees(accountId, SelfAccess.ALLOWED).stream()
                .map(Employee::getId).toList();
        return attendanceRepo.findByMonthAndEmployeeIdIn(month, ids);
    }

    public List<MyAttendanceDayDTO> getAttendanceDays(Long accountId, Long employeeId, String month) {
        teamAccess.requireManagedEmployee(accountId, employeeId, SelfAccess.ALLOWED);
        return attendanceService.getDays(employeeId, month).stream().map(MyAttendanceDayDTO::from).toList();
    }
}
